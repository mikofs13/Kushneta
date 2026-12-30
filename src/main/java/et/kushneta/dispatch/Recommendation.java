package et.kushneta.dispatch;

import java.util.List;
import java.util.Optional;

public record Recommendation(List<Candidate> ranked, List<String> reasons) {
    public Optional<Candidate> best() {
        return ranked.stream().findFirst();
    }
}
