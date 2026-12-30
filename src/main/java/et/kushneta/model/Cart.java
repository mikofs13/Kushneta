package et.kushneta.model;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Cart {
    private final Restaurant restaurant;
    private final Map<String, Integer> items = new HashMap<>();

    public Cart(Restaurant restaurant) {
        if (restaurant == null) {
            throw new IllegalArgumentException("A cart requires a restaurant.");
        }
        this.restaurant = restaurant;
    }

    public Restaurant getRestaurant() {
        return restaurant;
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public int getDistinctItemCount() {
        return items.size();
    }

    public int getQuantity(String itemId) {
        return items.getOrDefault(itemId, 0);
    }

    public void addItem(String itemId, int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity to add must be positive.");
        }
        long combined = (long) getQuantity(itemId) + quantity;
        if (combined > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Combined quantity is too large.");
        }
        validateSelection(itemId, (int) combined);
        items.put(itemId, (int) combined);
    }

    public void updateQuantity(String itemId, int newQuantity) {
        if (!items.containsKey(itemId)) {
            throw new IllegalArgumentException("Item is not in the cart.");
        }
        validateSelection(itemId, newQuantity);
        items.put(itemId, newQuantity);
    }

    private MenuItem validateSelection(String itemId, int quantity) {
        if (itemId == null || itemId.isBlank() || quantity <= 0) {
            throw new IllegalArgumentException("Provide an item ID and a positive quantity.");
        }
        if (!restaurant.isOpen()) {
            throw new IllegalStateException("The restaurant is closed.");
        }
        MenuItem item = restaurant.findMenuItem(itemId);
        if (item == null) {
            throw new IllegalArgumentException("Unknown menu item: " + itemId);
        }
        if (!item.isOrderable(quantity)) {
            throw new IllegalStateException(item.getName() + " is unavailable in the requested quantity.");
        }
        return item;
    }

    public void removeItem(String itemId) {
        if (items.remove(itemId) == null) {
            throw new IllegalArgumentException("Item is not in the cart.");
        }
    }

    public void clear() {
        items.clear();
    }

    public int getTotalQuantity() {
        int total = 0;
        for (int quantity : items.values()) {
            total = Math.addExact(total, quantity);
        }
        return total;
    }

    public BigDecimal calculateSubtotal() {
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            MenuItem item = restaurant.findMenuItem(entry.getKey());
            total = total.add(item.getPrice().multiply(BigDecimal.valueOf(entry.getValue())));
        }
        return total;
    }

    public long calculateTotalWeight() {
        long total = 0;
        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            MenuItem item = restaurant.findMenuItem(entry.getKey());
            long weight = (long) item.getWeightInGrams() * entry.getValue();
            total = Math.addExact(total, weight);
        }
        return total;
    }

    // Recheck current stock and capture prices without reserving inventory.
    public List<OrderLine> createOrderLines() {
        if (isEmpty()) {
            throw new IllegalStateException("The cart is empty.");
        }
        List<OrderLine> lines = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : items.entrySet()) {
            int quantity = entry.getValue();
            MenuItem item = validateSelection(entry.getKey(), quantity);
            lines.add(new OrderLine(item, quantity));
        }
        return List.copyOf(lines);
    }
}
