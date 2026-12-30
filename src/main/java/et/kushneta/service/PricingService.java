package et.kushneta.service;

import et.kushneta.model.DeliveryType;
import et.kushneta.model.Vehicle;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class PricingService {
    // Classroom rates in ETB. Distances from Dijkstra are in metres.
    private static final BigDecimal BASE_FEE = BigDecimal.valueOf(30);
    private static final BigDecimal PRICE_PER_KM = BigDecimal.TEN;
    private static final BigDecimal EXPRESS_EXTRA = BigDecimal.valueOf(25);
    private static final int SPEED_KMH = 20;

    private static BigDecimal kilometres(long metres) {
        if (metres < 0) throw new IllegalArgumentException("Distance cannot be negative.");
        return BigDecimal.valueOf(metres).movePointLeft(3);
    }

    public static BigDecimal calculateDeliveryFee(long deliveryMetres, DeliveryType type) {
        if (type == null) throw new IllegalArgumentException("Choose a delivery type.");
        BigDecimal distanceFee = kilometres(deliveryMetres).multiply(PRICE_PER_KM);
        BigDecimal fee = BASE_FEE.add(distanceFee);
        if (type == DeliveryType.EXPRESS) {
            fee = fee.add(EXPRESS_EXTRA);
        }
        return fee.setScale(2, RoundingMode.HALF_UP);
    }

    public static long estimateMinutes(long metres) {
        // Time in minutes = kilometres * 60 / speed. Round up once.
        return kilometres(metres).multiply(BigDecimal.valueOf(60))
                .divide(BigDecimal.valueOf(SPEED_KMH), 0, RoundingMode.CEILING)
                .longValueExact();
    }

    public static BigDecimal calculateOperatingCost(Vehicle vehicle, long totalMetres) {
        return vehicle.calculateOperatingCost(kilometres(totalMetres))
                .setScale(2, RoundingMode.HALF_UP);
    }
}
