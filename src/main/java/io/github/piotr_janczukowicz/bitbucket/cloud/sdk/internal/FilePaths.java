package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireFilePath;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

/** The names under which files are written and deleted. */
public final class FilePaths {

    private FilePaths() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Returns a file path without its leading slash.
     *
     * @param path the path, with or without one leading slash
     * @param argument the name of the argument, used in the exception message
     * @return the path without the slash
     * @throws NullPointerException if {@code path} is {@code null}
     * @throws IllegalArgumentException if {@code path} is blank, has a control character, or has a {@code .},
     *     {@code ..} or empty segment
     */
    public static String relative(final String path, final String argument) {
        requireNonNull(path, argument);
        return requireFilePath(path.startsWith("/") ? path.substring(1) : path, argument);
    }

    /**
     * Returns the path of a file to write, without its leading slash. A path with a double quote is refused, because a
     * multipart request cannot be relied on to store the file under that name.
     *
     * @param path the path, with or without one leading slash
     * @param argument the name of the argument, used in the exception message
     * @return the path without the slash
     * @throws NullPointerException if {@code path} is {@code null}
     * @throws IllegalArgumentException if {@link #relative} refuses the path, or it has a double quote or ends in a
     *     blank file name
     */
    public static String written(final String path, final String argument) {
        final String relative = relative(path, argument);
        if (relative.indexOf('"') >= 0) {
            throw new IllegalArgumentException(argument + " must not have a double quote: " + path);
        }
        if (fileName(relative).isBlank()) {
            throw new IllegalArgumentException(argument + " names no file: " + path);
        }
        return relative;
    }

    /**
     * Returns the last segment of a path.
     *
     * @param path the path
     * @return the file name
     */
    public static String fileName(final String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
