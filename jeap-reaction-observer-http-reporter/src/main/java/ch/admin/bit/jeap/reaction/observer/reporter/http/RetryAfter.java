package ch.admin.bit.jeap.reaction.observer.reporter.http;

import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

/**
 * The header Retry-After (RFC 9110, section 10.2.3): a number of seconds or an HTTP date.
 */
final class RetryAfter {

    private RetryAfter() {
    }

    /**
     * @param receivedAt when the response was received, the reference of an HTTP date
     * @return how long to wait, zero for a date in the past; empty if the header is missing or invalid
     */
    static Optional<Duration> parse(Optional<String> header, Instant receivedAt) {
        if (header.isEmpty()) {
            return Optional.empty();
        }
        String value = header.get().strip();
        if (!value.isEmpty() && value.chars().allMatch(Character::isDigit)) {
            try {
                return Optional.of(Duration.ofSeconds(Long.parseLong(value)));
            } catch (NumberFormatException | ArithmeticException e) {
                // Too large to be a number of seconds: as long as the reporter waits at most
                return Optional.of(Duration.ofSeconds(Long.MAX_VALUE));
            }
        }
        try {
            Instant date = ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            return Optional.of(date.isAfter(receivedAt) ? Duration.between(receivedAt, date) : Duration.ZERO);
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }
}
