package et.kushneta.model;

import java.math.BigDecimal;

public class Car extends Vehicle {
    private static final BigDecimal COST_PER_KM = BigDecimal.valueOf(15);

    public Car(String vehicleId, String registrationNumber) {
        super(vehicleId, registrationNumber, 100_000);
    }

    @Override
    public BigDecimal calculateOperatingCost(BigDecimal distanceKm) {
        validateDistance(distanceKm);
        return COST_PER_KM.multiply(distanceKm);
    }
}
