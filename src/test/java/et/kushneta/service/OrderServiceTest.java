package et.kushneta.service;

import et.kushneta.model.*;
import et.kushneta.routing.RoadGraph;

import java.math.BigDecimal;
import java.util.List;

// Run this class directly in IntelliJ, just like OrderTest.
public class OrderServiceTest {
    private final char[] password = "test-only passphrase".toCharArray();
    private final AuthService auth = new AuthService();
    private final RoadGraph map = new RoadGraph();
    private final OrderService service = new OrderService(auth, map);
    private final Dispatcher dispatcher = auth.setupDispatcher("selam", "Selam", password);
    private final Customer customer = auth.registerCustomer("abel", "Abel", password);
    private final Customer other = auth.registerCustomer("hana", "Hana", password);

    private void signIn(User user) {
        auth.logout();
        auth.login(user.getUserName(), password);
    }

    private final Restaurant cafe = new Restaurant("R1", "Maya Cafe", "Lebu", "0912345678", true);
    private final MenuItem pizza = new MenuItem("P", "Pizza", BigDecimal.valueOf(1200), 800, 30, true);
    private final MenuItem juice = new MenuItem("J", "Juice", BigDecimal.valueOf(400), 200, 12, true);

    private OrderServiceTest() {
        map.addLocation("Lebu");
        map.addLocation("Bole");
        map.addLocation("Megenagna");
        map.addRoad("Lebu", "Bole", 3000);
        map.addRoad("Megenagna", "Lebu", 1000);
        cafe.addMenuItem(pizza);
        cafe.addMenuItem(juice);
    }

    public static void main(String[] args) {
        new OrderServiceTest().checkoutAndHistory();
        new OrderServiceTest().rejectedCheckout();
        new OrderServiceTest().priorityAndDispatch();
        System.out.println("All order service checks passed.");
    }

    private Cart cart() {
        Cart cart = new Cart(cafe);
        cart.addItem("P", 1);
        cart.addItem("P", 1);
        cart.addItem("J", 1);
        return cart;
    }

    private OrderService.Quote quote(Customer buyer, Cart cart, DeliveryType type) {
        return service.quote(buyer, cart, "Bole", type);
    }

    private void checkoutAndHistory() {
        Cart cart = cart();
        signIn(customer);
        var quote = quote(customer, cart, DeliveryType.EXPRESS);
        signIn(dispatcher);
        check(service.getPendingOrders(dispatcher).isEmpty() && pizza.getStockQuantity() == 30, "Preview");
        signIn(other);
        reject(() -> service.placeOrder(other, quote));
        signIn(customer);
        Order order = service.placeOrder(customer, quote);
        check(cart.isEmpty() && order.getStatus() == OrderStatus.PENDING, "Checkout");
        cart.addItem("P", 2);
        cart.addItem("J", 1);
        reject(() -> service.placeOrder(customer, quote));
        check(pizza.getStockQuantity() == 28 && juice.getStockQuantity() == 11, "Duplicate stock deduction");
        check(service.getCustomerHistory(customer).equals(List.of(order)), "Customer history");
        signIn(other);
        check(service.getCustomerHistory(other).isEmpty(), "History leaked");
        check(service.findOrder(other, order.getOrderId()).isEmpty(), "Lookup leaked");
        signIn(customer);
        check(service.findOrder(customer, order.getOrderId()).orElseThrow() == order, "Customer lookup");
        signIn(dispatcher);
        check(service.findOrder(dispatcher, "UNKNOWN").isEmpty(), "Unknown ID");
        pizza.updatePrice(BigDecimal.ONE);
        check(order.calculateTotalPrice().compareTo(BigDecimal.valueOf(2885)) == 0, "Historical price");
    }

    private void rejectedCheckout() {
        signIn(customer);
        Cart cart = cart();
        reject(() -> quote(customer, new Cart(cafe), DeliveryType.STANDARD));
        reject(() -> service.quote(customer, cart, " ", DeliveryType.EXPRESS));
        reject(() -> service.quote(customer, cart, "Bole", null));
        var quote = quote(customer, cart, DeliveryType.EXPRESS);
        map.setRoadOpen("Lebu", "Bole", false);
        reject(() -> service.placeOrder(customer, quote));
        map.setRoadOpen("Lebu", "Bole", true);
        customer.deactivate();
        reject(() -> service.placeOrder(customer, quote));
        customer.activate();
        signIn(customer);
        cafe.closeRestaurant();
        reject(() -> service.placeOrder(customer, quote));
        cafe.openRestaurant();
        cart.updateQuantity("J", 2);
        reject(() -> service.placeOrder(customer, quote));
        cart.updateQuantity("J", 1);
        juice.setAvailable(false);
        reject(() -> service.placeOrder(customer, quote));
        juice.setAvailable(true);
        juice.updatePrice(BigDecimal.TEN);
        reject(() -> service.placeOrder(customer, quote));
        var revised = quote(customer, cart, DeliveryType.EXPRESS);
        juice.reduceStock(12);
        reject(() -> service.placeOrder(customer, revised));
        check(service.getCustomerHistory(customer).isEmpty(), "Rejected order saved");
        check(pizza.getStockQuantity() == 30 && juice.getStockQuantity() == 0, "Partial deduction");
        check(cart.getTotalQuantity() == 3, "Lost cart after rejection");
    }

