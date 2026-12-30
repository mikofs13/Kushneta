package et.kushneta.dispatch;

import java.util.Comparator;

public class LowestCost implements AssignmentStrategy {
    @Override
    public Comparator<Candidate> ranking() {
        // For equal costs, prefer the nearer driver, then the smaller driver ID.
        return Comparator.comparing(Candidate::cost)
                .thenComparing(new NearestDriver().ranking());
    }
}
