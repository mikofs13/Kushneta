package et.kushneta.service;

import java.math.BigDecimal;
import java.util.List;

public record DeliveryReport(int completed, BigDecimal deliveryFees, BigDecimal foodSales,
                             int activeNow, List<Workload> drivers) {
    public record Workload(String driverId, String name, int completed, int activeNow) {}
}
