package et.kushneta.dispatch;

import java.util.Comparator;

public interface AssignmentStrategy {
    Comparator<Candidate> ranking();
}
