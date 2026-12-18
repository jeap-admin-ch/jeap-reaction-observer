package ch.admin.bit.jeap.reaction.observer.configuration;

import org.springframework.boot.autoconfigure.condition.ConditionOutcome;
import org.springframework.boot.autoconfigure.condition.SpringBootCondition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

import java.util.Map;
import java.util.Objects;

/**
 * Has the default order, the lowest precedence: the property condition of the switch is evaluated first.
 */
class OnReportingTransportCondition extends SpringBootCondition {

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        Map<String, Object> attributes = Objects.requireNonNull(
                metadata.getAnnotationAttributes(ConditionalOnReportingTransport.class.getName()));
        ReportingTransport required = (ReportingTransport) attributes.get("value");
        ReportingTransport transport = ReactionObserverProperties.of(context.getEnvironment())
                .reportingTransport(context.getClassLoader());
        String message = "The instance reports by the transport " + transport.value();
        return transport == required ? ConditionOutcome.match(message) : ConditionOutcome.noMatch(message);
    }
}
