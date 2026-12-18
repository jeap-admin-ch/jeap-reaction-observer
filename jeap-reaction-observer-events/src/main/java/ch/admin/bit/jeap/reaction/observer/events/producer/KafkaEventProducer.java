package ch.admin.bit.jeap.reaction.observer.events.producer;

import ch.admin.bit.jeap.messaging.avro.AvroMessage;
import ch.admin.bit.jeap.messaging.avro.AvroMessageKey;
import ch.admin.bit.jeap.messaging.kafka.properties.KafkaProperties;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.ReactionModel;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionCount;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import ch.admin.bit.jeap.reaction.observer.event.identified.ReactionIdentifiedMessageKey;
import ch.admin.bit.jeap.reaction.observer.event.identified.v2.ReactionIdentifiedEvent;
import ch.admin.bit.jeap.reaction.observer.event.observed.ReactionsObservedEvent;
import ch.admin.bit.jeap.reaction.observer.events.spring.ReactionObserverKafkaConfigProperties;
import com.fasterxml.uuid.Generators;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

import static org.springframework.util.StringUtils.hasText;

/**
 * The reporter of the transport kafka: publishes a reaction-identified-event as soon as a reaction is identified,
 * and a reactions-observed-event with the counts of every interval in which reactions were counted.
 */
@Slf4j
public class KafkaEventProducer implements ReactionReporter {

    private final KafkaProperties kafkaProperties;
    private final ReactionObserverKafkaConfigProperties config;
    private final KafkaTemplate<AvroMessageKey, AvroMessage> kafkaTemplate;
    private final int reactionModelVersion;
    private final UUID serviceInstanceIdentifier = Generators.timeBasedEpochGenerator().generate();

    /**
     * @param reactionModel the reaction model the service observes by, its version is reported in both events
     */
    public KafkaEventProducer(KafkaProperties kafkaProperties, ReactionObserverKafkaConfigProperties config,
                              KafkaTemplate<AvroMessageKey, AvroMessage> kafkaTemplate, ReactionModel reactionModel) {
        this.kafkaProperties = kafkaProperties;
        this.config = config;
        this.kafkaTemplate = kafkaTemplate;
        this.reactionModelVersion = reactionModel.version();
    }

    @PostConstruct
    public void init() {
        if (!hasText(kafkaProperties.getSystemName())) {
            throw new IllegalArgumentException("System name is required");
        }
        if (!hasText(kafkaProperties.getServiceName())) {
            throw new IllegalArgumentException("Service name is required");
        }
    }

    @Override
    public void onReactionIdentified(Reaction reaction, Instant identificationStart) {
        ReactionIdentifiedEvent event = ReactionIdentifiedEventBuilder
                .buildEvent(kafkaProperties.getSystemName(), kafkaProperties.getServiceName(),
                        serviceInstanceIdentifier, reaction, reactionModelVersion, identificationStart);
        sendSync(config.getReactionIdentifiedTopic(), createKey(reaction), event);
    }

    /**
     * Publishes no event for an interval without counts.
     */
    @Override
    public void intervalClosed(ObservedInterval interval) {
        if (interval.isEmpty()) {
            log.trace("No reactions observed in the last interval. Skipping event production.");
            return;
        }
        sendReactionObservedEvent(interval.countsByReactionId().values(), interval.start(), interval.end());
    }

    void sendReactionObservedEvent(Collection<ReactionCount> counts, Instant from, Instant to) {
        ReactionsObservedEvent event = new ReactionsObservedEventBuilder(kafkaProperties.getSystemName(), kafkaProperties.getServiceName(),
                        reactionModelVersion)
                .serviceInstanceIdentifier(serviceInstanceIdentifier)
                .counts(counts)
                .timeframe(from, to)
                .build();
        sendSync(config.getReactionsObservedTopic(), null, event);
    }

    private void sendSync(String topic, AvroMessageKey key, AvroMessage message) {
        try {
            kafkaTemplate.send(topic, key, message).get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw ReactionObserverKafkaException.producingEventFailed(e);
        } catch (ExecutionException e) {
            throw ReactionObserverKafkaException.producingEventFailed(e);
        }
    }

    @Override
    public String toString() {
        return "kafka";
    }

    private static AvroMessageKey createKey(Reaction reaction) {
        return new ReactionIdentifiedMessageKey(reaction.id());
    }
}
