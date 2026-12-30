package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * What the objects for Bitbucket's variables share when they come from a list: which entries can be wrapped, and how
 * one variable is found among them.
 */
public final class ListedVariables {

    private ListedVariables() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Returns whether an entry names what a variable object needs.
     *
     * @param uuid the UUID of the entry, or {@code null} when it has none
     * @param key the key of the entry, or {@code null} when it has none
     * @return {@code true} when neither is {@code null} or blank
     */
    public static boolean isNamed(final @Nullable String uuid, final @Nullable String key) {
        return uuid != null && !uuid.isBlank() && key != null && !key.isBlank();
    }

    /**
     * Finds the first object of a list with an identity, such as a key or a UUID. The identity is compared exactly,
     * with its case. The list is read only as far as the match.
     *
     * @param listed the list
     * @param identity reads the identity of an object
     * @param wanted the identity that is looked for
     * @param <T> the type of the objects
     * @return the object, or empty when the list has none with that identity
     * @throws IOException if a page of the list cannot be loaded
     */
    @SuppressWarnings("PMD.PreserveStackTrace")
    public static <T> Optional<T> find(final Stream<T> listed, final Function<T, String> identity, final String wanted)
            throws IOException {
        try {
            return listed.filter(item -> wanted.equals(identity.apply(item))).findFirst();
        } catch (final UncheckedIOException e) {
            throw e.getCause();
        }
    }
}
