package et.kushneta.routing;

import java.util.List;

public class Route {
    private final List<String> locations;
    private final long totalMetres;

    public Route(List<String> locations, long totalMetres) {
        if (locations.isEmpty() || totalMetres < 0 || locations.stream().anyMatch(String::isBlank)) {
            throw new IllegalArgumentException("Invalid route.");
        }
        this.locations = List.copyOf(locations);
        this.totalMetres = totalMetres;
    }

    public List<String> getLocations() {
        return locations;
    }

    public long getTotalMetres() {
        return totalMetres;
    }

    @Override
    public String toString() {
        return String.join(" -> ", locations) + " (" + totalMetres + " m)";
    }
}
