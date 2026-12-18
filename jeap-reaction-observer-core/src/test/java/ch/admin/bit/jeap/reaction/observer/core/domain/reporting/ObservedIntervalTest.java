package ch.admin.bit.jeap.reaction.observer.core.domain.reporting;

import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ObservedIntervalTest {

    private static final Instant START = Instant.parse("2026-12-18T10:00:00Z");
    private static final Reaction REACTION = new Reaction(Observation.ofEvent("Event", "topic"), null);

    @Test
    void countsAreACopyThatDoesNotChange() {
        Map<String, ReactionCount> counts = new HashMap<>(Map.of(REACTION.id(), new ReactionCount(REACTION, 3)));
        ObservedInterval interval = new ObservedInterval(START, START.plusSeconds(300), counts);

        counts.clear();

        assertThat(interval.countsByReactionId()).containsOnlyKeys(REACTION.id());
        assertThat(interval.isEmpty()).isFalse();
        assertThatThrownBy(() -> interval.countsByReactionId().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void intervalWithoutCounts_isEmpty() {
        assertThat(new ObservedInterval(START, START, Map.of()).isEmpty()).isTrue();
    }

    @Test
    void endBeforeStart_isRejected() {
        assertThatThrownBy(() -> new ObservedInterval(START, START.minusMillis(1), Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void countBelowOne_isRejected() {
        assertThatThrownBy(() -> new ReactionCount(REACTION, 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
