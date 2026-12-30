package et.kushneta.model;

import et.kushneta.routing.Route;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public class Order {
    private final String orderId;
    private final String customerId;
    private final String restaurantId;
    private final String pickupLocationId;
    private final String destinationId;
    private final List<OrderLine> orderLines;
    private final DeliveryType deliveryType;
    private final BigDecimal deliveryFee;
    private Route deliveryRoute;
    private final Instant placedAt;

    // The simulation worker also reads this status.
    private volatile OrderStatus status = OrderStatus.PENDING;
    private Instant transitStartedAt;
    private String driverId;
    private String vehicleId;
    private Instant deliveredAt;

    public Order(String orderId, String customerId, String restaurantId,
                 String pickupLocationId, String destinationId, List<OrderLine> orderLines,
                 DeliveryType deliveryType, BigDecimal deliveryFee) {
        this(orderId, customerId, restaurantId, pickupLocationId, destinationId,
                orderLines, deliveryType, deliveryFee, null);
    }

    public Order(String orderId, String customerId, String restaurantId,
                 String pickupLocationId, String destinationId, List<OrderLine> orderLines,
                 DeliveryType deliveryType, BigDecimal deliveryFee, Route deliveryRoute) {
        this(orderId, customerId, restaurantId, pickupLocationId, destinationId, orderLines,
                deliveryType, deliveryFee, deliveryRoute, Instant.now());
    }

    private Order(String orderId, String customerId, String restaurantId,
                  String pickupLocationId, String destinationId, List<OrderLine> orderLines,
                  DeliveryType deliveryType, BigDecimal deliveryFee, Route deliveryRoute, Instant placedAt) {
        this.orderId = requireId(orderId, "Order ID");
        this.customerId = requireId(customerId, "Customer ID");
        this.restaurantId = requireId(restaurantId, "Restaurant ID");
        this.pickupLocationId = requireId(pickupLocationId, "Pickup location");
        this.destinationId = requireId(destinationId, "Destination");

        if (orderLines == null || orderLines.isEmpty()) {
            throw new IllegalArgumentException("An order needs at least one line.");
        }
        for (OrderLine line : orderLines) {
            if (line == null) {
                throw new IllegalArgumentException("Order lines cannot contain null.");
            }
        }
        if (deliveryType == null) {
            throw new IllegalArgumentException("Delivery type is required.");
        }
        if (deliveryFee == null || deliveryFee.signum() < 0) {
            throw new IllegalArgumentException("Delivery fee must be zero or greater.");
        }

        this.orderLines = List.copyOf(orderLines);
        this.deliveryType = deliveryType;
        this.deliveryFee = deliveryFee;
        this.deliveryRoute = deliveryRoute;
        this.placedAt = placedAt;
    }

    // Restore the original receipt and timestamps without repeating checkout or driver actions.
    public static Order restore(String id, String customerId, String restaurantId, String pickup,
                                String destination, List<OrderLine> lines, DeliveryType type,
                                BigDecimal fee, Route route, Instant placed, OrderStatus status,
                                Driver driver, String vehicleId, Instant started, Instant delivered) {
        Order order = new Order(id, customerId, restaurantId, pickup, destination, lines, type, fee, route, placed);
        boolean hasStarted = status == OrderStatus.IN_TRANSIT || status == OrderStatus.DELIVERED;
        if (!pickup.equals(route.getLocations().getFirst()) || !destination.equals(route.getLocations().getLast())
                || (started != null) != hasStarted || (delivered != null) != (status == OrderStatus.DELIVERED)
                || (started != null && started.isBefore(placed))
                || (delivered != null && delivered.isBefore(started))) {
            throw new IllegalArgumentException("Invalid route or delivery times.");
        }
        if (status == OrderStatus.PENDING) {
            if (driver != null || vehicleId != null) throw new IllegalArgumentException("Pending order has a driver.");
            return order;
        }
        if (driver == null) throw new IllegalArgumentException("Missing driver.");
        order.driverId = driver.getUserId();
        order.vehicleId = requireId(vehicleId, "Vehicle ID");
        order.transitStartedAt = started;
        order.deliveredAt = delivered;
        order.status = status;
        if (status != OrderStatus.DELIVERED) driver.restoreDelivery(order);
        return order;
    }

    private static String requireId(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required.");
        }
        return value;
    }

    public BigDecimal calculateFoodSubtotal() {
        BigDecimal subtotal = BigDecimal.ZERO;
        for (OrderLine line : orderLines) {
            subtotal = subtotal.add(line.calculateSubTotal());
        }
        return subtotal;
    }

    public BigDecimal calculateTotalPrice() {
        return calculateFoodSubtotal().add(deliveryFee);
    }

    public long calculateTotalWeight() {
        long grams = 0;
        for (OrderLine line : orderLines) {
            // Widen before multiplication so a large line cannot overflow an int.
            long lineWeight = (long) line.getUnitWeightGrams() * line.getQuantity();
            grams = Math.addExact(grams, lineWeight);
        }
        return grams;
    }

    public int getTotalQuantity() {
        int quantity = 0;
        for (OrderLine line : orderLines) {
            quantity = Math.addExact(quantity, line.getQuantity());
        }
        return quantity;
    }

    public void assignDriver(Driver driver) {
        assignDriver(driver, deliveryRoute);
    }

    public void assignDriver(Driver driver, Route currentRoute) {
        requireStatus(OrderStatus.PENDING);
        if (driver == null) {
            throw new IllegalArgumentException("A driver is required.");
        }
        driver.acceptDelivery(this);
        deliveryRoute = currentRoute;
        driverId = driver.getUserId();
        vehicleId = driver.getVehicle().getVehicleId();
        status = OrderStatus.ASSIGNED;
    }

    public void pickUp(Driver driver) {
        requireAssignedDriver(driver, OrderStatus.ASSIGNED);
        driver.updateLocation(pickupLocationId);
        status = OrderStatus.PICKED_UP;
    }

    public void startTransit(Driver driver) {
        requireAssignedDriver(driver, OrderStatus.PICKED_UP);
        transitStartedAt = Instant.now();
        status = OrderStatus.IN_TRANSIT;
    }

    public void completeDelivery(Driver driver) {
        requireAssignedDriver(driver, OrderStatus.IN_TRANSIT);
        driver.finishDelivery(this);
        deliveredAt = Instant.now();
        status = OrderStatus.DELIVERED;
    }

    private void requireStatus(OrderStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Order " + orderId + " must be " + expected + " but is " + status);
        }
    }

    private void requireAssignedDriver(Driver driver, OrderStatus expected) {
        requireStatus(expected);
        if (driver == null || !driver.isAssignedTo(this)) {
            throw new IllegalArgumentException("Only the assigned driver can update this delivery.");
        }
        if (!driver.isActive() || !driver.isOnDuty()) {
            throw new IllegalStateException("Driver must be active and on duty.");
        }
    }

    public String getOrderId() { return orderId; }
    public String getCustomerId() { return customerId; }
    public String getRestaurantId() { return restaurantId; }
    public String getPickupLocationId() { return pickupLocationId; }
    public String getDestinationId() { return destinationId; }
    public List<OrderLine> getOrderLines() { return orderLines; }
    public DeliveryType getDeliveryType() { return deliveryType; }
    public BigDecimal getDeliveryFee() { return deliveryFee; }
    public Route getDeliveryRoute() { return deliveryRoute; }
    public Instant getPlacedAt() { return placedAt; }
    public Instant getTransitStartedAt() { return transitStartedAt; }
    public OrderStatus getStatus() { return status; }
    public String getDriverId() { return driverId; }
    public String getVehicleId() { return vehicleId; }
    public Instant getDeliveredAt() { return deliveredAt; }
}
