package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/**
 * Collects changes to the branching model settings of a {@link Project} and sends them. Only what is set here is sent,
 * and Bitbucket keeps the rest. Nothing is sent until {@link #send()}.
 */
public final class ProjectBranchingModelUpdate {

    private final Project project;
    private final ModelSettingsFields fields = ModelSettingsFields.empty();
    private final UpdateState changes = new UpdateState();

    ProjectBranchingModelUpdate(final Project project) {
        this.project = requireNonNull(project, "project");
    }

    /**
     * Sets the development branch, in place of an earlier choice for it in this update. A repository that inherits the
     * model and has no such branch uses its main branch.
     *
     * @param name the name of the branch
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public ProjectBranchingModelUpdate developmentBranch(final String name) {
        fields.developmentBranch(name);
        return changed();
    }

    /**
     * Uses the main branch for development, in place of an earlier choice for it in this update.
     *
     * @return this update
     */
    public ProjectBranchingModelUpdate useMainBranchForDevelopment() {
        fields.useMainBranchForDevelopment();
        return changed();
    }

    /**
     * Sets the production branch and switches it on, in place of an earlier choice for it in this update. A repository
     * that inherits the model and has no such branch uses its main branch.
     *
     * @param name the name of the branch
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public ProjectBranchingModelUpdate productionBranch(final String name) {
        fields.productionBranch(name);
        return changed();
    }

    /**
     * Uses the main branch for production and switches the production branch on, in place of an earlier choice for it
     * in this update.
     *
     * @return this update
     */
    public ProjectBranchingModelUpdate useMainBranchForProduction() {
        fields.useMainBranchForProduction();
        return changed();
    }

    /**
     * Switches the production branch off, in place of an earlier choice for it in this update.
     *
     * @return this update
     */
    public ProjectBranchingModelUpdate disableProduction() {
        fields.disableProduction();
        return changed();
    }

    /**
     * Switches a branch type on with a prefix.
     *
     * @param kind the branch type
     * @param prefix the prefix of its branches
     * @return this update
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code kind} is {@code UNRECOGNIZED} or already set in this update, or
     *     {@code prefix} is blank
     */
    public ProjectBranchingModelUpdate branchType(
            final BitbucketBranchingModelSettingsBranchTypeKind kind, final String prefix) {
        fields.branchType(kind, prefix);
        return changed();
    }

    /**
     * Switches a branch type off.
     *
     * @param kind the branch type
     * @return this update
     * @throws NullPointerException if {@code kind} is {@code null}
     * @throws IllegalArgumentException if {@code kind} is {@code UNRECOGNIZED} or already set in this update
     */
    public ProjectBranchingModelUpdate disableBranchType(final BitbucketBranchingModelSettingsBranchTypeKind kind) {
        fields.disableBranchType(kind);
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /workspaces/{workspace}/projects/{project_key}/branching-model/settings}) and loads
     * the project's model with a second request ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/branching-model}). Bitbucket refuses a request it finds invalid,
     * so the call throws then.
     *
     * @return the model as Bitbucket holds it after the change
     * @throws IllegalStateException if nothing was set, or if Bitbucket answers HTTP 404 for the model after the change
     * @throws IOException if the transport fails; when only the second request fails, the settings are changed already
     */
    public ProjectBranchingModel send() throws IOException {
        changes.requireChange();
        Internals.bitbucket(Internals.sdk(project.workspace()))
                .branchingModel()
                .updateBranchingModelConfigForProject(
                        project.workspace().slug(), project.key(), fields.projectPayload());
        return requirePresent(project.branchingModel(), "Branching model of project " + project.key());
    }

    private ProjectBranchingModelUpdate changed() {
        changes.mark();
        return this;
    }
}
