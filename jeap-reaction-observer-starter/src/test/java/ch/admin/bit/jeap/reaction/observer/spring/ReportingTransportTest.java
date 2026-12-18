package ch.admin.bit.jeap.reaction.observer.spring;

import ch.admin.bit.jeap.messaging.kafka.KafkaConfiguration;
import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import ch.admin.bit.jeap.reaction.observer.configuration.ReportingTransport;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import ch.admin.bit.jeap.reaction.observer.events.spring.ReactionObserverEventAutoConfiguration;
import ch.admin.bit.jeap.reaction.observer.events.spring.ReactionObserverKafkaConfigProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The choice of the transport with the starter. With jEAP Messaging, reporting by Kafka is covered by the
 * integration tests of the starter, which report by Kafka without configuring the transport.
 */
class ReportingTransportTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReactionObserverEventAutoConfiguration.class,
                    ReactionObserverAutoConfiguration.class));

    @Test
    void notConfiguredWithJeapMessaging_kafka() {
        assertThat(ReactionObserverProperties.of(new MockEnvironment()).reportingTransport(getClass().getClassLoader()))
                .isEqualTo(ReportingTransport.KAFKA);
    }

    @Test
    void notConfiguredWithoutJeapMessaging_noReporterUntilThereIsOneForHttp() {
        contextRunner.withClassLoader(new FilteredClassLoader(KafkaConfiguration.class))
                .run(context -> {
                    assertThat(ReactionObserverProperties.of(context.getEnvironment())
                            .reportingTransport(context.getClassLoader())).isEqualTo(ReportingTransport.HTTP);
                    assertThat(context).hasNotFailed()
                            .hasSingleBean(ReactionObserverService.class)
                            .doesNotHaveBean(ReactionReporter.class)
                            .doesNotHaveBean(ReactionObserverKafkaConfigProperties.class);
                });
    }

    /**
     * jEAP Messaging on the classpath does not override a transport that is set.
     */
    @Test
    void httpConfiguredWithJeapMessaging_noKafkaReporter_failsTheStartUntilThereIsAReporterForHttp() {
        contextRunner.withPropertyValues("jeap.reaction.observer.reporting.transport=http")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("not available yet"));
    }
}
