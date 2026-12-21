package ch.admin.bit.jeap.reaction.observer.events.producer;

import ch.admin.bit.jeap.messaging.avro.security.AvroClassSecurity;
import ch.admin.bit.jeap.messaging.avro.AvroMessage;
import ch.admin.bit.jeap.messaging.avro.AvroMessageKey;
import ch.admin.bit.jeap.messaging.kafka.properties.KafkaProperties;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.ReactionModel;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionCount;
import ch.admin.bit.jeap.reaction.observer.event.observed.ReactionsObservedEvent;
import ch.admin.bit.jeap.reaction.observer.events.spring.ReactionObserverKafkaConfigProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

/**
 * The producer as the reporter of the transport kafka: what the core hands over becomes the same events as before.
 */
class KafkaEventProducerReporterTest {

    /**
     * Without a Spring context, the Avro whitelist of jEAP Messaging is installed by the test itself.
     */
    @BeforeAll
    static void trustTheMessageTypes() {
        AvroClassSecurity.installDefaultIfMissing();
    }

    private static final Instant START = Instant.parse("2026-12-18T10:00:00Z");
    private static final Instant END = START.plusSeconds(300);

    @SuppressWarnings("unchecked")
    private final KafkaTemplate<AvroMessageKey, AvroMessage> kafkaTemplate = mock(KafkaTemplate.class);
    private KafkaEventProducer producer;

    @BeforeEach
    void createProducer() {
        KafkaProperties kafkaProperties = mock(KafkaProperties.class);
        when(kafkaProperties.getSystemName()).thenReturn("test-system");
        when(kafkaProperties.getServiceName()).thenReturn("test-service");
        ReactionObserverKafkaConfigProperties config = new ReactionObserverKafkaConfigProperties();
        config.setReactionIdentifiedTopic("reaction-identified");
        config.setReactionsObservedTopic("reactions-observed");
        producer = new KafkaEventProducer(kafkaProperties, config, kafkaTemplate, ReactionModel.V2);
    }

    @Test
    void intervalClosed_publishesTheCountsOfTheInterval() {
        @SuppressWarnings("unchecked")
        SendResult<AvroMessageKey, AvroMessage> sendResult = mock(SendResult.class);
        when(kafkaTemplate.send(any(), any(), any())).thenReturn(CompletableFuture.completedFuture(sendResult));
        Reaction reaction = new Reaction(Observation.ofEvent("Event", "topic"), null);

        producer.intervalClosed(new ObservedInterval(START, END, Map.of(reaction.id(), new ReactionCount(reaction, 7))));

        ArgumentCaptor<AvroMessage> event = ArgumentCaptor.forClass(AvroMessage.class);
        verify(kafkaTemplate).send(eq("reactions-observed"), isNull(), event.capture());
        ReactionsObservedEvent reactionsObservedEvent = (ReactionsObservedEvent) event.getValue();
        assertThat(reactionsObservedEvent.getPublisher().getService()).isEqualTo("test-service");
        assertThat(reactionsObservedEvent.getPayload().getReactionModelVersion()).isEqualTo(2);
        assertThat(reactionsObservedEvent.getPayload().getTimeframe().getStart()).isEqualTo(START);
        assertThat(reactionsObservedEvent.getPayload().getTimeframe().getEnd()).isEqualTo(END);
        assertThat(reactionsObservedEvent.getPayload().getObservations()).singleElement().satisfies(observation -> {
            assertThat(observation.getReactionId()).isEqualTo(reaction.id());
            assertThat(observation.getCount()).isEqualTo(7);
        });
    }

    /**
     * As before, no event is published for an interval without counts.
     */
    @Test
    void intervalClosed_emptyInterval_publishesNothing() {
        producer.intervalClosed(new ObservedInterval(START, END, Map.of()));

        verifyNoInteractions(kafkaTemplate);
    }
}
