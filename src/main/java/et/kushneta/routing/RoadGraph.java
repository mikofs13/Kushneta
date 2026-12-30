package et.kushneta.routing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RoadGraph {
    // Each location has a list of roads leaving it.
    private final Map<String, List<Road>> roads = new HashMap<>();

    public void addLocation(String location) {
        if (location == null || location.isBlank()) {
            throw new IllegalArgumentException("Location is required.");
        }
        if (!roads.containsKey(location)) {
            roads.put(location, new ArrayList<>());
        }
    }

    public void addRoad(String from, String to, int metres) {
        requireLocation(from);
        requireLocation(to);
        if (from.equals(to) || findRoad(from, to) != null) {
            throw new IllegalArgumentException("Choose two different locations without an existing road.");
        }
        // All roads on this classroom map are two-way.
        roads.get(from).add(new Road(to, metres));
        roads.get(to).add(new Road(from, metres));
    }

    public void setRoadOpen(String from, String to, boolean open) {
        requireLocation(from);
        requireLocation(to);
        Road forward = findRoad(from, to);
        if (forward == null) {
            throw new IllegalArgumentException("No direct road connects these locations.");
        }
        forward.setOpen(open);
        findRoad(to, from).setOpen(open);
    }

    public List<String> getLocations() {
        return List.copyOf(roads.keySet());
    }

    public List<Road> getRoadsFrom(String location) {
        requireLocation(location);
        return List.copyOf(roads.get(location));
    }

    private Road findRoad(String from, String to) {
        for (Road road : roads.get(from)) {
            if (road.getDestination().equals(to)) return road;
        }
        return null;
    }

    public boolean hasLocation(String location) {
        return roads.containsKey(location);
    }

    void requireLocation(String location) {
        if (!roads.containsKey(location)) {
            throw new IllegalArgumentException("Unknown location: " + location);
        }
    }
}
