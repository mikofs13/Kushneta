package et.kushneta.model;

public class Driver extends User {
    private String currentLocationId;
    private boolean onDuty;
    private Vehicle vehicle;
    private Order activeDelivery;


    public Driver(String userId, String displayname, String userName, String currentLocationId){

        super(userId, userName, displayname);

        if(currentLocationId == null || currentLocationId.isBlank()){
            throw new IllegalArgumentException("Location must be valid");

        }
        this.currentLocationId = currentLocationId;
    }

    @Override
    public Role getRole() {
        return Role.DRIVER;
    }

    public String getCurrentLocationId() {
        return currentLocationId;
    }

    public boolean isOnDuty() {
        return onDuty;
    }

    public void goOnDuty() {
        if (!isActive()) throw new IllegalStateException("Driver account is inactive.");
        if (onDuty) throw new IllegalStateException("Driver is already on duty.");
        onDuty = true;
    }

    public void goOffDuty() {
        if (!onDuty) throw new IllegalStateException("Driver is already off duty.");
        onDuty = false;
    }

    @Override
    public void deactivate() {
        super.deactivate();
        onDuty = false;
    }

    public void updateLocation(String currentLocationId){
        if(currentLocationId == null || currentLocationId.isBlank()){
            throw new IllegalArgumentException("Location must be valid");

        }
        this.currentLocationId = currentLocationId;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public void assignVehicle(Vehicle vehicle) {
        if (vehicle == null) {
            throw new IllegalArgumentException("Vehicle cannot be null.");
        }
        if (hasVehicle()) {
            throw new IllegalStateException("Remove the current vehicle before assigning another.");
        }
        if (!vehicle.isAvailable()) {
            throw new IllegalStateException("Cannot assign a disabled vehicle.");
        }
        this.vehicle = vehicle;
    }

    public void removeVehicle() {
        if (isBusy()) {
            throw new IllegalStateException("Cannot remove a vehicle during a delivery.");
        }
        vehicle = null;
    }

    public boolean hasVehicle() {
        return vehicle != null;
    }

    public boolean isBusy() {
        return activeDelivery != null;
    }

    public boolean canAcceptDelivery(long orderWeightGrams) {
        return isActive() && isOnDuty() && !isBusy() && hasVehicle() && vehicle.canCarry(orderWeightGrams);
    }

    // Order coordinates both sides of the assignment.
    void acceptDelivery(Order order) {
        if (!canAcceptDelivery(order.calculateTotalWeight())) {
            throw new IllegalStateException("Driver cannot accept this delivery.");
        }
        activeDelivery = order;
    }

    // Restoring an existing assignment is different from accepting a new job.
    void restoreDelivery(Order order) {
        if (isBusy() || !hasVehicle() || !vehicle.getVehicleId().equals(order.getVehicleId())
                || order.calculateTotalWeight() > vehicle.getCapacityGrams()) {
            throw new IllegalArgumentException("Saved assignment does not match the driver and vehicle.");
        }
        activeDelivery = order;
    }

    boolean isAssignedTo(Order order) {
        return activeDelivery == order;
    }

    void finishDelivery(Order order) {
        if (!isAssignedTo(order)) {
            throw new IllegalStateException("This is not the driver's active delivery.");
        }
        updateLocation(order.getDestinationId());
        activeDelivery = null;
    }
}
