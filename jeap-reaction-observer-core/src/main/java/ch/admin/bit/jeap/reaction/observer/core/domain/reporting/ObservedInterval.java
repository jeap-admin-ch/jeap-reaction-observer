package ch.admin.bit.jeap.reaction.observer.core.domain.reporting;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * A closed interval of counting: what an instance executed between two reports. It does not change any more,
 * further executions are counted in the next interval.
 *
 * @param start              the start of the interval
 * @param end                the end of the interval, not before its start
 * @param countsByReactionId the counts of the interval by reaction id, of
 *                           {@link ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService#MAX_REACTION_COUNT}
 *                           reactions at most; empty if nothing was counted
 */
public record ObservedInterval(Instant start, Instant end, Map<String, ReactionCount> countsByReactionId) {

    public ObservedInterval {
        Objects.requireNonNull(start, "start");
        Objects.requireNonNull(end, "end");
        if (end.isBefore(start)) {
            throw new IllegalArgumentException("The interval ends at " + end + " before it starts at " + start);
        }
        countsByReactionId = Map.copyOf(countsByReactionId);
    }

    public boolean isEmpty() {
        return countsByReactionId.isEmpty();
    }
}
