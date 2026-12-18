package ch.admin.bit.jeap.reaction.observer.reporter.http;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

import java.util.EnumMap;
import java.util.Map;

/**
 * Publishes the attempts and the discarded reports as counters. They are registered at startup, so that they are
 * visible with the value 0.
 */
final class MicrometerHttpReporterMetrics implements HttpReporterMetrics {

    static final String REPORTS = "jeap.reaction.observer.reports";
    static final String DISCARDED_REPORTS = "jeap.reaction.observer.reports.discarded";
    static final String RESULT_TAG = "result";
    static final String REASON_TAG = "reason";

    private final Map<AttemptResult, Counter> attempts = new EnumMap<>(AttemptResult.class);
    private final Map<DiscardReason, Counter> discarded = new EnumMap<>(DiscardReason.class);

    MicrometerHttpReporterMetrics(MeterRegistry meterRegistry) {
        for (AttemptResult result : AttemptResult.values()) {
            attempts.put(result, Counter.builder(REPORTS)
                    .description("Attempts to send a reaction report to the Reaction Observer Service, by result")
                    .tag(RESULT_TAG, result.tagValue())
                    .register(meterRegistry));
        }
        for (DiscardReason reason : DiscardReason.values()) {
            discarded.put(reason, Counter.builder(DISCARDED_REPORTS)
                    .description("Reaction reports discarded without confirmation of the Reaction Observer Service, by reason")
                    .tag(REASON_TAG, reason.tagValue())
                    .register(meterRegistry));
        }
    }

    @Override
    public void attempt(AttemptResult result) {
        attempts.get(result).increment();
    }

    @Override
    public void discarded(DiscardReason reason) {
        discarded.get(reason).increment();
    }
}
