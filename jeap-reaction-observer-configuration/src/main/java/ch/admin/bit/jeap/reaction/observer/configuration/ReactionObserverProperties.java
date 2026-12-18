package ch.admin.bit.jeap.reaction.observer.configuration;

import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.ReactionModel;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.NestedConfigurationProperty;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.boot.convert.DurationUnit;
import org.springframework.core.env.Environment;
import org.springframework.util.ClassUtils;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * The settings of the Reaction Observer as a whole. Settings of a single part of the library are with that
 * part: the topics in jeap.reaction.observer.events.* and jeap.reaction.observer.http.*.
 * <p>
 * Every part of the library that depends on these settings reads them here, with {@link #of(Environment)}, so
 * that all parts decide alike. The switch jeap.reaction.observer.enabled is not one of these settings: a part
 * that is only to exist if the Reaction Observer is active carries {@link ConditionalOnReactionObserverEnabled}.
 */
@ConfigurationProperties(ReactionObserverProperties.PREFIX)
@Getter
@Setter
public class ReactionObserverProperties {

    static final String PREFIX = "jeap.reaction.observer";
    static final String ENABLED_PROPERTY = PREFIX + ".enabled";
    static final String MODEL_VERSION_PROPERTY = PREFIX + ".model-version";
    static final String REIDENTIFICATION_PERIOD_PROPERTY = PREFIX + ".reidentification-period";
    static final String REPORTING_TRANSPORT_PROPERTY = PREFIX + ".reporting.transport";
    static final String OBSERVED_EVENT_RATE_SECONDS_PROPERTY = PREFIX + ".events.observed-event-rate-seconds";
    /**
     * jEAP Messaging configures itself whenever it is on the classpath, with this auto-configuration: a service
     * that has it uses jEAP Messaging, and fails to start without its configuration anyway.
     */
    static final String JEAP_MESSAGING_CONFIGURATION_CLASS = "ch.admin.bit.jeap.messaging.kafka.KafkaConfiguration";
    private static final String JEAP_MESSAGING_SERVICE_NAME_PROPERTY = "jeap.messaging.kafka.service-name";
    private static final String APPLICATION_NAME_PROPERTY = "spring.application.name";

    /**
     * The version of the reaction model the service observes by: 1 or 2. Version 1 observes the events and
     * commands a service sends. Version 2 adds its outgoing HTTP requests as actions and its incoming HTTP
     * requests as triggers, and requires a Reaction Observer Service that supports reaction model version 2. A
     * version that does not exist fails the start of the
     * service.
     */
    private int modelVersion = 1;

    /**
     * How long an instance remembers which reactions it has identified. After that it identifies each reaction
     * again when it occurs, which also starts the limit of 4096 identified reactions per instance anew. The first
     * period of an instance lasts a random 50 to 100 percent of this time. A number without a unit is in
     * seconds. A period of less than 2 seconds or of more than 7 days fails the start of the service; the
     * reidentification cannot be switched off. Periods of seconds or minutes only make sense in tests and
     * demos: in operation, choose a period of one or several days.
     */
    @DurationUnit(ChronoUnit.SECONDS)
    private Duration reidentificationPeriod = ReactionObserverService.DEFAULT_REIDENTIFICATION_PERIOD;

    @NestedConfigurationProperty
    private final Reporting reporting = new Reporting();

    @NestedConfigurationProperty
    private final Events events = new Events();

    @Getter
    @Setter
    public static class Reporting {

        /**
         * The way the instance reports its reactions to the Reaction Observer Service: kafka or http. Not set
         * by default: the transport follows the service, kafka if it uses jEAP Messaging, else http. A value that
         * is set always applies, also if jEAP Messaging is on the classpath. An instance reports by exactly one
         * transport. Another value fails the start of the service, and so does http until the library supports
         * it.
         */
        private String transport;
    }

    @Getter
    @Setter
    public static class Events {

        /**
         * The interval in seconds at which the instance reports the counts of its reactions, five minutes by
         * default, for every transport. At least 1: the reporting of the counts cannot be switched off.
         * Intervals of seconds only make sense in tests and demos: in operation, choose minutes.
         */
        private int observedEventRateSeconds = 300;
    }

    /**
     * Reads the settings with the binder of Spring Boot. This also works where no bean exists yet, in a
     * condition.
     */
    public static ReactionObserverProperties of(Environment environment) {
        return Binder.get(environment).bindOrCreate(PREFIX, ReactionObserverProperties.class);
    }

    /**
     * @return the reaction model of the configured version
     * @throws InvalidConfigurationPropertyValueException if there is no reaction model of the configured
     *                                                    version; this fails the start of the service
     */
    public ReactionModel reactionModel() {
        return ReactionModel.ofVersion(modelVersion).orElseThrow(() -> new InvalidConfigurationPropertyValueException(
                MODEL_VERSION_PROPERTY, modelVersion, "There is no reaction model of this version"));
    }

    /**
     * @return the configured reidentification period
     * @throws InvalidConfigurationPropertyValueException if the period is not set, shorter than the minimum or
     *                                                    longer than the maximum; this fails the start of the
     *                                                    service
     */
    public Duration validReidentificationPeriod() {
        if (reidentificationPeriod == null ||
                reidentificationPeriod.compareTo(ReactionObserverService.MIN_REIDENTIFICATION_PERIOD) < 0 ||
                reidentificationPeriod.compareTo(ReactionObserverService.MAX_REIDENTIFICATION_PERIOD) > 0) {
            throw new InvalidConfigurationPropertyValueException(REIDENTIFICATION_PERIOD_PROPERTY, reidentificationPeriod,
                    "The reidentification period has to be at least " +
                            ReactionObserverService.MIN_REIDENTIFICATION_PERIOD.toSeconds() + " seconds and at most " +
                            ReactionObserverService.MAX_REIDENTIFICATION_PERIOD.toDays() + " days");
        }
        return reidentificationPeriod;
    }

    /**
     * @return the configured transport, empty if none is configured
     * @throws InvalidConfigurationPropertyValueException if the configured value names no transport; this fails
     *                                                    the start of the service
     */
    public Optional<ReportingTransport> configuredReportingTransport() {
        String value = reporting.getTransport();
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(ReportingTransport.ofValue(value).orElseThrow(() -> new InvalidConfigurationPropertyValueException(
                REPORTING_TRANSPORT_PROPERTY, value, "The transport has to be kafka or http")));
    }

    /**
     * The transport the instance reports by: the configured one, else the one that follows the service - kafka
     * if it uses jEAP Messaging, else http. The class loader is the one the service is loaded with, so that the
     * decision is made on its classpath.
     *
     * @throws InvalidConfigurationPropertyValueException if the configured value names no transport
     */
    public ReportingTransport reportingTransport(ClassLoader classLoader) {
        return reportingTransport(usesJeapMessaging(classLoader));
    }

    ReportingTransport reportingTransport(boolean usesJeapMessaging) {
        return configuredReportingTransport().orElse(usesJeapMessaging ? ReportingTransport.KAFKA : ReportingTransport.HTTP);
    }

    /**
     * @return whether the service uses jEAP Messaging, i.e. has it on the classpath
     */
    public static boolean usesJeapMessaging(ClassLoader classLoader) {
        return ClassUtils.isPresent(JEAP_MESSAGING_CONFIGURATION_CLASS, classLoader);
    }

    /**
     * The name of the component the instance reports its reactions for. With the transport kafka it is the
     * service name of jEAP Messaging, with which the events are published (by default the application name);
     * with the transport http it is the application name.
     *
     * @return the name, or empty if it is not configured
     */
    public static Optional<String> componentName(Environment environment, ReportingTransport transport) {
        Binder binder = Binder.get(environment);
        Optional<String> applicationName = Optional.ofNullable(binder.bind(APPLICATION_NAME_PROPERTY, String.class).orElse(null))
                .filter(name -> !name.isBlank());
        if (transport == ReportingTransport.KAFKA) {
            return Optional.ofNullable(binder.bind(JEAP_MESSAGING_SERVICE_NAME_PROPERTY, String.class).orElse(null))
                    .filter(name -> !name.isBlank())
                    .or(() -> applicationName);
        }
        return applicationName;
    }

    /**
     * @return the configured interval of the reports of the counts
     * @throws InvalidConfigurationPropertyValueException if the interval is shorter than a second; this fails the
     *                                                    start of the service
     */
    public Duration validReportingInterval() {
        int seconds = events.getObservedEventRateSeconds();
        if (seconds < 1) {
            throw new InvalidConfigurationPropertyValueException(OBSERVED_EVENT_RATE_SECONDS_PROPERTY, seconds,
                    "The interval has to be at least 1 second");
        }
        return Duration.ofSeconds(seconds);
    }
}
