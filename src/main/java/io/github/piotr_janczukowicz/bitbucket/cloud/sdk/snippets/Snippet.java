package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.emptyIfGone;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippet;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketCreateSnippetCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketCreateSnippetCommentPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketSnippetsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A snippet of a {@link Workspace}, identified by its id. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 *
 * <p>A snippet that {@link #revision(String)} returns shows the files as they were at that revision:
 * {@link #downloadFile(String, OutputStream)} and {@link #refresh()} stay on it. Only the files have revisions, so
 * everything else is as it is now, and {@link #update()}, {@link #delete()}, the comments and watching act on the
 * snippet itself.
 *
 * <p>A snippet is a Git repository, so a file pushed with Git can be in folders. {@code downloadFile} and
 * {@link SnippetUpdate#deleteFile(String)} take such a path, while a {@link SnippetDraft} and a {@link SnippetUpdate}
 * write only files without folders.
 */
public final class Snippet {

    private final Workspace workspace;
    private final String id;
    private final @Nullable String revision;
    private final BitbucketSnippet response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param workspace the workspace the snippet belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public Snippet(final Workspace workspace, final BitbucketSnippet response) {
        this(workspace, idOf(requireNonNull(response, "response")), null, response);
    }

    private Snippet(
            final Workspace workspace,
            final String id,
            final @Nullable String revision,
            final BitbucketSnippet response) {
        this.workspace = requireNonNull(workspace, "workspace");
        this.id = id;
        this.revision = revision;
        this.response = response;
    }

    /**
     * Returns the workspace the snippet belongs to.
     *
     * @return the workspace
     */
    public Workspace workspace() {
        return workspace;
    }

    /**
     * Returns the snippet id.
     *
     * @return the id
     */
    public String id() {
        return id;
    }

    /**
     * Returns the title.
     *
     * @return the title, or empty when Bitbucket gives none
     */
    public Optional<String> title() {
        return Optional.ofNullable(response.title());
    }

    /**
     * Returns whether the snippet is private. A snippet that is not private can be read by everyone.
     *
     * @return {@code true} only when Bitbucket says the snippet is private
     */
    public boolean isPrivate() {
        return Boolean.TRUE.equals(response.isPrivate());
    }

    /**
     * Returns the user who created the snippet, as a handle.
     *
     * @return the author, or empty when Bitbucket names none, as for a listed snippet
     */
    public Optional<User> author() {
        return Handles.user(Internals.sdk(workspace), response.creator());
    }

    /**
     * Returns the time the snippet was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the snippet was last changed.
     *
     * @return the time of the last change, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Returns the files of the snippet, by name. {@link #downloadFile(String, OutputStream)} reads one.
     *
     * @return an unmodifiable map of the files; empty when Bitbucket names none, as for a listed snippet
     */
    public Map<String, BitbucketSnippetFile> files() {
        return Optional.ofNullable(response.files()).orElseGet(Map::of);
    }

    /**
     * Writes the content of a file to a stream ({@code GET /snippets/{workspace}/{encoded_id}/files/{path}}), in its
     * newest version. On a snippet that {@link #revision(String)} returned it is the file of that revision ({@code GET
     * /snippets/{workspace}/{encoded_id}/{node_id}/files/{path}}). The stream is not closed. A file that does not exist
     * makes the call throw. The name is the one the file has in the revision that is read; another revision can have
     * other names.
     *
     * @param name the name of the file, with its folders if it is in any
     * @param out the stream to write the content to
     * @return the number of bytes written
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank or has a {@code .}, {@code ..} or empty segment
     * @throws IOException if the transport fails
     */
    public long downloadFile(final String name, final OutputStream out) throws IOException {
        requireNotBlank(name, "name");
        requireNonNull(out, "out");
        return revision == null
                ? snippets().getSnippetRawFileAtHead(workspace.slug(), id, name, out)
                : snippets().getSnippetRawFileAtRevision(workspace.slug(), id, revision, name, out);
    }

    /**
     * Writes the content that a file had at a revision to a stream ({@code GET
     * /snippets/{workspace}/{encoded_id}/{node_id}/files/{path}}). The stream is not closed. A file that does not exist
     * makes the call throw. The name is the one the file had in that revision; a revision can have other names.
     *
     * @param name the name of the file, with its folders if it is in any
     * @param ref the hash of the revision, which may be abbreviated
     * @param out the stream to write the content to
     * @return the number of bytes written
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code name} or {@code ref} is blank, or {@code name} has a {@code .},
     *     {@code ..} or empty segment
     * @throws IOException if the transport fails
     */
    public long downloadFile(final String name, final String ref, final OutputStream out) throws IOException {
        requireNotBlank(name, "name");
        requireNotBlank(ref, "ref");
        requireNonNull(out, "out");
        return snippets().getSnippetRawFileAtRevision(workspace.slug(), id, ref, name, out);
    }

    /**
     * Lists the commits of the snippet ({@code GET /snippets/{workspace}/{encoded_id}/commits}). An entry without a
     * hash is left out. The stream is lazy and can be used once.
     *
     * @return the commits
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<SnippetCommit> commits() throws IOException {
        return snippets().listSnippetChanges(workspace.slug(), id).stream()
                .filter(listed -> listed.hash() != null)
                .map(listed -> new SnippetCommit(this, listed));
    }

    /**
     * Loads one commit of the snippet ({@code GET /snippets/{workspace}/{encoded_id}/commits/{revision}}).
     *
     * @param sha the hash of the commit, which may be abbreviated
     * @return the commit, or empty when Bitbucket answers HTTP 404 or 410
     * @throws NullPointerException if {@code sha} is {@code null}
     * @throws IllegalArgumentException if {@code sha} is blank
     * @throws IOException if the transport fails
     */
    public Optional<SnippetCommit> commit(final String sha) throws IOException {
        requireNotBlank(sha, "sha");
        return emptyIfGone(() -> snippets().getPreviousSnippetChange(workspace.slug(), id, sha))
                .map(found -> new SnippetCommit(this, found));
    }

    /**
     * Loads the snippet with the files it had at a revision ({@code GET /snippets/{workspace}/{encoded_id}/{node_id}}).
     * Everything but the files is as it is now.
     *
     * @param sha the hash of the revision, which may be abbreviated
     * @return the snippet at the revision, or empty when Bitbucket answers HTTP 404 or 410
     * @throws NullPointerException if {@code sha} is {@code null}
     * @throws IllegalArgumentException if {@code sha} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Snippet> revision(final String sha) throws IOException {
        requireNotBlank(sha, "sha");
        return emptyIfGone(() -> snippets().getPreviousRevisionOfSnippet(workspace.slug(), id, sha))
                .map(found -> new Snippet(workspace, idOf(found), sha, found));
    }

    /**
     * Makes the authenticated user watch the snippet ({@code PUT /snippets/{workspace}/{encoded_id}/watch}).
     *
     * @throws IOException if the transport fails
     */
    public void watch() throws IOException {
        snippets().watchSnippet(workspace.slug(), id);
    }

    /**
     * Stops the authenticated user watching the snippet ({@code DELETE /snippets/{workspace}/{encoded_id}/watch}).
     *
     * @throws IOException if the transport fails
     */
    public void unwatch() throws IOException {
        snippets().stopWatchingSnippet(workspace.slug(), id);
    }

    /**
     * Returns whether the authenticated user watches the snippet ({@code GET
     * /snippets/{workspace}/{encoded_id}/watch}).
     *
     * @return {@code false} when the authenticated user does not watch the snippet, and also when the snippet does not
     *     exist, because Bitbucket answers HTTP 404 for both
     * @throws IOException if the transport fails
     */
    public boolean isWatched() throws IOException {
        return snippets().isWatchingSnippet(workspace.slug(), id);
    }

    /**
     * Lists the comments on the snippet ({@code GET /snippets/{workspace}/{encoded_id}/comments}). An entry without an
     * id is left out. The stream is lazy and can be used once.
     *
     * @return the comments
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<SnippetComment> comments() throws IOException {
        return snippets().listSnippetComments(workspace.slug(), id).stream()
                .filter(listed -> listed.id() != null)
                .map(listed -> new SnippetComment(this, listed));
    }

    /**
     * Loads one comment ({@code GET /snippets/{workspace}/{encoded_id}/comments/{comment_id}}).
     *
     * @param id the comment id
     * @return the comment, or empty when Bitbucket answers HTTP 404 or 410
     * @throws IOException if the transport fails
     */
    public Optional<SnippetComment> comment(final long id) throws IOException {
        return emptyIfGone(() -> snippets().getSnippetComment(workspace.slug(), this.id, id))
                .map(found -> new SnippetComment(this, found));
    }

    /**
     * Comments on the snippet ({@code POST /snippets/{workspace}/{encoded_id}/comments}).
     *
     * @param body the comment, as Markdown
     * @return the new comment
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public SnippetComment comment(final String body) throws IOException {
        return createComment(payload(body).build());
    }

    /**
     * Starts a change of the snippet. Nothing is sent until {@link SnippetUpdate#send()}.
     *
     * @return the update
     */
    public SnippetUpdate update() {
        return new SnippetUpdate(this);
    }

    /**
     * Deletes the whole snippet ({@code DELETE /snippets/{workspace}/{encoded_id}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        snippets().deleteSnippet(workspace.slug(), id);
    }

    /**
     * Loads the snippet again ({@code GET /snippets/{workspace}/{encoded_id}}), or the same revision of it when this
     * object is one ({@code GET /snippets/{workspace}/{encoded_id}/{node_id}}). This object is not changed.
     *
     * @return the snippet as Bitbucket holds it now
     * @throws IllegalStateException if the snippet is gone
     * @throws IOException if the transport fails
     */
    public Snippet refresh() throws IOException {
        return requirePresent(revision == null ? workspace.snippet(id) : revision(revision), "Snippet " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketSnippet response() {
        return response;
    }

    SnippetComment createComment(final BitbucketCreateSnippetCommentPayload payload) throws IOException {
        return new SnippetComment(this, snippets().createSnippetComment(workspace.slug(), id, payload));
    }

    static BitbucketCreateSnippetCommentPayloadBuilder payload(final String body) {
        return BitbucketCreateSnippetCommentPayloadBuilder.builder()
                .content(BitbucketSnippetCommentContentBuilder.builder()
                        .raw(requireNotBlank(body, "body"))
                        .build());
    }

    private BitbucketSnippetsApi snippets() {
        return Internals.bitbucket(Internals.sdk(workspace)).snippets();
    }

    private static String idOf(final BitbucketSnippet response) {
        final String id = response.id();
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }
}
