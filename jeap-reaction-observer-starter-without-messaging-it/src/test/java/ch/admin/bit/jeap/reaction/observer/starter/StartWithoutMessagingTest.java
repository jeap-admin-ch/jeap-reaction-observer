package ch.admin.bit.jeap.reaction.observer.starter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Without jEAP Messaging the starter reports by HTTP and requires its settings; Kafka cannot be chosen.
 */
class StartWithoutMessagingTest {

    @Test
    void withoutTheSettingsOfHttp_theStartFailsNamingTheMissingSetting() {
        assertThatThrownBy(() -> start("spring.application.name=jme-ros-no-messaging"))
                .hasStackTraceContaining("jeap.reaction.observer.reporting.http.url");
    }

    @Test
    void kafkaChosen_theStartFailsNamingJeapMessaging() {
        assertThatThrownBy(() -> start("spring.application.name=jme-ros-no-messaging",
                "jeap.reaction.observer.reporting.transport=kafka"))
                .hasStackTraceContaining("jeap-messaging-infrastructure-kafka");
    }

    private static void start(String... properties) {
        new SpringApplicationBuilder(ServiceWithoutMessaging.class)
                .web(WebApplicationType.NONE)
                .properties("products.url=http://localhost")
                .properties(properties)
                .run()
                .close();
    }
}
