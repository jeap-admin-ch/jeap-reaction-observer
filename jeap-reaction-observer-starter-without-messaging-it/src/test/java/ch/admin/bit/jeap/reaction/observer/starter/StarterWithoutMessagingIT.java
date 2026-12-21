package ch.admin.bit.jeap.reaction.observer.starter;

import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionReporter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The starter in a service without jEAP Messaging: nothing of jEAP Messaging, Kafka or Avro is on the classpath (the
 * enforcer rule of this module checks the dependencies), the service observes its HTTP requests and reports them by
 * HTTP, without a setting of the transport.
 */
@SpringBootTest(classes = ServiceWithoutMessaging.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.application.name=jme-ros-no-messaging",
                "jeap.reaction.observer.model-version=2",
                "jeap.reaction.observer.events.observed-event-rate-seconds=1",
                "jeap.reaction.observer.reporting.http.client-registration-id=reaction-observer",
                "spring.security.oauth2.client.registration.reaction-observer.client-id=jme-ros-no-messaging",
                "spring.security.oauth2.client.registration.reaction-observer.client-secret=secret",
                "spring.security.oauth2.client.registration.reaction-observer.authorization-grant-type=client_credentials",
                "spring.security.oauth2.client.registration.reaction-observer.provider=stub"})
class StarterWithoutMessagingIT {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final StubServer SERVER = stubServer();
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    private static final String TRIGGER = "jme-ros-no-messaging GET /api/prices/{}";

    @Autowired
    private ApplicationContext context;

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void urls(DynamicPropertyRegistry registry) {
        registry.add("jeap.reaction.observer.reporting.http.url", () -> SERVER.baseUrl() + StubServer.CONTEXT_PATH);
        registry.add("spring.security.oauth2.client.provider.stub.token-uri", () -> SERVER.baseUrl() + StubServer.TOKEN_PATH);
        registry.add("products.url", SERVER::baseUrl);
    }

    @AfterAll
    static void stop() {
        HTTP_CLIENT.close();
        SERVER.close();
    }

    @Test
    void noJeapMessagingKafkaOrAvroOnTheClasspath() {
        for (String className : List.of("ch.admin.bit.jeap.messaging.kafka.KafkaConfiguration",
                "org.springframework.kafka.core.KafkaTemplate", "org.apache.kafka.clients.producer.Producer",
                "org.apache.avro.specific.SpecificRecord")) {
            assertThatThrownBy(() -> Class.forName(className)).isInstanceOf(ClassNotFoundException.class);
        }
    }

    @Test
    void reportsByHttp_withoutObservationOfMessagesAndWithoutKafkaReporter() {
        assertThat(context.getBean(ReactionReporter.class).toString()).startsWith("http to ");
        assertThat(context.containsBean("jeapKafkaMessageCallback")).isFalse();
        assertThat(context.containsBean("kafkaEventProducingListener")).isFalse();
    }

    @Test
    void anIncomingRequestAndTheRequestItSends_areReportedAsAReaction_theRequestsOfTheReporterAreNot() throws Exception {
        HttpResponse<String> response = requestPrice();
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(SERVER.productRequests).containsExactly("/api/products/17");

        awaitTrue(() -> definitionsWithTrigger().findAny().isPresent());
        JsonNode definition = definitionsWithTrigger().findFirst().orElseThrow();
        assertThat(definition.get("trigger").get("type").asString()).isEqualTo("http_request");
        assertThat(definition.get("actions")).hasSize(1);
        assertThat(definition.get("actions").get(0).get("type").asString()).isEqualTo("http_request");
        JsonNode report = JSON.readTree(SERVER.reports.getFirst());
        assertThat(report.get("system").asString()).isEqualTo("jme");
        assertThat(report.get("component").asString()).isEqualTo("jme-ros-no-messaging");

        // Further intervals, each with a report: the token requests and the reports did not become actions without
        // trigger. A request of the reporter would be counted in the interval after it, and so be in a later report
        int reportsSeen = SERVER.reports.size();
        awaitTrue(() -> {
            requestPrice();
            return SERVER.reports.size() >= reportsSeen + 2;
        });
        assertThat(entries().map(entry -> entry.get("reactionId").asString())).noneMatch(id -> id.startsWith("#"));
    }

    private HttpResponse<String> requestPrice() {
        try {
            return HTTP_CLIENT.send(HttpRequest.newBuilder(
                    URI.create("http://localhost:" + port + "/api/prices/17")).build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private static Stream<JsonNode> definitionsWithTrigger() {
        return entries()
                .filter(entry -> entry.has("definition") && entry.get("definition").has("trigger"))
                .map(entry -> entry.get("definition"))
                .filter(definition -> definition.get("trigger").get("fqn").asString().equals(TRIGGER));
    }

    private static Stream<JsonNode> entries() {
        return SERVER.reports.stream()
                .flatMap(report -> StreamSupport.stream(JSON.readTree(report).get("entries").spliterator(), false));
    }

    private static void awaitTrue(Supplier<Boolean> condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (!condition.get()) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Condition not met within 15 seconds, reports: " + SERVER.reports);
            }
            Thread.sleep(50);
        }
    }

    private static StubServer stubServer() {
        try {
            return new StubServer();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
