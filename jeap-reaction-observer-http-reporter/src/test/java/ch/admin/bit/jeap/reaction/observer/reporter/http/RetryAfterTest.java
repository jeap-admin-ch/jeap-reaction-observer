package ch.admin.bit.jeap.reaction.observer.reporter.http;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class RetryAfterTest {

    private static final Instant RECEIVED_AT = Instant.parse("2026-12-18T10:00:00Z");

    @Test
    void seconds() {
        assertThat(parse("120")).contains(Duration.ofSeconds(120));
        assertThat(parse(" 0 ")).contains(Duration.ZERO);
    }

    @Test
    void secondsTooLargeForALong_theLongestWait() {
        assertThat(parse("99999999999999999999999")).contains(Duration.ofSeconds(Long.MAX_VALUE));
    }

    @Test
    void httpDate_untilThen() {
        assertThat(parse("Fri, 18 Dec 2026 10:02:30 GMT")).contains(Duration.ofSeconds(150));
    }

    @Test
    void httpDateInThePast_noWait() {
        assertThat(parse("Fri, 18 Dec 2026 09:00:00 GMT")).contains(Duration.ZERO);
    }

    @Test
    void missingOrInvalid_empty() {
        assertThat(RetryAfter.parse(Optional.empty(), RECEIVED_AT)).isEmpty();
        assertThat(parse("")).isEmpty();
        assertThat(parse("-5")).isEmpty();
        assertThat(parse("1.5")).isEmpty();
        assertThat(parse("soon")).isEmpty();
    }

    private static Optional<Duration> parse(String header) {
        return RetryAfter.parse(Optional.of(header), RECEIVED_AT);
    }
}
