package ch.admin.bit.jeap.reaction.observer.core.domain.reporting;

import ch.admin.bit.jeap.reaction.observer.core.domain.listener.ReactionIdentifiedListener;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;

import java.time.Instant;

/**
 * The way the observed reactions of an instance take to the Reaction Observer Service: the transport. The core
 * observes, identifies and counts the reactions alike for every transport, and hands them over to the one reporter
 * of the instance.
 * <p>
 * Internal interface between the modules of the reaction observer library, like {@link ReactionIdentifiedListener}:
 * it is not an extension point and can change in any release. Its {@code toString()} names the transport in the
 * log.
 */
public interface ReactionReporter extends ReactionIdentifiedListener {

    /**
     * A reporter for an instance that has no transport: it reports nothing.
     */
    ReactionReporter NONE = new ReactionReporter() {
        @Override
        public void onReactionIdentified(Reaction reaction, Instant identificationStart) {
            // Reports nothing
        }

        @Override
        public void intervalClosed(ObservedInterval interval) {
            // Reports nothing
        }

        @Override
        public String toString() {
            return "no transport";
        }
    };

    /**
     * Called on the thread of the identifications of the core, never on the observing thread, see
     * {@link ReactionIdentifiedListener}. A reporter that sends the identification right away throws if sending
     * fails, so that the reaction is identified again when it occurs again. One that sends it later with the
     * counts returns at once.
     */
    @Override
    void onReactionIdentified(Reaction reaction, Instant identificationStart);

    /**
     * Called when an interval of counting is closed, also when nothing was counted in it.
     * Called on a thread of the scheduler, never on the observing thread, and never
     * concurrently. A failure is logged and the counts of the interval are lost: the next interval is reported
     * as usual.
     */
    void intervalClosed(ObservedInterval interval);

    /**
     * The scheduler is stopping. Report this interval without scheduling retries, but stay ready for a restart
     * until {@link #shutdown()}.
     */
    default void lastIntervalClosed(ObservedInterval interval) {
        intervalClosed(interval);
    }

    /**
     * Called once when the instance shuts down, after the last interval. Returns within a short time.
     */
    default void shutdown() {
    }
}
