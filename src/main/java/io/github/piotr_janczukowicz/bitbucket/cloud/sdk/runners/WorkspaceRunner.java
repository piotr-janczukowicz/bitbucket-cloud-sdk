package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunner;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerOauthClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerStateStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * A self-hosted pipeline runner of a {@link Workspace}, identified by its UUID. The object is immutable, and
 * {@link #response()} gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class WorkspaceRunner {

    private final Workspace workspace;
    private final String id;
    private final BitbucketPipelineRunner response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param workspace the workspace the runner belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public WorkspaceRunner(final Workspace workspace, final BitbucketPipelineRunner response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.workspace = requireNonNull(workspace, "workspace");
        this.response = response;
    }

    /**
     * Returns the workspace the runner belongs to.
     *
     * @return the workspace
     */
    public Workspace workspace() {
        return workspace;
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
     * Returns the name.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> name() {
        return Optional.ofNullable(response.name());
    }

    /**
     * Returns the labels, which identify the runner and route steps to it.
     *
     * @return the labels, empty when Bitbucket gives none
     */
    public List<String> labels() {
        final List<String> labels = response.labels();
        return labels == null ? List.of() : labels;
    }

    /**
     * Returns the status.
     *
     * @return the status, or empty when Bitbucket gives none
     */
    public Optional<BitbucketPipelineRunnerStateStatus> status() {
        return Optional.ofNullable(response.state()).map(BitbucketPipelineRunnerState::status);
    }

    /**
     * Returns whether the runner is online. An online runner can still be cordoned and take no new steps;
     * {@code response().state()} says whether it is.
     *
     * @return {@code true} only when the status is {@code ONLINE}
     */
    public boolean isOnline() {
        return status().filter(BitbucketPipelineRunnerStateStatus.ONLINE::equals)
                .isPresent();
    }

    /**
     * Returns the OAuth client the runner authenticates with. Bitbucket sends its secret only in the answer that
     * creates the runner, so store the secret from the object that {@link Workspace#createRunner} returns. It cannot be
     * read again: an object loaded later, such as by {@link #refresh()}, does not hold it.
     *
     * @return the OAuth client, or empty when Bitbucket gives none
     */
    public Optional<BitbucketPipelineRunnerOauthClient> oauthClient() {
        return Optional.ofNullable(response.oauthClient());
    }

    /**
     * Returns the time the runner was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the runner was last updated.
     *
     * @return the time of the last update, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Starts a change of the runner. Nothing is sent until {@link WorkspaceRunnerUpdate#send()}. The request also
     * carries the name and the labels this object holds, unless the update sets others, and they replace newer ones
     * that another client has set since. A name or labels that Bitbucket did not send are not sent.
     *
     * @return the update builder
     */
    public WorkspaceRunnerUpdate update() {
        return new WorkspaceRunnerUpdate(this);
    }

    /**
     * Deletes the runner ({@code DELETE /workspaces/{workspace}/pipelines-config/runners/{runner_uuid}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        pipelines().deleteWorkspaceRunner(workspace.slug(), id);
    }

    /**
     * Loads the runner again ({@code GET /workspaces/{workspace}/pipelines-config/runners/{runner_uuid}}). This object
     * is not changed.
     *
     * @return the runner as Bitbucket holds it now
     * @throws IllegalStateException if the runner is gone
     * @throws IOException if the transport fails
     */
    public WorkspaceRunner refresh() throws IOException {
        return requirePresent(
                pipelines()
                        .getWorkspaceRunner(workspace.slug(), id)
                        .map(reloaded -> new WorkspaceRunner(workspace, reloaded)),
                "Runner " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipelineRunner response() {
        return response;
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(Internals.sdk(workspace)).pipelines();
    }

    private static String idOf(final BitbucketPipelineRunner response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
