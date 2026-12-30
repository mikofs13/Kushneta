package et.kushneta.simulation;

import et.kushneta.model.Order;
import et.kushneta.model.OrderStatus;
import et.kushneta.service.PricingService;
import java.time.Duration;
import java.time.Instant;

// Create one simulator per trip. Only the assigned driver can mark it delivered.
public class DeliverySimulator implements AutoCloseable {
    private final Order order;
    private final long durationMillis;
    private final Thread worker;
    private volatile int progress;

    public DeliverySimulator(Order order, long millisPerMinute) {
        if (order.getStatus() != OrderStatus.IN_TRANSIT || order.getDeliveryRoute() == null) {
            throw new IllegalStateException("Start a trip with a delivery route first.");
        }
        if (millisPerMinute <= 0) {
            throw new IllegalArgumentException("A simulated minute must take a positive amount of time.");
        }
        this.order = order;
        long minutes = PricingService.estimateMinutes(order.getDeliveryRoute().getTotalMetres());
        durationMillis = Math.multiplyExact(minutes, millisPerMinute);
        progress = calculateProgress();
        worker = Thread.startVirtualThread(this::runTrip);
    }

    private int calculateProgress() {
        if (durationMillis == 0) return 100;
        long elapsed = Duration.between(order.getTransitStartedAt(), Instant.now()).toMillis();
        return Math.clamp((int) (100.0 * elapsed / durationMillis), 0, 100);
    }

    private void runTrip() {
        try {
            while (progress < 100 && order.getStatus() == OrderStatus.IN_TRANSIT) {
                Thread.sleep(100);
                progress = calculateProgress();
            }
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }

    public int getProgress() {
        return order.getStatus() == OrderStatus.DELIVERED ? 100 : progress;
    }

    @Override
    public void close() {
        worker.interrupt();
    }
}
