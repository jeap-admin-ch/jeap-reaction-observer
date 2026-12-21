package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.core.domain.ReactionObserverService;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.http.ReactionObserverHttpAutoConfiguration;
import ch.admin.bit.jeap.reaction.observer.spring.ReactionObserverAutoConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientAutoConfiguration;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The reporter in a service that observes its outgoing HTTP requests (reaction model version 2), against a stub of
 * the token endpoint and of the ingestion API.
 */
class HttpReportingIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Reaction REACTION = new Reaction(Observation.ofEvent("JmeOrderSubmittedEvent", "jme-order-submitted"), null);

    private final StubServer server = new StubServer();
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RestClientAutoConfiguration.class, OAuth2ClientAutoConfiguration.class,
                    ReactionObserverHttpAutoConfiguration.class, ReactionObserverHttpReportingAutoConfiguration.class,
                    ReactionObserverAutoConfiguration.class))
            .withPropertyValues(
                    "spring.application.name=jme-ros-order-service",
                    "jeap.reaction.observer.model-version=2",
                    "jeap.reaction.observer.reporting.transport=http",
                    "jeap.reaction.observer.events.observed-event-rate-seconds=1",
                    "jeap.reaction.observer.reporting.http.url=" + server.baseUrl() + StubServer.CONTEXT_PATH,
                    "jeap.reaction.observer.reporting.http.client-registration-id=reaction-observer",
                    "spring.security.oauth2.client.registration.reaction-observer.client-id=jme-ros-order-service",
                    "spring.security.oauth2.client.registration.reaction-observer.client-secret=secret",
                    "spring.security.oauth2.client.registration.reaction-observer.authorization-grant-type=client_credentials",
                    "spring.security.oauth2.client.registration.reaction-observer.provider=stub",
                    "spring.security.oauth2.client.provider.stub.token-uri=" + server.baseUrl() + StubServer.TOKEN_PATH);

    HttpReportingIT() throws IOException {
    }

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    void theReactionsAreReported_theRequestsOfTheReporterAreNoReactions() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            ReactionObserverService reactionObserverService = context.getBean(ReactionObserverService.class);
            reactionObserverService.reactionObserved(REACTION);

            awaitTrue(() -> !server.reportRequests.isEmpty());
            StubServer.Request request = server.reportRequests.getFirst();
            assertThat(request.method()).isEqualTo("PUT");
            UUID reportId = UUID.fromString(request.path().substring(StubServer.REPORTS_PATH.length()));
            assertThat(reportId.version()).isEqualTo(7);
            assertThat(request.header("Authorization")).isEqualTo("Bearer token-1");
            JsonNode report = JSON.readTree(request.body());
            assertThat(report.get("system").asString()).isEqualTo("jme");
            assertThat(report.get("component").asString()).isEqualTo("jme-ros-order-service");
            assertThat(reactionIds(request)).containsExactly(REACTION.id());
            assertThat(server.tokenRequests).hasSize(1);

            // Further intervals, each with a report: neither the token request nor a report became a reaction. A
            // request of the reporter would be counted in the interval after it, and so be in a later report
            awaitTrue(() -> {
                reactionObserverService.reactionObserved(REACTION);
                return server.reportRequests.size() >= 3;
            });
            assertThat(server.reportRequests.stream().flatMap(r -> reactionIds(r).stream()).collect(Collectors.toSet()))
                    .containsOnly(REACTION.id());

            // A request of the service itself is observed and reported, as an action without trigger
            context.getBean(RestClient.Builder.class).build().get().uri(server.baseUrl() + "/partners").retrieve().toBodilessEntity();
            awaitTrue(() -> server.reportRequests.stream().flatMap(r -> reactionIds(r).stream()).anyMatch(id -> id.startsWith("#")));
        });
    }

    @Test
    void reportNotAccepted_theServiceRunsOn_theDefinitionComesAgain() {
        server.reports = request -> StubServer.Reply.status(503);
        contextRunner.run(context -> {
            ReactionObserverService reactionObserverService = context.getBean(ReactionObserverService.class);
            reactionObserverService.reactionObserved(REACTION);
            awaitTrue(() -> !server.reportRequests.isEmpty());

            server.reports = request -> StubServer.Reply.status(204);
            reactionObserverService.reactionObserved(REACTION);
            awaitTrue(() -> server.reportRequests.size() >= 2);

            assertThat(context).hasNotFailed();
            JsonNode entry = JSON.readTree(server.reportRequests.getLast().body()).get("entries").get(0);
            assertThat(entry.get("reactionId").asString()).isEqualTo(REACTION.id());
            assertThat(entry.has("definition")).isTrue();
        });
    }

    @Test
    void withoutOAuth2ClientOnClasspath_theStartFailsNamingTheClientRegistrationSetting() {
        new ApplicationContextRunner()
                .withClassLoader(new FilteredClassLoader("org.springframework.security"))
                .withConfiguration(AutoConfigurations.of(
                        ReactionObserverHttpReportingAutoConfiguration.class,
                        ReactionObserverAutoConfiguration.class))
                .withPropertyValues(
                        "spring.application.name=jme-ros-order-service",
                        "jeap.reaction.observer.reporting.transport=http",
                        "jeap.reaction.observer.reporting.http.url=" + server.baseUrl() + StubServer.CONTEXT_PATH,
                        "jeap.reaction.observer.reporting.http.client-registration-id=reaction-observer")
                .run(context -> assertThat(context).hasFailed().getFailure()
                        .hasRootCauseInstanceOf(InvalidConfigurationPropertyValueException.class)
                        .hasStackTraceContaining("jeap.reaction.observer.reporting.http.client-registration-id")
                        .hasStackTraceContaining("jeap-spring-boot-security-client-starter"));
    }

    private static Set<String> reactionIds(StubServer.Request request) {
        return StreamSupport.stream(JSON.readTree(request.body()).get("entries").spliterator(), false)
                .map(entry -> entry.get("reactionId").asString())
                .collect(Collectors.toSet());
    }

    private static void awaitTrue(Supplier<Boolean> condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!condition.get()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Condition not met within 15 seconds");
            }
            Thread.sleep(50);
        }
    }
}
