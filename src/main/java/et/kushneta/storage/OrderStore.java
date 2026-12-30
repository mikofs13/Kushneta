package et.kushneta.storage;

import et.kushneta.model.*;
import et.kushneta.routing.Route;
import java.io.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.*;

// The order section comes after the accounts in the same file.
public class OrderStore {
    public static void write(DataOutputStream out, Collection<Order> orders) throws IOException {
        out.writeInt(orders.size());
        for (Order order : orders) {
            out.writeUTF(order.getOrderId());
            out.writeUTF(order.getCustomerId());
            out.writeUTF(order.getRestaurantId());
            out.writeUTF(order.getPickupLocationId());
            out.writeUTF(order.getDestinationId());
            out.writeUTF(order.getDeliveryType().name());
            out.writeUTF(order.getDeliveryFee().toString());
            out.writeUTF(order.getPlacedAt().toString());
            writeLines(out, order.getOrderLines());

            Route route = order.getDeliveryRoute();
            out.writeLong(route.getTotalMetres());
            out.writeInt(route.getLocations().size());
            for (String location : route.getLocations()) out.writeUTF(location);

            out.writeUTF(order.getStatus().name());
            if (order.getStatus() != OrderStatus.PENDING) {
                out.writeUTF(order.getDriverId());
                out.writeUTF(order.getVehicleId());
            }
            if (order.getTransitStartedAt() != null) out.writeUTF(order.getTransitStartedAt().toString());
            if (order.getDeliveredAt() != null) out.writeUTF(order.getDeliveredAt().toString());
        }
    }

    private static void writeLines(DataOutputStream out, List<OrderLine> lines) throws IOException {
        out.writeInt(lines.size());
        for (OrderLine line : lines) {
            out.writeUTF(line.getItemId());
            out.writeUTF(line.getItemName());
            out.writeUTF(line.getUnitPrice().toString());
            out.writeInt(line.getUnitWeightGrams());
            out.writeInt(line.getQuantity());
        }
    }

    public static void read(DataInputStream in, Map<String, Order> orders, Map<String, User> users) throws IOException {
        int count = in.readInt();
        if (count < 0) throw new IOException("Invalid order count.");
        try {
            for (int i = 0; i < count; i++) {
                Order order = readOrder(in, users);
                if (orders.putIfAbsent(order.getOrderId(), order) != null) {
                    throw new IOException("Duplicate order ID.");
                }
            }
        } catch (DateTimeParseException | IllegalArgumentException | ArithmeticException error) {
            throw new IOException("Invalid saved order.", error);
        }
    }

    private static Order readOrder(DataInputStream in, Map<String, User> users) throws IOException {
        String id = in.readUTF();
        String customerId = in.readUTF();
        if (!(users.get(customerId) instanceof Customer)) throw new IOException("Unknown customer.");
        String restaurantId = in.readUTF();
        String pickup = in.readUTF();
        String destination = in.readUTF();
        DeliveryType type = DeliveryType.valueOf(in.readUTF());
        BigDecimal fee = new BigDecimal(in.readUTF());
        Instant placed = Instant.parse(in.readUTF());
        List<OrderLine> lines = readLines(in);

        long metres = in.readLong();
        int stops = in.readInt();
        List<String> locations = new ArrayList<>();
        for (int i = 0; i < stops; i++) locations.add(in.readUTF());
        Route route = new Route(locations, metres);

        OrderStatus status = OrderStatus.valueOf(in.readUTF());
        Driver driver = null;
        String vehicleId = null;
        Instant started = null;
        Instant delivered = null;
        if (status != OrderStatus.PENDING) {
            if (!(users.get(in.readUTF()) instanceof Driver assigned)) throw new IOException("Unknown driver.");
            driver = assigned;
            vehicleId = in.readUTF();
        }
        if (status == OrderStatus.IN_TRANSIT || status == OrderStatus.DELIVERED) started = Instant.parse(in.readUTF());
        if (status == OrderStatus.DELIVERED) delivered = Instant.parse(in.readUTF());
        return Order.restore(id, customerId, restaurantId, pickup, destination, lines, type,
                fee, route, placed, status, driver, vehicleId, started, delivered);
    }

    private static List<OrderLine> readLines(DataInputStream in) throws IOException {
        int count = in.readInt();
        List<OrderLine> lines = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String id = in.readUTF();
            String name = in.readUTF();
            BigDecimal price = new BigDecimal(in.readUTF());
            int grams = in.readInt();
            int quantity = in.readInt();
            // Use the original price without looking up or changing today's stock.
            MenuItem item = new MenuItem(id, name, price, grams, 0, false);
            lines.add(new OrderLine(item, quantity));
        }
        return lines;
    }
}
