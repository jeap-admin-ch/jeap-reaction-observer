package ch.admin.bit.jeap.reaction.observer.spring;

import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionRecorder;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import ch.admin.bit.jeap.reaction.observer.http.ReactionObserverHttpAutoConfiguration;
import ch.admin.bit.jeap.reaction.observer.http.ReactionObserverHttpTriggerAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The core and the observation of HTTP requests start in a service without jEAP Messaging, Kafka and Avro: none of
 * them is on the classpath of this module, which its enforcer rule ensures.
 */
class WithoutKafkaTest {

    private final WebApplicationContextRunner contextRunner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RestClientAutoConfiguration.class,
                    ReactionObserverHttpAutoConfiguration.class, ReactionObserverHttpTriggerAutoConfiguration.class,
                    ReactionObserverAutoConfiguration.class))
            .withPropertyValues("jeap.reaction.observer.model-version=2");

    @ParameterizedTest
    @ValueSource(strings = {"ch.admin.bit.jeap.messaging.kafka.KafkaConfiguration",
            "org.apache.kafka.clients.producer.KafkaProducer", "org.springframework.kafka.core.KafkaTemplate",
            "org.apache.avro.Schema"})
    void classpath_hasNoMessaging(String className) {
        assertThat(ClassUtils.isPresent(className, getClass().getClassLoader())).isFalse();
    }

    @Test
    void coreAndHttpObservation_start() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed()
                    .hasSingleBean(ReactionObserverService.class)
                    .hasSingleBean(ReactionRecorder.class)
                    .hasSingleBean(ClientHttpRequestInterceptor.class)
                    .doesNotHaveBean(ReactionReporter.class);
            assertThat(ReactionObserverProperties.of(context.getEnvironment()).reportingTransport(context.getClassLoader()))
                    .describedAs("Without jEAP Messaging, the transport follows the service")
                    .hasToString("HTTP");
        });
    }
}
