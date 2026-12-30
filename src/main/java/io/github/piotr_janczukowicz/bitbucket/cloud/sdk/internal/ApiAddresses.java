package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.net.URLDecoder;
import java.util.Arrays;
import java.util.List;

/** Reads what an address of Bitbucket's API names. */
public final class ApiAddresses {

    private static final String REPOSITORIES = "/repositories/";
    // What URLDecoder puts in place of bytes that are not valid UTF-8.
    private static final char MALFORMED = '\uFFFD';

    private ApiAddresses() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Returns the decoded path segments of an address, from {@code repositories} on. A query and a fragment are left
     * out.
     *
     * @param address the encoded address or path
     * @return the segments, or an empty list when the address has no {@code /repositories/} with something after it, or
     *     has a blank, {@code .} or {@code ..} segment, a malformed percent escape or a segment that is not valid UTF-8
     *     from there on
     * @throws NullPointerException if {@code address} is {@code null}
     */
    public static List<String> segments(final String address) {
        final String path = address.split("[?#]", 2)[0];
        final int start = path.indexOf(REPOSITORIES);
        if (start < 0) {
            return List.of();
        }
        final List<String> segments = decoded(path.substring(start + 1));
        return segments.stream().allMatch(ApiAddresses::isUsable) ? segments : List.of();
    }

    private static List<String> decoded(final String path) {
        try {
            return Arrays.stream(path.split("/", -1))
                    // A plus sign in a path is a plus sign, but URLDecoder reads it as a space.
                    .map(segment -> URLDecoder.decode(segment.replace("+", "%2B"), UTF_8))
                    .toList();
        } catch (final IllegalArgumentException malformedEscape) {
            return List.of();
        }
    }

    private static boolean isUsable(final String segment) {
        return !segment.isBlank() && !".".equals(segment) && !"..".equals(segment) && segment.indexOf(MALFORMED) < 0;
    }
}
