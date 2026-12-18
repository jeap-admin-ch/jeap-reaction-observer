package ch.admin.bit.jeap.reaction.observer.events.spring;

import ch.admin.bit.jeap.messaging.kafka.test.KafkaIntegrationTestBase;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import ch.admin.bit.jeap.reaction.observer.event.observed.ReactionsObservedEvent;
import ch.admin.bit.jeap.reaction.observer.events.producer.KafkaEventProducer;
import ch.admin.bit.jeap.reaction.observer.test.ReactionEventsTestConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A service with jEAP Messaging reports by the transport kafka without configuring it: the core hands the
 * identifications and the intervals over to the Kafka reporter, which publishes the events as before.
 */
@SpringBootTest(properties = "jeap.reaction.observer.events.observed-event-rate-seconds=1")
class KafkaReportingIT extends KafkaIntegrationTestBase {

    @Autowired
    private ReactionObserverService reactionObserverService;
    @Autowired
    private List<ReactionReporter> reporters;
    @Autowired
    private ReactionEventsTestConsumer testConsumer;

    @Test
    void withJeapMessaging_reportsByKafka() {
        assertThat(reporters).singleElement().isInstanceOf(KafkaEventProducer.class);

        Reaction reaction = new Reaction(Observation.ofEvent("KafkaReportingEvent", "topic"), null);
        reactionObserverService.reactionObserved(reaction);
        reactionObserverService.reactionObserved(reaction);

        testConsumer.awaitReactionIdentifiedEventForReactionId(reaction.id());
        ReactionsObservedEvent event = testConsumer.awaitReactionsObservedEventForReactionId(reaction.id());
        assertThat(event.getPublisher().getService()).isEqualTo("test-service-name");
        assertThat(event.getPublisher().getSystem()).isEqualTo("test-system-name");
        assertThat(event.getPayload().getTimeframe().getStart()).isBefore(event.getPayload().getTimeframe().getEnd());
        assertThat(event.getPayload().getObservations())
                .filteredOn(observation -> observation.getReactionId().equals(reaction.id()))
                .singleElement()
                .satisfies(observation -> assertThat(observation.getCount()).isEqualTo(2));
    }

    @TestConfiguration
    static class TestConfig {

        @Bean
        public ReactionEventsTestConsumer testConsumer() {
            return new ReactionEventsTestConsumer();
        }
    }

    @SpringBootApplication
    static class TestApp {
    }
}
