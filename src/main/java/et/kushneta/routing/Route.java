package et.kushneta.routing;

import java.util.List;

public class Route {
    private final List<String> locations;
    private final long totalMetres;

    Route(List<String> locations, long totalMetres) {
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
