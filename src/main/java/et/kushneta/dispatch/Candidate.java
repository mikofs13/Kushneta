package et.kushneta.dispatch;

import et.kushneta.model.Driver;
import et.kushneta.routing.Route;
import java.math.BigDecimal;

// One eligible driver's numbers for this order.
public record Candidate(Driver driver, Route pickup, int capacityGrams, BigDecimal cost) {
    public long pickupMetres() {
        return pickup.getTotalMetres();
    }
}
