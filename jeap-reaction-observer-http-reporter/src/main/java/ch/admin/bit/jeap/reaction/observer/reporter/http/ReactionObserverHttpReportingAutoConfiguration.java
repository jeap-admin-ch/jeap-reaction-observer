package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.configuration.ConditionalOnReactionObserverEnabled;
import ch.admin.bit.jeap.reaction.observer.configuration.ConditionalOnReportingTransport;
import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import ch.admin.bit.jeap.reaction.observer.configuration.ReportingTransport;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import com.fasterxml.uuid.Generators;
import com.fasterxml.uuid.impl.TimeBasedEpochGenerator;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.util.ClassUtils;

import java.time.Clock;
import java.util.random.RandomGenerator;

/**
 * The reporter of the transport http, for an instance that reports by it
 * (jeap.reaction.observer.reporting.transport). The core hands the closed intervals over to it. A setting that is
 * missing or invalid fails the start of the service: switching the reporting off silently would hide that nothing
 * is reported.
 */
@AutoConfiguration
@ConditionalOnReactionObserverEnabled
@ConditionalOnReportingTransport(ReportingTransport.HTTP)
@EnableConfigurationProperties(HttpReportingProperties.class)
@Slf4j
public class ReactionObserverHttpReportingAutoConfiguration {

    private static final String CLIENT_REGISTRATION_REPOSITORY_CLASS =
            "org.springframework.security.oauth2.client.registration.ClientRegistrationRepository";

    @Bean
    ReactionReporter jeapReactionObserverHttpReporter(HttpReportingProperties properties, Environment environment,
                                                      ApplicationContext applicationContext,
                                                      ObjectProvider<HttpReporterMetrics> metrics) {
        HttpReportingSettings settings = HttpReportingSettings.of(properties, environment);
        AccessTokenProvider accessTokens = accessTokenProvider(settings, applicationContext);
        ReactionObserverProperties observerProperties = ReactionObserverProperties.of(environment);
        TimeBasedEpochGenerator reportIds = Generators.timeBasedEpochGenerator();
        ReportBuilder reportBuilder = new ReportBuilder(settings.system(), settings.component(),
                observerProperties.reactionModel().version(), settings.maxBodySize(), reportIds::generate);
        ReportSender sender = new JdkHttpReportSender(JdkHttpReportSender.httpClient(settings.connectTimeout()),
                settings.reportsUri());
        HttpReactionReporter.Timing timing = new HttpReactionReporter.Timing(observerProperties.validReportingInterval(),
                settings.attemptTimeout(), settings.shutdownTimeout(), observerProperties.validReidentificationPeriod());
        log.info("The Reaction Observer reports the reactions of the component {} of the system {} to {}",
                settings.component(), settings.system(), settings.reportsUri());
        if (settings.sendsInClearText()) {
            log.warn("The Reaction Observer sends the reaction reports and their access token unencrypted to {}: " +
                     "use an https URL in jeap.reaction.observer.reporting.http.url", settings.reportsUri());
        }
        return new HttpReactionReporter(reportBuilder, sender, accessTokens,
                metrics.getIfAvailable(() -> HttpReporterMetrics.NONE), ReporterExecutor.singleThread(),
                Clock.systemUTC(), RandomGenerator.getDefault(), timing, settings.reportsUri().toString());
    }

    /**
     * spring-security-oauth2-client is optional so that services reporting by Kafka do not get Spring Security on
     * their classpath. Only once its presence is verified is {@link ClientCredentialsAccessTokenProvider} loaded.
     */
    private static AccessTokenProvider accessTokenProvider(HttpReportingSettings settings,
                                                           ApplicationContext applicationContext) {
        if (!ClassUtils.isPresent(CLIENT_REGISTRATION_REPOSITORY_CLASS, applicationContext.getClassLoader())) {
            throw HttpReportingSettings.noOAuth2ClientRegistrations(settings.clientRegistrationId());
        }
        return ClientCredentialsAccessTokenProvider.of(settings, applicationContext);
    }

    /**
     * The metrics are published if the service has a meter registry, looked up when the bean is created, as the
     * core does.
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(MeterRegistry.class)
    static class MicrometerMetricsConfiguration {

        @Bean
        @ConditionalOnMissingBean
        HttpReporterMetrics jeapReactionObserverHttpReporterMetrics(ObjectProvider<MeterRegistry> meterRegistry) {
            MeterRegistry registry = meterRegistry.getIfUnique();
            return registry == null ? HttpReporterMetrics.NONE : new MicrometerHttpReporterMetrics(registry);
        }
    }
}
