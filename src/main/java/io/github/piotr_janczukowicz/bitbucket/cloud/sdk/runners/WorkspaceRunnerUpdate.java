package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlankElements;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunner;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateWorkspaceRunnerPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;
import java.util.Collection;

/**
 * Collects changes to a {@link WorkspaceRunner} and sends them in one request. The request also carries the name and
 * the labels that the runner this update was made from holds, unless {@link #name} and {@link #labels} set others. A
 * name or labels that Bitbucket did not send are not sent. The state is never sent. Nothing is sent until
 * {@link #send()}.
 */
public final class WorkspaceRunnerUpdate {

    private final WorkspaceRunner runner;
    private final BitbucketUpdateWorkspaceRunnerPayloadBuilder payload =
            BitbucketUpdateWorkspaceRunnerPayloadBuilder.builder();
    private final UpdateState changes = new UpdateState();

    WorkspaceRunnerUpdate(final WorkspaceRunner runner) {
        this.runner = requireNonNull(runner, "runner");
        final BitbucketPipelineRunner held = runner.response();
        payload.name(held.name()).labels(held.labels());
    }

    /**
     * Sets the name.
     *
     * @param name the name
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public WorkspaceRunnerUpdate name(final String name) {
        payload.name(requireNotBlank(name, "name"));
        return changed();
    }

    /**
     * Sets the labels.
     *
     * @param labels the labels; an empty collection is sent as an empty list
     * @return this update
     * @throws NullPointerException if {@code labels} or one of them is {@code null}
     * @throws IllegalArgumentException if a label is blank
     */
    public WorkspaceRunnerUpdate labels(final Collection<String> labels) {
        payload.labels(requireNotBlankElements(labels, "labels"));
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /workspaces/{workspace}/pipelines-config/runners/{runner_uuid}}). The runner this
     * update was made from is not changed. The name and the labels it holds replace newer ones that another client has
     * set since, when they were not set here. The state is not sent, and Bitbucket does not document whether it keeps
     * it, so check {@link WorkspaceRunner#status()} of the result for a disabled runner.
     *
     * @return the runner as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public WorkspaceRunner send() throws IOException {
        changes.requireChange();
        final Workspace workspace = runner.workspace();
        return new WorkspaceRunner(
                workspace,
                Internals.bitbucket(Internals.sdk(workspace))
                        .pipelines()
                        .updateWorkspaceRunner(workspace.slug(), runner.id(), payload.build()));
    }

    private WorkspaceRunnerUpdate changed() {
        changes.mark();
        return this;
    }
}
