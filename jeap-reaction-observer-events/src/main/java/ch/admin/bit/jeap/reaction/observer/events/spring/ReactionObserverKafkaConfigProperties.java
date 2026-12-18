package ch.admin.bit.jeap.reaction.observer.events.spring;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties("jeap.reaction.observer.events")
@Validated
@Data
public class ReactionObserverKafkaConfigProperties {

    private String reactionIdentifiedTopic;

    private String reactionsObservedTopic;

    /**
     * The topics are required whenever these properties exist. They only exist in an active Reaction Observer
     * that reports by the transport kafka: the auto-configuration that enables them carries the conditions on the
     * switch and the transport. The interval of the counts, jeap.reaction.observer.events.observed-event-rate-seconds,
     * applies to every transport and is a setting of the Reaction Observer as a whole.
     */
    @PostConstruct
    public void validate() {
        if (reactionIdentifiedTopic == null || reactionIdentifiedTopic.isEmpty()) {
            throw new IllegalArgumentException("jeap.reaction.observer.events.reaction-identified-topic must not be empty");
        }
        if (reactionsObservedTopic == null || reactionsObservedTopic.isEmpty()) {
            throw new IllegalArgumentException("jeap.reaction.observer.events.reactions-observed-topic must not be empty");
        }
    }
}
