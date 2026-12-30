package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequestStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.Pipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * A pull request waiting in a {@link MergeQueue}, identified by the id of the pull request. The object is immutable: it
 * keeps the state of the moment it was loaded, so call {@link #refresh()} to load the entry again. {@link #response()}
 * gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class MergeQueueEntry {

    private final MergeQueue mergeQueue;
    private final long pullRequestId;
    private final BitbucketMergeQueuePullRequest response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param mergeQueue the queue the entry is in
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no pull request id
     */
    public MergeQueueEntry(final MergeQueue mergeQueue, final BitbucketMergeQueuePullRequest response) {
        this.pullRequestId = idOf(requireNonNull(response, "response"));
        this.mergeQueue = requireNonNull(mergeQueue, "mergeQueue");
        this.response = response;
    }

    /**
     * Returns the queue the entry is in.
     *
     * @return the queue
     */
    public MergeQueue mergeQueue() {
        return mergeQueue;
    }

    /**
     * Returns the id of the pull request.
     *
     * @return the id
     */
    public long pullRequestId() {
        return pullRequestId;
    }

    /**
     * Loads the pull request ({@code GET /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}).
     *
     * @return the pull request
     * @throws IllegalStateException if the pull request is gone
     * @throws IOException if the transport fails
     */
    public PullRequest requestPullRequest() throws IOException {
        return requirePresent(mergeQueue.repository().pullRequest(pullRequestId), "Pull request " + pullRequestId);
    }

    /**
     * Returns what the queue is doing with the pull request.
     *
     * @return the status, or empty when Bitbucket gives none
     */
    public Optional<BitbucketMergeQueuePullRequestStatus> status() {
        return Optional.ofNullable(response.status());
    }

    /**
     * Returns the position in the queue, which Bitbucket calls the rank. The first entry has position 1.
     *
     * @return the position, or empty when Bitbucket gives none
     */
    public OptionalInt position() {
        final Integer rank = response.rank();
        return rank == null ? OptionalInt.empty() : OptionalInt.of(rank);
    }

    /**
     * Returns the time the pull request joined the queue.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> queuedAt() {
        return Optional.ofNullable(response.queuedOn());
    }

    /**
     * Returns the time of the last activity on the entry.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> lastActivityAt() {
        return Optional.ofNullable(response.lastActivityOn());
    }

    /**
     * Returns the pipeline of the entry, as Bitbucket describes it here, which can leave out fields;
     * {@link Pipeline#refresh()} loads all of them.
     *
     * @return the pipeline, or empty when Bitbucket names no pipeline with a UUID
     */
    public Optional<Pipeline> pipeline() {
        return Optional.ofNullable(response.pipeline())
                .filter(MergeQueueEntry::isIdentified)
                .map(identified -> new Pipeline(mergeQueue.repository(), identified));
    }

    /**
     * Takes the pull request out of the queue ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/merge-queues/{merge_queue_uuid}/queue/{pullrequest_id}}). Bitbucket only
     * accepts the request, so the pull request can still be in the queue when this returns.
     *
     * @throws IOException if the transport fails
     */
    public void remove() throws IOException {
        final Repository repository = mergeQueue.repository();
        Internals.bitbucket(repository)
                .mergeQueues()
                .removePullRequestFromMergeQueue(
                        repository.workspace().slug(), repository.id(), mergeQueue.id(), pullRequestId);
    }

    /**
     * Loads the entry again ({@code GET
     * /repositories/{workspace}/{repo_slug}/merge-queues/{merge_queue_uuid}/queue/{pullrequest_id}}). This object is
     * not changed.
     *
     * @return the entry as Bitbucket holds it now
     * @throws IllegalStateException if the pull request is no longer in the queue
     * @throws IOException if the transport fails
     */
    public MergeQueueEntry refresh() throws IOException {
        return requirePresent(mergeQueue.entry(pullRequestId), "Merge queue entry " + pullRequestId);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketMergeQueuePullRequest response() {
        return response;
    }

    private static long idOf(final BitbucketMergeQueuePullRequest response) {
        return MergeQueue.pullRequestIdOf(response)
                .orElseThrow(() -> new IllegalArgumentException("response has no pull request id"));
    }

    private static boolean isIdentified(final BitbucketPipeline pipeline) {
        final String uuid = pipeline.uuid();
        return uuid != null && !uuid.isBlank();
    }
}
