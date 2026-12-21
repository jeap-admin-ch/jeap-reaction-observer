package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import ch.admin.bit.jeap.reaction.observer.reporter.http.HttpReporterMetrics.AttemptResult;
import ch.admin.bit.jeap.reaction.observer.reporter.http.HttpReporterMetrics.DiscardReason;
import ch.admin.bit.jeap.reaction.observer.reporter.http.ReporterExecutor.Cancellable;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.random.RandomGenerator;

/**
 * The reporter of the transport http: sends the counts of each closed interval as a reaction report to the ingestion
 * API of the Reaction Observer Service, in the background.
 * <p>
 * It is a small state machine with bounded memory:
 * <ul>
 * <li>At most one open interval, i.e. one that is not confirmed yet, and one request at a time. A new interval
 * replaces the open one: the reports of the open one are discarded, older intervals are never caught up with. While
 * a request blocks the thread, at most one closed interval waits for it, the one closed last.</li>
 * <li>The reports of an interval are created once, when it is closed, and sent unchanged with the same report id on
 * every repetition. An interval that does not fit into one report is sent as several reports.</li>
 * <li>Only 204 is success. A report is repeated after a transient failure only if a whole attempt fits before the
 * next interval is closed. 429 and 503 with Retry-After lock the sending of the whole reporter until then, across
 * intervals.</li>
 * <li>A report carries the definitions of the reactions it counts whose definitions have not been confirmed yet, and
 * they count as reported once it is answered with 204. That set is emptied every reidentification period, and is
 * empty after a start. A definition carries the time the reaction was identified, the moment the core notified
 * the reporter, as the event of the transport kafka does; it goes without it if its interval is closed before the
 * notification has reached the reporter.</li>
 * </ul>
 * Apart from the bounded hand-off, all state is changed on the single thread of the {@link ReporterExecutor},
 * never on a thread that observes reactions.
 */
@Slf4j
final class HttpReactionReporter implements ReactionReporter {

    static final Duration INITIAL_BACKOFF = Duration.ofSeconds(1);
    static final Duration MAX_BACKOFF = Duration.ofMinutes(1);
    static final Duration MAX_RETRY_AFTER = Duration.ofMinutes(15);
    static final Duration MAX_SEND_LOCK_JITTER = Duration.ofSeconds(10);
    static final Duration MAX_FIRST_ATTEMPT_JITTER = Duration.ofSeconds(10);
    /** Like the number of reactions an instance identifies per identification period. */
    static final int MAX_REPORTED_DEFINITIONS = 4096;
    private static final Duration WARNING_INTERVAL = Duration.ofMinutes(1);
    /** The executor may take a little longer than the shutdown timeout, which the last attempt is bounded by. */
    private static final Duration SHUTDOWN_MARGIN = Duration.ofSeconds(1);

    /**
     * @param interval               the interval at which the core closes the intervals of counting
     * @param attemptTimeout         how long an attempt may take
     * @param shutdownTimeout        how long the last attempt at shutdown may take
     * @param reidentificationPeriod how often the set of reported definitions is emptied
     */
    record Timing(Duration interval, Duration attemptTimeout, Duration shutdownTimeout, Duration reidentificationPeriod) {
    }

    private final ReportBuilder reportBuilder;
    private final ReportSender sender;
    private final AccessTokenProvider accessTokens;
    private final HttpReporterMetrics metrics;
    private final ReporterExecutor executor;
    private final Clock clock;
    private final RandomGenerator random;
    private final Timing timing;
    private final String target;
    private final AtomicBoolean shutdownStarted = new AtomicBoolean();
    /**
     * The interval closed last that the thread of the executor has not taken yet. While a request blocks the
     * thread, a new interval replaces the waiting one, so that at most one interval waits.
     */
    private final AtomicReference<WaitingInterval> waitingInterval = new AtomicReference<>();
    /** Guarded by itself. A single task takes the times, even if a request blocks across several periods. */
    private final Map<String, Instant> waitingIdentifications = new HashMap<>();

    private record WaitingInterval(ObservedInterval interval, Instant shutdownDeadline) {
    }

    // The state, changed on the thread of the executor only
    private final Set<String> reportedDefinitions = new HashSet<>();
    /** When the reactions whose definitions are not reported yet were identified, the first time if repeatedly. */
    private final Map<String, Instant> identifiedAt = new HashMap<>();
    private OpenInterval open;
    private Instant sendLockedUntil;
    private Cancellable pendingAttempt;
    private boolean failing;
    private Instant lastWarning;

