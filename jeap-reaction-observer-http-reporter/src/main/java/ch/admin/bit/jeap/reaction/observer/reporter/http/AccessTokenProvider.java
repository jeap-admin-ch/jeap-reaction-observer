package ch.admin.bit.jeap.reaction.observer.reporter.http;

/**
 * The access token the reports are sent with.
 */
interface AccessTokenProvider {

    /**
     * @return a valid access token, from the cache or fetched from the token endpoint
     * @throws RuntimeException if no token can be fetched
     */
    String accessToken();

    /**
     * Forgets the cached token, so that the next {@link #accessToken()} fetches a new one: the Reaction Observer
     * Service did not accept it.
     */
    void invalidate();

    /**
     * Releases the client of the token endpoint, once, at shutdown after the last attempt.
     */
    default void close() {
    }
}
