package et.kushneta.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// Run this main method directly, like OrderTest.
public class DeliveryLifecycleTest {
    public static void main(String[] args) {
        testAssignmentEligibility();
        testDeliveryAndRelease();
        testInterruptedShift();
        System.out.println("All delivery lifecycle checks passed.");
    }

    private static Order order(String id, int grams, int quantity) {
        MenuItem item = new MenuItem("M1", "Meal", BigDecimal.TEN, grams, quantity, true);
        return new Order(id, "C1", "R1", "Lebu", "Bole", List.of(new OrderLine(item, quantity)),
                DeliveryType.STANDARD, BigDecimal.ONE);
    }

    private static Driver readyDriver(String id) {
        Driver driver = new Driver(id, "Kaleb", "kaleb" + id, "Megenagna");
        driver.assignVehicle(new Bicycle("V" + id, "BIKE-" + id));
        driver.goOnDuty();
        return driver;
    }

    private static void testAssignmentEligibility() {
        Order order = order("O1", 5000, 1);
        Driver driver = new Driver("D1", "Abel", "abel", "Mexico");
        reject(IllegalArgumentException.class, () -> order.assignDriver(null));
        driver.goOnDuty();
        reject(IllegalStateException.class, () -> order.assignDriver(driver));
        driver.assignVehicle(new Bicycle("V1", "BIKE-1"));
        driver.goOffDuty();
        reject(IllegalStateException.class, () -> order.assignDriver(driver));
        driver.deactivate();
        reject(IllegalStateException.class, () -> order.assignDriver(driver));
        driver.activate();
        driver.goOnDuty();
        driver.getVehicle().disable();
        reject(IllegalStateException.class, () -> order.assignDriver(driver));
        driver.getVehicle().enable();
        reject(IllegalStateException.class, () -> order("O2", 5001, 1).assignDriver(driver));
        // 2^32 + 4 grams would look like four grams if narrowed to int.
        reject(IllegalStateException.class, () -> order("O3", 429_496_730, 10).assignDriver(driver));
        check(order.getStatus() == OrderStatus.PENDING && order.getDriverId() == null
                && order.getVehicleId() == null && !driver.isBusy(), "Failed assignment changed state");
        order.assignDriver(driver);
        check(driver.isBusy() && order.getStatus() == OrderStatus.ASSIGNED, "Exact capacity");
    }

    private static void testDeliveryAndRelease() {
        Driver driver = readyDriver("D1");
        Driver other = readyDriver("D2");
        Order order = order("O1", 800, 2);
        Order next = order("O2", 500, 1);
        reject(IllegalStateException.class, () -> order.pickUp(driver));
        reject(IllegalStateException.class, () -> order.completeDelivery(driver));
        order.assignDriver(driver);
        check(order.getStatus() == OrderStatus.ASSIGNED && !driver.canAcceptDelivery(1), "Busy after assignment");
        reject(IllegalStateException.class, () -> order.assignDriver(other));
        reject(IllegalStateException.class, () -> next.assignDriver(driver));
        reject(IllegalStateException.class, driver::removeVehicle);
        reject(IllegalStateException.class, () -> order.startTransit(driver));
        reject(IllegalArgumentException.class, () -> order.pickUp(other));
        reject(IllegalArgumentException.class, () -> order.pickUp(null));
        check(!other.isBusy() && driver.getCurrentLocationId().equals("Megenagna"), "Premature pickup");

        order.pickUp(driver);
        check(order.getStatus() == OrderStatus.PICKED_UP && driver.getCurrentLocationId().equals("Lebu"),
                "Pickup location");
        reject(IllegalStateException.class, () -> order.pickUp(driver));
        reject(IllegalStateException.class, () -> order.completeDelivery(driver));
        reject(IllegalArgumentException.class, () -> order.startTransit(other));
        order.startTransit(driver);
        reject(IllegalStateException.class, () -> order.startTransit(driver));
        reject(IllegalArgumentException.class, () -> order.completeDelivery(other));
        check(order.getStatus() == OrderStatus.IN_TRANSIT && order.getDeliveredAt() == null
                && driver.isBusy() && driver.getCurrentLocationId().equals("Lebu"), "Premature completion");

        order.completeDelivery(driver);
        Instant completed = order.getDeliveredAt();
        check(order.getStatus() == OrderStatus.DELIVERED && completed != null
                && !completed.isBefore(order.getPlacedAt()), "Completion time");
        check(driver.getCurrentLocationId().equals("Bole") && driver.canAcceptDelivery(500), "Driver released");
        next.assignDriver(driver);
        reject(IllegalStateException.class, () -> order.completeDelivery(driver));
        reject(IllegalStateException.class, () -> order.assignDriver(other));
        check(completed.equals(order.getDeliveredAt()) && driver.isAssignedTo(next), "Repeat completion changed state");
        check("D1".equals(order.getDriverId()) && "VD1".equals(order.getVehicleId()), "Assignment history");
    }

    private static void testInterruptedShift() {
        Driver driver = readyDriver("D1");
        Order order = order("O1", 800, 2);
        order.assignDriver(driver);
        driver.deactivate();
        reject(IllegalStateException.class, () -> order.pickUp(driver));
        driver.activate();
        reject(IllegalStateException.class, () -> order.pickUp(driver));
        driver.goOnDuty();
        order.pickUp(driver);
        check(driver.isBusy() && order.getStatus() == OrderStatus.PICKED_UP, "Resume assigned delivery");
    }

    private static void reject(Class<? extends RuntimeException> expected, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException error) {
            if (expected.isInstance(error)) return;
            throw error;
        }
        throw new AssertionError("Expected " + expected.getSimpleName());
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
