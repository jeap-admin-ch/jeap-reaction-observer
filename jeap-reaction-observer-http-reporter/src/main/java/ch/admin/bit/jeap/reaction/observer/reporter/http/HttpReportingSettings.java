package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.configuration.ReactionObserverProperties;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.core.env.Environment;

import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

/**
 * The checked settings of the transport http. Everything the Reaction Observer Service checks in the envelope of a
 * report is checked here, at the start of the service: an envelope it rejects would make it reject every report of
 * the instance, and nothing would be reported for as long as the instance runs.
 *
 * @param system               the system of the envelope of the reports
 * @param component            the component of the envelope of the reports
 * @param reportsUri           the collection of the reports in the ingestion API, without a trailing slash
 * @param clientRegistrationId the id of the OAuth2 client registration the reports are authenticated with
 * @param maxBodySize          the largest body of a report, in bytes
 */
record HttpReportingSettings(String system, String component, URI reportsUri, String clientRegistrationId,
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
     * @throws InvalidConfigurationPropertyValueException if a setting is missing or invalid; this fails the start
     *                                                    of the service
     */
    static HttpReportingSettings of(HttpReportingProperties properties, Environment environment) {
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
        String missingSettingHint = missingSettingHint(environment);
        return new HttpReportingSettings(system, component, reportsUri(properties.getUrl(), missingSettingHint),
                clientRegistrationId(properties.getClientRegistrationId(), missingSettingHint),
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

    /**
     * The explanation of a missing required setting: why the instance reports by http - often not chosen, but
     * followed from a service without jEAP Messaging - which settings it needs, and how to switch the observer off
     * where no Reaction Observer Service is reported to, as in tests and local runs.
     */
    static String missingSettingHint(Environment environment) {
        String transport = ReactionObserverProperties.of(environment).configuredReportingTransport().isPresent()
                ? ReactionObserverProperties.REPORTING_TRANSPORT_PROPERTY + " is http"
                : ReactionObserverProperties.REPORTING_TRANSPORT_PROPERTY + " is not set and the service does not " +
                  "use jEAP Messaging";
        return "The reactions are reported by http, as " + transport + ". Set both " + property("url") + " and " +
               property("client-registration-id") + " where the service reports to a Reaction Observer Service, " +
               "or switch the observer off where it does not, e.g. in tests and local runs, with " +
               "jeap.reaction.observer.enabled=false";
    }

    private static URI reportsUri(URI url, String missingSettingHint) {
        if (url == null) {
            throw new InvalidConfigurationPropertyValueException(property("url"), null,
                    "The URL of the Reaction Observer Service is not set. " + missingSettingHint);
        }
        String scheme = url.getScheme();
        if (url.getPort() == 0 || url.getPort() > 65535) {
            throw new InvalidConfigurationPropertyValueException(property("url"), withoutUserInfo(url),
                    "The port of the Reaction Observer Service has to be between 1 and 65535");
        }
        if (!url.isAbsolute() || url.getHost() == null || url.getRawUserInfo() != null
            || !("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme))
            || url.getRawQuery() != null || url.getRawFragment() != null) {
            throw new InvalidConfigurationPropertyValueException(property("url"), withoutUserInfo(url),
                    "The URL of the Reaction Observer Service has to be an absolute http or https URL without user info, " +
                    "query and fragment");
        }
        String base = url.toString();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return URI.create(base + REACTION_REPORTS_PATH);
    }

    /**
     * The URL as it may be shown in the failure of the start: the user info could hold a password, which must not
     * end up in the log.
     */
    static String withoutUserInfo(URI url) {
        if (url.getRawUserInfo() == null) {
            return url.toString();
        }
        try {
            return new URI(url.getScheme(), null, url.getHost(), url.getPort(), url.getPath(), url.getQuery(),
                    url.getFragment()).toString();
        } catch (URISyntaxException e) {
            return "(not shown: the URL has user info)";
        }
    }

    private static String clientRegistrationId(String id, String missingSettingHint) {
        if (id == null || id.isBlank()) {
            throw new InvalidConfigurationPropertyValueException(property("client-registration-id"), id,
                    "The OAuth2 client registration the reports are authenticated with is not set. " +
                    missingSettingHint);
        }
        return id;
    }

    static InvalidConfigurationPropertyValueException noOAuth2ClientRegistrations(String id) {
        return new InvalidConfigurationPropertyValueException(property("client-registration-id"), id,
                "The service has no OAuth2 client registrations: add the OAuth2 client of Spring Boot, e.g. with " +
                "jeap-spring-boot-security-client-starter, and configure the registration in " +
                "spring.security.oauth2.client.registration." + id);
    }

    private static int maxBodySize(HttpReportingProperties properties) {
        long bytes = properties.getMaxBodySize() == null ? -1 : properties.getMaxBodySize().toBytes();
        if (bytes < MIN_BODY_SIZE || bytes > Integer.MAX_VALUE) {
            throw new InvalidConfigurationPropertyValueException(property("max-body-size"), properties.getMaxBodySize(),
                    "The largest body of a report has to be at least " + MIN_BODY_SIZE / 1024 + "KB and at most " +
                    Integer.MAX_VALUE + " bytes");
        }
        return (int) bytes;
    }

    private static Duration positive(String name, Duration duration) {
        if (duration == null || duration.isNegative() || duration.isZero()) {
            throw new InvalidConfigurationPropertyValueException(property(name), duration, "The duration has to be positive");
        }
        return duration;
    }

    static String property(String name) {
        return HttpReportingProperties.PREFIX + "." + name;
    }

    private static int utf8Length(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length;
    }
}
