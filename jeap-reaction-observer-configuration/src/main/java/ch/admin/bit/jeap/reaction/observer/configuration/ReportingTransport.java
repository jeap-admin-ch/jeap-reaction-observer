package ch.admin.bit.jeap.reaction.observer.configuration;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The way an instance reports its reactions to the Reaction Observer Service. An instance reports by exactly one
 * transport, see {@link ReactionObserverProperties#reportingTransport(ClassLoader)}.
 */
public enum ReportingTransport {

    /**
     * The events reaction-identified-event and reactions-observed-event, published with jEAP Messaging.
     */
    KAFKA("kafka"),

    /**
     * Reaction reports sent to the ingestion API of the Reaction Observer Service, for services without jEAP
     * Messaging.
     */
    HTTP("http");

    private final String value;

    ReportingTransport(String value) {
        this.value = value;
    }

    /**
     * @return the value of the transport in jeap.reaction.observer.reporting.transport
     */
    public String value() {
        return value;
    }

    /**
     * @return the transport of the value, case-insensitive and without surrounding blanks, or empty if there is
     * no transport of this value
     */
    static Optional<ReportingTransport> ofValue(String value) {
        String normalized = value.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values()).filter(transport -> transport.value.equals(normalized)).findFirst();
    }
}
