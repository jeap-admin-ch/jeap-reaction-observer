package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.reporter.http.HttpReporterMetrics.AttemptResult;
import ch.admin.bit.jeap.reaction.observer.reporter.http.HttpReporterMetrics.DiscardReason;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;

/** The test doubles of the collaborators of the {@link HttpReactionReporter}. */
final class ReporterTestDoubles {

    private ReporterTestDoubles() {
    }

    /** Draws no jitter: every random duration is the shortest possible. */
    static final RandomGenerator NO_JITTER = () -> 0L;

    /** Answers with the queued responses, else with 204, and records every request. */
    static final class StubSender implements ReportSender {

        record Sent(Instant at, ReactionReport report, String accessToken, Duration timeout) {
        }

        private final ManualExecutor clock;
        private final Deque<Object> responses = new ArrayDeque<>();
        final List<Sent> sent = new ArrayList<>();
        /** How long a request takes. */
        Duration requestDuration = Duration.ZERO;
        /** Whether every request fails to connect, before the queued responses. */
        boolean unreachable;
        /** The number of requests sent when the sender was closed, -1 if it was not. */
        int closedAfter = -1;

        StubSender(ManualExecutor clock) {
            this.clock = clock;
        }

        StubSender respond(int status) {
            responses.add(new Response(status, Optional.empty()));
            return this;
        }

        StubSender respond(int status, String retryAfter) {
            responses.add(new Response(status, Optional.of(retryAfter)));
            return this;
        }

        StubSender fail(IOException failure) {
            responses.add(failure);
            return this;
        }

        @Override
        public Response send(ReactionReport report, String accessToken, Duration timeout) throws IOException {
            sent.add(new Sent(clock.instant(), report, accessToken, timeout));
            clock.elapse(requestDuration);
            if (unreachable) {
                throw new java.net.ConnectException("Connection refused");
            }
            Object response = responses.isEmpty() ? new Response(204, Optional.empty()) : responses.poll();
            if (response instanceof IOException failure) {
                throw failure;
            }
            return (Response) response;
        }

        @Override
        public void close() {
            closedAfter = sent.size();
        }

        Sent last() {
            return sent.getLast();
        }

        List<Instant> times() {
            return sent.stream().map(Sent::at).toList();
        }
    }

    static final class StubAccessTokens implements AccessTokenProvider {

        private int generation = 1;
        private int failures;
        int invalidations;
        boolean closed;

        void failNext(int count) {
            failures = count;
        }

        @Override
        public String accessToken() {
            if (failures > 0) {
                failures--;
                throw new IllegalStateException("token endpoint unreachable");
            }
            return "token-" + generation;
        }

        @Override
        public void invalidate() {
            invalidations++;
            generation++;
        }

        @Override
        public void close() {
            closed = true;
        }
    }

    static final class RecordingMetrics implements HttpReporterMetrics {

        private final Map<Object, Integer> counts = new HashMap<>();

        @Override
        public void attempt(AttemptResult result) {
            counts.merge(result, 1, Integer::sum);
        }

        @Override
        public void discarded(DiscardReason reason) {
            counts.merge(reason, 1, Integer::sum);
        }

        int count(Object resultOrReason) {
            return counts.getOrDefault(resultOrReason, 0);
        }

        Map<Object, Integer> all() {
            return Map.copyOf(counts);
        }
    }
}
