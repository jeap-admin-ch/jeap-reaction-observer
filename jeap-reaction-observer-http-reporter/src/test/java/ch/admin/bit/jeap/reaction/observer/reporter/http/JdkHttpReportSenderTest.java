package ch.admin.bit.jeap.reaction.observer.reporter.http;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class JdkHttpReportSenderTest {

    private static final UUID REPORT_ID = UUID.fromString("019b3c4d-5e6f-7a80-9b1c-2d3e4f506172");
    private static final ReactionReport REPORT = new ReactionReport(REPORT_ID,
            "{\"schemaVersion\":1}".getBytes(StandardCharsets.UTF_8), Set.of(), 0);

    private final StubServer server = new StubServer();
    private final JdkHttpReportSender sender = new JdkHttpReportSender(
            JdkHttpReportSender.httpClient(Duration.ofSeconds(2)),
            URI.create(server.baseUrl() + StubServer.REPORTS_PATH.substring(0, StubServer.REPORTS_PATH.length() - 1)));

    JdkHttpReportSenderTest() throws IOException {
    }

    @AfterEach
    void stop() {
        sender.close();
        server.close();
    }

    @Test
    void send_putsTheReportUnderItsId() throws Exception {
        ReportSender.Response response = sender.send(REPORT, "token-1", Duration.ofSeconds(5));

        assertThat(response).isEqualTo(new ReportSender.Response(204, Optional.empty()));
        StubServer.Request request = server.reportRequests.getFirst();
        assertThat(request.method()).isEqualTo("PUT");
        assertThat(request.path()).isEqualTo(StubServer.REPORTS_PATH + REPORT_ID);
        assertThat(request.header("Authorization")).isEqualTo("Bearer token-1");
        assertThat(request.header("Content-Type")).isEqualTo("application/json");
        assertThat(request.body()).isEqualTo("{\"schemaVersion\":1}");
    }

    @Test
    void send_retryAfter() throws Exception {
        server.reports = request -> new StubServer.Reply(429, Map.of("Retry-After", "7"), null);

        assertThat(sender.send(REPORT, "token-1", Duration.ofSeconds(5)))
                .isEqualTo(new ReportSender.Response(429, Optional.of("7")));
    }

    @Test
    void send_redirect_isNotFollowed() throws Exception {
        server.reports = request -> new StubServer.Reply(302, Map.of("Location", server.baseUrl() + "/login"), null);

        assertThat(sender.send(REPORT, "token-1", Duration.ofSeconds(5)).status()).isEqualTo(302);
        assertThat(server.otherRequests).isEmpty();
        assertThat(server.reportRequests).hasSize(1);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void send_stalledOrTruncatedBody_keepsStatusAndRetryAfter(boolean stall) {
        CountDownLatch release = new CountDownLatch(1);
        server.handleReport(REPORT_ID, exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                exchange.getResponseHeaders().set("Retry-After", "120");
                exchange.sendResponseHeaders(503, 2);
                exchange.getResponseBody().write(1);
                exchange.getResponseBody().flush();
                if (stall) {
                    release.await(10, TimeUnit.SECONDS);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        });

        try {
            ReportSender.Response response = assertTimeoutPreemptively(Duration.ofSeconds(5),
                    () -> sender.send(REPORT, "token-1", Duration.ofSeconds(2)));
            assertThat(response).isEqualTo(new ReportSender.Response(503, Optional.of("120")));
        } finally {
            release.countDown();
        }
    }

    @Test
    void send_noResponseWithinTheTimeout_fails() {
        server.reports = request -> {
            sleep(Duration.ofSeconds(2));
            return StubServer.Reply.status(204);
        };

        assertThatThrownBy(() -> sender.send(REPORT, "token-1", Duration.ofMillis(200)))
                .isInstanceOf(HttpTimeoutException.class);
    }

    @Test
    void accessToken_isCached_andFetchedAgainOnceInvalidated() {
        ClientCredentialsAccessTokenProvider accessTokens = new ClientCredentialsAccessTokenProvider(ClientRegistration
                .withRegistrationId("reaction-observer")
                .clientId("jme-ros-order-service")
                .clientSecret("secret")
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .tokenUri(server.baseUrl() + StubServer.TOKEN_PATH)
                .build(), Duration.ofSeconds(2), Duration.ofSeconds(5));

        assertThat(accessTokens.accessToken()).isEqualTo("token-1");
        assertThat(accessTokens.accessToken()).isEqualTo("token-1");
        accessTokens.invalidate();
        assertThat(accessTokens.accessToken()).isEqualTo("token-2");

        assertThat(server.tokenRequests).hasSize(2);
        assertThat(server.tokenRequests.getFirst().body()).contains("grant_type=client_credentials");
    }

    private static void sleep(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
