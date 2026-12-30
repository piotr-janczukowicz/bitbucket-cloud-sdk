package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/**
 * Collects changes to the branching model settings of a {@link Repository} and sends them. Only what is set here is
 * sent, and Bitbucket keeps the rest of the repository's own settings. A repository that inherits the model of its
 * project leaves it with the change, and its own settings apply from then on. Nothing is sent until {@link #send()}.
 */
public final class BranchingModelUpdate {

    private final Repository repository;
    private final ModelSettingsFields fields = ModelSettingsFields.empty();
    private final UpdateState changes = new UpdateState();

    BranchingModelUpdate(final Repository repository) {
        this.repository = requireNonNull(repository, "repository");
    }

    /**
     * Sets the development branch, in place of an earlier choice for it in this update. Bitbucket refuses a branch that
     * does not exist when the update is sent.
     *
     * @param name the name of the branch
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public BranchingModelUpdate developmentBranch(final String name) {
        fields.developmentBranch(name);
        return changed();
    }

    /**
     * Uses the main branch for development, in place of an earlier choice for it in this update.
     *
     * @return this update
     */
    public BranchingModelUpdate useMainBranchForDevelopment() {
        fields.useMainBranchForDevelopment();
        return changed();
    }

    /**
     * Sets the production branch and switches it on, in place of an earlier choice for it in this update. Bitbucket
     * refuses a branch that does not exist when the update is sent.
     *
     * @param name the name of the branch
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public BranchingModelUpdate productionBranch(final String name) {
        fields.productionBranch(name);
        return changed();
    }

    /**
     * Uses the main branch for production and switches the production branch on, in place of an earlier choice for it
     * in this update.
     *
     * @return this update
     */
    public BranchingModelUpdate useMainBranchForProduction() {
        fields.useMainBranchForProduction();
        return changed();
    }

    /**
     * Switches the production branch off, in place of an earlier choice for it in this update.
     *
     * @return this update
     */
    public BranchingModelUpdate disableProduction() {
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
    public BranchingModelUpdate branchType(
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
    public BranchingModelUpdate disableBranchType(final BitbucketBranchingModelSettingsBranchTypeKind kind) {
        fields.disableBranchType(kind);
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /repositories/{workspace}/{repo_slug}/branching-model/settings}) and loads the
     * repository's model with a second request ({@code GET /repositories/{workspace}/{repo_slug}/branching-model}). A
     * change ends the repository's inheritance of the project's model. Bitbucket refuses a request it finds invalid,
     * such as one that names a branch that does not exist, so the call throws then.
     *
     * @return the model as Bitbucket holds it after the change
     * @throws IllegalStateException if nothing was set, or if Bitbucket answers HTTP 404 for the model after the change
     * @throws IOException if the transport fails; when only the second request fails, the settings are changed already
     */
    public BranchingModel send() throws IOException {
        changes.requireChange();
        Internals.bitbucket(repository)
                .branchingModel()
                .updateBranchingModelConfigForRepository(
                        repository.workspace().slug(), repository.id(), fields.repositoryPayload());
        return requirePresent(
                repository.branchingModel(),
                "Branching model of " + repository.workspace().slug() + "/" + repository.id());
    }

    private BranchingModelUpdate changed() {
        changes.mark();
        return this;
    }
}
