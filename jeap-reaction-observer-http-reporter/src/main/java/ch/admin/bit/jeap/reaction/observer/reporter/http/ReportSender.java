package ch.admin.bit.jeap.reaction.observer.reporter.http;

import java.io.IOException;
import java.time.Duration;
import java.util.Optional;

/**
 * Sends one report to the Reaction Observer Service, once: it neither repeats a request nor follows a redirect.
 * Whether and when a report is sent again is up to the {@link HttpReactionReporter} alone.
 */
interface ReportSender {

    /**
     * @param timeout how long the attempt may take until the response
     * @throws IOException if there is no response, e.g. the connection fails or the timeout passes
     */
    Response send(ReactionReport report, String accessToken, Duration timeout) throws IOException, InterruptedException;

    /**
     * Releases the client, once, at shutdown after the last attempt.
     */
    default void close() {
    }

    /**
     * @param status     the status code of the response
     * @param retryAfter the header Retry-After, if present
     */
    record Response(int status, Optional<String> retryAfter) {
    }
}
