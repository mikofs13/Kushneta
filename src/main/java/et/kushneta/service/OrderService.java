package et.kushneta.service;

import et.kushneta.dispatch.AssignmentStrategy;
import et.kushneta.dispatch.Recommendation;
import et.kushneta.model.*;
import et.kushneta.routing.DijkstraRouter;
import et.kushneta.routing.RoadGraph;
import et.kushneta.routing.Road;
import et.kushneta.routing.Route;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;


public class OrderService {
    private final Map<String, Order> orders;
    private final AuthService auth;
    private final DispatchService dispatch;
    private final RoadGraph map;
    private final DijkstraRouter router = new DijkstraRouter();

    public OrderService(AuthService auth) {
        this(auth, auth.state.map);
    }

    public OrderService(AuthService auth, RoadGraph map) {
        this.auth = java.util.Objects.requireNonNull(auth);
        this.orders = auth.state.orders;
        // The supplied map seeds a new project. A saved map keeps its road closures.
        if (auth.state.map.getLocations().isEmpty()) auth.state.map = java.util.Objects.requireNonNull(map);
        this.map = auth.state.map;
        this.dispatch = new DispatchService(this.map);
    }

    public List<String> locations() {
        return map.getLocations().stream().sorted().toList();
    }

    public Optional<Route> pickupRoute(Driver driver, String orderId) {
        Order order = requireOrder(driver, orderId);
        return router.shortestPath(map, driver.getCurrentLocationId(), order.getPickupLocationId());
    }

    public Restaurant restaurantFor(User user, String orderId) {
        Order order = requireOrder(user, orderId);
        return auth.state.restaurants.stream()
                .filter(r -> r.getRestaurantId().equals(order.getRestaurantId())).findFirst().orElse(null);
    }

    public void addRestaurant(Dispatcher dispatcher, Restaurant restaurant) {
        auth.requireCurrent(dispatcher);
        if (!map.hasLocation(restaurant.getLocationId())) throw new IllegalArgumentException("Unknown location.");
        for (Restaurant existing : auth.state.restaurants) {
            if (existing.getRestaurantId().equals(restaurant.getRestaurantId())) {
                throw new IllegalArgumentException("Duplicate restaurant ID.");
            }
        }
        auth.state.restaurants.add(restaurant);
        auth.saveChanges();
    }

    public List<Restaurant> restaurants(User user) {
        auth.requireCurrent(user);
        if (user instanceof Dispatcher) return List.copyOf(auth.state.restaurants);
        return auth.state.restaurants.stream().filter(Restaurant::isOpen).toList();
    }

    public List<Road> roadsFrom(Dispatcher dispatcher, String location) {
        auth.requireCurrent(dispatcher);
        return map.getRoadsFrom(location);
    }

    public void setRoadOpen(Dispatcher dispatcher, String from, String to, boolean open) {
        auth.requireCurrent(dispatcher);
        map.setRoadOpen(from, to, open);
        auth.saveChanges();
    }

    public int deliveryProgress(User user, String orderId) {
        return auth.state.progress(requireOrder(user, orderId));
    }

    private Route findRoute(String from, String to) {
        return router.shortestPath(map, from, to).orElseThrow(
                () -> new IllegalStateException("No open route from " + from + " to " + to + "."));
    }

    public static final class Quote {
        private final Customer customer;
        private final Cart cart;
        private final String pickup;
        private final String destination;
        private final DeliveryType type;
        private final Route route;
        private final BigDecimal fee;
        private final List<OrderLine> lines;
        private boolean confirmed;

        private Quote(Customer customer, Cart cart, String destination, DeliveryType type, Route route) {
            this.customer = customer;
            this.cart = cart;
            this.pickup = cart.getRestaurant().getLocationId();
            this.destination = destination;
            this.type = type;
            this.route = route;
            this.fee = PricingService.calculateDeliveryFee(route.getTotalMetres(), type);
            this.lines = cart.createOrderLines();
        }

        public List<OrderLine> getLines() { return lines; }
        public Route getRoute() { return route; }
        public long getEstimatedMinutes() { return PricingService.estimateMinutes(route.getTotalMetres()); }
        public BigDecimal getDeliveryFee() { return fee; }

