package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionCount;
import ch.admin.bit.jeap.reaction.observer.reporter.http.HttpReporterMetrics.AttemptResult;
import ch.admin.bit.jeap.reaction.observer.reporter.http.HttpReporterMetrics.DiscardReason;
import ch.admin.bit.jeap.reaction.observer.reporter.http.ReporterTestDoubles.RecordingMetrics;
import ch.admin.bit.jeap.reaction.observer.reporter.http.ReporterTestDoubles.StubAccessTokens;
import ch.admin.bit.jeap.reaction.observer.reporter.http.ReporterTestDoubles.StubSender;
import ch.admin.bit.jeap.reaction.observer.spring.ReactionReportingScheduler;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.ConnectException;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class HttpReactionReporterTest {

    private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");
    private static final Duration INTERVAL = Duration.ofMinutes(5);
    private static final Duration ATTEMPT_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration SHUTDOWN_TIMEOUT = Duration.ofSeconds(5);
    private static final Duration PERIOD = Duration.ofDays(1);
    private static final int MAX_BODY_SIZE = 8 * 1024 * 1024;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static final Reaction A = new Reaction(Observation.ofEvent("JmeOrderSubmittedEvent", "jme-order-submitted"),
            List.of(Observation.ofHttpRequest("jme-partner-service POST /api/partners/{}/reservations")));
    private static final Reaction B = new Reaction(Observation.ofEvent("JmeOrderCancelledEvent", "jme-order-cancelled"), null);

    private final ManualExecutor executor = new ManualExecutor(T0);
    private final StubSender sender = new StubSender(executor);
    private final StubAccessTokens accessTokens = new StubAccessTokens();
    private final RecordingMetrics metrics = new RecordingMetrics();
    private final AtomicLong reportIds = new AtomicLong();
    private HttpReactionReporter reporter = reporter(MAX_BODY_SIZE);

    private HttpReactionReporter reporter(int maxBodySize) {
        ReportBuilder reportBuilder = new ReportBuilder("jme", "jme-test-service", 2, maxBodySize,
                () -> new UUID(0x0190000000007000L, 0x8000000000000000L | reportIds.incrementAndGet()));
        return new HttpReactionReporter(reportBuilder, sender, accessTokens, metrics, executor, executor,
                ReporterTestDoubles.NO_JITTER,
                new HttpReactionReporter.Timing(INTERVAL, ATTEMPT_TIMEOUT, SHUTDOWN_TIMEOUT, PERIOD), "ros");
    }

    @Test
    void normalCase_theDefinitionIsSentUntilAReportWithItIsConfirmed() {
        closeInterval(count(A, 3));

        assertThat(sender.sent).hasSize(1);
        JsonNode entry = entries(sender.last()).getFirst();
        assertThat(entry.get("reactionId").asString()).isEqualTo(A.id());
        assertThat(entry.get("count").asInt()).isEqualTo(3);
        assertThat(entry.get("reactionModelVersion").asInt()).isEqualTo(2);
        assertThat(entry.has("definition")).isTrue();
        assertThat(sender.last().accessToken()).isEqualTo("token-1");
        assertThat(sender.last().timeout()).isEqualTo(ATTEMPT_TIMEOUT);

        executor.advance(INTERVAL);
        closeInterval(count(A, 2), count(B, 1));

        assertThat(sender.sent).hasSize(2);
        Map<String, JsonNode> entries = entriesById(sender.last());
        assertThat(entries.get(A.id()).has("definition")).describedAs("confirmed before").isFalse();
        assertThat(entries.get(B.id()).has("definition")).isTrue();
        assertThat(metrics.all()).isEqualTo(Map.of(AttemptResult.SUCCESS, 2));
    }

    @Test
    void reportNotConfirmed_theDefinitionComesAgain_theCountsAreNotCaughtUp() {
        sender.respond(400);
        closeInterval(count(A, 3));
        executor.advance(INTERVAL);

        closeInterval(count(A, 1));

        assertThat(sender.sent).hasSize(2);
        JsonNode entry = entries(sender.last()).getFirst();
        assertThat(entry.has("definition")).isTrue();
        assertThat(entry.get("count").asInt()).isEqualTo(1);
        assertThat(metrics.count(DiscardReason.UNEXPECTED_STATUS)).isEqualTo(1);
    }

    @Test
    void transientFailure_isRepeatedUnchangedWithTheSameReportId_afterABackoff() {
        sender.respond(500).fail(new ConnectException("refused")).respond(204);

        closeInterval(count(A, 3));
        executor.advance(Duration.ofSeconds(10));

        assertThat(sender.times()).containsExactly(T0, T0.plusSeconds(1), T0.plusSeconds(3));
        assertThat(sender.sent).extracting(sent -> sent.report().reportId()).containsOnly(sender.sent.getFirst().report().reportId());
        assertThat(sender.sent).extracting(sent -> new String(sent.report().body())).containsOnly(new String(sender.sent.getFirst().report().body()));
        assertThat(metrics.count(AttemptResult.FAILED)).isEqualTo(2);
        assertThat(metrics.count(AttemptResult.SUCCESS)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {408, 429, 500, 502, 503, 504})
    void transientStatus_isRepeated(int status) {
        sender.respond(status);

        closeInterval(count(A, 3));
        executor.advance(Duration.ofSeconds(1));

        assertThat(sender.sent).hasSize(2);
        assertThat(metrics.count(AttemptResult.SUCCESS)).isEqualTo(1);
    }

    @Test
    void timeout_isRepeated() {
        sender.fail(new HttpTimeoutException("request timed out"));

        closeInterval(count(A, 3));
        executor.advance(Duration.ofSeconds(1));

        assertThat(sender.sent).hasSize(2);
    }

    @Test
    void noAccessToken_isRepeatedLikeATransientFailure() {
        accessTokens.failNext(1);

        closeInterval(count(A, 3));
        assertThat(sender.sent).isEmpty();
        executor.advance(Duration.ofSeconds(1));

        assertThat(sender.sent).hasSize(1);
        assertThat(metrics.count(AttemptResult.FAILED)).isEqualTo(1);
    }

    /**
     * Backoffs of 1, 2, 4 ... 32, then 60 seconds: the attempts start at 0, 1, 3, 7, 15, 31, 63, 123 and 183
     * seconds. One at 243 seconds would not end before the next interval at 300 seconds.
     */
    @Test
    void repetitions_onlyWhileAWholeAttemptFitsBeforeTheNextInterval() {
        for (int i = 0; i < 20; i++) {
            sender.respond(503);
        }

        closeInterval(count(A, 3));
        executor.advance(INTERVAL.minusSeconds(1));

        assertThat(sender.times()).containsExactly(IntStream.of(0, 1, 3, 7, 15, 31, 63, 123, 183)
                .mapToObj(T0::plusSeconds).toArray(Instant[]::new));
        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isZero();

        executor.advance(Duration.ofSeconds(1));
        closeInterval(count(B, 1));

        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isEqualTo(1);
        assertThat(entriesById(sender.last())).containsOnlyKeys(B.id());
    }

    @Test
    void retryAfter_locksTheSendingUntilThen() {
        sender.respond(429, "120");

        closeInterval(count(A, 3));
        executor.advance(Duration.ofSeconds(119));
        assertThat(sender.sent).hasSize(1);
        executor.advance(Duration.ofSeconds(1));

        assertThat(sender.times()).containsExactly(T0, T0.plusSeconds(120));
        assertThat(sender.sent.get(1).report().reportId()).isEqualTo(sender.sent.getFirst().report().reportId());
    }

    @Test
    void retryAfterAsHttpDate_locksTheSendingUntilThen() {
        sender.respond(503, "Fri, 18 Dec 2026 10:02:00 GMT");

        closeInterval(count(A, 3));
        executor.advance(Duration.ofSeconds(150));

        assertThat(sender.times()).containsExactly(T0, T0.plusSeconds(120));
    }

    @Test
    void invalidRetryAfter_theUsualBackoff() {
        sender.respond(429, "soon");

        closeInterval(count(A, 3));
        executor.advance(Duration.ofSeconds(1));

        assertThat(sender.times()).containsExactly(T0, T0.plusSeconds(1));
    }

    @Test
    void retryAfterBeyondTheNextInterval_theLockAppliesToTheNextInterval() {
        sender.respond(503, "400");
        closeInterval(count(A, 3));
        executor.advance(INTERVAL);

        closeInterval(count(B, 1));
        assertThat(sender.sent).describedAs("locked until 400 seconds").hasSize(1);
        executor.advance(Duration.ofSeconds(100));

        assertThat(sender.times()).containsExactly(T0, T0.plusSeconds(400));
        assertThat(entriesById(sender.last())).containsOnlyKeys(B.id());
        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isEqualTo(1);
    }

    /**
     * At 270 seconds an attempt would not end before the next interval at 300 seconds: the reporter waits for it.
     */
    @Test
    void lockEndsTooCloseToTheNextInterval_theReporterWaitsForTheNextInterval() {
        sender.respond(429, "270");
        closeInterval(count(A, 3));
        executor.advance(INTERVAL);

        closeInterval(count(B, 1));

        assertThat(sender.times()).containsExactly(T0, T0.plus(INTERVAL));
    }

    @Test
    void retryAfterOfMoreThan15Minutes_isShortenedTo15Minutes() {
        sender.respond(429, "100000");
        closeInterval(count(A, 3));
        for (int i = 0; i < 3; i++) {
            executor.advance(INTERVAL);
            closeInterval(count(B, 1));
        }

        assertThat(sender.times()).containsExactly(T0, T0.plus(Duration.ofMinutes(15)));
    }

    @Test
    void unauthorized_theTokenIsRenewedOnce() {
        sender.respond(401);

        closeInterval(count(A, 3));

        assertThat(accessTokens.invalidations).isEqualTo(1);
        assertThat(sender.sent).extracting(StubSender.Sent::accessToken).containsExactly("token-1", "token-2");
        assertThat(metrics.count(AttemptResult.SUCCESS)).isEqualTo(1);
    }

    @Test
    void unauthorizedAgain_theReportIsDiscarded() {
        sender.respond(401).respond(401);

        closeInterval(count(A, 3));
        executor.advance(INTERVAL.minusSeconds(1));

        assertThat(sender.sent).hasSize(2);
        assertThat(metrics.count(DiscardReason.UNAUTHORIZED)).isEqualTo(1);
    }

    @Test
    void tooLarge_isDiscarded_withoutMarkingItsDefinitions() {
        sender.respond(413);
        closeInterval(count(A, 3));
        executor.advance(INTERVAL);

        closeInterval(count(A, 1));

        assertThat(sender.sent).hasSize(2);
        assertThat(entries(sender.last()).getFirst().has("definition")).isTrue();
        assertThat(metrics.count(DiscardReason.TOO_LARGE)).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {200, 202, 301, 302, 307, 400, 403, 404, 409, 415, 501, 505})
    void unexpectedStatus_isDiscardedWithoutRepetition(int status) {
        sender.respond(status);

        closeInterval(count(A, 3));
        executor.advance(INTERVAL.minusSeconds(1));

        assertThat(sender.sent).hasSize(1);
        assertThat(metrics.count(DiscardReason.UNEXPECTED_STATUS)).isEqualTo(1);
    }

    @Test
    void emptyInterval_sendsNothing_andReplacesTheOpenInterval() {
        closeInterval();
        assertThat(sender.sent).isEmpty();

        sender.unreachable = true;
        closeInterval(count(A, 3));
        executor.advance(INTERVAL);
        closeInterval();
        executor.advance(INTERVAL);

        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isEqualTo(1);
        assertThat(sender.times()).allSatisfy(time -> assertThat(time).isBefore(T0.plus(INTERVAL)));
        assertThat(executor.hasScheduledTasks()).describedAs("only the reset of the definitions").isTrue();
    }

    @Test
    void intervalLargerThanAReport_isSentAsSeveralReports() {
        reporter = reporter(1200);
        ReactionCount[] counts = IntStream.range(0, 10)
                .mapToObj(i -> count(new Reaction(Observation.ofEvent("JmeEvent" + i, "jme-topic-" + i), null), i + 1))
                .toArray(ReactionCount[]::new);

        closeInterval(counts);

        assertThat(sender.sent).hasSizeGreaterThan(1);
        assertThat(sender.sent).extracting(sent -> sent.report().reportId()).doesNotHaveDuplicates();
        assertThat(sender.sent).allSatisfy(sent -> assertThat(sent.report().body().length).isLessThanOrEqualTo(1200));
        assertThat(sender.sent.stream().flatMap(sent -> entries(sent).stream()).map(entry -> entry.get("reactionId").asString()))
                .containsExactlyInAnyOrderElementsOf(Arrays.stream(counts).map(ReactionCount::reactionId).toList());
        assertThat(sender.sent).allSatisfy(sent ->
                assertThat(JSON.readTree(sent.report().body()).get("timeframe").get("start").asString()).isEqualTo(T0.minus(INTERVAL).toString()));

        executor.advance(INTERVAL);
        closeInterval(counts);
        assertThat(entries(sender.last())).describedAs("all definitions confirmed").allSatisfy(entry ->
                assertThat(entry.has("definition")).isFalse());
    }

    @Test
    void entryTooLargeForAReportOnItsOwn_isDropped_theOthersAreSent() {
        reporter = reporter(1000);
        Reaction large = new Reaction(Observation.ofEvent("JmeEvent" + "x".repeat(1000), "jme-topic"), null);

        closeInterval(count(A, 1), count(large, 1));

        assertThat(sender.sent).hasSize(1);
        assertThat(entriesById(sender.last())).containsOnlyKeys(A.id());
        assertThat(metrics.count(DiscardReason.TOO_LARGE)).isEqualTo(1);
    }

    @Test
    void reportedDefinitions_areForgottenEveryPeriod_theFirstPeriodHasARandomLength() {
        closeInterval(count(A, 3));
        executor.advance(PERIOD.dividedBy(2));

        closeInterval(count(A, 1));

        assertThat(entries(sender.last()).getFirst().has("definition")).isTrue();
    }

    @Test
    void confirmationAfterTheDefinitionsWereForgotten_stillMarksTheDefinitionsOfItsReport() {
        sender.respond(500);
        executor.advance(PERIOD.dividedBy(2).minusSeconds(1));
        closeInterval(count(A, 3));
        executor.advance(Duration.ofSeconds(1));

        executor.advance(INTERVAL.minusSeconds(1));
        closeInterval(count(A, 1));

        assertThat(sender.sent).hasSize(3);
        assertThat(entries(sender.last()).getFirst().has("definition")).isFalse();
    }

    @Test
    void stopBeforeDestroy_theLastIntervalGetsOneBoundedAttemptEvenIfItFails() {
        ReactionObserverService service = new ReactionObserverService(reporter, Runnable::run);
        ReactionReportingScheduler scheduler = new ReactionReportingScheduler(service, reporter, INTERVAL, executor);
        scheduler.start();
        service.reactionObserved(A);
        sender.respond(500);

        scheduler.stop();
        executor.elapse(Duration.ofSeconds(1));
        executor.runDue();
        assertThat(sender.sent).singleElement().satisfies(sent ->
                assertThat(sent.timeout()).isEqualTo(SHUTDOWN_TIMEOUT.minusSeconds(1)));
        executor.advance(Duration.ofSeconds(2));
        scheduler.destroy();

        assertThat(sender.sent).hasSize(1);
        assertThat(metrics.count(DiscardReason.SHUTDOWN)).isEqualTo(1);
        assertThat(sender.closedAfter).isEqualTo(1);
    }

    @Test
    void restart_keepsConfirmationsAndRetryAfterFromTheLastInterval() {
        reporter.lastIntervalClosed(interval(count(A, 1)));
        executor.runDue();
        sender.respond(503, "60");
        reporter.lastIntervalClosed(interval(count(B, 1)));
        executor.runDue();

        closeInterval(count(A, 2), count(B, 2));
        assertThat(sender.sent).hasSize(2);
        executor.advance(Duration.ofSeconds(60));

        assertThat(sender.sent).hasSize(3);
        assertThat(entriesById(sender.last()).get(A.id()).has("definition")).isFalse();
        assertThat(entriesById(sender.last()).get(B.id()).has("definition")).isTrue();
    }

    @Test
    void shutdown_sendsTheLastIntervalOnceWithoutRepetition() {
        sender.respond(500).respond(500);
        closeInterval(count(A, 3));

        reporter.lastIntervalClosed(interval(count(B, 1)));
        reporter.shutdown();

        assertThat(sender.sent).hasSize(2);
        assertThat(entriesById(sender.last())).containsOnlyKeys(B.id());
        assertThat(sender.last().timeout()).isEqualTo(SHUTDOWN_TIMEOUT);
        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isEqualTo(1);
        assertThat(metrics.count(DiscardReason.SHUTDOWN)).isEqualTo(1);
        assertThat(executor.hasScheduledTasks()).isFalse();
    }

    @Test
    void shutdown_whileTheSendingIsLocked_sendsNothing() {
        sender.respond(429, "60");
        closeInterval(count(A, 3));

        reporter.intervalClosed(interval(count(B, 1)));
        reporter.shutdown();

        assertThat(sender.sent).hasSize(1);
        assertThat(metrics.count(DiscardReason.SHUTDOWN)).isEqualTo(1);
    }

    @Test
    void shutdown_closesTheClientsAfterTheLastAttempt() {
        reporter.intervalClosed(interval(count(A, 3)));

        reporter.shutdown();

        assertThat(sender.sent).hasSize(1);
        assertThat(sender.closedAfter).isEqualTo(1);
        assertThat(accessTokens.closed).isTrue();
    }

    @Test
    void shutdown_withoutOpenInterval_closesTheClients() {
        reporter.shutdown();

        assertThat(sender.closedAfter).isZero();
        assertThat(accessTokens.closed).isTrue();
    }

    @Test
    void shutdown_executorTimesOutBeforeShutdownTaskRuns_stillClosesTheClients() {
        ReporterExecutor timingOutExecutor = new ReporterExecutor() {
            @Override
            public void execute(Runnable task) {
                // Simulates a stuck attempt occupying the single thread so queued tasks never run before shutdownNow
            }

            @Override
            public Cancellable schedule(Runnable task, Duration delay) {
                return () -> {
                };
            }

            @Override
            public void shutdown(Duration timeout) {
                // Returns after timeout without running queued tasks
            }
        };
        ReportBuilder reportBuilder = new ReportBuilder("jme", "jme-test-service", 2, MAX_BODY_SIZE,
                () -> new UUID(0x0190000000007000L, 0x8000000000000000L | reportIds.incrementAndGet()));
        HttpReactionReporter stuckReporter = new HttpReactionReporter(reportBuilder, sender, accessTokens, metrics,
                timingOutExecutor, executor, ReporterTestDoubles.NO_JITTER,
                new HttpReactionReporter.Timing(INTERVAL, ATTEMPT_TIMEOUT, SHUTDOWN_TIMEOUT, PERIOD), "ros");

        stuckReporter.shutdown();

        assertThat(sender.closedAfter).isZero();
        assertThat(accessTokens.closed).isTrue();
    }

    @Test
    void shutdown_slowTokenFetch_senderGetsOnlyRemainingShutdownTimeout() {
        AccessTokenProvider slowTokens = new AccessTokenProvider() {
            @Override
            public String accessToken() {
                executor.elapse(Duration.ofSeconds(2));
                return "token-slow";
            }

            @Override
            public void invalidate() {
            }
        };
        ReportBuilder reportBuilder = new ReportBuilder("jme", "jme-test-service", 2, MAX_BODY_SIZE,
                () -> new UUID(0x0190000000007000L, 0x8000000000000000L | reportIds.incrementAndGet()));
        HttpReactionReporter slowTokenReporter = new HttpReactionReporter(reportBuilder, sender, slowTokens, metrics,
                executor, executor, ReporterTestDoubles.NO_JITTER,
                new HttpReactionReporter.Timing(INTERVAL, ATTEMPT_TIMEOUT, SHUTDOWN_TIMEOUT, PERIOD), "ros");

        slowTokenReporter.intervalClosed(interval(count(A, 1)));
        slowTokenReporter.shutdown();

        assertThat(sender.sent).hasSize(1);
        assertThat(sender.last().timeout()).isEqualTo(SHUTDOWN_TIMEOUT.minusSeconds(2));
    }

    @Test
    void intervalLargerThanAReport_subsequentReportDoesNotStartTooCloseToNextInterval() {
        reporter = reporter(1200);
        ReactionCount[] counts = IntStream.range(0, 10)
                .mapToObj(i -> count(new Reaction(Observation.ofEvent("JmeEvent" + i, "jme-topic-" + i), null), i + 1))
                .toArray(ReactionCount[]::new);
        // First report takes almost the whole interval; when it succeeds at 250s, a 60s attempt for report 2 does not fit
        sender.requestDuration = Duration.ofSeconds(250);

        closeInterval(counts);
        executor.advance(Duration.ofSeconds(49));

        assertThat(sender.sent).hasSize(1);
        executor.advance(Duration.ofSeconds(1));
        closeInterval();
        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isGreaterThanOrEqualTo(1);
    }

    /** The thread is blocked by a request while intervals are closed: they do not pile up, the last one replaces them. */
    @Test
    void intervalsClosedWhileTheThreadIsBusy_onlyTheLastOneWaits() {
        reporter.intervalClosed(interval(count(A, 1)));
        reporter.intervalClosed(interval(count(A, 2)));
        reporter.intervalClosed(interval());
        reporter.intervalClosed(interval(count(B, 3)));

        executor.runDue();

        assertThat(sender.sent).hasSize(1);
        assertThat(entriesById(sender.last())).containsOnlyKeys(B.id());
        assertThat(metrics.count(DiscardReason.SUPERSEDED)).describedAs("the empty interval discards nothing").isEqualTo(2);

        executor.advance(INTERVAL);
        closeInterval(count(A, 4));

        assertThat(sender.sent).describedAs("a new interval is taken again").hasSize(2);
        assertThat(entriesById(sender.last())).containsOnlyKeys(A.id());
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 503})
    void shutdown_retryAfterForAPartOfTheInterval_theRemainingPartsAreNotSent(int status) {
        reporter = reporter(1200);
        ReactionCount[] counts = IntStream.range(0, 10)
                .mapToObj(i -> count(new Reaction(Observation.ofEvent("JmeEvent" + i, "jme-topic-" + i), null), i + 1))
                .toArray(ReactionCount[]::new);
        reporter.intervalClosed(interval(counts));
        sender.respond(status, "60");

        reporter.shutdown();

        assertThat(sender.sent).hasSize(1);
        assertThat(metrics.count(DiscardReason.SHUTDOWN)).describedAs("every report of the split interval")
                .isGreaterThan(1);
        assertThat(metrics.count(AttemptResult.FAILED)).isEqualTo(1);
    }

    @Test
    void shutdown_failureWithoutRetryAfter_theRemainingPartsAreSent() {
        reporter = reporter(1200);
        ReactionCount[] counts = IntStream.range(0, 10)
                .mapToObj(i -> count(new Reaction(Observation.ofEvent("JmeEvent" + i, "jme-topic-" + i), null), i + 1))
                .toArray(ReactionCount[]::new);
        reporter.intervalClosed(interval(counts));
        sender.respond(503);

        reporter.shutdown();

        assertThat(sender.sent).hasSizeGreaterThan(1);
        assertThat(metrics.count(DiscardReason.SHUTDOWN)).isEqualTo(1);
        assertThat(metrics.count(AttemptResult.SUCCESS)).isEqualTo(sender.sent.size() - 1);
    }

    @Test
    void intervalClosedAfterShutdown_isIgnored() {
        reporter.shutdown();

        reporter.intervalClosed(interval(count(A, 1)));

        assertThat(sender.sent).isEmpty();
    }

    @Test
    void retryAfterShortened_logsStatusAndLockTimeInOneWarning(CapturedOutput output) {
        sender.respond(429, "100000");

        closeInterval(count(A, 3));

        assertThat(output)
                .contains("status 429")
                .contains("shortened to PT15M")
                .contains("no report is sent before " + T0.plus(Duration.ofMinutes(15)));
    }

    @Test
    void deliveryFailedThenConfirmed_theRecoveryIsLogged(CapturedOutput output) {
        sender.respond(500);
        closeInterval(count(A, 3));

        executor.advance(HttpReactionReporter.INITIAL_BACKOFF);

        assertThat(sender.sent).hasSize(2);
        assertThat(output).contains("The reactions are reported to the Reaction Observer Service again");
    }

    @ParameterizedTest
    @ValueSource(ints = {409, 413})
    void reportDiscardedForItsContentThenConfirmed_noRecoveryIsLogged(int status, CapturedOutput output) {
        sender.respond(status);
        closeInterval(count(A, 3));
        executor.advance(INTERVAL);

        closeInterval(count(A, 1));

        assertThat(sender.sent).hasSize(2);
        assertThat(metrics.count(AttemptResult.SUCCESS)).isEqualTo(1);
        assertThat(output).doesNotContain("reported to the Reaction Observer Service again");
    }

    @Test
    void shutdown_twice_shutsDownOnce() {
        reporter.intervalClosed(interval(count(A, 3)));
        reporter.shutdown();
        reporter.shutdown();

        assertThat(sender.sent).hasSize(1);
        assertThat(metrics.count(AttemptResult.SUCCESS)).isEqualTo(1);
    }

    @Test
    void identificationsWhileBusy_queueOneTaskAndOnlyTheFirstTimesThatFit() {
        int scheduled = executor.pendingTaskCount();
        reporter.onReactionIdentified(A, T0);
        executor.elapse(Duration.ofSeconds(1));
        reporter.onReactionIdentified(A, T0);
        IntStream.range(1, HttpReactionReporter.MAX_REPORTED_DEFINITIONS).forEach(i ->
                reporter.onReactionIdentified(new Reaction(Observation.ofEvent("Event" + i, "topic"), null), T0));
        reporter.onReactionIdentified(B, T0);

        assertThat(executor.pendingTaskCount()).isEqualTo(scheduled + 1);
        closeInterval(count(A, 1), count(B, 1));

        Map<String, JsonNode> entries = entriesById(sender.last());
        assertThat(entries.get(A.id()).get("definition").get("identifiedAt").asString()).isEqualTo(T0.toString());
        assertThat(entries.get(B.id()).get("definition").has("identifiedAt")).isFalse();
        assertThat(entries.get(B.id()).get("count").asInt()).isEqualTo(1);
    }

    @Test
    void identifiedReaction_itsDefinitionCarriesTheTimeOfTheIdentification() {
        executor.advance(Duration.ofSeconds(30));
        Instant identified = executor.instant();
        reporter.onReactionIdentified(A, T0.minus(Duration.ofDays(1)));
        executor.advance(Duration.ofSeconds(30));

        closeInterval(count(A, 1), count(B, 1));

        Map<String, JsonNode> entries = entriesById(sender.last());
        assertThat(entries.get(A.id()).get("definition").get("identifiedAt").asString()).isEqualTo(identified.toString());
        assertThat(entries.get(B.id()).get("definition").has("identifiedAt")).describedAs("not notified").isFalse();
    }

    @Test
    void identifiedAgainBeforeItsDefinitionIsConfirmed_theFirstTimeIsSent() {
        sender.respond(400);
        reporter.onReactionIdentified(A, T0);
        closeInterval(count(A, 1));
        executor.advance(INTERVAL);
        reporter.onReactionIdentified(A, T0);

        closeInterval(count(A, 1));

        assertThat(entries(sender.last()).getFirst().get("definition").get("identifiedAt").asString()).isEqualTo(T0.toString());
    }

    @Test
    void definitionConfirmed_theTimeOfTheIdentificationIsForgotten() {
        reporter.onReactionIdentified(A, T0);
        closeInterval(count(A, 1));
        executor.advance(PERIOD.dividedBy(2));
        Instant identifiedAgain = executor.instant();
        reporter.onReactionIdentified(A, T0);

        closeInterval(count(A, 1));

        assertThat(entries(sender.last()).getFirst().get("definition").get("identifiedAt").asString())
                .isEqualTo(identifiedAgain.toString());
    }

    /**
     * An interval can be closed before the notification of an identification has reached the reporter. The time
     * that comes after the definition was confirmed is not kept: such times would take the place of the times of
     * reactions identified later.
     */
    @Test
    void identifiedAfterItsDefinitionWasConfirmed_theTimeIsNotKept() {
        ReactionCount[] counts = IntStream.range(0, HttpReactionReporter.MAX_REPORTED_DEFINITIONS)
                .mapToObj(i -> count(new Reaction(Observation.ofEvent("JmeEvent" + i, "jme-topic"), null), 1))
                .toArray(ReactionCount[]::new);
        closeInterval(counts);
        Arrays.stream(counts).forEach(count -> reporter.onReactionIdentified(count.reaction(), T0));
        executor.advance(INTERVAL);
        Instant identified = executor.instant();
        reporter.onReactionIdentified(B, T0);

        closeInterval(count(B, 1));

        assertThat(entries(sender.last()).getFirst().get("definition").get("identifiedAt").asString())
                .isEqualTo(identified.toString());
    }

    @Test
    void identificationAfterShutdown_isIgnored() {
        reporter.shutdown();

        reporter.onReactionIdentified(A, T0);

        assertThat(sender.sent).isEmpty();
    }

    @Test
    void identification_sendsNothing() {
        reporter.onReactionIdentified(A, T0);
        executor.advance(INTERVAL);

        assertThat(sender.sent).isEmpty();
    }

    /**
     * During an outage each interval replaces the one before, which is discarded: memory does not grow with the
     * outage, and after it only the interval then open is reported, with its own counts.
     */
    @Test
    void outageOfAnHour_afterItOnlyTheOpenIntervalIsReported() {
        sender.unreachable = true;
        for (int i = 0; i < 12; i++) {
            closeInterval(count(A, 1));
            executor.advance(INTERVAL);
        }
        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isEqualTo(11);
        assertThat(metrics.count(AttemptResult.FAILED)).isGreaterThan(12);
        assertThat(metrics.count(AttemptResult.SUCCESS)).isZero();

        sender.unreachable = false;
        sender.sent.clear();
        closeInterval(count(A, 5));

        assertThat(metrics.count(DiscardReason.SUPERSEDED)).isEqualTo(12);
        assertThat(sender.sent).hasSize(1);
        JsonNode entry = entries(sender.last()).getFirst();
        assertThat(entry.get("count").asInt()).isEqualTo(5);
        assertThat(entry.has("definition")).isTrue();
    }

    private ReactionCount count(Reaction reaction, int count) {
        return new ReactionCount(reaction, count);
    }

    private ObservedInterval interval(ReactionCount... counts) {
        Map<String, ReactionCount> byId = Arrays.stream(counts)
                .collect(Collectors.toMap(ReactionCount::reactionId, count -> count, (a, b) -> b, HashMap::new));
        Instant end = executor.instant();
        return new ObservedInterval(end.minus(INTERVAL), end, byId);
    }

    /** Closes the interval that ends now, and runs what the reporter does right away. */
    private void closeInterval(ReactionCount... counts) {
        reporter.intervalClosed(interval(counts));
        executor.runDue();
    }

    private static List<JsonNode> entries(StubSender.Sent sent) {
        return StreamSupport.stream(JSON.readTree(sent.report().body()).get("entries").spliterator(), false).toList();
    }

    private static Map<String, JsonNode> entriesById(StubSender.Sent sent) {
        return entries(sent).stream().collect(Collectors.toMap(entry -> entry.get("reactionId").asString(), entry -> entry));
    }

}
