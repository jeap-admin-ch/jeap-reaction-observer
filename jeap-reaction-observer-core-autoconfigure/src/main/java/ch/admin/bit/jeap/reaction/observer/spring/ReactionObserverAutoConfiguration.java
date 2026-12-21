package ch.admin.bit.jeap.reaction.observer.spring;

import ch.admin.bit.jeap.reaction.observer.configuration.ConditionalOnReactionObserverEnabled;
import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import ch.admin.bit.jeap.reaction.observer.configuration.ReportingTransport;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverMetrics;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionRecorder;
import ch.admin.bit.jeap.reaction.observer.core.domain.listener.ReactionIdentifiedListener;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.time.Clock;

/**
 * The core of the Reaction Observer, the same for every transport: it observes, identifies and counts the
 * reactions and hands them over to the reporter of the transport the instance reports by
 * (jeap.reaction.observer.reporting.transport). The reporters are configured by the modules of their transport,
 * each with the condition on its transport, so that an instance has one reporter at most.
 */
@AutoConfiguration
@EnableScheduling
@ConditionalOnReactionObserverEnabled
@Slf4j
public class ReactionObserverAutoConfiguration {

    /**
     * The identifications go to the reporter. A service that has a {@link ReactionIdentifiedListener} bean of its
     * own marked as primary gets that one instead; the interface is an internal one all the same and can change
     * in any release.
     */
    @Bean
    ReactionObserverService reactionObserverService(ObjectProvider<ReactionReporter> reporters,
                                                    ObjectProvider<ReactionIdentifiedListener> listeners,
                                                    Environment environment, ApplicationContext applicationContext,
                                                    ObjectProvider<ReactionObserverMetrics> metrics) {
        ReactionObserverProperties properties = ReactionObserverProperties.of(environment);
        properties.reactionModel(); // Validate also when neither a reporter nor HTTP observation is present.
        ReactionReporter reporter = reporter(reporters, properties, applicationContext.getClassLoader());
        ReactionIdentifiedListener listener = listeners.getIfAvailable(() -> reporter);
        ReactionObserverMetrics reactionObserverMetrics = metrics.getIfAvailable(() -> ReactionObserverMetrics.NONE);
        ReactionObserverService reactionObserverService = new ReactionObserverService(listener,
                properties.validReidentificationPeriod(), Clock.systemUTC(),
                reactionObserverMetrics);
        reactionObserverMetrics.identifiedReactions(reactionObserverService::identifiedReactionCount);
        return reactionObserverService;
    }

    @Bean
    ReactionRecorder reactionRecorder(ReactionObserverService reactionObserverService) {
        return new ReactionRecorder(reactionObserverService);
    }

    @Bean
    ReactionReportingScheduler reactionReportingScheduler(ReactionObserverService reactionObserverService,
                                                          ObjectProvider<ReactionReporter> reporters,
                                                          Environment environment, ApplicationContext applicationContext) {
        ReactionObserverProperties properties = ReactionObserverProperties.of(environment);
        ReactionReporter reporter = reporter(reporters, properties, applicationContext.getClassLoader());
        if (reporter == ReactionReporter.NONE) {
            log.info("The Reaction Observer reports no reactions: the service does not use jEAP Messaging, and the " +
                    "reporter of the transport http (jeap-reaction-observer-http-reporter) is not on the classpath. " +
                    "Reactions are observed and counted, but not reported.");
        }
        return new ReactionReportingScheduler(reactionObserverService, reporter,
                properties.validReportingInterval(), Clock.systemUTC());
    }

    /**
     * @return the reporter of the transport the instance reports by. {@link ReactionReporter#NONE} if the transport
     * follows the service and there is no reporter for it (a service without jEAP Messaging and without the
     * module jeap-reaction-observer-http-reporter)
     * @throws IllegalStateException if a transport is chosen there is no reporter for; this fails the start
     */
    static ReactionReporter reporter(ObjectProvider<ReactionReporter> reporters, ReactionObserverProperties properties,
                                     ClassLoader classLoader) {
        ReportingTransport transport = properties.reportingTransport(classLoader);
        ReactionReporter reporter = reporters.getIfAvailable();
        if (reporter != null) {
            return reporter;
        }
        if (transport == ReportingTransport.KAFKA) {
            throw new IllegalStateException("The Reaction Observer reports by the transport kafka, which requires " +
                    "jEAP Messaging (jeap-messaging-infrastructure-kafka) and the module jeap-reaction-observer-events. " +
                    "Add them, or choose another transport in " + ReactionObserverProperties.REPORTING_TRANSPORT_PROPERTY);
        }
        if (properties.configuredReportingTransport().isPresent()) {
            throw new InvalidConfigurationPropertyValueException(ReactionObserverProperties.REPORTING_TRANSPORT_PROPERTY, transport.value(),
                    "The transport http requires the module jeap-reaction-observer-http-reporter, which is part of " +
                    "jeap-reaction-observer-starter");
        }
        return ReactionReporter.NONE;
    }

    /**
     * The metrics are published if the service has a meter registry. The registry is looked up when the bean is
     * created instead of with a bean condition, which would depend on the order of the auto-configurations.
     * Without Micrometer there is no such bean, and the service publishes no metrics. A service that has a
     * {@link ReactionObserverMetrics} bean of its own gets that one instead; the interface is an internal one
     * all the same and can change in any release.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(MeterRegistry.class)
    static class MicrometerMetricsConfiguration {

        @Bean
        @ConditionalOnMissingBean
        ReactionObserverMetrics jeapReactionObserverMicrometerMetrics(ObjectProvider<MeterRegistry> meterRegistry) {
            MeterRegistry registry = meterRegistry.getIfUnique();
            return registry == null ? ReactionObserverMetrics.NONE : new MicrometerReactionObserverMetrics(registry);
        }
    }
}
