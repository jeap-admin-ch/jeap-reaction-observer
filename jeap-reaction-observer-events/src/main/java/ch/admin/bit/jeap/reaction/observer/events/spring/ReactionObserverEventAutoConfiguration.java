package ch.admin.bit.jeap.reaction.observer.events.spring;

import ch.admin.bit.jeap.messaging.avro.AvroMessage;
import ch.admin.bit.jeap.messaging.avro.AvroMessageKey;
import ch.admin.bit.jeap.messaging.kafka.properties.KafkaProperties;
import ch.admin.bit.jeap.reaction.observer.configuration.ConditionalOnReactionObserverEnabled;
import ch.admin.bit.jeap.reaction.observer.configuration.ConditionalOnReportingTransport;
import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import ch.admin.bit.jeap.reaction.observer.configuration.ReportingTransport;
import ch.admin.bit.jeap.reaction.observer.events.producer.KafkaEventProducer;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.kafka.core.KafkaTemplate;

/**
 * The reporter of the transport kafka. The core hands the identifications and the intervals over to it, see the
 * ReactionObserverAutoConfiguration of the module jeap-reaction-observer-core-autoconfigure.
 * <p>
 * Only with jEAP Messaging, which the starter does not bring: the condition names its classes instead of referring to
 * them, so that nothing of it is loaded in a service without it.
 */
@AutoConfiguration
@ConditionalOnClass(name = {"ch.admin.bit.jeap.messaging.kafka.KafkaConfiguration",
        "org.springframework.kafka.core.KafkaTemplate"})
@EnableConfigurationProperties(ReactionObserverKafkaConfigProperties.class)
@ConditionalOnReactionObserverEnabled
@ConditionalOnReportingTransport(ReportingTransport.KAFKA)
public class ReactionObserverEventAutoConfiguration {

    @Bean
    KafkaEventProducer kafkaEventProducingListener(
            ReactionObserverKafkaConfigProperties config,
            KafkaProperties kafkaProperties,
            KafkaTemplate<AvroMessageKey, AvroMessage> kafkaTemplate,
            Environment environment) {
        // The events report the version of the reaction model the service is configured to observe by
        return new KafkaEventProducer(kafkaProperties, config, kafkaTemplate, ReactionObserverProperties.of(environment).reactionModel());
    }
}
