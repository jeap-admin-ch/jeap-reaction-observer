package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

/**
 * The checked settings of the transport http. Everything the Reaction Observer Service checks in the envelope of a
 * report is checked here, at the start of the service: an envelope it rejects would make it reject every report of
 * the instance, and nothing would be reported for as long as the instance runs.
 *
 * @param system             the system of the envelope of the reports
 * @param component          the component of the envelope of the reports
 * @param reportsUri         the collection of the reports in the ingestion API, without a trailing slash
 * @param clientRegistration the client registration the reports are authenticated with
 * @param maxBodySize        the largest body of a report, in bytes
 */
record HttpReportingSettings(String system, String component, URI reportsUri, ClientRegistration clientRegistration,
                             int maxBodySize, Duration attemptTimeout, Duration connectTimeout,
                             Duration shutdownTimeout) {

    /**
     * @return whether the reports and their access token are sent unencrypted to another host: by http, not to a
     * loopback address. Allowed, as the network may be protected otherwise, but warned about at startup.
     */
    boolean sendsInClearText() {
        return "http".equalsIgnoreCase(reportsUri.getScheme()) && !isLoopback(reportsUri.getHost());
    }

    /** Without a lookup of the name: localhost, 127.0.0.0/8 and ::1. */
    private static boolean isLoopback(String host) {
        String name = host.toLowerCase(Locale.ROOT);
        return name.equals("localhost") || name.endsWith(".localhost") || name.matches("127(\\.\\d{1,3}){3}")
               || name.equals("[::1]") || name.equals("[0:0:0:0:0:0:0:1]");
    }

    /** The path of the reports below the URL of the Reaction Observer Service. */
    static final String REACTION_REPORTS_PATH = "/ingestion-api/reaction-reports";

    /** The limits of the Reaction Observer Service for the envelope of a report. */
    static final int MAX_NAME_LENGTH = 1024;
    static final int MAX_COMPONENT_BYTES = 1024;

    /** A report of this size holds at least one large entry. */
    static final int MIN_BODY_SIZE = 64 * 1024;

    private static final String APPLICATION_NAME_PROPERTY = ReactionObserverProperties.APPLICATION_NAME_PROPERTY;

    /**
     * @param clientRegistrations null if the service has no OAuth2 client registrations
     * @throws InvalidConfigurationPropertyValueException if a setting is missing or invalid; this fails the start
     *                                                    of the service
     */
    static HttpReportingSettings of(HttpReportingProperties properties, Environment environment,
                                    ClientRegistrationRepository clientRegistrations) {
        String component = ReactionObserverProperties.httpComponentName(environment)
                .orElseThrow(() -> new InvalidConfigurationPropertyValueException(APPLICATION_NAME_PROPERTY, null,
                        "The transport http reports for the component named by spring.application.name, which is not set"));
        checkName(APPLICATION_NAME_PROPERTY, component);
        if (utf8Length(component) > MAX_COMPONENT_BYTES) {
            throw new InvalidConfigurationPropertyValueException(APPLICATION_NAME_PROPERTY, component,
                    "The Reaction Observer Service accepts a component of at most " + MAX_COMPONENT_BYTES +
                    " bytes in UTF-8");
        }
        String system = systemName(properties.getSystemName(), component);
        checkName(property("system-name"), system);
        return new HttpReportingSettings(system, component, reportsUri(properties.getUrl()),
                clientRegistration(properties.getClientRegistrationId(), clientRegistrations),
                maxBodySize(properties), positive("attempt-timeout", properties.getAttemptTimeout()),
                positive("connect-timeout", properties.getConnectTimeout()),
                positive("shutdown-timeout", properties.getShutdownTimeout()));
    }

    /**
     * @return the configured system, else the component up to its first hyphen
     */
    static String systemName(String configured, String component) {
        if (configured != null && !configured.isBlank()) {
            return configured.strip();
        }
        int hyphen = component.indexOf('-');
        return hyphen > 0 ? component.substring(0, hyphen) : component;
    }

    private static void checkName(String property, String name) {
        if (name.isBlank() || name.length() > MAX_NAME_LENGTH || name.indexOf('\u0000') >= 0) {
            throw new InvalidConfigurationPropertyValueException(property, name, "The Reaction Observer Service " +
                    "accepts a name that is not blank, has at most " + MAX_NAME_LENGTH + " characters and no NUL character");
        }
    }

    private static URI reportsUri(URI url) {
        if (url == null) {
            throw new InvalidConfigurationPropertyValueException(property("url"), null,
                    "The URL of the Reaction Observer Service is required with the transport http");
        }
        String scheme = url.getScheme();
        if (!url.isAbsolute() || url.getHost() == null || !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
            || url.getRawQuery() != null || url.getRawFragment() != null) {
            throw new InvalidConfigurationPropertyValueException(property("url"), url,
                    "The URL of the Reaction Observer Service has to be an absolute http or https URL without query " +
                    "and fragment");
        }
        String base = url.toString();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return URI.create(base + REACTION_REPORTS_PATH);
    }

    private static ClientRegistration clientRegistration(String id, ClientRegistrationRepository clientRegistrations) {
        if (id == null || id.isBlank()) {
            throw new InvalidConfigurationPropertyValueException(property("client-registration-id"), id,
                    "The OAuth2 client registration the reports are authenticated with is required with the transport http");
        }
        if (clientRegistrations == null) {
            throw new InvalidConfigurationPropertyValueException(property("client-registration-id"), id,
                    "The service has no OAuth2 client registrations: add the OAuth2 client of Spring Boot, e.g. with " +
                    "jeap-spring-boot-security-client-starter, and configure the registration in " +
                    "spring.security.oauth2.client.registration." + id);
        }
        ClientRegistration registration = clientRegistrations.findByRegistrationId(id);
        if (registration == null) {
            throw new InvalidConfigurationPropertyValueException(property("client-registration-id"), id,
                    "There is no OAuth2 client registration with this id: configure it in " +
                    "spring.security.oauth2.client.registration." + id);
        }
        if (!AuthorizationGrantType.CLIENT_CREDENTIALS.equals(registration.getAuthorizationGrantType())) {
            throw new InvalidConfigurationPropertyValueException(property("client-registration-id"), id,
                    "The OAuth2 client registration has to use the grant type client_credentials, but uses " +
                    registration.getAuthorizationGrantType().getValue());
        }
        return registration;
    }

    private static int maxBodySize(HttpReportingProperties properties) {
        long bytes = properties.getMaxBodySize() == null ? -1 : properties.getMaxBodySize().toBytes();
        if (bytes < MIN_BODY_SIZE || bytes > Integer.MAX_VALUE) {
            throw new InvalidConfigurationPropertyValueException(property("max-body-size"), properties.getMaxBodySize(),
                    "The largest body of a report has to be at least " + MIN_BODY_SIZE / 1024 + "KB");
        }
        return (int) bytes;
    }

    private static Duration positive(String name, Duration duration) {
        if (duration == null || duration.isNegative() || duration.isZero()) {
            throw new InvalidConfigurationPropertyValueException(property(name), duration, "The duration has to be positive");
        }
        return duration;
    }

    private static String property(String name) {
        return HttpReportingProperties.PREFIX + "." + name;
    }

    private static int utf8Length(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}
