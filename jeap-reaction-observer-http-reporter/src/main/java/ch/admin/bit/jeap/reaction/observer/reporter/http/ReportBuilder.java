package ch.admin.bit.jeap.reaction.observer.reporter.http;

import ch.admin.bit.jeap.reaction.observer.core.domain.model.Observation;
import ch.admin.bit.jeap.reaction.observer.core.domain.model.Reaction;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ObservedInterval;
import ch.admin.bit.jeap.reaction.observer.core.domain.reporting.ReactionCount;
import com.fasterxml.jackson.annotation.JsonInclude;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Turns a closed interval into the reports that carry it, in the format of the ingestion API of the Reaction
 * Observer Service (schema version 1). The ids of reactions and observations are those the core computed, the same
 * as in the events of the transport kafka.
 * <p>
 * A report is at most {@code maxBodySize} bytes large. If the entries of an interval do not fit into one report,
 * they are sent as several reports with the same timeframe, each with its own report id. The Reaction Observer
 * Service stores the counts of each of them. An entry that alone does not fit into a report is dropped.
 */
final class ReportBuilder {

    static final int SCHEMA_VERSION = 1;

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final byte[] ENTRY_SEPARATOR = {','};
    private static final byte[] SUFFIX = "]}".getBytes(StandardCharsets.UTF_8);

    private final String system;
    private final String component;
    private final int reactionModelVersion;
    private final int maxBodySize;
    private final Supplier<UUID> reportIds;

    /**
     * @param reportIds generates the ids of the reports, UUIDs version 7
     */
    ReportBuilder(String system, String component, int reactionModelVersion, int maxBodySize, Supplier<UUID> reportIds) {
        this.system = system;
        this.component = component;
        this.reactionModelVersion = reactionModelVersion;
        this.maxBodySize = maxBodySize;
        this.reportIds = reportIds;
    }

    /**
     * @param reports         the reports of the interval, in the order they are to be sent; empty if nothing was
     *                        counted
     * @param droppedEntries  how many entries were too large for a report on their own and are not reported
     */
    record Reports(List<ReactionReport> reports, int droppedEntries) {
    }

    /**
     * @param definitionReported whether the definition of the reaction of this id has been reported; a report
     *                           carries the definitions of all other reactions it counts
     */
    Reports build(ObservedInterval interval, Predicate<String> definitionReported) {
        return build(interval, definitionReported, reactionId -> null);
    }

    /**
     * @param definitionReported whether the definition of the reaction of this id has been reported; a report
     *                           carries the definitions of all other reactions it counts
     * @param identifiedAt       when the reaction of this id was identified, null if unknown
     */
    Reports build(ObservedInterval interval, Predicate<String> definitionReported, Function<String, Instant> identifiedAt) {
        byte[] prefix = prefix(interval.start(), interval.end());
        int emptyReportSize = prefix.length + SUFFIX.length;
        List<ReactionReport> reports = new ArrayList<>();
        List<byte[]> entries = new ArrayList<>();
        Set<String> definitionIds = new HashSet<>();
        int size = emptyReportSize;
        int droppedEntries = 0;
        List<ReactionCount> counts = interval.countsByReactionId().values().stream()
                .sorted(Comparator.comparing(ReactionCount::reactionId))
                .toList();
        for (ReactionCount count : counts) {
            boolean withDefinition = !definitionReported.test(count.reactionId());
            byte[] entry = entry(count, withDefinition ? identifiedAt : null);
            if (emptyReportSize + entry.length > maxBodySize) {
                droppedEntries++;
                continue;
            }
            int added = entries.isEmpty() ? entry.length : ENTRY_SEPARATOR.length + entry.length;
            if (size + added > maxBodySize) {
                reports.add(report(prefix, entries, definitionIds));
                entries.clear();
                definitionIds.clear();
                size = emptyReportSize;
                added = entry.length;
            }
            entries.add(entry);
            if (withDefinition) {
                definitionIds.add(count.reactionId());
            }
            size += added;
        }
        if (!entries.isEmpty()) {
            reports.add(report(prefix, entries, definitionIds));
        }
        return new Reports(List.copyOf(reports), droppedEntries);
    }

    private ReactionReport report(byte[] prefix, List<byte[]> entries, Set<String> definitionIds) {
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        body.writeBytes(prefix);
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                body.writeBytes(ENTRY_SEPARATOR);
            }
            body.writeBytes(entries.get(i));
        }
        body.writeBytes(SUFFIX);
        return new ReactionReport(reportIds.get(), body.toByteArray(), definitionIds, entries.size());
    }

    /** The report up to the first entry: the envelope and the start of the array of the entries. */
    private byte[] prefix(Instant start, Instant end) {
        String prefix = "{\"schemaVersion\":" + SCHEMA_VERSION +
                        ",\"system\":" + JSON.writeValueAsString(system) +
                        ",\"component\":" + JSON.writeValueAsString(component) +
                        ",\"timeframe\":{\"start\":" + JSON.writeValueAsString(start.toString()) +
                        ",\"end\":" + JSON.writeValueAsString(end.toString()) + "}" +
                        ",\"entries\":[";
        return prefix.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * @param identifiedAt when the reactions were identified; null for an entry without definition
     */
    private byte[] entry(ReactionCount count, Function<String, Instant> identifiedAt) {
        Reaction reaction = count.reaction();
        Instant identified = identifiedAt == null ? null : identifiedAt.apply(count.reactionId());
        DefinitionJson definition = identifiedAt != null ? new DefinitionJson(
                identified == null ? null : identified.toString(),
                reaction.trigger() == null ? null : observation(reaction.trigger()),
                reaction.actions().stream().map(ReportBuilder::observation).toList()) : null;
        return JSON.writeValueAsBytes(new EntryJson(count.reactionId(), count.count(), reactionModelVersion, definition));
    }

    private static ObservationJson observation(Observation observation) {
        return new ObservationJson(observation.id().value(), observation.type().name().toLowerCase(Locale.ROOT),
                observation.fqn(), observation.props() == null ? Map.of() : observation.props());
    }

    /**
     * An entry of a report. A definition without identifiedAt, of a reaction whose identification time is not known,
     * is stored by the Reaction Observer Service with the time it receives it.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    record EntryJson(String reactionId, int count, int reactionModelVersion, DefinitionJson definition) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record DefinitionJson(String identifiedAt, ObservationJson trigger, List<ObservationJson> actions) {
    }

    record ObservationJson(String id, String type, String fqn, Map<String, String> props) {
    }
}
