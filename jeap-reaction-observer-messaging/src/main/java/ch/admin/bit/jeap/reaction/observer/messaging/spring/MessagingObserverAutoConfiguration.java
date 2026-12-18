package ch.admin.bit.jeap.reaction.observer.messaging.spring;

import ch.admin.bit.jeap.reaction.observer.configuration.ConditionalOnReactionObserverEnabled;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionRecorder;
import ch.admin.bit.jeap.reaction.observer.messaging.ObserverKafkaMessageCallback;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;

/**
 * The observation of the messages a service consumes and sends with jEAP Messaging. Only with jEAP Messaging, which
 * the starter does not bring: its classes are named instead of referred to, so that nothing of it is loaded in a
 * service without it.
 */
@AutoConfiguration(beforeName = "ch.admin.bit.jeap.messaging.kafka.KafkaConfiguration")
@ConditionalOnClass(name = "ch.admin.bit.jeap.messaging.kafka.interceptor.JeapKafkaMessageCallback")
@ConditionalOnReactionObserverEnabled
public class MessagingObserverAutoConfiguration {

    /**
     * @param reactionRecorder the reaction recorder - this is a lazy dependency to avoid circular dependencies, the
     *                         kafka infrastructure uses the callback, and the callback uses the reaction recorder,
     *                         which is using the kafka infrastructure to send events.
     */
    @Bean
    public ObserverKafkaMessageCallback jeapKafkaMessageCallback(@Lazy ReactionRecorder reactionRecorder) {
        return new ObserverKafkaMessageCallback(reactionRecorder);
    }
}
