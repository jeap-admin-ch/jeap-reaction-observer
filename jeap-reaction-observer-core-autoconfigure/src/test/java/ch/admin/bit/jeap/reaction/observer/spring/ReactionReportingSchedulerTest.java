package ch.admin.bit.jeap.reaction.observer.spring;

import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.scheduling.config.FixedRateTask;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ReactionReportingSchedulerTest {

    private static final Instant START = Instant.parse("2026-12-18T10:00:00Z");
    private static final Duration INTERVAL = Duration.ofMinutes(5);
    private static final Reaction REACTION = new Reaction(Observation.ofEvent("Event", "topic"), null);

    private final MutableClock clock = new MutableClock(START);
    private final ReactionReporter reporter = mock(ReactionReporter.class);
    private final ReactionObserverService service = new ReactionObserverService(reporter, Runnable::run);
    private final ReactionReportingScheduler scheduler = new ReactionReportingScheduler(service, reporter, INTERVAL, clock);

    @Test
    void closeInterval_handsTheCountsOfTheIntervalToTheReporter() {
        scheduler.start();
        service.reactionObserved(REACTION);
        service.reactionObserved(REACTION);
        clock.advance(INTERVAL);

        scheduler.closeInterval();

        ObservedInterval interval = reportedIntervals(1).getFirst();
        assertThat(interval.start()).isEqualTo(START);
        assertThat(interval.end()).isEqualTo(START.plus(INTERVAL));
        assertThat(interval.countsByReactionId()).containsOnlyKeys(REACTION.id());
        assertThat(interval.countsByReactionId().get(REACTION.id()).count()).isEqualTo(2);
        assertThat(interval.countsByReactionId().get(REACTION.id()).reaction()).isEqualTo(REACTION);
    }

    @Test
    void closeInterval_nextIntervalStartsWhereTheLastEnds() {
        scheduler.start();
        clock.advance(INTERVAL);
        scheduler.closeInterval();
        service.reactionObserved(REACTION);
        clock.advance(INTERVAL);

        scheduler.closeInterval();

        List<ObservedInterval> intervals = reportedIntervals(2);
        assertThat(intervals.get(1).start()).isEqualTo(intervals.get(0).end());
        assertThat(intervals.get(1).end()).isEqualTo(START.plus(INTERVAL.multipliedBy(2)));
        assertThat(intervals.get(1).countsByReactionId()).containsOnlyKeys(REACTION.id());
    }

    /**
     * The reporter decides what an empty interval means for its transport, e.g. not to publish an event.
     */
    @Test
    void closeInterval_emptyInterval_isHandedOverAsWell() {
        scheduler.start();
        clock.advance(INTERVAL);

        scheduler.closeInterval();

        assertThat(reportedIntervals(1).getFirst().isEmpty()).isTrue();
    }

    @Test
    void closeInterval_notStarted_reportsNothing() {
        service.reactionObserved(REACTION);

        scheduler.closeInterval();

        verify(reporter, never()).intervalClosed(any());
        assertThat(service.getAndClearCounts())
                .describedAs("The counts are left for the first interval")
                .containsOnlyKeys(REACTION.id());
    }

    @Test
    void closeInterval_reporterFails_nextIntervalIsReportedAsUsual() {
        doThrow(new IllegalStateException("broker unreachable")).doNothing().when(reporter).intervalClosed(any());
        scheduler.start();
        service.reactionObserved(REACTION);
        clock.advance(INTERVAL);
        scheduler.closeInterval();
        service.reactionObserved(REACTION);
        clock.advance(INTERVAL);

        scheduler.closeInterval();

        List<ObservedInterval> intervals = reportedIntervals(2);
        assertThat(intervals.get(1).countsByReactionId().get(REACTION.id()).count())
                .describedAs("The counts of the failed interval are not reported again")
                .isEqualTo(1);
    }

    @Test
    void closeInterval_clockSetBack_reportsTheCountsInAnIntervalThatEndsWhereItStarts() {
        scheduler.start();
        service.reactionObserved(REACTION);
        clock.advance(Duration.ofSeconds(-30));

        scheduler.closeInterval();

        ObservedInterval interval = reportedIntervals(1).getFirst();
        assertThat(interval.start()).isEqualTo(START);
        assertThat(interval.end()).isEqualTo(START);
        assertThat(interval.countsByReactionId().get(REACTION.id()).count()).isEqualTo(1);
    }

    @Test
    void closeInterval_clockSetBack_nextIntervalStartsWhereTheLastEnds() {
        scheduler.start();
        clock.advance(Duration.ofSeconds(-30));
        scheduler.closeInterval();
        clock.advance(INTERVAL);

        scheduler.closeInterval();

        List<ObservedInterval> intervals = reportedIntervals(2);
        assertThat(intervals.get(1).start()).isEqualTo(START);
        assertThat(intervals.get(1).end()).isEqualTo(START.minusSeconds(30).plus(INTERVAL));
    }

    @Test
    void stop_countsCannotBeRead_stops() {
        ReactionObserverService failingService = mock(ReactionObserverService.class);
        when(failingService.getAndClearCounts()).thenThrow(new IllegalStateException("failed"));
        ReactionReportingScheduler failingScheduler =
                new ReactionReportingScheduler(failingService, reporter, INTERVAL, clock);
        failingScheduler.start();

        failingScheduler.stop();

        assertThat(failingScheduler.isRunning()).isFalse();
        verify(reporter, never()).lastIntervalClosed(any());
    }

    @Test
    void stopThenDestroy_reportsTheLastIntervalThenShutsTheReporterDown() {
        scheduler.start();
        service.reactionObserved(REACTION);
        clock.advance(Duration.ofSeconds(10));

        scheduler.stop();

        verify(reporter, never()).shutdown();
        assertThat(scheduler.isRunning()).isFalse();
        scheduler.closeInterval();
        verify(reporter, never()).intervalClosed(any());

        scheduler.destroy();

        InOrder inOrder = inOrder(reporter);
        ArgumentCaptor<ObservedInterval> last = ArgumentCaptor.forClass(ObservedInterval.class);
        inOrder.verify(reporter).lastIntervalClosed(last.capture());
        assertThat(last.getValue().end()).isEqualTo(START.plusSeconds(10));
        assertThat(last.getValue().countsByReactionId()).containsKey(REACTION.id());
        inOrder.verify(reporter).shutdown();
    }

    @Test
    void stopThenStart_reportsAgain() {
        scheduler.start();
        scheduler.stop();
        scheduler.start();
        service.reactionObserved(REACTION);
        clock.advance(INTERVAL);

        scheduler.closeInterval();

        verify(reporter).lastIntervalClosed(any());
        verify(reporter, never()).shutdown();
        assertThat(reportedIntervals(1).getFirst().countsByReactionId()).containsKey(REACTION.id());
    }

    @Test
    void destroy_reporterFailsToShutDown_doesNotThrow() {
        doThrow(new IllegalStateException("failed")).when(reporter).shutdown();
        scheduler.start();
        scheduler.stop();

        scheduler.destroy();

        assertThat(scheduler.isRunning()).isFalse();
    }

    @Test
    void configureTasks_registersAFixedRateTaskOfTheInterval() {
        ScheduledTaskRegistrar registrar = new ScheduledTaskRegistrar();

        scheduler.configureTasks(registrar);

        assertThat(registrar.getFixedRateTaskList()).singleElement().satisfies(task -> {
            FixedRateTask fixedRateTask = (FixedRateTask) task;
            assertThat(fixedRateTask.getIntervalDuration()).isEqualTo(INTERVAL);
            assertThat(fixedRateTask.getInitialDelayDuration()).isEqualTo(INTERVAL);
        });
    }

    private List<ObservedInterval> reportedIntervals(int expected) {
        ArgumentCaptor<ObservedInterval> captor = ArgumentCaptor.forClass(ObservedInterval.class);
        verify(reporter, times(expected)).intervalClosed(captor.capture());
        return captor.getAllValues();
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        private MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
