package et.kushneta.model;

import java.math.BigDecimal;

public abstract class Vehicle {
    private final String vehicleId;
    private final String registrationNumber;
    private final int capacityGrams;
    private boolean available = true;

    protected Vehicle(String vehicleId, String registrationNumber, int capacityGrams) {
        if (vehicleId == null || vehicleId.isBlank()) {
            throw new IllegalArgumentException("Vehicle ID is required.");
        }
        if (registrationNumber == null || registrationNumber.isBlank() || registrationNumber.length() < 2) {
            throw new IllegalArgumentException("Registration number must have at least two characters.");
        }
        if (capacityGrams <= 0) {
            throw new IllegalArgumentException("Capacity must be positive.");
        }

        this.vehicleId = vehicleId;
        this.registrationNumber = registrationNumber;
        this.capacityGrams = capacityGrams;
    }

    public int getCapacityGrams() {
        return capacityGrams;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getVehicleId() {
        return vehicleId;
    }

    public boolean isAvailable() {
        return available;
    }

    public void enable() {
        available = true;
    }

    public void disable() {
        available = false;
    }

    public boolean canCarry(long weightInGrams) {
        return available && weightInGrams > 0 && weightInGrams <= capacityGrams;
    }

    protected static void validateDistance(BigDecimal distanceKm) {
        if (distanceKm == null || distanceKm.signum() < 0) {
            throw new IllegalArgumentException("Distance must be zero or greater.");
        }
    }

    public abstract BigDecimal calculateOperatingCost(BigDecimal distanceKm);
}
