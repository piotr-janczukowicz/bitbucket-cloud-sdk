package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;
import java.util.Collection;
import java.util.List;

/**
 * Collects changes to a {@link PullRequest} and sends them in one request. The reviewers the pull request holds are
 * sent along unless {@link #reviewers} sets others, because Bitbucket can remove the reviewers of a request that leaves
 * them out. Besides those only the fields that were set are sent, and nothing is sent until {@link #send()}.
 */
public final class PullRequestUpdate {

    private final PullRequest pullRequest;
    private final BitbucketUpdatePullRequestPayloadBuilder payload = BitbucketUpdatePullRequestPayloadBuilder.builder();
    private final UpdateState state = new UpdateState();

    PullRequestUpdate(final PullRequest pullRequest) {
        this.pullRequest = requireNonNull(pullRequest, "pullRequest");
        final List<String> held = pullRequest.reviewers().stream().map(User::id).toList();
        if (!held.isEmpty()) {
            payload.reviewers(PullRequest.accounts(held));
        }
    }

    /**
     * Sets the title.
     *
     * @param title the title
     * @return this update
     * @throws NullPointerException if {@code title} is {@code null}
     * @throws IllegalArgumentException if {@code title} is blank
     */
    public PullRequestUpdate title(final String title) {
        payload.title(requireNotBlank(title, "title"));
        return changed();
    }

    /**
     * Sets the description.
     *
     * @param description the description, as Markdown
     * @return this update
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public PullRequestUpdate description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return changed();
    }

    /**
     * Sets the branch to merge into.
     *
     * @param branch the name of the branch
     * @return this update
     * @throws NullPointerException if {@code branch} is {@code null}
     * @throws IllegalArgumentException if {@code branch} is blank
     */
    public PullRequestUpdate destination(final String branch) {
        payload.destination(PullRequest.endpoint(branch));
        return changed();
    }

    /**
     * Sets the reviewers, in place of the ones the pull request has. An empty collection is sent as an empty list.
     *
     * @param userIds the ids of the users: the UUID with its curly braces, or the account id
     * @return this update
     * @throws NullPointerException if {@code userIds} or an id is {@code null}
     * @throws IllegalArgumentException if an id is blank
     */
    public PullRequestUpdate reviewers(final Collection<String> userIds) {
        payload.reviewers(PullRequest.accounts(userIds));
        return changed();
    }

    /**
     * Sets whether Bitbucket deletes the source branch when it merges the pull request.
     *
     * @param isRemoved whether the source branch is deleted
     * @return this update
     */
    public PullRequestUpdate removeSourceBranchOnMerge(final boolean isRemoved) {
        payload.closeSourceBranch(isRemoved);
        return changed();
    }

    /**
     * Sets whether the pull request is a draft.
     *
     * @param isDraft whether it is a draft
     * @return this update
     */
    public PullRequestUpdate draft(final boolean isDraft) {
        payload.draft(isDraft);
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}). The pull
     * request this update was made from is not changed. Bitbucket changes only an open pull request, so the call throws
     * for any other. The reviewers it holds replace newer ones that another client has set since, when no reviewers
     * were set.
     *
     * @return the pull request as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public PullRequest send() throws IOException {
        state.requireChange();
        return pullRequest.apply(payload.build());
    }

    private PullRequestUpdate changed() {
        state.mark();
        return this;
    }
}
