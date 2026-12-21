package ch.admin.bit.jeap.reaction.observer.http;

import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import ch.admin.bit.jeap.reaction.observer.configuration.ReportingTransport;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.Environment;

/**
 * An incoming HTTP request is named after the provider of the header module: jeap.rest.tracing.application-name,
 * or else spring.application.name. The reporting transport determines the component name.
 * If the two differ, the operations of the service carry another name in the
 * reaction graph than the component they belong to. Nothing breaks, but the graph is harder to read - the
 * service is told at its start.
 * <p>
 * The name of the component is read as a property, this module does not depend on jEAP Messaging.
 */
@Slf4j
@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class HttpTriggerComponentName {

    private static final String KAFKA_COMPONENT_NAME_PROPERTY = "jeap.messaging.kafka.service-name";

    /**
     * Logs a warning if both names are set and differ. Without one of them there is nothing to compare: without
     * a provider no request is named at all, which the header module reports itself.
     *
     * @return whether the warning was logged
     */
    static boolean warnIfDifferentFromProvider(String provider, Environment environment, ReportingTransport transport) {
        boolean http = transport == ReportingTransport.HTTP;
        String property = http ? ReactionObserverProperties.APPLICATION_NAME_PROPERTY : KAFKA_COMPONENT_NAME_PROPERTY;
        String componentName = http ? ReactionObserverProperties.httpComponentName(environment).orElse("")
                : Binder.get(environment).bind(property, String.class).orElse("");
        if (provider == null || provider.isBlank() || componentName.isBlank() || provider.equals(componentName)) {
            return false;
        }
        log.warn("The incoming HTTP requests of this service are observed as triggers of the provider '{}' " +
                "(jeap.rest.tracing.application-name, or else spring.application.name), but its reactions are " +
                "reported for the component '{}' ({}). In the reaction graph the operations of the service carry " +
                "another name than the component they belong to. Set both to the same name.",
                provider, componentName, property);
        return true;
    }
}
