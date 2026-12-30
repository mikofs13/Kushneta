package et.kushneta.model;

import java.math.BigDecimal;

public class Motorcycle extends Vehicle {
    private static final BigDecimal COST_PER_KM = BigDecimal.valueOf(8);

    public Motorcycle(String vehicleId, String registrationNumber) {
        super(vehicleId, registrationNumber, 20_000);
    }

    @Override
    public BigDecimal calculateOperatingCost(BigDecimal distanceKm) {
        validateDistance(distanceKm);
        return COST_PER_KM.multiply(distanceKm);
    }
}