    /**
     * @param target names the Reaction Observer Service in the log
     */
    HttpReactionReporter(ReportBuilder reportBuilder, ReportSender sender, AccessTokenProvider accessTokens,
                         HttpReporterMetrics metrics, ReporterExecutor executor, Clock clock, RandomGenerator random,
                         Timing timing, String target) {
        this.reportBuilder = reportBuilder;
        this.sender = sender;
        this.accessTokens = accessTokens;
        this.metrics = metrics;
        this.executor = executor;
        this.clock = clock;
        this.random = random;
        this.timing = timing;
        this.target = target;
        // The first period lasts a random 50 to 100 percent of the period, so that the instances of a fleet that
        // start together do not send all definitions again at the same time
        Duration firstPeriod = randomBetween(timing.reidentificationPeriod().dividedBy(2), timing.reidentificationPeriod());
        executor.schedule(this::resetReportedDefinitions, firstPeriod);
    }

    /**
     * The definitions are sent with the counts: a definition is part of every report that counts its reaction until
     * a report with it is confirmed. Here, only the time of the identification is noted, on the thread that notifies
     * the reporter right after the identification.
     */
    @Override
    public void onReactionIdentified(Reaction reaction, Instant identificationStart) {
        if (shutdownStarted.get()) {
            return;
        }
        synchronized (waitingIdentifications) {
            if (waitingIdentifications.size() >= MAX_REPORTED_DEFINITIONS) {
                return;
            }
            boolean first = waitingIdentifications.isEmpty();
            waitingIdentifications.putIfAbsent(reaction.id(), clock.instant());
            if (!first) {
                return;
            }
        }
        try {
            executor.execute(this::takeIdentifications);
        } catch (RejectedExecutionException e) {
            // Shutting down: the time is not needed any more
        }
    }

    private void takeIdentifications() {
        synchronized (waitingIdentifications) {
            waitingIdentifications.forEach(this::identified);
            waitingIdentifications.clear();
        }
    }

    /**
     * The time can come after the definition was confirmed already: an interval closed before the notification. The
     * definition was then sent without the time, which is not needed any more.
     */
    private void identified(String reactionId, Instant at) {
        if (reportedDefinitions.contains(reactionId)) {
            return;
        }
        if (identifiedAt.size() < MAX_REPORTED_DEFINITIONS || identifiedAt.containsKey(reactionId)) {
            identifiedAt.putIfAbsent(reactionId, at);
        }
    }

    @Override
    public void intervalClosed(ObservedInterval interval) {
        submit(new WaitingInterval(interval, null));
    }

    @Override
    public void lastIntervalClosed(ObservedInterval interval) {
        submit(new WaitingInterval(interval, clock.instant().plus(timing.shutdownTimeout())));
    }

    private void submit(WaitingInterval interval) {
        if (shutdownStarted.get()) {
            return;
        }
        WaitingInterval replaced = waitingInterval.getAndSet(interval);
        if (replaced != null) {
            // The task that takes the waiting interval is queued already, and takes this one instead
            if (!replaced.interval().isEmpty()) {
                metrics.discarded(DiscardReason.SUPERSEDED);
            }
            return;
        }
        try {
            executor.execute(this::closeWaitingInterval);
        } catch (RejectedExecutionException e) {
            // Shutting down: the interval is not reported any more
        }
    }

    private void closeWaitingInterval() {
        WaitingInterval waiting = waitingInterval.getAndSet(null);
        if (waiting != null) {
            closed(waiting.interval(), waiting.shutdownDeadline());
        }
    }

    @Override
    public void shutdown() {
        if (!shutdownStarted.compareAndSet(false, true)) {
            return;
        }
        try {
            Instant deadline = clock.instant().plus(timing.shutdownTimeout());
            executor.execute(() -> sendLastInterval(deadline));
            executor.shutdown(timing.shutdownTimeout().plus(SHUTDOWN_MARGIN));
        } finally {
            closeClients();
        }
    }

    @Override
    public String toString() {
        return "http to " + target;
    }

    private void closed(ObservedInterval interval, Instant shutdownDeadline) {
        discardOpen(DiscardReason.SUPERSEDED);
        if (interval.isEmpty()) {
            return;
        }
        ReportBuilder.Reports reports = reportBuilder.build(interval, reportedDefinitions::contains, identifiedAt::get);
        if (reports.droppedEntries() > 0) {
            for (int i = 0; i < reports.droppedEntries(); i++) {
                metrics.discarded(DiscardReason.TOO_LARGE);
            }
            warn("{} entries of the interval from {} to {} are too large for a report on their own and are not reported",
                    reports.droppedEntries(), interval.start(), interval.end());
        }
        if (reports.reports().isEmpty()) {
            return;
        }
        open = new OpenInterval(new ArrayDeque<>(reports.reports()), interval.end().plus(timing.interval()));
        if (shutdownDeadline != null) {
            sendLastInterval(shutdownDeadline);
            return;
        }
        Instant now = clock.instant();
        if (isSendLocked(now)) {
            scheduleAttempt(Duration.between(now, sendLockedUntil), true);
        } else {
            scheduleAttempt(firstAttemptJitter(), false);
        }
    }

