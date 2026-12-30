package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestTaskContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestTaskPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTask;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTaskState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestTaskContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestTaskPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestTaskPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestTaskState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A task of a {@link PullRequest}, identified by its id. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class PullRequestTask {

    private final PullRequest pullRequest;
    private final long id;
    private final BitbucketPullRequestCommentTask response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param pullRequest the pull request the task belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public PullRequestTask(final PullRequest pullRequest, final BitbucketPullRequestCommentTask response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.pullRequest = requireNonNull(pullRequest, "pullRequest");
        this.response = response;
    }

    /**
     * Returns the pull request the task belongs to.
     *
     * @return the pull request
     */
    public PullRequest pullRequest() {
        return pullRequest;
    }

    /**
     * Returns the task id.
     *
     * @return the id
     */
    public long id() {
        return id;
    }

    /**
     * Returns the text as it was written.
     *
     * @return the Markdown text, or empty when Bitbucket gives none
     */
    public Optional<String> text() {
        return Optional.ofNullable(response.content().raw());
    }

    /**
     * Returns whether the task is done.
     *
     * @return {@code true} only when Bitbucket says it is resolved
     */
    public boolean isResolved() {
        return response.state() == BitbucketPullRequestCommentTaskState.RESOLVED;
    }

    /**
     * Returns the user who created the task, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when Bitbucket names none
     */
    public Optional<User> creator() {
        return Handles.user(Internals.sdk(pullRequest.repository()), response.creator());
    }

    /**
     * Returns the user who resolved the task, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when Bitbucket names none
     */
    public Optional<User> resolvedBy() {
        return Handles.user(Internals.sdk(pullRequest.repository()), response.resolvedBy());
    }

    /**
     * Returns the time the task was resolved.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> resolvedAt() {
        return Optional.ofNullable(response.resolvedOn());
    }

    /**
     * Returns the time the task was created.
     *
     * @return the creation time
     */
    public Instant createdAt() {
        return response.createdOn();
    }

    /**
     * Returns the time the task was last changed.
     *
     * @return the time of the last change
     */
    public Instant updatedAt() {
        return response.updatedOn();
    }

    /**
     * Replaces the text ({@code PUT
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks/{task_id}}). This object is not
     * changed.
     *
     * @param text the new text, as Markdown
     * @return the task as Bitbucket returned it
     * @throws NullPointerException if {@code text} is {@code null}
     * @throws IllegalArgumentException if {@code text} is blank
     * @throws IOException if the transport fails
     */
    public PullRequestTask update(final String text) throws IOException {
        return apply(BitbucketUpdatePullRequestTaskPayloadBuilder.builder()
                .content(BitbucketUpdatePullRequestTaskContentBuilder.builder()
                        .raw(requireNotBlank(text, "text"))
                        .build())
                .build());
    }

    /**
     * Marks the task as done ({@code PUT
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks/{task_id}}). This object is not
     * changed.
     *
     * @return the task as Bitbucket returned it
     * @throws IOException if the transport fails
     */
    public PullRequestTask resolve() throws IOException {
        return apply(state(BitbucketUpdatePullRequestTaskState.RESOLVED));
    }

    /**
     * Marks the task as open again ({@code PUT
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks/{task_id}}). This object is not
     * changed.
     *
     * @return the task as Bitbucket returned it
     * @throws IOException if the transport fails
     */
    public PullRequestTask reopen() throws IOException {
        return apply(state(BitbucketUpdatePullRequestTaskState.UNRESOLVED));
    }

    /**
     * Deletes the task ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks/{task_id}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        pullRequests()
                .deletePullRequestTask(workspace(), pullRequest.repository().id(), pullRequest.id(), id);
    }

    /**
     * Loads the task again ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks/{task_id}}). This object is not
     * changed.
     *
     * @return the task as Bitbucket holds it now
     * @throws IllegalStateException if the task is gone
     * @throws IOException if the transport fails
     */
    public PullRequestTask refresh() throws IOException {
        return requirePresent(pullRequest.task(id), "Pull request task " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPullRequestCommentTask response() {
        return response;
    }

    static BitbucketCreatePullRequestTaskPayloadBuilder payload(final String text) {
        return BitbucketCreatePullRequestTaskPayloadBuilder.builder()
                .content(BitbucketCreatePullRequestTaskContentBuilder.builder()
                        .raw(requireNotBlank(text, "text"))
                        .build());
    }

    private static BitbucketUpdatePullRequestTaskPayload state(final BitbucketUpdatePullRequestTaskState state) {
        return BitbucketUpdatePullRequestTaskPayloadBuilder.builder()
                .state(state)
                .build();
    }

    private static long idOf(final BitbucketPullRequestCommentTask response) {
        final Long id = response.id();
        if (id == null) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }

    private PullRequestTask apply(final BitbucketUpdatePullRequestTaskPayload payload) throws IOException {
        final BitbucketPullRequestCommentTask updated = pullRequests()
                .updatePullRequestTask(workspace(), pullRequest.repository().id(), pullRequest.id(), id, payload);
        return new PullRequestTask(pullRequest, updated);
    }

    private String workspace() {
        return pullRequest.repository().workspace().slug();
    }

    private BitbucketPullRequestsApi pullRequests() {
        return Internals.bitbucket(pullRequest.repository()).pullRequests();
    }
}
