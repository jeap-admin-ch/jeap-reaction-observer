package ch.admin.bit.jeap.reaction.observer.reporter.http;

import java.util.Locale;

/**
 * The metrics of the reporter of the transport http.
 */
interface HttpReporterMetrics {

    HttpReporterMetrics NONE = new HttpReporterMetrics() {
        @Override
        public void attempt(AttemptResult result) {
            // No metrics
        }

        @Override
        public void discarded(DiscardReason reason) {
            // No metrics
        }
    };

    /** An attempt to send a report, with its result. */
    void attempt(AttemptResult result);

    /** A report that is not sent any more, so that its counts are not confirmed by the Reaction Observer Service. */
    void discarded(DiscardReason reason);

    enum AttemptResult {
        /** Answered with 204. */
        SUCCESS,
        /** Any other response, or none. */
        FAILED;

        String tagValue() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    enum DiscardReason {
        /** The next interval was closed before the report was confirmed. */
        SUPERSEDED,
        /** The report, or an entry alone, is larger than the Reaction Observer Service accepts. */
        TOO_LARGE,
        /** The Reaction Observer Service did not accept the access token, also not a new one. */
        UNAUTHORIZED,
        /** A response the reporter cannot repeat the report after, e.g. 400, 403, 404 or a redirect. */
        UNEXPECTED_STATUS,
        /** The instance shut down before the report was confirmed. */
        SHUTDOWN;

        String tagValue() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