    /**
     * @param mustFit whether the attempt is only made if it fits before the next interval is closed: a repetition,
     *                and the first attempt after a send lock
     */
    private void scheduleAttempt(Duration delay, boolean mustFit) {
        cancelPendingAttempt();
        pendingAttempt = schedule(() -> attempt(mustFit), delay);
    }

    private Cancellable schedule(Runnable task, Duration delay) {
        if (shutdownStarted.get()) {
            return null;
        }
        try {
            return executor.schedule(task, delay);
        } catch (RejectedExecutionException e) {
            // A request can finish just as shutdown stops the executor accepting scheduled tasks.
            if (!shutdownStarted.get()) {
                throw e;
            }
            return null;
        }
    }

    private void attempt(boolean mustFit) {
        pendingAttempt = null;
        if (open == null || shutdownStarted.get()) {
            return;
        }
        Instant now = clock.instant();
        if (isSendLocked(now)) {
            scheduleAttempt(Duration.between(now, sendLockedUntil), true);
            return;
        }
        if (mustFit && !fitsBeforeNextInterval(now)) {
            log.debug("Not sending the reaction report before the next interval: an attempt does not fit before it");
            return;
        }
        ReactionReport report = open.reports.getFirst();
        String accessToken;
        try {
            accessToken = accessTokens.accessToken();
        } catch (RuntimeException e) {
            metrics.attempt(AttemptResult.FAILED);
            transientFailure(report, "no access token: " + e);
            return;
        }
        ReportSender.Response response;
        try {
            response = sender.send(report, accessToken, timing.attemptTimeout());
        } catch (IOException e) {
            metrics.attempt(AttemptResult.FAILED);
            transientFailure(report, e.toString());
            return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        handle(report, response);
    }

    private void handle(ReactionReport report, ReportSender.Response response) {
        int status = response.status();
        if (status == 204) {
            confirmed(report);
            return;
        }
        metrics.attempt(AttemptResult.FAILED);
        Instant receivedAt = clock.instant();
        switch (status) {
            case 401 -> unauthorized(report);
            case 413 -> {
                warn("The Reaction Observer Service rejected the {} as too large (413), it is discarded", report);
                discardFirst(DiscardReason.TOO_LARGE);
            }
            case 429, 503 -> {
                Optional<Duration> retryAfter = RetryAfter.parse(response.retryAfter(), receivedAt);
                if (retryAfter.isPresent()) {
                    lockSending(report, status, retryAfter.get(), receivedAt);
                    scheduleAttempt(Duration.between(clock.instant(), sendLockedUntil), true);
                } else {
                    transientFailure(report, "status " + status);
                }
            }
            case 408, 500, 502, 504 -> transientFailure(report, "status " + status);
            case 409 -> {
                warn("The Reaction Observer Service has stored another report with the id of the {} (409), it is " +
                     "discarded", report);
                discardFirst(DiscardReason.UNEXPECTED_STATUS);
            }
            default -> {
                // 404 indicates a Reaction Observer Service without the ingestion API
                deliveryFailed("The Reaction Observer Service answered the {} with the unexpected status {}, the reports of " +
                     "the interval are discarded", report, status);
                discardOpen(DiscardReason.UNEXPECTED_STATUS);
            }
        }
    }

    private void confirmed(ReactionReport report) {
        markReported(report);
        open.reports.removeFirst();
        open.startNextReport();
        if (open.reports.isEmpty()) {
            open = null;
        } else {
            scheduleAttempt(Duration.ZERO, true);
        }
    }

    private void markReported(ReactionReport report) {
        metrics.attempt(AttemptResult.SUCCESS);
        for (String reactionId : report.definitionIds()) {
            identifiedAt.remove(reactionId);
            if (reportedDefinitions.size() >= MAX_REPORTED_DEFINITIONS) {
                // The definitions of further reactions are sent again every time they are counted
                continue;
            }
            reportedDefinitions.add(reactionId);
        }
        if (failing) {
            failing = false;
            log.info("The reactions are reported to the Reaction Observer Service again");
        }
    }

    private void unauthorized(ReactionReport report) {
        if (!open.tokenRenewed) {
            open.tokenRenewed = true;
            accessTokens.invalidate();
            if (fitsBeforeNextInterval(clock.instant())) {
                scheduleAttempt(Duration.ZERO, true);
            }
            return;
        }
        deliveryFailed("The Reaction Observer Service did not accept the access token of the {}, also not a new one (401): " +
             "the reports of the interval are discarded", report);
        discardOpen(DiscardReason.UNAUTHORIZED);
    }

    /** A failure after which the report can be repeated; the attempt is counted already. */
    private void transientFailure(ReactionReport report, String failure) {
        open.failedAttempts++;
        Duration backoff = backoff(open.failedAttempts);
        Duration delay = backoff.plus(randomBetween(Duration.ZERO, backoff.dividedBy(2)));
        boolean repeated = fitsBeforeNextInterval(clock.instant().plus(delay));
        deliveryFailed("Sending the {} to the Reaction Observer Service failed ({}), {}", report, failure,
                repeated ? "it is repeated in " + delay : "it is not repeated before the next interval");
        if (repeated) {
            scheduleAttempt(delay, true);
        }
    }

    /**
     * The wait is the longer of Retry-After and the backoff, counted from the response, at most
     * {@link #MAX_RETRY_AFTER}, plus a jitter. It applies to the whole reporter, also after the interval is
     * replaced: the next report is not sent before it is over.
     */
    private void lockSending(ReactionReport report, int status, Duration retryAfter, Instant receivedAt) {
        open.failedAttempts++;
        Duration wait = max(retryAfter, backoff(open.failedAttempts));
        boolean shortened = wait.compareTo(MAX_RETRY_AFTER) > 0;
        if (shortened) {
            wait = MAX_RETRY_AFTER;
        }
        sendLockedUntil = receivedAt.plus(wait).plus(randomBetween(Duration.ZERO, MAX_SEND_LOCK_JITTER));
        if (shortened) {
            deliveryFailed("The Reaction Observer Service asks to wait with the {} (status {}, Retry-After {} shortened " +
                    "to {}), no report is sent before {}", report, status, retryAfter, MAX_RETRY_AFTER, sendLockedUntil);
        } else {
            deliveryFailed("The Reaction Observer Service asks to wait with the {} (status {}), no report is sent before {}",
                    report, status, sendLockedUntil);
        }
    }

    /**
     * At shutdown, the interval closed last is sent once, without repetition, within the shutdown timeout; not at
     * all while the sending is locked by a Retry-After.
     */
    private void sendLastInterval(Instant deadline) {
        cancelPendingAttempt();
        if (open == null) {
            return;
        }
        if (isSendLocked(clock.instant())) {
            discardOpen(DiscardReason.SHUTDOWN);
            return;
        }
        while (!open.reports.isEmpty() && !Thread.currentThread().isInterrupted()) {
            Duration remaining = Duration.between(clock.instant(), deadline);
            if (remaining.isNegative() || remaining.isZero()) {
                break;
            }
            ReactionReport report = open.reports.removeFirst();
            LastAttempt result = lastAttempt(report, deadline);
            if (result != LastAttempt.CONFIRMED) {
                metrics.discarded(DiscardReason.SHUTDOWN);
            }
            if (result == LastAttempt.SEND_LOCKED) {
                break;
            }
        }
        discardOpen(DiscardReason.SHUTDOWN);
    }

    private void closeClients() {
        try {
            sender.close();
        } finally {
            accessTokens.close();
        }
    }

    private enum LastAttempt {
        CONFIRMED,
        FAILED,
        /** Answered with 429 or 503 and a Retry-After: the remaining reports are not sent either. */
        SEND_LOCKED
    }

    private LastAttempt lastAttempt(ReactionReport report, Instant deadline) {
        try {
            String accessToken = accessTokens.accessToken();
            Duration remaining = Duration.between(clock.instant(), deadline);
            if (remaining.isNegative() || remaining.isZero()) {
                log.warn("Sending the last {} to the Reaction Observer Service timed out while fetching an access token", report);
                metrics.attempt(AttemptResult.FAILED);
                return LastAttempt.FAILED;
            }
            ReportSender.Response response = sender.send(report, accessToken, min(remaining, timing.attemptTimeout()));
            if (response.status() == 204) {
                markReported(report);
                return LastAttempt.CONFIRMED;
            }
            metrics.attempt(AttemptResult.FAILED);
            if (response.status() == 429 || response.status() == 503) {
                Instant receivedAt = clock.instant();
                Optional<Duration> retryAfter = RetryAfter.parse(response.retryAfter(), receivedAt);
                if (retryAfter.isPresent()) {
                    lockSending(report, response.status(), retryAfter.get(), receivedAt);
                    return LastAttempt.SEND_LOCKED;
                }
            }
            log.warn("The Reaction Observer Service answered the last {} with the status {}", report, response.status());
            return LastAttempt.FAILED;
        } catch (IOException | RuntimeException e) {
            log.warn("Sending the last {} to the Reaction Observer Service failed: {}", report, e.toString());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        metrics.attempt(AttemptResult.FAILED);
        return LastAttempt.FAILED;
    }

    private void resetReportedDefinitions() {
        reportedDefinitions.clear();
        // Also the times of definitions that were never confirmed, so that they cannot fill the map for good
        identifiedAt.clear();
        schedule(this::resetReportedDefinitions, timing.reidentificationPeriod());
    }

    private void discardFirst(DiscardReason reason) {
        metrics.discarded(reason);
        open.reports.removeFirst();
        open.startNextReport();
        if (open.reports.isEmpty()) {
            open = null;
        } else {
            scheduleAttempt(Duration.ZERO, true);
        }
    }

    private void discardOpen(DiscardReason reason) {
        cancelPendingAttempt();
        if (open == null) {
            return;
        }
        for (int i = 0; i < open.reports.size(); i++) {
            metrics.discarded(reason);
        }
        open = null;
    }

    private void cancelPendingAttempt() {
        if (pendingAttempt != null) {
            pendingAttempt.cancel();
            pendingAttempt = null;
        }
    }

    private boolean isSendLocked(Instant now) {
        return sendLockedUntil != null && now.isBefore(sendLockedUntil);
    }

    /**
     * Whether an attempt that starts then ends before the next interval is closed. If the interval is not longer
     * than an attempt (in tests and demos), any time fits: a new interval replaces the open one anyway.
     */
    private boolean fitsBeforeNextInterval(Instant start) {
        return timing.attemptTimeout().compareTo(timing.interval()) >= 0
               || !start.plus(timing.attemptTimeout()).isAfter(open.nextBoundary);
    }

    /** At most a tenth of the interval, so that the report is sent well within the interval. */
    private Duration firstAttemptJitter() {
        return randomBetween(Duration.ZERO, min(MAX_FIRST_ATTEMPT_JITTER, timing.interval().dividedBy(10)));
    }

    /** 1, 2, 4 ... seconds, at most {@link #MAX_BACKOFF}. */
    static Duration backoff(int failedAttempts) {
        int doublings = Math.min(Math.max(failedAttempts - 1, 0), 30);
        return min(INITIAL_BACKOFF.multipliedBy(1L << doublings), MAX_BACKOFF);
    }

    private Duration randomBetween(Duration from, Duration to) {
        long range = to.toMillis() - from.toMillis();
        return range <= 0 ? from : from.plusMillis(random.nextLong(range + 1));
    }

    /**
     * A warning that the reports do not reach the Reaction Observer Service: the next confirmation is logged as the
     * recovery. A report discarded for its content (409, 413, too large) is no such failure.
     */
    private void deliveryFailed(String message, Object... arguments) {
        failing = true;
        warn(message, arguments);
    }

    /**
     * At most one warning per {@link #WARNING_INTERVAL}, the others are logged as debug, so that a failing Reaction
     * Observer Service does not flood the log.
     */
    private void warn(String message, Object... arguments) {
        Instant now = clock.instant();
        if (lastWarning == null || !now.isBefore(lastWarning.plus(WARNING_INTERVAL))) {
            lastWarning = now;
            log.warn(message, arguments);
        } else {
            log.debug(message, arguments);
        }
    }

    private static Duration min(Duration first, Duration second) {
        return first.compareTo(second) <= 0 ? first : second;
    }

    private static Duration max(Duration first, Duration second) {
        return first.compareTo(second) >= 0 ? first : second;
    }

    private static final class OpenInterval {

        private final Deque<ReactionReport> reports;
        /** When the next interval is closed, which replaces this one. */
        private final Instant nextBoundary;
        /** Of the first report. */
        private int failedAttempts;
        /** Whether the access token was renewed for the first report. */
        private boolean tokenRenewed;

        private OpenInterval(Deque<ReactionReport> reports, Instant nextBoundary) {
            this.reports = reports;
            this.nextBoundary = nextBoundary;
        }

        private void startNextReport() {
            failedAttempts = 0;
            tokenRenewed = false;
        }
    }
}
