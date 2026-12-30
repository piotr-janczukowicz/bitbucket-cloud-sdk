package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.http.HttpHeaderNames.LOCATION;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketGetMergeTaskStatusForPullRequestResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ApiAddresses;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.http.HttpStatus;
import io.github.piotr_janczukowicz.http.client.HttpResult;
import io.github.piotr_janczukowicz.json.JsonDecodeException;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * A merge of a {@link PullRequest} that Bitbucket accepted. It is done, or it is pending because Bitbucket still works
 * on it or the pull request waits in a merge queue. The object is immutable: {@link #refresh()} returns a new one, and
 * nothing asks Bitbucket for the state until it is called.
 */
public final class Merge {

    private static final String TASK_STATUS = "task-status";
    private static final String UNREADABLE = "its answer cannot be read";
    private static final String READ_IT = "; read the pull request to see its state";
    // The slash that ends the path, before a query, a fragment or the end of the address.
    private static final Pattern ONE_TRAILING_SLASH = Pattern.compile("/(?=[?#]|$)");

    private final PullRequest requested;
    private final @Nullable String taskId;
    private final @Nullable PullRequest merged;

    private Merge(final PullRequest requested, final @Nullable String taskId, final @Nullable PullRequest merged) {
        this.requested = requested;
        this.taskId = taskId;
        this.merged = merged;
    }

    /**
     * Returns whether Bitbucket has not reported the merge as done. Bitbucket also reports an unknown or expired merge
     * task as pending, so this can stay {@code true} for good. Set a limit on how long to call {@link #refresh()}, and
     * then read the pull request itself with {@link PullRequest#refresh()}.
     *
     * @return {@code true} until the merge is done
     */
    public boolean isPending() {
        return merged == null;
    }

    /**
     * Returns the merged pull request.
     *
     * @return the pull request, or empty while the merge is pending
     */
    public Optional<PullRequest> pullRequest() {
        return Optional.ofNullable(merged);
    }

    /**
     * Asks Bitbucket once for the state of a pending merge ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/merge/task-status/{task_id}}). When the
     * merge is done but the answer leaves the pull request out, a second request loads it ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}). This object is not changed. A merge that
     * is done is returned as it is, without a request. When the second request fails or its answer cannot be read, the
     * merge is done all the same; call this method again to load the pull request.
     *
     * <p>Bitbucket answers HTTP 400 when the merge failed or the pull request left the merge queue without being
     * merged, but also for a task that does not belong to this pull request, and HTTP 409 when a branch changed during
     * the merge. Any other failure, such as HTTP 403 for a user who did not start the merge, does not tell whether the
     * merge failed. Read the pull request with {@link PullRequest#refresh()} to see whether it was merged.
     *
     * @return the merge in its current state
     * @throws IllegalStateException if Bitbucket answers HTTP 404 for the merge task or the pull request, or if its
     *     answer about the merge cannot be read; read the pull request then
     * @throws BitbucketApiException if the merge failed or Bitbucket refuses the request
     * @throws IOException if the transport fails
     */
    public Merge refresh() throws IOException {
        if (taskId == null) {
            return this;
        }
        final Repository repository = requested.repository();
        final BitbucketGetMergeTaskStatusForPullRequestResponse task = task(repository, taskId);
        if (task.taskStatus() != BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus.SUCCESS) {
            return new Merge(requested, taskId, null);
        }
        final BitbucketPullRequest result = task.mergeResult();
        return done(requested, result == null ? requested.refresh() : new PullRequest(requested.repository(), result));
    }

    static Merge send(
            final PullRequest pullRequest,
            final BitbucketMergePullRequestPayload payload,
            final BitbucketMergePullRequestFilter filter)
            throws IOException {
        final HttpResult<BitbucketPullRequest> answer = post(pullRequest, payload, filter);
        if (answer.response().hasStatus(HttpStatus.ACCEPTED)) {
            final String taskId = answer.response()
                    .header(LOCATION)
                    .flatMap(Merge::taskId)
                    .orElseThrow(() -> new IllegalStateException(accepted(pullRequest, "named no task")));
            return new Merge(pullRequest, taskId, null);
        }
        final BitbucketPullRequest result =
                answer.value().orElseThrow(() -> new IllegalStateException(accepted(pullRequest, UNREADABLE)));
        return done(pullRequest, new PullRequest(pullRequest.repository(), result));
    }

    private static HttpResult<BitbucketPullRequest> post(
            final PullRequest pullRequest,
            final BitbucketMergePullRequestPayload payload,
            final BitbucketMergePullRequestFilter filter)
            throws IOException {
        final Repository repository = pullRequest.repository();
        try {
            return Internals.bitbucket(repository)
                    .pullRequests()
                    .mergePullRequest(
                            repository.workspace().slug(), repository.id(), pullRequest.id(), payload, filter);
        } catch (final JsonDecodeException e) {
            throw new IllegalStateException(accepted(pullRequest, UNREADABLE), e);
        }
    }

    private BitbucketGetMergeTaskStatusForPullRequestResponse task(final Repository repository, final String task)
            throws IOException {
        try {
            return Internals.bitbucket(repository)
                    .pullRequests()
                    .getMergeTaskStatusForPullRequest(
                            repository.workspace().slug(), repository.id(), requested.id(), task)
                    .orElseThrow(() -> new IllegalStateException(
                            "Merge task " + task + " of pull request " + requested.id() + " is gone" + READ_IT));
        } catch (final JsonDecodeException e) {
            throw new IllegalStateException(
                    "Bitbucket's answer about the merge of pull request " + requested.id() + " cannot be read"
                            + READ_IT,
                    e);
        }
    }

    private static Merge done(final PullRequest requested, final PullRequest merged) {
        return new Merge(requested, null, merged);
    }

    // Bitbucket reports a task it does not know as pending, so an address of anything else must not pass as a task.
    private static Optional<String> taskId(final String location) {
        final List<String> segments =
                ApiAddresses.segments(ONE_TRAILING_SLASH.matcher(location).replaceFirst(""));
        final int last = segments.size() - 1;
        return last > 0 && TASK_STATUS.equals(segments.get(last - 1))
                ? Optional.of(segments.get(last))
                : Optional.empty();
    }

    private static String accepted(final PullRequest pullRequest, final String problem) {
        return "Bitbucket accepted the merge of pull request " + pullRequest.id() + " but " + problem + READ_IT;
    }
}
