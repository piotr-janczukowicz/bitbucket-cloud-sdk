package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A build status of a {@link Commit}, identified by its key. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class CommitStatus {

    private final Commit commit;
    private final String key;
    private final BitbucketCommitStatus response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param commit the commit the status belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     */
    public CommitStatus(final Commit commit, final BitbucketCommitStatus response) {
        this.key = requireNonNull(response, "response").key();
        this.commit = requireNonNull(commit, "commit");
        this.response = response;
    }

    /**
     * Returns the commit the status belongs to.
     *
     * @return the commit
     */
    public Commit commit() {
        return commit;
    }

    /**
     * Returns the key.
     *
     * @return the key
     */
    public String key() {
        return key;
    }

    /**
     * Returns the state of the build.
     *
     * @return the state
     */
    public BitbucketCommitStatusState state() {
        return response.state();
    }

    /**
     * Returns the name of the build.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> name() {
        return Optional.ofNullable(response.name());
    }

    /**
     * Returns the description.
     *
     * @return the description, or empty when Bitbucket gives none
     */
    public Optional<String> description() {
        return Optional.ofNullable(response.description());
    }

    /**
     * Returns the address of the build's page.
     *
     * @return the address, or empty when Bitbucket gives none
     */
    public Optional<String> targetUrl() {
        return Optional.ofNullable(response.url());
    }

    /**
     * Returns the branch or tag the build ran for.
     *
     * @return the name of the ref, or empty when Bitbucket gives none
     */
    public Optional<String> refname() {
        return Optional.ofNullable(response.refname());
    }

    /**
     * Returns the time the status was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the status was last changed.
     *
     * @return the time of the last change, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Starts a change of the status. Nothing is sent until {@link CommitStatusUpdate#send()}.
     *
     * @return the update builder
     */
    public CommitStatusUpdate update() {
        return new CommitStatusUpdate(this);
    }

    /**
     * Loads the status again ({@code GET /repositories/{workspace}/{repo_slug}/commit/{commit}/statuses/build/{key}}).
     * This object is not changed. Bitbucket refuses an unauthenticated request for a private repository, so the call
     * throws then.
     *
     * @return the status as Bitbucket holds it now
     * @throws IllegalStateException if the status is gone
     * @throws IOException if the transport fails
     */
    public CommitStatus refresh() throws IOException {
        return requirePresent(commit.status(key()), "Commit status " + key());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketCommitStatus response() {
        return response;
    }
}
