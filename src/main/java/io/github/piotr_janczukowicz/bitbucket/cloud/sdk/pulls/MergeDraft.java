package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestMergeStrategy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestPayloadBuilder;
import java.io.IOException;

/**
 * Collects the options of a merge of a {@link PullRequest} and sends them in one request. Bitbucket uses its defaults
 * for the options that were not set, and nothing is sent until {@link #send()}.
 */
public final class MergeDraft {

    private final PullRequest pullRequest;
    private final BitbucketMergePullRequestPayloadBuilder payload =
            BitbucketMergePullRequestPayloadBuilder.builder().type("pullrequest_merge_parameters");
    private BitbucketMergePullRequestFilter filter = BitbucketMergePullRequestFilter.empty();

    MergeDraft(final PullRequest pullRequest) {
        this.pullRequest = requireNonNull(pullRequest, "pullRequest");
    }

    /**
     * Sets the message of the resulting commit.
     *
     * @param message the commit message, at most 128 KiB
     * @return this draft
     * @throws NullPointerException if {@code message} is {@code null}
     * @throws IllegalArgumentException if {@code message} is blank
     */
    public MergeDraft message(final String message) {
        payload.message(requireNotBlank(message, "message"));
        return this;
    }

    /**
     * Sets how the commits are merged. A merge queue supports only {@code MERGE_COMMIT}, {@code SQUASH} and
     * {@code REBASE_MERGE}.
     *
     * @param strategy the merge strategy
     * @return this draft
     * @throws NullPointerException if {@code strategy} is {@code null}
     */
    public MergeDraft strategy(final BitbucketMergePullRequestMergeStrategy strategy) {
        payload.mergeStrategy(requireNonNull(strategy, "strategy"));
        return this;
    }

    /**
     * Sets whether Bitbucket deletes the source branch when it merges, in place of what the pull request says.
     *
     * @param isRemoved whether the source branch is deleted
     * @return this draft
     */
    public MergeDraft removeSourceBranchOnMerge(final boolean isRemoved) {
        payload.closeSourceBranch(isRemoved);
        return this;
    }

    /**
     * Sets whether Bitbucket answers at once and merges afterwards. Otherwise it answers when the merge is done, unless
     * the merge takes too long or goes through a merge queue.
     *
     * @param isAsync whether Bitbucket answers at once
     * @return this draft
     */
    public MergeDraft async(final boolean isAsync) {
        filter = BitbucketMergePullRequestFilterBuilder.builder().async(isAsync).build();
        return this;
    }

    /**
     * Merges the pull request ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/merge}). The merge is pending when Bitbucket
     * was asked to answer at once, when it takes too long, or when the destination branch has a merge queue, which the
     * pull request then joins. The pull request this draft was made from is not changed.
     *
     * <p>After an {@link IOException} or an HTTP 5xx answer the merge may still have happened, so read the pull request
     * with {@link PullRequest#refresh()} before merging again.
     *
     * @return the merge, done or pending
     * @throws IllegalStateException if Bitbucket accepted the merge but its answer names no merge task or cannot be
     *     read; read the pull request then instead of merging again
     * @throws BitbucketApiException if Bitbucket refuses the merge, as it does with HTTP 409 when a branch changed
     *     during the merge
     * @throws IOException if the transport fails
     */
    public Merge send() throws IOException {
        return Merge.send(pullRequest, payload.build(), filter);
    }
}