        public BigDecimal getTotalPrice() {
            BigDecimal total = fee;
            for (OrderLine line : lines) {
                total = total.add(line.calculateSubTotal());
            }
            return total;
        }

        private void revalidate() {
            if (confirmed) {
                throw new IllegalStateException("This purchase has already been confirmed.");
            }
            Restaurant restaurant = cart.getRestaurant();
            if (!restaurant.isOpen() || !pickup.equals(restaurant.getLocationId())
                    || cart.getDistinctItemCount() != lines.size()) {
                throw new IllegalStateException("Restaurant or cart changed. Review a new quote.");
            }
            for (OrderLine line : lines) {
                MenuItem item = restaurant.findMenuItem(line.getItemId());
                if (item == null || cart.getQuantity(line.getItemId()) != line.getQuantity()
                        || !item.isOrderable(line.getQuantity())
                        || item.getPrice().compareTo(line.getUnitPrice()) != 0) {
                    throw new IllegalStateException("Review the updated selection for " + line.getItemName());
                }
            }
        }
    }

    public Quote quote(Customer customer, Cart cart, String destination, DeliveryType type) {
        auth.requireCurrent(customer);
        if (cart == null || destination == null || destination.isBlank() || type == null) {
            throw new IllegalArgumentException("Provide a cart, destination and delivery type.");
        }
        Route route = findRoute(cart.getRestaurant().getLocationId(), destination);
        return new Quote(customer, cart, destination, type, route);
    }

    public Order placeOrder(Customer customer, Quote quote) {
        auth.requireCurrent(customer);
        if (quote == null || quote.customer != customer) {
            throw new IllegalArgumentException("The customer must confirm their own quote.");
        }
        quote.revalidate();
        Restaurant restaurant = quote.cart.getRestaurant();
        if (auth.isPersistent() && !auth.state.restaurants.contains(restaurant)) {
            throw new IllegalStateException("Use a restaurant from the saved catalog.");
        }
        Route currentRoute = findRoute(quote.pickup, quote.destination);
        if (currentRoute.getTotalMetres() != quote.route.getTotalMetres()) {
            throw new IllegalStateException("Delivery distance changed. Review a new quote.");
        }
        Order order = new Order("ORD-" + UUID.randomUUID(), customer.getUserId(),
                restaurant.getRestaurantId(), quote.pickup, quote.destination, quote.lines, quote.type,
                quote.fee, currentRoute);

        // Every line has passed validation before the first stock change.
        for (OrderLine line : quote.lines) {
            restaurant.findMenuItem(line.getItemId()).reduceStock(line.getQuantity());
        }
        orders.put(order.getOrderId(), order);
        auth.saveChanges();
        quote.confirmed = true;
        quote.cart.clear();
        return order;
    }

    public Optional<Order> findOrder(User user, String orderId) {
        auth.requireCurrent(user);
        Order order = orders.get(orderId);
        if (order == null) return Optional.empty();
        boolean visible = switch (user.getRole()) {
            case DISPATCHER -> true;
            case CUSTOMER -> user.getUserId().equals(order.getCustomerId());
            case DRIVER -> user.getUserId().equals(order.getDriverId());
        };
        return visible ? Optional.of(order) : Optional.empty();
    }

    public List<Order> getCustomerHistory(Customer customer) {
        auth.requireCurrent(customer);
        return matching(order -> customer.getUserId().equals(order.getCustomerId()));
    }

    public List<Order> getPendingOrders(Dispatcher dispatcher) {
        auth.requireCurrent(dispatcher);
        // Stable sorting retains insertion order when two timestamps are equal.
        return orders.values().stream()
                .filter(order -> order.getStatus() == OrderStatus.PENDING)
                .sorted(Comparator.comparing((Order order) -> order.getDeliveryType() != DeliveryType.EXPRESS)
                        .thenComparing(Order::getPlacedAt))
                .toList();
    }

    public List<Order> getActiveDeliveries(Dispatcher dispatcher) {
        auth.requireCurrent(dispatcher);
        return matching(OrderService::isActiveDelivery);
    }

