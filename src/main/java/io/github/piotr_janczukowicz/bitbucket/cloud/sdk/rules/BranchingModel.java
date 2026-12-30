package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBranchTypeBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelDevelopment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelDevelopmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelProduction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelProductionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelDevelopment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelProduction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Branch;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The branching model of a {@link Repository}: its development branch, its production branch and the prefixes of its
 * branch types. It is the repository's own model from {@link Repository#branchingModel()}, or the model in use from
 * {@link Repository#effectiveBranchingModel()}, which is the project's while the repository inherits it. The object is
 * immutable, and {@link #response()} gives the complete response.
 */
public final class BranchingModel {

    static {
        Internals.registerEffectiveBranchingModelFactory(BranchingModel::effective);
    }

    private final Repository repository;
    private final BitbucketBranchingModel response;
    private final boolean isEffective;

    /**
     * Wraps a response as the repository's own model. Applications normally get this object from the object that owns
     * it; call the constructor only to wrap a response that was loaded some other way.
     *
     * @param repository the repository the model belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     */
    public BranchingModel(final Repository repository, final BitbucketBranchingModel response) {
        this(repository, response, false);
    }

    private BranchingModel(
            final Repository repository, final BitbucketBranchingModel response, final boolean isEffective) {
        this.repository = requireNonNull(repository, "repository");
        this.response = requireNonNull(response, "response");
        this.isEffective = isEffective;
    }

    /**
     * Returns the repository the model belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the development branch, as the model describes it.
     *
     * @return the branch, or empty when Bitbucket gives none, such as when the configured branch was deleted
     */
    public Optional<Branch> developmentBranch() {
        return Optional.ofNullable(response.development())
                .map(BitbucketBranchingModelDevelopment::branch)
                .flatMap(this::named);
    }

    /**
     * Returns the production branch, as the model describes it.
     *
     * @return the branch, or empty when Bitbucket gives none, such as when the production branch is disabled or the
     *     configured branch was deleted
     */
    public Optional<Branch> productionBranch() {
        return Optional.ofNullable(response.production())
                .map(BitbucketBranchingModelProduction::branch)
                .flatMap(this::named);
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
                .filter(type -> type.kind() == kind)
                .map(BitbucketBranchingModelBranchType::prefix)
                .findFirst();
    }

    /**
     * Starts a change of the repository's branching model settings, also when this is the model in use that the
     * repository inherits. The change ends the inheritance, and what it leaves out comes from the repository's own
     * settings, not from the inherited model. Nothing is sent until {@link BranchingModelUpdate#send()}.
     *
     * @return the update
     */
    public BranchingModelUpdate update() {
        return new BranchingModelUpdate(repository);
    }

    /**
     * Loads the model again, the same one this object was loaded as: the repository's own ({@code GET
     * /repositories/{workspace}/{repo_slug}/branching-model}) or the one in use ({@code GET
     * /repositories/{workspace}/{repo_slug}/effective-branching-model}). This object is not changed.
     *
     * @return the model as Bitbucket holds it now
     * @throws IllegalStateException if Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public BranchingModel refresh() throws IOException {
        return requirePresent(
                isEffective ? repository.effectiveBranchingModel() : repository.branchingModel(),
                "Branching model of " + repository.workspace().slug() + "/" + repository.id());
    }

    /**
     * Returns the complete response. For the model in use it holds what the answer of Bitbucket holds, in the record of
     * the repository's model.
     *
     * @return the response record
     */
    public BitbucketBranchingModel response() {
        return response;
    }

    private Optional<Branch> named(final BitbucketBranch branch) {
        final String name = branch.name();
        return name == null || name.isBlank() ? Optional.empty() : Optional.of(new Branch(repository, branch));
    }

    private static BranchingModel effective(
            final Repository repository, final BitbucketEffectiveRepoBranchingModel effective) {
        return new BranchingModel(repository, converted(effective), true);
    }

    private static BitbucketBranchingModel converted(final BitbucketEffectiveRepoBranchingModel effective) {
        final List<BitbucketEffectiveRepoBranchingModelBranchType> types = effective.branchTypes();
        return BitbucketBranchingModelBuilder.builder()
                .type(effective.type())
                .branchTypes(
                        types == null
                                ? null
                                : types.stream().map(BranchingModel::converted).toList())
                .development(converted(effective.development()))
                .production(converted(effective.production()))
                .additionalProperties(effective.additionalProperties())
                .build();
    }

    private static BitbucketBranchingModelBranchType converted(
            final BitbucketEffectiveRepoBranchingModelBranchType type) {
        return BitbucketBranchingModelBranchTypeBuilder.builder()
                .kind(BitbucketBranchingModelBranchTypeKind.of(type.kind().value()))
                .prefix(type.prefix())
                .build();
    }

    private static @Nullable BitbucketBranchingModelDevelopment converted(
            final @Nullable BitbucketEffectiveRepoBranchingModelDevelopment development) {
        return development == null
                ? null
                : BitbucketBranchingModelDevelopmentBuilder.builder()
                        .branch(development.branch())
                        .name(development.name())
                        .useMainbranch(development.useMainbranch())
                        .build();
    }

    private static @Nullable BitbucketBranchingModelProduction converted(
            final @Nullable BitbucketEffectiveRepoBranchingModelProduction production) {
        return production == null
                ? null
                : BitbucketBranchingModelProductionBuilder.builder()
                        .branch(production.branch())
                        .name(production.name())
                        .useMainbranch(production.useMainbranch())
                        .build();
    }
}
