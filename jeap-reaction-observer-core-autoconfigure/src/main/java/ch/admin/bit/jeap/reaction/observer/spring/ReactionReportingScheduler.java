package ch.admin.bit.jeap.reaction.observer.spring;

import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.function.Consumer;

/**
 * Closes the intervals of counting and hands them over to the reporter of the instance, whatever its transport:
 * at a fixed rate, and a last time when it is stopped. The reporter is shut down when the scheduler is destroyed, not
 * when it is stopped: a context that is stopped can be started again.
 * <p>
 * Reporting is best-effort: if the reporter fails, the counts of the interval are lost, and the next interval is
 * reported as usual.
 */
@Slf4j
public class ReactionReportingScheduler implements SmartLifecycle, SchedulingConfigurer, DisposableBean {

    private final ReactionObserverService reactionObserverService;
    private final ReactionReporter reporter;
    private final Duration interval;
    private final Clock clock;
    private Instant intervalStart;
    private volatile boolean running;

    /**
     * @param interval how long an interval lasts, also the delay of the first one
     * @param clock    gives the start and end of the intervals
     */
    public ReactionReportingScheduler(ReactionObserverService reactionObserverService, ReactionReporter reporter,
                                      Duration interval, Clock clock) {
        this.reactionObserverService = reactionObserverService;
        this.reporter = reporter;
        this.interval = interval;
        this.clock = clock;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        taskRegistrar.addFixedRateTask(new FixedRateTask(this::closeInterval, interval, interval));
    }

    /**
     * Closes the current interval and hands it over to the reporter, if the scheduler is running. The next
     * interval starts where this one ends.
     */
    public synchronized void closeInterval() {
        closeInterval(reporter::intervalClosed);
    }

    private void closeInterval(Consumer<ObservedInterval> report) {
        if (!running) {
            return;
        }
        Instant start = intervalStart;
        // The clock is a wall clock and can be set back, e.g. by NTP: the interval then ends where it starts, so
        // that its counts are still reported
        Instant end = latest(start, clock.instant());
        intervalStart = end;
        try {
            ObservedInterval observedInterval = new ObservedInterval(start, end, reactionObserverService.getAndClearCounts());
            if (observedInterval.isEmpty()) {
                log.trace("No reactions observed from {} to {}", start, end);
            } else {
                log.debug("Reporting the counts from {} to {}: {}", start, end, observedInterval.countsByReactionId());
            }
            report.accept(observedInterval);
        } catch (Exception e) {
            // Best-effort: the next interval is reported as usual
            log.warn("Reporting the counts of the reactions from {} to {} failed, they are lost", start, end, e);
        }
    }

    @Override
    public synchronized void start() {
        log.info("Starting the reporting of the reactions every {} by {}", interval, reporter);
        if (intervalStart == null) {
            intervalStart = clock.instant();
        }
        running = true;
    }

    /**
     * Reports the counts of the last interval.
     */
    @Override
    public synchronized void stop() {
        log.info("Stopping the reporting of the reactions");
        try {
            closeInterval(reporter::lastIntervalClosed);
        } finally {
            running = false;
        }
    }

    /**
     * Shuts the reporter down, after the last interval: the context stops the scheduler before it destroys it.
     */
    @Override
    public synchronized void destroy() {
        try {
            reporter.shutdown();
        } catch (Exception e) {
            log.warn("Shutting down the reporter of the reactions failed", e);
        }
    }

    private static Instant latest(Instant first, Instant second) {
        return second.isBefore(first) ? first : second;
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}
