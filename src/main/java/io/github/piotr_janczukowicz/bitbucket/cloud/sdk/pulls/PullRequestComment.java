package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommentResolution;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentContent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentInline;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestCommentPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestCommentPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * A comment on a {@link PullRequest}, on one of the lines it changes, or in reply to another comment, identified by its
 * id. The object is immutable, and {@link #response()} gives Bitbucket's complete response for every field the
 * accessors here do not cover.
 */
public final class PullRequestComment {

    private final PullRequest pullRequest;
    private final long id;
    private final BitbucketPullRequestComment response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param pullRequest the pull request the comment is on
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public PullRequestComment(final PullRequest pullRequest, final BitbucketPullRequestComment response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.pullRequest = requireNonNull(pullRequest, "pullRequest");
        this.response = response;
    }

    /**
     * Returns the pull request the comment is on.
     *
     * @return the pull request
     */
    public PullRequest pullRequest() {
        return pullRequest;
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
        return Optional.ofNullable(response.content()).map(BitbucketPullRequestCommentContent::raw);
    }

    /**
     * Returns the user who wrote the comment, as a handle; call {@link User#find()} to load it.
     *
     * @return the author, or empty when Bitbucket names none
     */
    public Optional<User> author() {
        return Handles.user(Internals.sdk(pullRequest.repository()), response.user());
    }

    /**
     * Returns the file the comment is on.
     *
     * @return the path, or empty for a comment on the pull request as a whole
     */
    public Optional<String> path() {
        return Optional.ofNullable(response.inline()).map(BitbucketPullRequestCommentInline::path);
    }

    /**
     * Returns the line the comment is on, in the new version of the file. For a comment on several lines it is the last
     * one.
     *
     * @return the line, or empty for a comment on a removed line, on a whole file or on the pull request
     */
    public OptionalInt line() {
        final BitbucketPullRequestCommentInline inline = response.inline();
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
     * Returns whether the thread that the comment starts is resolved. A reply is not resolved on its own.
     *
     * @return {@code true} only when Bitbucket sends a resolution
     */
    public boolean isResolved() {
        return response.resolution() != null;
    }

    /**
     * Returns the user who resolved the thread, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when the comment is not resolved or Bitbucket names none
     */
    public Optional<User> resolvedBy() {
        return Optional.ofNullable(response.resolution())
                .map(BitbucketCommentResolution::user)
                .flatMap(user -> Handles.user(Internals.sdk(pullRequest.repository()), user));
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
     * Replaces the text ({@code PUT
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments/{comment_id}}). This object is not
     * changed.
     *
     * @param body the new text, as Markdown
     * @return the comment as Bitbucket returned it
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public PullRequestComment update(final String body) throws IOException {
        final BitbucketUpdatePullRequestCommentPayload payload =
                BitbucketUpdatePullRequestCommentPayloadBuilder.builder()
                        .content(content(body))
                        .build();
        final BitbucketPullRequestComment updated = pullRequests()
                .updatePullRequestComment(workspace(), pullRequest.repository().id(), pullRequest.id(), id, payload);
        return new PullRequestComment(pullRequest, updated);
    }

    /**
     * Replies to the comment ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments}).
     *
     * @param body the reply, as Markdown
     * @return the reply
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public PullRequestComment reply(final String body) throws IOException {
        return pullRequest.createComment(payload(body).parent(reference()).build());
    }

    /**
     * Adds a task that Bitbucket shows below the comment ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks}).
     *
     * @param text what is to be done, as Markdown
     * @return the new task
     * @throws NullPointerException if {@code text} is {@code null}
     * @throws IllegalArgumentException if {@code text} is blank
     * @throws IOException if the transport fails
     */
    public PullRequestTask addTask(final String text) throws IOException {
        return pullRequest.createTask(
                PullRequestTask.payload(text).comment(reference()).build());
    }

    /**
     * Resolves the thread that the comment starts ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments/{comment_id}/resolve}), then loads
     * the comment again as {@link #refresh()} does. If only the loading fails, the thread is already resolved. This
     * object is not changed. Bitbucket refuses the call for a reply and for a thread that is already resolved, so it
     * throws then.
     *
     * @return the comment as Bitbucket holds it now
     * @throws IllegalStateException if the comment is gone when it is loaded again
     * @throws IOException if the transport fails
     */
    public PullRequestComment resolve() throws IOException {
        pullRequests()
                .resolveCommentThread(workspace(), pullRequest.repository().id(), pullRequest.id(), id);
        return refresh();
    }

    /**
     * Reopens the resolved thread that the comment starts ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments/{comment_id}/resolve}), then loads
     * the comment again as {@link #refresh()} does. If only the loading fails, the thread is already open. This object
     * is not changed. Bitbucket refuses the call for a reply and for a thread that is not resolved, so it throws then.
     *
     * @return the comment as Bitbucket holds it now
     * @throws IllegalStateException if the comment is gone when it is loaded again
     * @throws IOException if the transport fails
     */
    public PullRequestComment reopen() throws IOException {
        pullRequests().reopenCommentThread(workspace(), pullRequest.repository().id(), pullRequest.id(), id);
        return refresh();
    }

    /**
     * Deletes the comment ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments/{comment_id}}). Bitbucket can still
     * return a deleted comment, marked so that {@link #isDeleted()} is {@code true}.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        pullRequests()
                .deletePullRequestComment(workspace(), pullRequest.repository().id(), pullRequest.id(), id);
    }

    /**
     * Loads the comment again ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments/{comment_id}}). This object is not
     * changed.
     *
     * @return the comment as Bitbucket holds it now
     * @throws IllegalStateException if the comment is gone
     * @throws IOException if the transport fails
     */
    public PullRequestComment refresh() throws IOException {
        return requirePresent(pullRequest.comment(id), "Pull request comment " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPullRequestComment response() {
        return response;
    }

    static BitbucketCreatePullRequestCommentPayloadBuilder payload(final String body) {
        return BitbucketCreatePullRequestCommentPayloadBuilder.builder().content(content(body));
    }

    private static BitbucketPullRequestCommentContent content(final String body) {
        return BitbucketPullRequestCommentContentBuilder.builder()
                .raw(requireNotBlank(body, "body"))
                .build();
    }

    private static long idOf(final BitbucketPullRequestComment response) {
        final Long id = response.id();
        if (id == null) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }

    private BitbucketPullRequestComment reference() {
        return BitbucketPullRequestCommentBuilder.builder().id(id).build();
    }

    private String workspace() {
        return pullRequest.repository().workspace().slug();
    }

    private BitbucketPullRequestsApi pullRequests() {
        return Internals.bitbucket(pullRequest.repository()).pullRequests();
    }
}
