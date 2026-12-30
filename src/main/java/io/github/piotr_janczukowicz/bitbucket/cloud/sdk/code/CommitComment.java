package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCommitsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketUpdateCommitCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketUpdateCommitCommentPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentContent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentInline;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * A comment on a {@link Commit} or on one of its lines, identified by its id. The object is immutable, and
 * {@link #response()} gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class CommitComment {

    private final Commit commit;
    private final long id;
    private final BitbucketCommitComment response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param commit the commit the comment is on
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public CommitComment(final Commit commit, final BitbucketCommitComment response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.commit = requireNonNull(commit, "commit");
        this.response = response;
    }

    /**
     * Returns the commit the comment is on.
     *
     * @return the commit
     */
    public Commit commit() {
        return commit;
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
        return Optional.ofNullable(response.content()).map(BitbucketCommitCommentContent::raw);
    }

    /**
     * Returns the user who wrote the comment, as a handle.
     *
     * @return the author, or empty when Bitbucket names none
     */
    public Optional<User> author() {
        return Handles.user(Internals.sdk(commit.repository()), response.user());
    }

    /**
     * Returns the file the comment is on.
     *
     * @return the path, or empty for a comment on the commit as a whole
     */
    public Optional<String> path() {
        return Optional.ofNullable(response.inline()).map(BitbucketCommitCommentInline::path);
    }

    /**
     * Returns the line the comment is on, in the new version of the file. For a comment on several lines it is the last
     * one.
     *
     * @return the line, or empty for a comment on a removed line, on a whole file or on the commit
     */
    public OptionalInt line() {
        final BitbucketCommitCommentInline inline = response.inline();
        final Integer line = inline == null ? null : inline.to();
        return line == null ? OptionalInt.empty() : OptionalInt.of(line);
    }

    /**
     * Returns whether Bitbucket marks the comment as deleted.
     *
     * @return {@code true} only when Bitbucket says it is deleted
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
     * Replaces the text ({@code PUT /repositories/{workspace}/{repo_slug}/commit/{commit}/comments/{comment_id}}). This
     * object is not changed.
     *
     * @param body the new text, as Markdown
     * @return the comment as Bitbucket returned it
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public CommitComment update(final String body) throws IOException {
        final BitbucketUpdateCommitCommentPayload payload = BitbucketUpdateCommitCommentPayloadBuilder.builder()
                .content(BitbucketCommitCommentContentBuilder.builder()
                        .raw(requireNotBlank(body, "body"))
                        .build())
                .build();
        final Repository repository = commit.repository();
        final BitbucketCommitComment updated = commits()
                .updateCommitComment(repository.workspace().slug(), repository.id(), commit.sha(), id, payload);
        return new CommitComment(commit, updated);
    }

    /**
     * Replies to the comment ({@code POST /repositories/{workspace}/{repo_slug}/commit/{commit}/comments}).
     *
     * @param body the reply, as Markdown
     * @return the reply
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public CommitComment reply(final String body) throws IOException {
        return commit.createComment(Commit.payload(body)
                .parent(BitbucketCommitCommentBuilder.builder().id(id).build())
                .build());
    }

    /**
     * Deletes the comment ({@code DELETE /repositories/{workspace}/{repo_slug}/commit/{commit}/comments/{comment_id}}).
     * Bitbucket keeps a comment that has visible replies and only blanks its text, so {@link #refresh()} still finds it
     * then.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        final Repository repository = commit.repository();
        commits().deleteCommitComment(repository.workspace().slug(), repository.id(), commit.sha(), id);
    }

    /**
     * Loads the comment again ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/comments/{comment_id}}). This object is not changed.
     *
     * @return the comment as Bitbucket holds it now
     * @throws IllegalStateException if the comment is gone
     * @throws IOException if the transport fails
     */
    public CommitComment refresh() throws IOException {
        return requirePresent(commit.comment(id), "Commit comment " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketCommitComment response() {
        return response;
    }

    private BitbucketCommitsApi commits() {
        return Internals.bitbucket(commit.repository()).commits();
    }

    private static long idOf(final BitbucketCommitComment response) {
        final Long id = response.id();
        if (id == null) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }
}
