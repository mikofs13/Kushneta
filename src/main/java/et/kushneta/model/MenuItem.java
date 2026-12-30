package et.kushneta.model;

import java.math.BigDecimal;

public class MenuItem {

    private final String id;
    private String name;
    private BigDecimal price;
    private int weightInGrams;
    private int stockQuantity;
    private boolean available;
    public MenuItem(String id, String name, BigDecimal price, int weightInGrams, int stockQunatity, boolean available){
        if(id == null || id.isBlank()){
            throw new IllegalArgumentException("Id must be valid");

        }
        if(name == null || name.isBlank()){
            throw new IllegalArgumentException("Name must be valid");

        }
        if(name.length() < 2){
            throw new IllegalArgumentException("The value of name is too short");
        }
        if(price == null){
            throw new IllegalArgumentException("Name must be valid");

        }

        if(price.compareTo(new BigDecimal(0)) <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero");

        }
        if(weightInGrams <= 0){
            throw new IllegalArgumentException("Weight must be grater than 0");

        }
        if(stockQunatity < 0){
            throw new IllegalArgumentException("Stock must be at least 0");
        }

            this.price = price;
            this.name = name;
            this.id = id;
            this.weightInGrams = weightInGrams;
            this.stockQuantity = stockQunatity;
            this.available = available;




    }



    public String getId() {
        return id;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public int getStockQuantity() {
        return stockQuantity;
    }

    public int getWeightInGrams() {
        return weightInGrams;
    }

    public String getName() {
        return name;
    }

    public boolean isAvailable() {
        return available;
    }

    public void updatePrice(BigDecimal newPrice){
        if(newPrice == null || newPrice.signum() <= 0) {
            throw new IllegalArgumentException("Price must be greater than zero");

        }
        this.price = newPrice;

    }
    public void restock(int quantity){
        if(quantity <= 0){
            throw new IllegalArgumentException("restock quantity must be greater than 0");
        }else {
            this.stockQuantity += quantity;
        }
    }
    public void reduceStock(int quantity){
        if(quantity <=0) {
            throw new IllegalArgumentException("Must be valid number of quantities");

        }
        if(quantity <= stockQuantity){
        this.stockQuantity -= quantity;}
        else {
            throw new IllegalStateException("Quantity must be less than or equal to the available stock");
        }

    }

    public void setAvailable(boolean available) {
        this.available = available;
    }
    public boolean isOrderable(int quantity){
        if(isAvailable() && getStockQuantity() > 0 && quantity > 0){
            if(quantity <= getStockQuantity()) return true;
            else{
                return false;
            }
        }
        else{
        return false;
    }
}}

