package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionCount;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ReportBuilderTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Instant START = Instant.parse("2026-12-18T10:00:00Z");
    private static final Instant END = Instant.parse("2026-12-18T10:05:00.123Z");
    private static final UUID REPORT_ID = UUID.fromString("019b3c4d-5e6f-7a80-9b1c-2d3e4f506172");

    private static final Observation TRIGGER = Observation.ofHttpRequest("jme-ros-order-service POST /api/orders");
    private static final Observation EVENT = Observation.ofEvent("JmeOrderAcceptedEvent", "jme-order-accepted");
    private static final Observation CALL = Observation.ofHttpRequest("jme-partner-service GET /api/partners/{}:check");
    private static final Reaction FULL = new Reaction(TRIGGER, List.of(EVENT, CALL));
    private static final Reaction ACTION_ONLY = Reaction.actionOnly(EVENT);

    private final ReportBuilder builder = new ReportBuilder("jme", "jme-ros-order-service", 2, 8 * 1024 * 1024, () -> REPORT_ID);

    @Test
    void build_theEnvelope() {
        JsonNode report = single(builder.build(interval(new ReactionCount(FULL, 7)), id -> false));

        assertThat(report.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(report.get("system").asString()).isEqualTo("jme");
        assertThat(report.get("component").asString()).isEqualTo("jme-ros-order-service");
        assertThat(report.get("timeframe").get("start").asString()).isEqualTo("2026-12-18T10:00:00Z");
        assertThat(report.get("timeframe").get("end").asString()).isEqualTo("2026-12-18T10:05:00.123Z");
        assertThat(report.has("reportId")).describedAs("the report id is in the path only").isFalse();
    }

    /**
     * The ids are those the core computed, the same the events of the transport kafka carry.
     */
    @Test
    void build_anEntryWithItsDefinition_theIdsOfTheCore() {
        JsonNode entry = single(builder.build(interval(new ReactionCount(FULL, 7)), id -> false)).get("entries").get(0);

        assertThat(entry.get("reactionId").asString()).isEqualTo(FULL.id());
        assertThat(entry.get("count").asInt()).isEqualTo(7);
        assertThat(entry.get("reactionModelVersion").asInt()).isEqualTo(2);
        JsonNode definition = entry.get("definition");
        assertThat(definition.has("identifiedAt")).isFalse();
        JsonNode trigger = definition.get("trigger");
        assertThat(trigger.get("id").asString()).isEqualTo(TRIGGER.id().value()).startsWith("http_request:");
        assertThat(trigger.get("type").asString()).isEqualTo("http_request");
        assertThat(trigger.get("fqn").asString()).isEqualTo("jme-ros-order-service POST /api/orders");
        assertThat(trigger.get("props").isEmpty()).isTrue();
        JsonNode event = definition.get("actions").get(0);
        assertThat(event.get("id").asString()).isEqualTo(EVENT.id().value());
        assertThat(event.get("type").asString()).isEqualTo("event");
        assertThat(event.get("props").get("topic").asString()).isEqualTo("jme-order-accepted");
        assertThat(definition.get("actions").get(1).get("id").asString()).isEqualTo(CALL.id().value()).contains("%3A");
    }

    @Test
    void build_identifiedAt_ofTheReactionsWithDefinition() {
        Instant identified = Instant.parse("2026-12-18T10:01:02.345Z");
        ReportBuilder.Reports reports = builder.build(interval(new ReactionCount(FULL, 7), new ReactionCount(ACTION_ONLY, 2)),
                ACTION_ONLY.id()::equals, reactionId -> identified);

        JsonNode entries = JSON.readTree(reports.reports().getFirst().body()).get("entries");
        for (JsonNode entry : entries) {
            if (entry.get("reactionId").asString().equals(FULL.id())) {
                assertThat(entry.get("definition").get("identifiedAt").asString()).isEqualTo("2026-12-18T10:01:02.345Z");
            } else {
                assertThat(entry.has("definition")).isFalse();
            }
        }
    }

    @Test
    void build_identifiedAtUnknown_notSent() {
        JsonNode definition = single(builder.build(interval(new ReactionCount(FULL, 7)), id -> false, id -> null))
                .get("entries").get(0).get("definition");

        assertThat(definition.has("identifiedAt")).isFalse();
        assertThat(definition.has("trigger")).isTrue();
    }

    @Test
    void build_actionOnly_withoutTrigger() {
        JsonNode definition = single(builder.build(interval(new ReactionCount(ACTION_ONLY, 1)), id -> false))
                .get("entries").get(0).get("definition");

        assertThat(definition.has("trigger")).isFalse();
        assertThat(definition.get("actions")).hasSize(1);
    }

    @Test
    void build_definitionReported_onlyTheCount() {
        ReportBuilder.Reports reports = builder.build(interval(new ReactionCount(FULL, 7), new ReactionCount(ACTION_ONLY, 2)),
                FULL.id()::equals);

        ReactionReport report = reports.reports().getFirst();
        assertThat(report.definitionIds()).containsExactly(ACTION_ONLY.id());
        JsonNode entries = JSON.readTree(report.body()).get("entries");
        assertThat(entries).hasSize(2);
        for (JsonNode entry : entries) {
            assertThat(entry.has("definition")).isEqualTo(entry.get("reactionId").asString().equals(ACTION_ONLY.id()));
        }
        assertThat(report.reportId()).isEqualTo(REPORT_ID);
        assertThat(report.entryCount()).isEqualTo(2);
    }

    @Test
    void build_emptyInterval_noReport() {
        assertThat(builder.build(new ObservedInterval(START, END, Map.of()), id -> false).reports()).isEmpty();
    }

    @Test
    void build_textIsEscaped() {
        Reaction quoted = new Reaction(Observation.ofEvent("Jme\"Quoted\"Event\n", "topic"), null);
        ReportBuilder withQuotes = new ReportBuilder("j\"me", "jme-ros-order-service", 2, 8 * 1024 * 1024, () -> REPORT_ID);

        JsonNode report = single(withQuotes.build(interval(new ReactionCount(quoted, 1)), id -> false));

        assertThat(report.get("system").asString()).isEqualTo("j\"me");
        assertThat(report.get("entries").get(0).get("definition").get("trigger").get("fqn").asString())
                .isEqualTo("Jme\"Quoted\"Event\n");
    }

    private static ObservedInterval interval(ReactionCount... counts) {
        return new ObservedInterval(START, END, java.util.Arrays.stream(counts)
                .collect(java.util.stream.Collectors.toMap(ReactionCount::reactionId, count -> count)));
    }

    private static JsonNode single(ReportBuilder.Reports reports) {
        assertThat(reports.reports()).hasSize(1);
        assertThat(reports.droppedEntries()).isZero();
        return JSON.readTree(reports.reports().getFirst().body());
    }
}
