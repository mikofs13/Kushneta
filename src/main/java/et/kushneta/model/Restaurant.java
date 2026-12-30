package et.kushneta.model;

import java.util.ArrayList;
import java.util.List;

public class Restaurant {
    private final String restaurantId;
    private String restaurantName;
    private String locationId;
    private String contactNumber;
    private boolean open;
    private final List<MenuItem> menu = new ArrayList<>();


    public Restaurant(String restaurantId, String restaurantName, String locationId, String contactNumber , boolean open) {

        if(restaurantId == null || restaurantId.isBlank()){
            throw new IllegalArgumentException("restaurant Id is required");

        }
        if(restaurantName == null || restaurantName.isBlank()){
            throw new IllegalArgumentException("Name of the restaurant must be valid");
        }
        if(locationId == null || locationId.isBlank()){
            throw new IllegalArgumentException("Location ID must be valid");

        }
        if(contactNumber == null || contactNumber.isBlank()){
            throw new IllegalArgumentException("Contact number must not be empty");
        }

        this.restaurantId = restaurantId;
        this.restaurantName = restaurantName;
        this.locationId = locationId;
        this.contactNumber = contactNumber;
        this.open = open;
    }

    public String getContactNumber() {
        return contactNumber;
    }

    public String getLocationId() {
        return locationId;
    }

    public String getRestaurantId() {
        return restaurantId;
    }

    public String getRestaurantName() {
        return restaurantName;
    }


    public boolean isOpen() {
        return open;
    }

    public MenuItem findMenuItem(String itemId){
        for (MenuItem menuItem : menu) {
            if(menuItem.getId().equals(itemId)){
                return menuItem;


            };

        }
        return null;
    }

    public void addMenuItem(MenuItem newMenuItem){
        if(newMenuItem == null) throw new IllegalArgumentException("Empty menu is not allowed");
        if(findMenuItem(newMenuItem.getId()) != null){
                throw new IllegalArgumentException("Item already exists");

        }
        menu.add(newMenuItem);
    }
    public List<MenuItem> getMenu(){
        return List.copyOf(menu);
    }

    public List<MenuItem> getAvailableItems(){

        List<MenuItem> availableItems = new java.util.ArrayList<>(List.of());
        if(!isOpen()) return availableItems;
        for (MenuItem menuItem : menu) {
            if(menuItem.isOrderable(1)) {
                availableItems.add(menuItem);
            }
        }
        return availableItems;
    }

    public void openRestaurant(){
        this.open = true;
    }

    public void closeRestaurant(){
        this.open = false;
    }

    public void updateName(String restaurantName){
        if(restaurantName == null || restaurantName.isBlank()) {
            throw new IllegalArgumentException("Restaurant name cant be empty");

        }
        this.restaurantName = restaurantName;

    }
    public void updateLocation(String locationId){
        if(locationId == null || locationId.isBlank()) {
            throw new IllegalArgumentException("Location cant be empty");

        }
        this.locationId = locationId;

    }
    public void updateContactNumber(String contactNumber){
        if(contactNumber == null || contactNumber.isBlank()) {
            throw new IllegalArgumentException("Contact number cant be empty");

        }
        this.contactNumber = contactNumber;

    }


}
