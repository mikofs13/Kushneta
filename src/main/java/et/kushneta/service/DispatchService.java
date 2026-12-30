package et.kushneta.service;

import et.kushneta.dispatch.*;
import et.kushneta.model.*;
import et.kushneta.routing.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

// OrderService supplies the pending order and the registered drivers.
class DispatchService {
    private final RoadGraph map;
    private final DijkstraRouter router = new DijkstraRouter();

    DispatchService(RoadGraph map) {
        this.map = map;
    }

    Recommendation recommend(Order order, List<Driver> drivers, List<Order> active,
                             AssignmentStrategy strategy) {
        List<Candidate> candidates = new ArrayList<>();
        List<String> reasons = new ArrayList<>();
        if (drivers.isEmpty()) reasons.add("No drivers registered.");

        Route delivery = deliveryRoute(order);
        if (delivery == null) {
            reasons.add("No open route to the customer.");
            return new Recommendation(List.of(), List.copyOf(reasons));
        }

        for (Driver driver : drivers) {
            String reason = rejectionReason(driver, order, active);
            if (reason != null) {
                reasons.add(driver.getDisplayName() + " - " + reason);
                continue;
            }
            Route pickup = pickupRoute(driver, order);
            if (pickup == null) {
                reasons.add(driver.getDisplayName() + " - cannot reach the restaurant");
                continue;
            }

            Vehicle vehicle = driver.getVehicle();
            long metres = pickup.getTotalMetres() + delivery.getTotalMetres();
            BigDecimal cost = PricingService.calculateOperatingCost(vehicle, metres);
            candidates.add(new Candidate(driver, pickup, vehicle.getCapacityGrams(), cost));
        }
        candidates.sort(strategy.ranking());
        return new Recommendation(List.copyOf(candidates), List.copyOf(reasons));
    }

    Route confirm(Order order, Driver driver, List<Order> active) {
        // Availability and roads may have changed since the recommendation.
        String reason = rejectionReason(driver, order, active);
        if (reason != null) throw new IllegalStateException(reason);
        Route pickup = pickupRoute(driver, order);
        if (pickup == null) throw new IllegalStateException("Cannot reach the restaurant.");
        Route delivery = deliveryRoute(order);
        if (delivery == null) throw new IllegalStateException("No open route to the customer.");
        order.assignDriver(driver, delivery);
        return pickup;
    }

    private String rejectionReason(Driver driver, Order order, List<Order> active) {
        if (!driver.isActive()) return "inactive account";
        if (!driver.isOnDuty()) return "off duty";
        if (driver.isBusy()) return "already delivering";
        if (!driver.hasVehicle()) return "no vehicle";
        Vehicle vehicle = driver.getVehicle();
        if (!vehicle.isAvailable()) return "vehicle disabled";
        if (!vehicle.canCarry(order.calculateTotalWeight())) return "order too heavy";
        for (Order trip : active) {
            if (trip.getDriverId().equals(driver.getUserId())
                    || trip.getVehicleId().equals(vehicle.getVehicleId())) {
                return "driver or vehicle already assigned";
            }
        }
        return null;
    }

    private Route pickupRoute(Driver driver, Order order) {
        String location = driver.getCurrentLocationId();
        if (!map.hasLocation(location)) return null;
        return router.shortestPath(map, location, order.getPickupLocationId()).orElse(null);
    }

    private Route deliveryRoute(Order order) {
        return router.shortestPath(map, order.getPickupLocationId(), order.getDestinationId()).orElse(null);
    }
}
