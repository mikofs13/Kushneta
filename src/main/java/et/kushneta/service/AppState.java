package et.kushneta.service;

import et.kushneta.model.*;
import et.kushneta.routing.RoadGraph;
import et.kushneta.simulation.DeliverySimulator;
import java.util.*;

// Shared across logins. Only the data is saved, never the worker threads.
final class AppState {
    RoadGraph map = new RoadGraph();
    final List<Restaurant> restaurants = new ArrayList<>();
    final Map<String, Order> orders = new LinkedHashMap<>();
    private final Map<String, DeliverySimulator> trips = new HashMap<>();

    void resumeTrips() {
        for (Order order : orders.values()) {
            if (order.getStatus() == OrderStatus.IN_TRANSIT) startTrip(order);
        }
    }

    void startTrip(Order order) {
        // One real minute per estimated minute. The simulation demo uses a faster clock.
        trips.put(order.getOrderId(), new DeliverySimulator(order, 60_000));
    }

    int progress(Order order) {
        if (order.getStatus() == OrderStatus.DELIVERED) return 100;
        DeliverySimulator trip = trips.get(order.getOrderId());
        return trip == null ? 0 : trip.getProgress();
    }

    void stopTrip(String id) {
        DeliverySimulator trip = trips.remove(id);
        if (trip != null) trip.close();
    }

    void stopAll() {
        for (DeliverySimulator trip : trips.values()) trip.close();
        trips.clear();
    }
}
