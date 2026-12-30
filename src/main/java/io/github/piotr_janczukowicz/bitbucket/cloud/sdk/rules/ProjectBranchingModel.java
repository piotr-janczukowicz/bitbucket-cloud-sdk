package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelDevelopment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelProduction;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import java.io.IOException;
import java.util.List;
import java.util.Optional;

/**
 * The branching model of a {@link Project}: the names of its development and production branches and the prefixes of
 * its branch types. The object is immutable, and {@link #response()} gives Bitbucket's complete response.
 */
public final class ProjectBranchingModel {

    private final Project project;
    private final BitbucketProjectBranchingModel response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param project the project the model belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     */
    public ProjectBranchingModel(final Project project, final BitbucketProjectBranchingModel response) {
        this.project = requireNonNull(project, "project");
        this.response = requireNonNull(response, "response");
    }

    /**
     * Returns the project the model belongs to.
     *
     * @return the project
     */
    public Project project() {
        return project;
    }

    /**
     * Returns the name of the development branch.
     *
     * @return the name, or empty when Bitbucket gives none or an empty one, such as when the development branch follows
     *     the main branch
     */
    public Optional<String> developmentBranch() {
        return Optional.ofNullable(response.development())
                .map(BitbucketProjectBranchingModelDevelopment::name)
                .filter(name -> !name.isBlank());
    }

    /**
     * Returns the name of the production branch.
     *
     * @return the name, or empty when Bitbucket gives none or an empty one, such as when the production branch is
     *     disabled or follows the main branch
     */
    public Optional<String> productionBranch() {
        return Optional.ofNullable(response.production())
                .map(BitbucketProjectBranchingModelProduction::name)
                .filter(name -> !name.isBlank());
    }

    /**
     * Returns the prefix of a branch type.
     *
     * @param kind the branch type
     * @return the prefix, or empty when the model has no such type, as for a disabled one
     * @throws NullPointerException if {@code kind} is {@code null}
     */
    public Optional<String> prefix(final BitbucketBranchingModelBranchTypeKind kind) {
        requireNonNull(kind, "kind");
        return Optional.ofNullable(response.branchTypes()).orElseGet(List::of).stream()
                .filter(type -> type.kind().value().equals(kind.value()))
                .map(BitbucketProjectBranchingModelBranchType::prefix)
                .findFirst();
    }

    /**
     * Starts a change of the project's branching model settings. Nothing is sent until
     * {@link ProjectBranchingModelUpdate#send()}.
     *
     * @return the update
     */
    public ProjectBranchingModelUpdate update() {
        return new ProjectBranchingModelUpdate(project);
    }

    /**
     * Loads the model again ({@code GET /workspaces/{workspace}/projects/{project_key}/branching-model}). This object
     * is not changed.
     *
     * @return the model as Bitbucket holds it now
     * @throws IllegalStateException if Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public ProjectBranchingModel refresh() throws IOException {
        return requirePresent(project.branchingModel(), "Branching model of project " + project.key());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketProjectBranchingModel response() {
        return response;
    }
}
