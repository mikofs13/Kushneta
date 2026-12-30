package et.kushneta.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Run main directly in IntelliJ. No external test libraries are required.
public class OrderTest {
    public static void main(String[] args) {
        testPurchaseHistory();
        testInvalidInputs();
        testLargeWeightAndFreeDelivery();
        System.out.println("All order checks passed.");
    }

    private static void testPurchaseHistory() {
        MenuItem item = new MenuItem("B1", "Burger", new BigDecimal("25.10"), 400, 5, true);
        List<OrderLine> source = new ArrayList<>();
        source.add(new OrderLine(item, 2));
        Instant before = Instant.now();
        Order order = new Order("O1", "C1", "R1", "Lebu", "Bole", source,
                DeliveryType.EXPRESS, new BigDecimal("12.75"));

        check(!order.getPlacedAt().isBefore(before) && !order.getPlacedAt().isAfter(Instant.now()), "Timestamp");
        check(order.getStatus() == OrderStatus.PENDING && order.getDeliveredAt() == null, "Initial status");
        check(order.getVehicleId() == null && order.getDriverId() == null, "Initial assignment");
        check(order.getOrderId().equals("O1") && order.getCustomerId().equals("C1")
                && order.getRestaurantId().equals("R1"), "Record IDs");
        check(order.getPickupLocationId().equals("Lebu") && order.getDestinationId().equals("Bole"),
                "Location IDs");
        check(order.getDeliveryType() == DeliveryType.EXPRESS
                && order.getDeliveryFee().compareTo(new BigDecimal("12.75")) == 0, "Delivery details");

        source.clear();
        item.updatePrice(BigDecimal.valueOf(30));
        check(order.getOrderLines().size() == 1 && order.getTotalQuantity() == 2, "Defensive copy");
        check(order.calculateFoodSubtotal().compareTo(new BigDecimal("50.20")) == 0, "Saved price");
        check(order.calculateTotalPrice().compareTo(new BigDecimal("62.95")) == 0, "Fee added once");
        check(item.getStockQuantity() == 5, "Inventory untouched");
        try {
            order.getOrderLines().clear();
            throw new AssertionError("Order lines were editable.");
        } catch (UnsupportedOperationException expected) {
            // Only the caller's original list should be editable.
        }
    }

    private static void testInvalidInputs() {
        MenuItem item = new MenuItem("M1", "Juice", BigDecimal.TEN, 200, 10, true);
        List<OrderLine> lines = List.of(new OrderLine(item, 1));
        DeliveryType type = DeliveryType.STANDARD;
        BigDecimal fee = BigDecimal.ZERO;
        for (String invalid : new String[]{null, "", "  "}) {
            reject(() -> new Order(invalid, "C", "R", "A", "B", lines, type, fee));
            reject(() -> new Order("O", invalid, "R", "A", "B", lines, type, fee));
            reject(() -> new Order("O", "C", invalid, "A", "B", lines, type, fee));
            reject(() -> new Order("O", "C", "R", invalid, "B", lines, type, fee));
            reject(() -> new Order("O", "C", "R", "A", invalid, lines, type, fee));
        }
        List<OrderLine> withNull = new ArrayList<>(lines);
        withNull.add(null);
        reject(() -> new Order("O", "C", "R", "A", "B", null, type, fee));
        reject(() -> new Order("O", "C", "R", "A", "B", List.of(), type, fee));
        reject(() -> new Order("O", "C", "R", "A", "B", withNull, type, fee));
        reject(() -> new Order("O", "C", "R", "A", "B", lines, null, fee));
        reject(() -> new Order("O", "C", "R", "A", "B", lines, type, null));
        reject(() -> new Order("O", "C", "R", "A", "B", lines, type, new BigDecimal("-0.01")));
    }

    private static void testLargeWeightAndFreeDelivery() {
        MenuItem item = new MenuItem("M1", "Burger", BigDecimal.ONE, 400, 6_000_000, true);
        Order order = new Order("O", "C", "R", "A", "B", List.of(new OrderLine(item, 6_000_000)),
                DeliveryType.STANDARD, BigDecimal.ZERO);
        check(order.calculateTotalWeight() == 2_400_000_000L, "Weight overflow");
        check(order.calculateTotalPrice().compareTo(order.calculateFoodSubtotal()) == 0, "Free delivery");
    }

    private static void reject(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Accepted invalid order data.");
    }

    private static void check(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }
}
