package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueue;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.mergequeues.BitbucketMergeQueuesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A merge queue of a {@link Repository}, identified by its UUID. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response.
 */
public final class MergeQueue {

    private final Repository repository;
    private final String id;
    private final BitbucketMergeQueue response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the queue belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public MergeQueue(final Repository repository, final BitbucketMergeQueue response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the queue belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the UUID.
     *
     * @return the UUID
     */
    public String id() {
        return id;
    }

    /**
     * Returns the name.
     *
     * @return the name, or empty when Bitbucket gives an empty one
     */
    public Optional<String> name() {
        return Optional.of(response.name()).filter(name -> !name.isBlank());
    }

    /**
     * Returns the state of the queue, as Bitbucket writes it. Its known states are {@code ACTIVE}, {@code DRAINING},
     * {@code INACTIVE} and {@code UNKNOWN}.
     *
     * @return the state, or empty when Bitbucket gives an empty one
     */
    public Optional<String> status() {
        return Optional.of(response.state()).filter(state -> !state.isBlank());
    }

    /**
     * Lists the pull requests in the queue ({@code GET
     * /repositories/{workspace}/{repo_slug}/merge-queues/{merge_queue_uuid}/queue}). An entry without a pull request id
     * is left out. The stream is lazy and can be used once.
     *
     * @return the entries
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<MergeQueueEntry> entries() throws IOException {
        return queues().listMergeQueuePullRequests(repository.workspace().slug(), repository.id(), id).stream()
                .filter(entry -> pullRequestIdOf(entry).isPresent())
                .map(entry -> new MergeQueueEntry(this, entry));
    }

    /**
     * Loads the entry of a pull request ({@code GET
     * /repositories/{workspace}/{repo_slug}/merge-queues/{merge_queue_uuid}/queue/{pullrequest_id}}).
     *
     * @param pullRequestId the id of the pull request
     * @return the entry, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<MergeQueueEntry> entry(final long pullRequestId) throws IOException {
        return queues().getMergeQueuePullRequest(repository.workspace().slug(), repository.id(), id, pullRequestId)
                .map(found -> new MergeQueueEntry(this, found));
    }

    /**
     * Loads the queue again ({@code GET /repositories/{workspace}/{repo_slug}/merge-queues/{merge_queue_uuid}}). This
     * object is not changed.
     *
     * @return the queue as Bitbucket holds it now
     * @throws IllegalStateException if the queue is gone
     * @throws IOException if the transport fails
     */
    public MergeQueue refresh() throws IOException {
        return requirePresent(repository.mergeQueue(id), "Merge queue " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketMergeQueue response() {
        return response;
    }

    static Optional<Long> pullRequestIdOf(final BitbucketMergeQueuePullRequest entry) {
        return Optional.ofNullable(entry.pullrequest()).map(BitbucketPullRequest::id);
    }

    private BitbucketMergeQueuesApi queues() {
        return Internals.bitbucket(repository).mergeQueues();
    }

    private static String idOf(final BitbucketMergeQueue response) {
        if (response.uuid().isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return response.uuid();
    }
}
