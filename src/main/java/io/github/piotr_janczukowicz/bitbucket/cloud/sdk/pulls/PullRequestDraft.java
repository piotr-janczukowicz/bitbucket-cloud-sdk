package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Collection;

/**
 * Collects the fields of a new pull request into a {@link Repository} and creates it in one request. Only the fields
 * that were set are sent besides the title and the source branch, and nothing is sent until {@link #send()}.
 */
public final class PullRequestDraft {

    static {
        Internals.registerPullRequestDraftFactory(PullRequestDraft::new);
    }

    private final Repository repository;
    private final BitbucketPullRequestEndpointBuilder source = BitbucketPullRequestEndpointBuilder.builder();
    private final BitbucketCreatePullRequestPayloadBuilder payload = BitbucketCreatePullRequestPayloadBuilder.builder();

    PullRequestDraft(final Repository repository, final String title, final String sourceBranch) {
        this.repository = requireNonNull(repository, "repository");
        payload.title(requireNotBlank(title, "title"));
        source.branch(BitbucketPullRequestEndpointBranchBuilder.builder()
                .name(requireNotBlank(sourceBranch, "sourceBranch"))
                .build());
    }

    /**
     * Sets the description.
     *
     * @param description the description, as Markdown
     * @return this draft
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public PullRequestDraft description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return this;
    }

    /**
     * Sets the branch to merge into. Without one, Bitbucket uses the default branch of the repository.
     *
     * @param branch the name of the branch
     * @return this draft
     * @throws NullPointerException if {@code branch} is {@code null}
     * @throws IllegalArgumentException if {@code branch} is blank
     */
    public PullRequestDraft destination(final String branch) {
        payload.destination(PullRequest.endpoint(branch));
        return this;
    }

    /**
     * Sets the repository the source branch is in, such as a fork. Without one, the branch is in the repository the
     * pull request is opened in.
     *
     * @param fullName the full name of the repository: the workspace slug, a slash and the repository slug
     * @return this draft
     * @throws NullPointerException if {@code fullName} is {@code null}
     * @throws IllegalArgumentException if {@code fullName} is not two non-blank parts around one slash
     */
    public PullRequestDraft sourceRepository(final String fullName) {
        if (Handles.workspaceSlug(requireNonNull(fullName, "fullName")).isEmpty()) {
            throw new IllegalArgumentException(
                    "fullName must be a workspace slug, a slash and a repository slug, but is: " + fullName);
        }
        source.repository(
                BitbucketRepositoryBuilder.builder().fullName(fullName).build());
        return this;
    }

    /**
     * Sets the reviewers.
     *
     * @param userIds the ids of the users: the UUID with its curly braces, or the account id
     * @return this draft
     * @throws NullPointerException if {@code userIds} or an id is {@code null}
     * @throws IllegalArgumentException if an id is blank
     */
    public PullRequestDraft reviewers(final Collection<String> userIds) {
        payload.reviewers(PullRequest.accounts(userIds));
        return this;
    }

    /**
     * Sets whether Bitbucket deletes the source branch when it merges the pull request.
     *
     * @param isRemoved whether the source branch is deleted
     * @return this draft
     */
    public PullRequestDraft removeSourceBranchOnMerge(final boolean isRemoved) {
        payload.closeSourceBranch(isRemoved);
        return this;
    }

    /**
     * Sets whether the pull request is a draft.
     *
     * @param isDraft whether it is a draft
     * @return this draft
     */
    public PullRequestDraft draft(final boolean isDraft) {
        payload.draft(isDraft);
        return this;
    }

    /**
     * Creates the pull request as the authenticated user ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests}).
     *
     * @return the new pull request
     * @throws IOException if the transport fails
     */
    public PullRequest send() throws IOException {
        return new PullRequest(
                repository,
                Internals.bitbucket(repository)
                        .pullRequests()
                        .createPullRequest(
                                repository.workspace().slug(),
                                repository.id(),
                                payload.source(source.build()).build()));
    }
}
