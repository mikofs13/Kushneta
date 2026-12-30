package et.kushneta.routing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;

public class DijkstraRouter {
    // Each entry remembers the distance we knew when we queued the location.
    private static class Visit {
        final String location;
        final long metres;

        Visit(String location, long metres) {
            this.location = location;
            this.metres = metres;
        }
    }

    public Optional<Route> shortestPath(RoadGraph graph, String start, String destination) {
        graph.requireLocation(start);
        graph.requireLocation(destination);
        Map<String, Long> distance = new HashMap<>();
        Map<String, String> previous = new HashMap<>();
        PriorityQueue<Visit> queue = new PriorityQueue<>(Comparator.comparingLong(visit -> visit.metres));

        distance.put(start, 0L);
        queue.add(new Visit(start, 0));

        while (!queue.isEmpty()) {
            Visit current = queue.poll();
            // A shorter path may have been found since this entry was added.
            if (current.metres > distance.get(current.location)) continue;

            // Stop when the destination is the closest remaining location.
            if (current.location.equals(destination)) {
                return Optional.of(buildRoute(previous, destination, current.metres));
            }

            for (Road road : graph.getRoadsFrom(current.location)) {
                if (!road.isOpen()) continue;

                String neighbour = road.getDestination();
                long candidate = current.metres + road.getMetres();
                long bestKnown = distance.getOrDefault(neighbour, Long.MAX_VALUE);
                if (candidate < bestKnown) {
                    distance.put(neighbour, candidate);
                    previous.put(neighbour, current.location);
                    queue.add(new Visit(neighbour, candidate));
                }
            }
        }
        return Optional.empty();
    }

    private Route buildRoute(Map<String, String> previous, String destination, long metres) {
        List<String> path = new ArrayList<>();
        String location = destination;
        while (location != null) {
            path.add(location);
            location = previous.get(location);
        }
        Collections.reverse(path);
        return new Route(path, metres);
    }
}
