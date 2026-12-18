package ch.admin.bit.jeap.reaction.observer.spring;

import ch.admin.bit.jeap.messaging.kafka.KafkaConfiguration;
import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import ch.admin.bit.jeap.reaction.observer.configuration.ReportingTransport;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import ch.admin.bit.jeap.reaction.observer.events.spring.ReactionObserverEventAutoConfiguration;
import ch.admin.bit.jeap.reaction.observer.events.spring.ReactionObserverKafkaConfigProperties;
import ch.admin.bit.jeap.reaction.observer.reporter.http.ReactionObserverHttpReportingAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientAutoConfiguration;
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
                    ReactionObserverHttpReportingAutoConfiguration.class, OAuth2ClientAutoConfiguration.class,
                    ReactionObserverAutoConfiguration.class));

    private static final String[] HTTP_SETTINGS = {
            "spring.application.name=jme-test-service",
            "jeap.reaction.observer.reporting.http.url=https://ros.example.ch/reaction-observer-service",
            "jeap.reaction.observer.reporting.http.client-registration-id=reaction-observer",
            "spring.security.oauth2.client.registration.reaction-observer.client-id=jme-test-service",
            "spring.security.oauth2.client.registration.reaction-observer.client-secret=secret",
            "spring.security.oauth2.client.registration.reaction-observer.authorization-grant-type=client_credentials",
            "spring.security.oauth2.client.registration.reaction-observer.provider=keycloak",
            "spring.security.oauth2.client.provider.keycloak.token-uri=https://keycloak.example.ch/token"};

    @Test
    void notConfiguredWithJeapMessaging_kafka() {
        assertThat(ReactionObserverProperties.of(new MockEnvironment()).reportingTransport(getClass().getClassLoader()))
                .isEqualTo(ReportingTransport.KAFKA);
    }

    @Test
    void notConfiguredWithoutJeapMessaging_reportsByHttp() {
        contextRunner.withClassLoader(new FilteredClassLoader(KafkaConfiguration.class))
                .withPropertyValues(HTTP_SETTINGS)
                .run(context -> {
                    assertThat(ReactionObserverProperties.of(context.getEnvironment())
                            .reportingTransport(context.getClassLoader())).isEqualTo(ReportingTransport.HTTP);
                    assertThat(context).hasNotFailed()
                            .hasSingleBean(ReactionObserverService.class)
                            .doesNotHaveBean(ReactionObserverKafkaConfigProperties.class);
                    assertThat(context.getBean(ReactionReporter.class)).hasToString(
                            "http to https://ros.example.ch/reaction-observer-service/ingestion-api/reaction-reports");
                });
    }

    @Test
    void notConfiguredWithoutJeapMessaging_withoutTheSettingsOfHttp_failsTheStart() {
        contextRunner.withClassLoader(new FilteredClassLoader(KafkaConfiguration.class))
                .withPropertyValues("spring.application.name=jme-test-service")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("jeap.reaction.observer.reporting.http.url"));
    }

    /**
     * jEAP Messaging on the classpath does not override a transport that is set.
     */
    @Test
    void httpConfiguredWithJeapMessaging_reportsByHttp() {
        contextRunner.withPropertyValues("jeap.reaction.observer.reporting.transport=http")
                .withPropertyValues(HTTP_SETTINGS)
                .run(context -> {
                    assertThat(context).hasNotFailed().doesNotHaveBean(ReactionObserverKafkaConfigProperties.class);
                    assertThat(context.getBean(ReactionReporter.class).toString()).startsWith("http to ");
                });
    }
}