    private Driver driver(String id, String vehicleId) {
        Driver driver = auth.createDriver("kaleb" + id, "Kaleb", password, "Megenagna");
        driver.assignVehicle(new Motorcycle(vehicleId, "MOTO-" + vehicleId));
        driver.goOnDuty();
        return driver;
    }

    private void priorityAndDispatch() {
        signIn(customer);
        Order standard = service.placeOrder(customer, quote(customer, cart(), DeliveryType.STANDARD));
        signIn(other);
        Order first = service.placeOrder(other, quote(other, cart(), DeliveryType.EXPRESS));
        signIn(customer);
        Order second = service.placeOrder(customer, quote(customer, cart(), DeliveryType.EXPRESS));
        signIn(dispatcher);
        check(service.getPendingOrders(dispatcher).equals(List.of(first, second, standard)), "Queue order");
        signIn(customer);
        check(service.getCustomerHistory(customer).equals(List.of(standard, second)), "Separate repeat purchases");
        signIn(dispatcher);
        Driver driver = driver("DR1", "V1");
        Driver backup = driver("DR2", "V2");
        String id = first.getOrderId();
        dispatcher.deactivate();
        reject(() -> service.assignDriver(dispatcher, id, driver));
        dispatcher.activate();
        signIn(dispatcher);
        reject(() -> service.assignDriver(dispatcher, "UNKNOWN", driver));
        service.assignDriver(dispatcher, id, driver);
        signIn(driver);
        check(service.getDriverAssignments(driver).equals(List.of(first)), "Driver workload");
        signIn(dispatcher);
        check(service.getActiveDeliveries(dispatcher).equals(List.of(first)), "Active list");
        signIn(backup);
        check(service.getDriverAssignments(backup).isEmpty(), "Unassigned driver");
        signIn(dispatcher);
        reject(() -> service.assignDriver(dispatcher, id, backup));
        reject(() -> service.assignDriver(dispatcher, second.getOrderId(), driver));
        reject(() -> service.assignDriver(dispatcher, second.getOrderId(), driver("DR3", "V1")));
        Driver impostor = new Driver(driver.getUserId(), "Kaleb", driver.getUserName(), "Lebu");
        impostor.assignVehicle(new Motorcycle("V3", "MOTO-V3"));
        impostor.goOnDuty();
        reject(() -> service.assignDriver(dispatcher, second.getOrderId(), impostor));
        signIn(backup);
        reject(() -> service.pickUp(backup, id));
        signIn(driver);
        reject(() -> service.completeDelivery(driver, id));
        service.pickUp(driver, id);
        service.startTransit(driver, id);
        signIn(dispatcher);
        check(service.getActiveDeliveries(dispatcher).equals(List.of(first)), "In transit");
        signIn(driver);
        service.completeDelivery(driver, id);
        reject(() -> service.completeDelivery(driver, id));
        check(service.getDriverAssignments(driver).isEmpty(),
                "Workload after completion");
        signIn(dispatcher);
        check(service.getActiveDeliveries(dispatcher).isEmpty(), "Active list after completion");
        check(service.getCompletedDeliveries(dispatcher).equals(List.of(first)), "Delivery history");
        signIn(other);
        check(service.findOrder(other, id).orElseThrow().getStatus() == OrderStatus.DELIVERED, "Customer tracking");
        signIn(dispatcher);
        service.assignDriver(dispatcher, second.getOrderId(), driver);
        check(service.getPendingOrders(dispatcher).equals(List.of(standard)), "Driver reuse");
    }

    private static void reject(Runnable action) {
        try {
            action.run();
        } catch (IllegalStateException | IllegalArgumentException | SecurityException expected) {
            return;
        }
        throw new AssertionError("Invalid operation was accepted.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
