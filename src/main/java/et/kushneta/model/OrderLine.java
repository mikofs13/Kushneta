package et.kushneta.model;

import java.math.BigDecimal;

public class OrderLine {
    private final String itemId;
    private final String itemName;
    private final BigDecimal unitPrice;
    private final int unitWeightGrams;
    private final int quantity;

    public OrderLine(MenuItem menuItem, int quantity){
        if (menuItem == null) {
            throw new IllegalArgumentException("Menu item cannot be null.");
        }
        if (quantity <= 0) {
            throw new IllegalArgumentException("Quantity must be at least one.");
        }
        itemId = menuItem.getId();
        itemName = menuItem.getName();
        unitPrice = menuItem.getPrice();
        unitWeightGrams = menuItem.getWeightInGrams();
        this.quantity = quantity;

    }

    public String getItemId() {
        return itemId;
    }

    public String getItemName() {
        return itemName;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getUnitWeightGrams() {
        return unitWeightGrams;
    }

    public BigDecimal calculateSubTotal(){
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public int calculateTotalWeight(){
        return unitWeightGrams * quantity;
    }

}
