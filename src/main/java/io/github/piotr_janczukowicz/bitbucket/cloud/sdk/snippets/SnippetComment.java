package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentContent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketSnippetsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketUpdateSnippetCommentPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A comment on a {@link Snippet}, identified by its id. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class SnippetComment {

    private final Snippet snippet;
    private final long id;
    private final BitbucketSnippetComment response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param snippet the snippet the comment is on
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public SnippetComment(final Snippet snippet, final BitbucketSnippetComment response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.snippet = requireNonNull(snippet, "snippet");
        this.response = response;
    }

    /**
     * Returns the snippet the comment is on.
     *
     * @return the snippet
     */
    public Snippet snippet() {
        return snippet;
    }

    /**
     * Returns the comment id.
     *
     * @return the id
     */
    public long id() {
        return id;
    }

    /**
     * Returns the comment as it was written.
     *
     * @return the comment as Markdown, or empty when Bitbucket gives none
     */
    public Optional<String> body() {
        return Optional.ofNullable(response.content()).map(BitbucketSnippetCommentContent::raw);
    }

    /**
     * Returns the user who wrote the comment, as a handle.
     *
     * @return the author, or empty when Bitbucket names none
     */
    public Optional<User> author() {
        return Handles.user(Internals.sdk(snippet.workspace()), response.user());
    }

    /**
     * Returns whether the comment was deleted.
     *
     * @return {@code true} only when Bitbucket says the comment is deleted
     */
    public boolean isDeleted() {
        return Boolean.TRUE.equals(response.deleted());
    }

    /**
     * Returns the time the comment was written.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the comment was last changed.
     *
     * @return the time of the last change, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Replaces the text ({@code PUT /snippets/{workspace}/{encoded_id}/comments/{comment_id}}). This object is not
     * changed.
     *
     * @param body the new text, as Markdown
     * @return the comment as Bitbucket returned it
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public SnippetComment update(final String body) throws IOException {
        final BitbucketSnippetComment updated = snippets()
                .updateSnippetComment(
                        workspace(),
                        snippet.id(),
                        id,
                        BitbucketUpdateSnippetCommentPayloadBuilder.builder()
                                .content(BitbucketSnippetCommentContentBuilder.builder()
                                        .raw(requireNotBlank(body, "body"))
                                        .build())
                                .build());
        return new SnippetComment(snippet, updated);
    }

    /**
     * Replies to the comment ({@code POST /snippets/{workspace}/{encoded_id}/comments}).
     *
     * @param body the reply, as Markdown
     * @return the reply
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public SnippetComment reply(final String body) throws IOException {
        return snippet.createComment(Snippet.payload(body)
                .parent(BitbucketSnippetCommentBuilder.builder().id(id).build())
                .build());
    }

    /**
     * Deletes the comment ({@code DELETE /snippets/{workspace}/{encoded_id}/comments/{comment_id}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        snippets().deleteSnippetComment(workspace(), snippet.id(), id);
    }

    /**
     * Loads the comment again ({@code GET /snippets/{workspace}/{encoded_id}/comments/{comment_id}}). This object is
     * not changed.
     *
     * @return the comment as Bitbucket holds it now
     * @throws IllegalStateException if the comment is gone
     * @throws IOException if the transport fails
     */
    public SnippetComment refresh() throws IOException {
        return requirePresent(snippet.comment(id), "Snippet comment " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketSnippetComment response() {
        return response;
    }

    private String workspace() {
        return snippet.workspace().slug();
    }

    private BitbucketSnippetsApi snippets() {
        return Internals.bitbucket(Internals.sdk(snippet.workspace())).snippets();
    }

    private static long idOf(final BitbucketSnippetComment response) {
        final Long id = response.id();
        if (id == null) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }
}
