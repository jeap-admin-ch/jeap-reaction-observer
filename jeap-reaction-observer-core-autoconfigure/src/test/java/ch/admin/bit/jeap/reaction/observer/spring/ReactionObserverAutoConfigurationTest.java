package ch.admin.bit.jeap.reaction.observer.spring;

import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionRecorder;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.config.ScheduledTaskHolder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * The core starts without jEAP Messaging, Kafka and Avro on the classpath: this module does not depend on them,
 * which its enforcer rule ensures.
 */
class ReactionObserverAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReactionObserverAutoConfiguration.class));

    @Test
    void withoutJeapMessaging_startsWithoutReporter() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed()
                    .hasSingleBean(ReactionObserverService.class)
                    .hasSingleBean(ReactionRecorder.class)
                    .hasSingleBean(ReactionReportingScheduler.class)
                    .doesNotHaveBean(ReactionReporter.class);
            assertThat(context.getBean(ScheduledTaskHolder.class).getScheduledTasks())
                    .describedAs("The intervals are closed also without reporter, so that the counts do not pile up")
                    .isNotEmpty();
        });
    }

    @Test
    void reporterOfTheTransport_getsIdentificationsAndIntervals() {
        ReactionReporter reporter = mock(ReactionReporter.class);
        contextRunner.withBean(ReactionReporter.class, () -> reporter)
                .withPropertyValues("jeap.reaction.observer.reporting.transport=kafka")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    Reaction reaction = new Reaction(Observation.ofEvent("Event", "topic"), null);
                    context.getBean(ReactionObserverService.class).reactionObserved(reaction);
                    verify(reporter, timeout(5000)).onReactionIdentified(eq(reaction), any());

                    context.getBean(ReactionReportingScheduler.class).closeInterval();
                    verify(reporter).intervalClosed(any());
                });
    }

    @Test
    void kafkaWithoutReporter_failsTheStart() {
        contextRunner.withPropertyValues("jeap.reaction.observer.reporting.transport=kafka")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("jeap-messaging-infrastructure-kafka")
                        .hasStackTraceContaining("jeap.reaction.observer.reporting.transport"));
    }

    @Test
    void httpConfiguredWithoutReporterModule_failsTheStart() {
        contextRunner.withPropertyValues("jeap.reaction.observer.reporting.transport=http")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("jeap.reaction.observer.reporting.transport")
                        .hasStackTraceContaining("jeap-reaction-observer-http-reporter"));
    }

    @Test
    void invalidModelWithoutReporter_failsTheStart() {
        contextRunner.withPropertyValues("jeap.reaction.observer.model-version=3")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("jeap.reaction.observer.model-version"));
    }

    @Test
    void invalidTransport_failsTheStart() {
        contextRunner.withPropertyValues("jeap.reaction.observer.reporting.transport=mail")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("jeap.reaction.observer.reporting.transport"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-5"})
    void reportingIntervalShorterThanASecond_failsTheStart(String seconds) {
        contextRunner.withPropertyValues("jeap.reaction.observer.events.observed-event-rate-seconds=" + seconds)
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("jeap.reaction.observer.events.observed-event-rate-seconds"));
    }

    @Test
    void disabled_nothingIsConfiguredAndNothingIsRead() {
        contextRunner.withPropertyValues("jeap.reaction.observer.enabled=false",
                        "jeap.reaction.observer.reporting.transport=mail",
                        "jeap.reaction.observer.events.observed-event-rate-seconds=0")
                .run(context -> assertThat(context).hasNotFailed()
                        .doesNotHaveBean(ReactionObserverService.class)
                        .doesNotHaveBean(ReactionReportingScheduler.class));
    }
}
