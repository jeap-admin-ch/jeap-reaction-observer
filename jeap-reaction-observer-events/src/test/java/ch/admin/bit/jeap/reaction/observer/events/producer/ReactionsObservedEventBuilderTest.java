package ch.admin.bit.jeap.reaction.observer.events.producer;

import ch.admin.bit.jeap.messaging.avro.security.AvroClassSecurity;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.ReactionModel;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionCount;
import ch.admin.bit.jeap.reaction.observer.event.observed.Observation;
import ch.admin.bit.jeap.reaction.observer.event.observed.ReactionsObservedEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReactionsObservedEventBuilderTest {

    /**
     * Without a Spring context, the Avro whitelist of jEAP Messaging is installed by the test itself.
     */
    @BeforeAll
    static void trustTheMessageTypes() {
        AvroClassSecurity.installDefaultIfMissing();
    }

    private static final Instant FROM = Instant.parse("2026-10-26T04:10:00Z");
    private static final Instant TO = Instant.parse("2026-10-26T04:15:00Z");
    private static final Reaction REACTION = new Reaction(
            ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation.ofEvent("Event", "topic"), null);
    private static final UUID SERVICE_INSTANCE = UUID.fromString("019b2f6e-0000-7000-8000-000000000001");

    @Test
    void build_reportsTheReactionModelVersion() {
        assertThat(builder(ReactionModel.V1).build().getPayload().getReactionModelVersion()).isEqualTo(1);
        assertThat(builder(ReactionModel.V2).build().getPayload().getReactionModelVersion()).isEqualTo(2);
    }

    @Test
    void build_neverSetsTheCountersOfUnidentifiedActions() {
        ReactionsObservedEvent event = builder(ReactionModel.V2).build();

        Observation observation = event.getPayload().getObservations().getFirst();
        assertThat(observation.getReactionId()).isEqualTo(REACTION.id());
        assertThat(observation.getCount()).isEqualTo(3);
        assertThat(observation.getObservationsWithUnidentifiedActions()).isZero();
        assertThat(observation.getMinUnidentifiedActions()).isZero();
        assertThat(observation.getUnidentifiedActions()).isZero();
    }

    /**
     * The event is the same as before the transport became replaceable: publisher, payload and idempotence id
     * for fixed inputs. The idempotence id gives the timeframe in the default time zone of the JVM.
     */
    @Test
    void build_fixedInputs_sameEventAsBefore() {
        TimeZone defaultTimeZone = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));

            ReactionsObservedEvent event = builder(ReactionModel.V1).build();

            assertThat(event.getIdentity().getIdempotenceId())
                    .isEqualTo("20261026041000-20261026041500-test-service-" + SERVICE_INSTANCE);
            assertThat(event.getPublisher().getSystem()).isEqualTo("test-system");
            assertThat(event.getPublisher().getService()).isEqualTo("test-service");
            assertThat(event.getPayload().getTimeframe().getStart()).isEqualTo(FROM);
            assertThat(event.getPayload().getTimeframe().getEnd()).isEqualTo(TO);
            assertThat(event.getPayload().getReactionModelVersion()).isEqualTo(1);
            assertThat(event.getPayload().getObservations()).singleElement().satisfies(observation -> {
                assertThat(observation.getReactionId()).isEqualTo(REACTION.id());
                assertThat(observation.getCount()).isEqualTo(3);
            });
        } finally {
            TimeZone.setDefault(defaultTimeZone);
        }
    }

    private static ReactionsObservedEventBuilder builder(ReactionModel reactionModel) {
        return new ReactionsObservedEventBuilder("test-system", "test-service", reactionModel.version())
                .serviceInstanceIdentifier(SERVICE_INSTANCE)
                .counts(List.of(new ReactionCount(REACTION, 3)))
                .timeframe(FROM, TO);
    }
}
