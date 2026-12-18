package ch.admin.bit.jeap.reaction.observer.core.domain.reporting;

import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;

import java.util.Objects;

/**
 * How often a reaction was executed in an interval. The structure of the reaction is part of the count, so that a
 * reporter can send it along with the count where it has to.
 *
 * @param reaction the reaction that was counted
 * @param count    how often it was executed in the interval, at least 1
 */
public record ReactionCount(Reaction reaction, int count) {

    public ReactionCount {
        Objects.requireNonNull(reaction, "reaction");
        if (count < 1) {
            throw new IllegalArgumentException("A count is at least 1, but is " + count);
        }
    }

    public String reactionId() {
        return reaction.id();
    }
}
