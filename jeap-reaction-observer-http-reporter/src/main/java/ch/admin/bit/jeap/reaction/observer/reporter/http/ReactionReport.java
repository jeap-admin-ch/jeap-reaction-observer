package ch.admin.bit.jeap.reaction.observer.reporter.http;

import java.util.Set;
import java.util.UUID;

/**
 * One report as it is sent, and sent again unchanged on every repetition: its id and its body are fixed when it is
 * created.
 *
 * @param reportId      the id of the report, a UUID version 7, generated once
 * @param body          the serialized report
 * @param definitionIds the ids of the reactions whose definitions the report carries; they count as reported once
 *                      the report is answered with 204
 * @param entryCount    how many entries the report has
 */
record ReactionReport(UUID reportId, byte[] body, Set<String> definitionIds, int entryCount) {

    ReactionReport {
        definitionIds = Set.copyOf(definitionIds);
    }

    @Override
    public String toString() {
        return "report " + reportId + " (" + entryCount + " entries, " + definitionIds.size() + " definitions, " +
               body.length + " bytes)";
    }
}
