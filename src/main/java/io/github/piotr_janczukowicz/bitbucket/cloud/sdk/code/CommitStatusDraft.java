package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.commitstatuses.BitbucketCreateBuildStatusForCommitPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;

/**
 * Collects the fields of a new build status of a {@link Commit} and creates it in one request. Only the fields that
 * were set are sent besides the key, the state and the address, and nothing is sent until {@link #send()}.
 */
public final class CommitStatusDraft {

    private final Commit commit;
    private final BitbucketCreateBuildStatusForCommitPayloadBuilder payload =
            BitbucketCreateBuildStatusForCommitPayloadBuilder.builder();

    CommitStatusDraft(
            final Commit commit, final String key, final BitbucketCommitStatusState state, final String targetUrl) {
        this.commit = requireNonNull(commit, "commit");
        payload.key(requireNotBlank(key, "key"))
                .state(requireNonNull(state, "state"))
                .url(requireNotBlank(targetUrl, "targetUrl"));
    }

    /**
     * Sets the name of the build.
     *
     * @param name the name
     * @return this draft
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public CommitStatusDraft name(final String name) {
        payload.name(requireNotBlank(name, "name"));
        return this;
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this draft
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public CommitStatusDraft description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return this;
    }

    /**
     * Sets the branch or tag the build ran for. Bitbucket shows the status on a pull request when this names its source
     * branch.
     *
     * @param refname the name of the ref
     * @return this draft
     * @throws NullPointerException if {@code refname} is {@code null}
     * @throws IllegalArgumentException if {@code refname} is blank
     */
    public CommitStatusDraft refname(final String refname) {
        payload.refname(requireNotBlank(refname, "refname"));
        return this;
    }

    /**
     * Creates the status ({@code POST /repositories/{workspace}/{repo_slug}/commit/{commit}/statuses/build}). Bitbucket
     * replaces a status the commit already has under the same key.
     *
     * @return the new status
     * @throws IOException if the transport fails
     */
    public CommitStatus send() throws IOException {
        final Repository repository = commit.repository();
        return new CommitStatus(
                commit,
                Internals.bitbucket(repository)
                        .commitStatuses()
                        .createBuildStatusForCommit(
                                repository.workspace().slug(), repository.id(), commit.sha(), payload.build()));
    }
}
