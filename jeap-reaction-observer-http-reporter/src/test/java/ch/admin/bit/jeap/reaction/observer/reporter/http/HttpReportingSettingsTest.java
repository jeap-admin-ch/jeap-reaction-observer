package ch.admin.bit.jeap.reaction.observer.reporter.http;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.util.unit.DataSize;

import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HttpReportingSettingsTest {

    private final MockEnvironment environment = new MockEnvironment().withProperty("spring.application.name", "jme-ros-order-service");
    private final HttpReportingProperties properties = new HttpReportingProperties();
    private final InMemoryClientRegistrationRepository clientRegistrations = new InMemoryClientRegistrationRepository(
            registration("reaction-observer", AuthorizationGrantType.CLIENT_CREDENTIALS));

    HttpReportingSettingsTest() {
        properties.setUrl(URI.create("https://ros.example.ch/reaction-observer-service/"));
        properties.setClientRegistrationId("reaction-observer");
    }

    @Test
    void of_theEnvelopeAndTheTarget() {
        HttpReportingSettings settings = HttpReportingSettings.of(properties, environment);

        assertThat(settings.component()).isEqualTo("jme-ros-order-service");
        assertThat(settings.system()).isEqualTo("jme");
        assertThat(settings.reportsUri()).hasToString(
                "https://ros.example.ch/reaction-observer-service/ingestion-api/reaction-reports");
        assertThat(settings.clientRegistrationId()).isEqualTo("reaction-observer");
        assertThat(settings.maxBodySize()).isEqualTo(8 * 1024 * 1024);
        assertThat(settings.attemptTimeout()).isEqualTo(Duration.ofSeconds(60));
        assertThat(settings.connectTimeout()).isEqualTo(Duration.ofSeconds(2));
        assertThat(settings.shutdownTimeout()).isEqualTo(Duration.ofSeconds(5));
    }

    @Test
    void systemName_configured_isUsed() {
        properties.setSystemName(" ordering ");

        assertThat(HttpReportingSettings.of(properties, environment).system()).isEqualTo("ordering");
    }

    @Test
    void componentWithSurroundingWhitespace_isStripped() {
        HttpReportingSettings settings = HttpReportingSettings.of(properties,
                new MockEnvironment().withProperty("spring.application.name", " -service "));

        assertThat(settings.component()).isEqualTo("-service");
        assertThat(settings.system()).isEqualTo("-service");
    }

    @Test
    void systemName_notConfigured_theComponentUpToItsFirstHyphen() {
        assertThat(HttpReportingSettings.systemName(null, "jme-ros-order-service")).isEqualTo("jme");
        assertThat(HttpReportingSettings.systemName("", "orders")).isEqualTo("orders");
        assertThat(HttpReportingSettings.systemName(" ", "-orders")).isEqualTo("-orders");
    }

    @Test
    void applicationNameMissing_failsTheStart() {
        assertFails(new MockEnvironment(), "spring.application.name");
    }

    @Test
    void componentLongerThanTheServiceAccepts_failsTheStart() {
        assertFails(new MockEnvironment().withProperty("spring.application.name", "jme-" + "ö".repeat(511)),
                "spring.application.name");
    }

    @Test
    void systemLongerThanTheServiceAccepts_failsTheStart() {
        properties.setSystemName("s".repeat(1025));

        assertFails(environment, "jeap.reaction.observer.reporting.http.system-name");
    }

    @Test
    void urlMissing_failsTheStart() {
        properties.setUrl(null);

        assertFails(environment, "jeap.reaction.observer.reporting.http.url");
    }

    @Test
    void urlMissing_explainsTheTransportTheSettingsAndTheSwitch() {
        properties.setUrl(null);

        assertThatThrownBy(() -> HttpReportingSettings.of(properties, environment))
                .hasMessageContaining("The URL of the Reaction Observer Service is not set")
                .hasMessageContaining("jeap.reaction.observer.reporting.transport is not set and the service does " +
                                      "not use jEAP Messaging")
                .hasMessageContaining("jeap.reaction.observer.reporting.http.url")
                .hasMessageContaining("jeap.reaction.observer.reporting.http.client-registration-id")
                .hasMessageContaining("jeap.reaction.observer.enabled=false");
    }

    @Test
    void urlMissing_withTheTransportSet_namesTheSetting() {
        properties.setUrl(null);
        environment.setProperty("jeap.reaction.observer.reporting.transport", "http");

        assertThatThrownBy(() -> HttpReportingSettings.of(properties, environment))
                .hasMessageContaining("as jeap.reaction.observer.reporting.transport is http.");
    }

    @Test
    void urlNotAbsoluteHttp_failsTheStart() {
        for (String url : new String[]{"/reaction-observer-service", "ftp://ros.example.ch",
                "https://ros.example.ch?x=1", "https://user:secret@ros.example.ch"}) {
            properties.setUrl(URI.create(url));

            assertFails(environment, "jeap.reaction.observer.reporting.http.url");
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 65536})
    void invalidPort_failsTheStart(int port) {
        properties.setUrl(URI.create("https://ros.example.ch:" + port));

        assertFails(environment, "jeap.reaction.observer.reporting.http.url");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://user:secret@ros.example.ch/ros", "https://user:secret@ros.example.ch/ros?x=1",
            "//user:secret@ros.example.ch/ros", "ftp://user:secret@ros.example.ch"})
    void urlWithUserInfo_failsTheStartWithoutShowingIt(String url) {
        properties.setUrl(URI.create(url));

        assertThatThrownBy(() -> HttpReportingSettings.of(properties, environment))
                .isInstanceOfSatisfying(InvalidConfigurationPropertyValueException.class, e -> {
                    assertThat(e.getName()).isEqualTo("jeap.reaction.observer.reporting.http.url");
                    assertThat(e.getMessage()).doesNotContain("secret").doesNotContain("user:").contains("ros.example.ch");
                    assertThat(String.valueOf(e.getValue())).doesNotContain("secret");
                });
    }

    @Test
    void withoutUserInfo_aUrlWithoutUserInfoIsShownAsItIs() {
        assertThat(HttpReportingSettings.withoutUserInfo(URI.create("https://ros.example.ch:8443/ros?x=1")))
                .isEqualTo("https://ros.example.ch:8443/ros?x=1");
        assertThat(HttpReportingSettings.withoutUserInfo(URI.create("https://user:secret@ros.example.ch:8443/ros")))
                .isEqualTo("https://ros.example.ch:8443/ros");
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://ros.example.ch", "http://localhost:8080", "http://LOCALHOST", "http://ros.localhost",
            "http://127.0.0.1:8080", "http://127.1.2.3", "http://[::1]:8080"})
    void encryptedOrToALoopbackAddress_notInClearText(String url) {
        properties.setUrl(URI.create(url));

        assertThat(HttpReportingSettings.of(properties, environment).sendsInClearText()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://ros.example.ch", "HTTP://ros.example.ch", "http://10.0.0.1", "http://127.0.0.1.example.ch",
            "http://localhost.example.ch"})
    void httpToAnotherHost_inClearText(String url) {
        properties.setUrl(URI.create(url));

        assertThat(HttpReportingSettings.of(properties, environment).sendsInClearText()).isTrue();
    }

    @Test
    void clientRegistrationIdMissing_failsTheStart() {
        properties.setClientRegistrationId(null);

        assertFails(environment, "jeap.reaction.observer.reporting.http.client-registration-id");
    }

    @Test
    void clientRegistrationIdMissing_explainsTheSettingsAndTheSwitch() {
        properties.setClientRegistrationId(null);

        assertThatThrownBy(() -> HttpReportingSettings.of(properties, environment))
                .hasMessageContaining("The OAuth2 client registration the reports are authenticated with is not set")
                .hasMessageContaining("jeap.reaction.observer.reporting.http.url")
                .hasMessageContaining("jeap.reaction.observer.enabled=false");
    }

    @Test
    void clientRegistrationUnknown_failsTheStart() {
        assertThatThrownBy(() -> ClientCredentialsAccessTokenProvider.clientRegistration("other", clientRegistrations))
                .isInstanceOf(InvalidConfigurationPropertyValueException.class)
                .hasMessageContaining("spring.security.oauth2.client.registration.other");
    }

    @Test
    void noClientRegistrations_failsTheStart() {
        assertThatThrownBy(() -> ClientCredentialsAccessTokenProvider.clientRegistration("reaction-observer", null))
                .isInstanceOf(InvalidConfigurationPropertyValueException.class)
                .hasMessageContaining("jeap.reaction.observer.reporting.http.client-registration-id")
                .hasMessageContaining("jeap-spring-boot-security-client-starter");
    }

    @Test
    void clientRegistrationWithoutClientCredentials_failsTheStart() {
        InMemoryClientRegistrationRepository authorizationCode = new InMemoryClientRegistrationRepository(
                registration("reaction-observer", AuthorizationGrantType.AUTHORIZATION_CODE));

        assertThatThrownBy(() -> ClientCredentialsAccessTokenProvider.clientRegistration("reaction-observer", authorizationCode))
                .isInstanceOf(InvalidConfigurationPropertyValueException.class)
                .hasMessageContaining("client_credentials");
    }

    @Test
    void maxBodySizeTooSmall_failsTheStart() {
        properties.setMaxBodySize(DataSize.ofKilobytes(1));

        assertFails(environment, "jeap.reaction.observer.reporting.http.max-body-size");
    }

    @Test
    void maxBodySizeTooLarge_failsTheStartNamingTheUpperLimit() {
        properties.setMaxBodySize(DataSize.ofGigabytes(3));

        assertThatThrownBy(() -> HttpReportingSettings.of(properties, environment))
                .isInstanceOf(InvalidConfigurationPropertyValueException.class)
                .hasMessageContaining("at most " + Integer.MAX_VALUE);
    }

    @Test
    void timeoutNotPositive_failsTheStart() {
        properties.setAttemptTimeout(Duration.ZERO);

        assertFails(environment, "jeap.reaction.observer.reporting.http.attempt-timeout");
    }

    private void assertFails(MockEnvironment environment, String property) {
        assertThatThrownBy(() -> HttpReportingSettings.of(properties, environment))
                .isInstanceOf(InvalidConfigurationPropertyValueException.class)
                .extracting(e -> ((InvalidConfigurationPropertyValueException) e).getName())
                .isEqualTo(property);
    }

    private static ClientRegistration registration(String id, AuthorizationGrantType grantType) {
        return ClientRegistration.withRegistrationId(id)
                .clientId("jme-ros-order-service")
                .clientSecret("secret")
                .authorizationGrantType(grantType)
                .redirectUri("https://app.example.ch/login")
                .authorizationUri("https://keycloak.example.ch/auth")
                .tokenUri("https://keycloak.example.ch/token")
                .build();
    }
}
