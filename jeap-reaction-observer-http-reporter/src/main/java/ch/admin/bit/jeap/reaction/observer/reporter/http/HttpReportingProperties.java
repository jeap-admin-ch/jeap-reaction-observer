package ch.admin.bit.jeap.reaction.observer.reporter.http;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.net.URI;
import java.time.Duration;

/**
 * The settings of the transport http. The transport itself is chosen with jeap.reaction.observer.reporting.transport.
 */
@ConfigurationProperties(HttpReportingProperties.PREFIX)
@Getter
@Setter
public class HttpReportingProperties {

    static final String PREFIX = "jeap.reaction.observer.reporting.http";

    /**
     * The URL of the Reaction Observer Service, including its context path, e.g.
     * https://reaction-observer.example.ch/reaction-observer-service. The reports are sent to its ingestion API
     * below it. Required with the transport http.
     */
    private URI url;

    /**
     * The id of the OAuth2 client registration (spring.security.oauth2.client.registration.&lt;id&gt;) the reports
     * are authenticated with, by client credentials. The client needs the role &lt;system&gt;_@reactions_#report of the
     * Reaction Observer Service. Required with the transport http.
     */
    private String clientRegistrationId;

    /**
     * The system the instance reports its reactions for. By default the name of the component up to its first
     * hyphen, e.g. jme for jme-ros-order-service. Set it if the name of the component does not start with the
     * name of its system.
     */
    private String systemName;

    /**
     * The largest body of a report. An interval whose report would be larger is sent as several reports. The
     * Reaction Observer Service accepts 8MB by default (jeap.reaction.observer.service.ingestion.max-report-size):
     * this value must not be larger than what it and the ingress in front of it accept.
     */
    private DataSize maxBodySize = DataSize.ofMegabytes(8);

    /**
     * How long one attempt to send a report may take, until the response. A report is repeated only if a whole
     * attempt fits before the next interval is closed.
     */
    private Duration attemptTimeout = Duration.ofSeconds(60);

    /**
     * How long establishing the connection to the Reaction Observer Service or to the token endpoint may take.
     */
    private Duration connectTimeout = Duration.ofSeconds(2);

    /**
     * How long the last attempt when the instance shuts down may take. There is no repetition at shutdown.
     */
    private Duration shutdownTimeout = Duration.ofSeconds(5);
}
