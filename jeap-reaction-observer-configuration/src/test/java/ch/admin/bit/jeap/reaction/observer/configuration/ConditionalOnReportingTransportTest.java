package ch.admin.bit.jeap.reaction.observer.configuration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

class ConditionalOnReportingTransportTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(ReporterConfiguration.class);

    @Test
    void notConfiguredWithoutJeapMessaging_http() {
        contextRunner.run(context -> assertThat(context).hasNotFailed()
                .hasBean("httpReporter")
                .doesNotHaveBean("kafkaReporter"));
    }

    @Test
    void configured_applies() {
        contextRunner.withPropertyValues("jeap.reaction.observer.reporting.transport=kafka")
                .run(context -> assertThat(context).hasNotFailed()
                        .hasBean("kafkaReporter")
                        .doesNotHaveBean("httpReporter"));
    }

    @Test
    void invalidTransport_failsTheStart() {
        contextRunner.withPropertyValues("jeap.reaction.observer.reporting.transport=mail")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasStackTraceContaining("jeap.reaction.observer.reporting.transport"));
    }

    @Test
    void disabled_transportIsNotRead() {
        contextRunner.withPropertyValues("jeap.reaction.observer.enabled=false", "jeap.reaction.observer.reporting.transport=mail")
                .run(context -> assertThat(context).hasNotFailed()
                        .doesNotHaveBean("kafkaReporter")
                        .doesNotHaveBean("httpReporter"));
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnReactionObserverEnabled
    static class ReporterConfiguration {

        @Bean
        @ConditionalOnReportingTransport(ReportingTransport.KAFKA)
        String kafkaReporter() {
            return "kafka";
        }

        @Bean
        @ConditionalOnReportingTransport(ReportingTransport.HTTP)
        String httpReporter() {
            return "http";
        }
    }
}
