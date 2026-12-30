package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.commitstatuses.BitbucketUpdateBuildStatusForCommitPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commitstatuses.BitbucketUpdateBuildStatusForCommitPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/**
 * Collects changes to a {@link CommitStatus} and sends them in one request. Bitbucket requires the key and the state,
 * so the request carries both: the state of the status this update was made from, unless {@link #state} sets another
 * one. Besides those only the fields that were set are sent, and nothing is sent until {@link #send()}.
 */
public final class CommitStatusUpdate {

    private final CommitStatus status;
    private final BitbucketUpdateBuildStatusForCommitPayloadBuilder payload =
            BitbucketUpdateBuildStatusForCommitPayloadBuilder.builder();
    private final UpdateState changes = new UpdateState();

    CommitStatusUpdate(final CommitStatus status) {
        this.status = requireNonNull(status, "status");
        payload.key(status.key()).state(status.state());
    }

    /**
     * Sets the state of the build.
     *
     * @param state the state
     * @return this update
     * @throws NullPointerException if {@code state} is {@code null}
     */
    public CommitStatusUpdate state(final BitbucketCommitStatusState state) {
        payload.state(requireNonNull(state, "state"));
        return changed();
    }

    /**
     * Sets the address of the build's page.
     *
     * @param targetUrl the address
     * @return this update
     * @throws NullPointerException if {@code targetUrl} is {@code null}
     * @throws IllegalArgumentException if {@code targetUrl} is blank
     */
    public CommitStatusUpdate targetUrl(final String targetUrl) {
        payload.url(requireNotBlank(targetUrl, "targetUrl"));
        return changed();
    }

    /**
     * Sets the name of the build.
     *
     * @param name the name
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public CommitStatusUpdate name(final String name) {
        payload.name(requireNotBlank(name, "name"));
        return changed();
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this update
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public CommitStatusUpdate description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return changed();
    }

    /**
     * Sets the branch or tag the build ran for. Bitbucket shows the status on a pull request when this names its source
     * branch.
     *
     * @param refname the name of the ref
     * @return this update
     * @throws NullPointerException if {@code refname} is {@code null}
     * @throws IllegalArgumentException if {@code refname} is blank
     */
    public CommitStatusUpdate refname(final String refname) {
        payload.refname(requireNotBlank(refname, "refname"));
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /repositories/{workspace}/{repo_slug}/commit/{commit}/statuses/build/{key}}). The
     * status this update was made from is not changed. The state it holds replaces a newer one that another client has
     * reported since, when no state was set. A status that holds a state the client does not know is updated only when
     * {@link #state} sets one.
     *
     * @return the status as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set, or the held state is unknown and no other was set
     * @throws IOException if the transport fails
     */
    public CommitStatus send() throws IOException {
        changes.requireChange();
        final BitbucketUpdateBuildStatusForCommitPayload body = payload.build();
        if (body.state() == BitbucketCommitStatusState.UNRECOGNIZED) {
            throw new IllegalStateException(
                    "The state of the status is unknown to the client; set one with state(...)");
        }
        final Commit commit = status.commit();
        final Repository repository = commit.repository();
        return new CommitStatus(
                commit,
                Internals.bitbucket(repository)
                        .commitStatuses()
                        .updateBuildStatusForCommit(
                                repository.workspace().slug(), repository.id(), commit.sha(), status.key(), body));
    }

    private CommitStatusUpdate changed() {
        changes.mark();
        return this;
    }
}
