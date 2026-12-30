package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import java.io.IOException;
import java.util.Optional;

/** Refuses a reload of an object that Bitbucket no longer has. */
public final class Resources {

    private static final int GONE = 410;

    private Resources() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Returns the object a reload found, or refuses a reload of an object that Bitbucket no longer has.
     *
     * @param found the result of the lookup
     * @param description what was looked up, such as {@code "Access token 12"}; the message is this text followed by
     *     {@code " is gone"}
     * @param <T> the type of the object
     * @return the found object
     * @throws NullPointerException if {@code found} is {@code null}
     * @throws IllegalStateException if {@code found} is empty
     */
    public static <T> T requirePresent(final Optional<T> found, final String description) {
        return requireNonNull(found, "found").orElseThrow(() -> new IllegalStateException(description + " is gone"));
    }

    /**
     * Loads something that Bitbucket can answer HTTP 410 for. A lookup of the client is empty only for HTTP 404.
     *
     * @param loading the lookup
     * @param <T> what is looked up
     * @return what the lookup found, or empty when Bitbucket answers HTTP 410
     * @throws IOException if the transport fails
     */
    public static <T> Optional<T> emptyIfGone(final Loading<T> loading) throws IOException {
        try {
            return loading.load();
        } catch (final BitbucketApiException e) {
            if (e.statusCode() == GONE) {
                return Optional.empty();
            }
            throw e;
        }
    }

    /**
     * A lookup that sends a request.
     *
     * @param <T> what is looked up
     */
    @FunctionalInterface
    public interface Loading<T> {

        /**
         * Looks the thing up.
         *
         * @return the thing, or empty when it is not found
         * @throws IOException if the transport fails
         */
        Optional<T> load() throws IOException;
    }
}
