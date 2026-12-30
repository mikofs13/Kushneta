package et.kushneta.dispatch;

import java.util.Comparator;

public class NearestDriver implements AssignmentStrategy {
    @Override
    public Comparator<Candidate> ranking() {
        return Comparator.comparingLong(Candidate::pickupMetres)
                .thenComparing(candidate -> candidate.driver().getUserId());
    }
}
