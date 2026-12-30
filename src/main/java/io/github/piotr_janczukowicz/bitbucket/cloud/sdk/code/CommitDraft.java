package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;
import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.FilePaths;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * Collects the files a new commit writes and deletes on a branch, and makes the commit in one request. Every other file
 * is carried over from the parent commit. Nothing is sent until {@link #send()}.
 *
 * <p>A path is taken from the root of the repository, with or without one leading slash, and may be any file name,
 * including {@code message}, {@code author} or {@code branch}. When a path is given more than once, the last call for
 * it counts. A file whose path has a double quote can be deleted but not written.
 */
public final class CommitDraft {

    private static final String MEDIA_TYPE = "application/octet-stream";

    static {
        Internals.registerCommitDraftFactory(CommitDraft::new);
    }

    private final Repository repository;
    private final String branch;
    private final String message;
    // By field name, in the order first given; an empty content marks a deletion.
    private final Map<String, Optional<byte[]>> changes = new LinkedHashMap<>();
    private @Nullable String author;
    private @Nullable String parent;

    CommitDraft(final Repository repository, final String branch, final String message) {
        this.repository = requireNonNull(repository, "repository");
        this.branch = requireNotBlank(branch, "branch");
        this.message = requireNotBlank(message, "message");
    }

    /**
     * Writes a file, creating it or replacing its content. The content is copied. The file becomes a regular one, also
     * when it replaces an executable file or a symbolic link. A path with a double quote is refused, because the
     * request cannot be relied on to store the file under that name.
     *
     * @param path the path of the file
     * @param content the content of the file
     * @return this draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code path} is blank, has a control character or a double quote, has a
     *     {@code .}, {@code ..} or empty segment, as {@code docs/} has, or ends in a blank file name
     */
    public CommitDraft writeFile(final String path, final byte[] content) {
        requireNonNull(content, "content");
        return written(path, content.clone());
    }

    /**
     * Writes a text file, encoded as UTF-8, as {@link #writeFile(String, byte[])} does.
     *
     * @param path the path of the file
     * @param content the content of the file
     * @return this draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code path} is blank, has a control character or a double quote, has a
     *     {@code .}, {@code ..} or empty segment, as {@code docs/} has, or ends in a blank file name
     */
    public CommitDraft writeFile(final String path, final String content) {
        return written(path, requireNonNull(content, "content").getBytes(UTF_8));
    }

    /**
     * Deletes a file.
     *
     * @param path the path of the file
     * @return this draft
     * @throws NullPointerException if {@code path} is {@code null}
     * @throws IllegalArgumentException if {@code path} is blank, has a control character, or has a {@code .},
     *     {@code ..} or empty segment, as {@code docs/} has
     */
    public CommitDraft deleteFile(final String path) {
        changes.put(fieldName(FilePaths.relative(path, "path")), Optional.empty());
        return this;
    }

    /**
     * Sets the author of the commit. Without it Bitbucket takes the authenticated user.
     *
     * @param raw the author as the commit records it, such as {@code Ada Lovelace <ada@example.com>}
     * @return this draft
     * @throws NullPointerException if {@code raw} is {@code null}
     * @throws IllegalArgumentException if {@code raw} is blank
     */
    public CommitDraft author(final String raw) {
        author = requireNotBlank(raw, "raw");
        return this;
    }

    /**
     * Sets the parent of the commit. On a branch that exists it must be the tip of the branch, so that {@link #send()}
     * fails when the branch has moved; a new branch starts at it. Without it the commit goes on the tip of the branch,
     * and a new branch starts at the tip of the default branch.
     *
     * @param hash the hash of the parent commit
     * @return this draft
     * @throws NullPointerException if {@code hash} is {@code null}
     * @throws IllegalArgumentException if {@code hash} is blank
     */
    public CommitDraft parent(final String hash) {
        parent = requireNotBlank(hash, "hash");
        return this;
    }

    /**
     * Makes the commit ({@code POST /repositories/{workspace}/{repo_slug}/src}). A branch that does not exist is
     * created. Bitbucket refuses a user without write access, and a parent that is not the tip of an existing branch,
     * so the call throws then.
     *
     * @throws IllegalStateException if no file was written or deleted
     * @throws IOException if the transport fails
     */
    public void send() throws IOException {
        if (changes.isEmpty()) {
            throw new IllegalStateException("CommitDraft has no file to write or delete");
        }
        Internals.bitbucket(repository)
                .source()
                .createCommitByUploadingFile(repository.workspace().slug(), repository.id(), form());
    }

    private MultipartFormData form() {
        final MultipartFormData.Builder form =
                MultipartFormData.builder().text("branch", branch).text("message", message);
        if (author != null) {
            form.text("author", author);
        }
        if (parent != null) {
            form.text("parents", parent);
        }
        changes.forEach((name, content) -> content.ifPresentOrElse(
                bytes -> form.file(name, FilePaths.fileName(name), MEDIA_TYPE, bytes), () -> form.text("files", name)));
        return form.build();
    }

    private CommitDraft written(final String path, final byte[] content) {
        changes.put(fieldName(FilePaths.written(path, "path")), Optional.of(content));
        return this;
    }

    // The leading slash keeps a file such as "message" apart from the field of the same name.
    private static String fieldName(final String relativePath) {
        return "/" + relativePath;
    }
}
