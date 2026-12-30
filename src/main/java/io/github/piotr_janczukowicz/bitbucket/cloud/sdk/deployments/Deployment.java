package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeployment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentRelease;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateCompleted;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateCompletedStatusSuccessful;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateInProgress;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A deployment of a {@link Repository}: a release that goes to an environment, identified by its UUID. The object is
 * immutable: it keeps the state of the moment it was loaded, so call {@link #refresh()} to see how the deployment goes
 * on. {@link #response()} gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class Deployment {

    private final Repository repository;
    private final String id;
    private final BitbucketDeployment response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the deployment belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public Deployment(final Repository repository, final BitbucketDeployment response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the deployment belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the UUID, with its curly braces.
     *
     * @return the UUID
     */
    public String id() {
        return id;
    }

    /**
     * Returns the environment the release is deployed to, as a handle; call {@link Environment#find()} to load it.
     *
     * @return the environment, or empty when Bitbucket names none
     */
    public Optional<Environment> environment() {
        return Optional.ofNullable(response.environment())
                .map(BitbucketDeploymentEnvironment::uuid)
                .filter(uuid -> !uuid.isBlank())
                .map(uuid -> Internals.environmentHandle(repository, uuid));
    }

    /**
     * Returns the state of the deployment, with what Bitbucket gives with it.
     *
     * @return the state, or empty when Bitbucket gives none
     */
    public Optional<BitbucketDeploymentState> status() {
        return Optional.ofNullable(response.state());
    }

    /**
     * Returns whether the deployment is over, however it ended.
     *
     * @return {@code true} only when the state is completed
     */
    public boolean isCompleted() {
        return response.state() instanceof BitbucketDeploymentStateCompleted;
    }

    /**
     * Returns whether the deployment is over and succeeded.
     *
     * @return {@code true} only when the state is completed with a successful status
     */
    public boolean isSuccessful() {
        return response.state() instanceof final BitbucketDeploymentStateCompleted completed
                && completed.status() instanceof BitbucketDeploymentStateCompletedStatusSuccessful;
    }

    /**
     * Returns the commit of the release, as a handle; call {@link Commit#find()} to load it. The commit belongs to the
     * repository Bitbucket names for it, or to {@link #repository()} when it names none.
     *
     * @return the commit, or empty when Bitbucket names none
     */
    public Optional<Commit> commit() {
        final BitbucketDeploymentRelease release = response.release();
        final BitbucketCommit summary = release == null ? null : release.commit();
        return summary == null
                ? Optional.empty()
                : Handles.commit(Handles.repositoryOr(repository, summary.repository()), summary);
    }

    /**
     * Returns the user who deployed, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when Bitbucket names none, as for a deployment that has not started
     */
    public Optional<User> deployer() {
        final BitbucketAccount account = switch (response.state()) {
            case final BitbucketDeploymentStateInProgress state -> state.deployer();
            case final BitbucketDeploymentStateCompleted state -> state.deployer();
            case null, default -> null;
        };
        return Handles.user(Internals.sdk(repository), account);
    }

    /**
     * Returns the name of the release.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> releaseName() {
        return Optional.ofNullable(response.release()).map(BitbucketDeploymentRelease::name);
    }

    /**
     * Returns the time the deployment started.
     *
     * @return the time, or empty when Bitbucket gives none, as for a deployment that has not started
     */
    public Optional<Instant> startedAt() {
        return Optional.ofNullable(
                switch (response.state()) {
                    case final BitbucketDeploymentStateInProgress state -> state.startDate();
                    case final BitbucketDeploymentStateCompleted state -> state.startDate();
                    case null, default -> null;
                });
    }

    /**
     * Returns the time the deployment ended.
     *
     * @return the time, or empty when Bitbucket gives none, as for a deployment that is not over
     */
    public Optional<Instant> completedAt() {
        return response.state() instanceof final BitbucketDeploymentStateCompleted completed
                ? Optional.ofNullable(completed.completionDate())
                : Optional.empty();
    }

    /**
     * Loads the deployment again ({@code GET /repositories/{workspace}/{repo_slug}/deployments/{deployment_uuid}}).
     * This object is not changed.
     *
     * @return the deployment as Bitbucket holds it now
     * @throws IllegalStateException if the deployment is gone
     * @throws IOException if the transport fails
     */
    public Deployment refresh() throws IOException {
        return requirePresent(
                Internals.bitbucket(repository)
                        .deployments()
                        .getDeploymentForRepository(repository.workspace().slug(), repository.id(), id)
                        .map(reloaded -> new Deployment(repository, reloaded)),
                "Deployment " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketDeployment response() {
        return response;
    }

    private static String idOf(final BitbucketDeployment response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