    public List<Order> getCompletedDeliveries(Dispatcher dispatcher) {
        auth.requireCurrent(dispatcher);
        return matching(order -> order.getStatus() == OrderStatus.DELIVERED);
    }

    public DeliveryReport report(Dispatcher dispatcher, LocalDate from, LocalDate to) {
        auth.requireCurrent(dispatcher);
        if (from == null || to == null || from.isAfter(to)) {
            throw new IllegalArgumentException("Choose a valid start and end date.");
        }
        BigDecimal fees = BigDecimal.ZERO;
        BigDecimal food = BigDecimal.ZERO;
        int completed = 0;
        Map<String, Integer> counts = new LinkedHashMap<>();
        ZoneId zone = ZoneId.systemDefault();
        for (Order order : getCompletedDeliveries(dispatcher)) {
            LocalDate day = order.getDeliveredAt().atZone(zone).toLocalDate();
            if (day.isBefore(from) || day.isAfter(to)) continue;

            completed++;
            fees = fees.add(order.getDeliveryFee());
            food = food.add(order.calculateFoodSubtotal());
            String id = order.getDriverId();
            counts.put(id, counts.getOrDefault(id, 0) + 1);
        }

        // Work in progress is a live count, independent of the report dates.
        List<Order> active = getActiveDeliveries(dispatcher);
        List<DeliveryReport.Workload> rows = new ArrayList<>();
        for (Driver driver : auth.drivers()) {
            String id = driver.getUserId();
            int jobs = 0;
            for (Order order : active) {
                if (id.equals(order.getDriverId())) jobs++;
            }
            rows.add(new DeliveryReport.Workload(id, driver.getDisplayName(), counts.getOrDefault(id, 0), jobs));
        }
        return new DeliveryReport(completed, fees, food, active.size(), List.copyOf(rows));
    }

    public List<Order> getDriverAssignments(Driver driver) {
        auth.requireCurrent(driver);
        return matching(order -> isActiveDelivery(order) && driver.getUserId().equals(order.getDriverId()));
    }

    private Order pendingOrder(Dispatcher dispatcher, String orderId) {
        auth.requireCurrent(dispatcher);
        Order order = requireOrder(dispatcher, orderId);
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new IllegalStateException("Only pending orders can be assigned.");
        }
        return order;
    }

    public Recommendation recommend(Dispatcher dispatcher, String orderId, AssignmentStrategy strategy) {
        Order order = pendingOrder(dispatcher, orderId);
        return dispatch.recommend(order, auth.drivers(), getActiveDeliveries(dispatcher), strategy);
    }

    public Route assignDriver(Dispatcher dispatcher, String orderId, Driver driver) {
        Order order = pendingOrder(dispatcher, orderId);
        auth.requireRegisteredDriver(driver);
        Route pickup = dispatch.confirm(order, driver, getActiveDeliveries(dispatcher));
        auth.saveChanges();
        return pickup;
    }

    public void pickUp(Driver driver, String orderId) {
        requireOrder(driver, orderId).pickUp(driver);
        auth.saveChanges();
    }

    public void startTransit(Driver driver, String orderId) {
        Order order = requireOrder(driver, orderId);
        order.startTransit(driver);
        auth.saveChanges();
        if (auth.isPersistent()) auth.state.startTrip(order);
    }

    public void completeDelivery(Driver driver, String orderId) {
        requireOrder(driver, orderId).completeDelivery(driver);
        auth.state.stopTrip(orderId);
        auth.saveChanges();
    }

    private Order requireOrder(User user, String orderId) {
        return findOrder(user, orderId).orElseThrow(() -> new IllegalArgumentException("Order not found."));
    }

    private List<Order> matching(Predicate<Order> condition) {
        return orders.values().stream().filter(condition).toList();
    }

    private static boolean isActiveDelivery(Order order) {
        return switch (order.getStatus()) {
            case ASSIGNED, PICKED_UP, IN_TRANSIT -> true;
            case PENDING, DELIVERED -> false;
        };
    }
}
