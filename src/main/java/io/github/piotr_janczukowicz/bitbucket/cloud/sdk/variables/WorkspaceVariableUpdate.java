package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdatePipelineVariableForWorkspacePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdatePipelineVariableForWorkspacePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/**
 * Collects changes to a {@link WorkspaceVariable} and sends them in one request. The request always carries the key and
 * whether the variable is secured, and for a variable that is not secured also its value: those of the variable this
 * update was made from, unless {@link #key}, {@link #secured} and {@link #value} set others. The secured flag and the
 * value are left out when Bitbucket sent none. Besides these only the fields that were set are sent, and nothing is
 * sent until {@link #send()}.
 */
public final class WorkspaceVariableUpdate {

    private final WorkspaceVariable variable;
    private final BitbucketUpdatePipelineVariableForWorkspacePayloadBuilder payload =
            BitbucketUpdatePipelineVariableForWorkspacePayloadBuilder.builder();
    private final UpdateState changes = new UpdateState();

    WorkspaceVariableUpdate(final WorkspaceVariable variable) {
        this.variable = requireNonNull(variable, "variable");
        payload.key(variable.key()).secured(variable.response().secured());
        variable.value().ifPresent(payload::value);
    }

    /**
     * Sets the key.
     *
     * @param key the key
     * @return this update
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     */
    public WorkspaceVariableUpdate key(final String key) {
        payload.key(requireNotBlank(key, "key"));
        return changed();
    }

    /**
     * Sets the value.
     *
     * @param value the value, which can be empty
     * @return this update
     * @throws NullPointerException if {@code value} is {@code null}
     */
    public WorkspaceVariableUpdate value(final String value) {
        payload.value(requireNonNull(value, "value"));
        return changed();
    }

    /**
     * Sets whether the variable is secured: its value is hidden.
     *
     * @param isSecured whether the value is hidden
     * @return this update
     */
    public WorkspaceVariableUpdate secured(final boolean isSecured) {
        payload.secured(isSecured);
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /workspaces/{workspace}/pipelines-config/variables/{variable_uuid}}). The variable
     * this update was made from is not changed. The key, the secured flag and the value it holds replace newer ones
     * that another client has set since, when they were not set here. The value of a secured variable is not held, so
     * the request carries one only when it is set here; Bitbucket does not document whether it keeps a value that is
     * left out.
     *
     * @return the variable as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public WorkspaceVariable send() throws IOException {
        changes.requireChange();
        final BitbucketUpdatePipelineVariableForWorkspacePayload sent = payload.build();
        final Workspace workspace = variable.workspace();
        return new WorkspaceVariable(
                workspace,
                Internals.bitbucket(Internals.sdk(workspace))
                        .pipelines()
                        .updatePipelineVariableForWorkspace(workspace.slug(), variable.id(), sent));
    }

    private WorkspaceVariableUpdate changed() {
        changes.mark();
        return this;
    }
}
