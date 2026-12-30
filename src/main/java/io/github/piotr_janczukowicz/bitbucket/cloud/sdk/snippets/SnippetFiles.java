package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.FilePaths;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** The files a draft or an update writes and deletes. */
final class SnippetFiles {

    private static final String MEDIA_TYPE = "application/octet-stream";
    private static final String NAME = "name";

    // By file name, in the order first given; an empty content marks a deletion.
    private final Map<String, Optional<byte[]>> changes;

    SnippetFiles() {
        changes = new LinkedHashMap<>();
    }

    void write(final String name, final byte[] content) {
        final byte[] copy = requireNonNull(content, "content").clone();
        final String written = FilePaths.written(name, NAME);
        if (name.indexOf('/') >= 0) {
            throw new IllegalArgumentException("name must not have a /: " + name);
        }
        add(written, Optional.of(copy));
    }

    void write(final String name, final String content) {
        write(name, requireNonNull(content, "content").getBytes(UTF_8));
    }

    void delete(final String name) {
        add(FilePaths.relative(name, NAME), Optional.empty());
    }

    boolean isEmpty() {
        return changes.isEmpty();
    }

    void addTo(final MultipartFormData.Builder form) {
        changes.forEach((name, content) -> content.ifPresentOrElse(
                bytes -> form.file("file", name, MEDIA_TYPE, bytes), () -> form.text("files", name)));
    }

    private void add(final String name, final Optional<byte[]> content) {
        if (changes.putIfAbsent(name, content) != null) {
            throw new IllegalArgumentException("file name is given twice: " + name);
        }
    }
}
