package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchTypeBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsDevelopment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsDevelopmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsProduction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsProductionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketUpdateBranchingModelConfigForProjectPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketUpdateBranchingModelConfigForProjectPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketUpdateBranchingModelConfigForRepositoryPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketUpdateBranchingModelConfigForRepositoryPayloadBuilder;
import io.github.piotr_janczukowicz.json.OptionalNull;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/** The parts of the branching model settings that a request changes. What is not set is not sent. */
final class ModelSettingsFields {

    private final Map<BitbucketBranchingModelSettingsBranchTypeKind, BitbucketBranchingModelSettingsBranchType> types =
            new LinkedHashMap<>();
    private @Nullable BitbucketBranchingModelSettingsDevelopment development;
    private @Nullable BitbucketBranchingModelSettingsProduction production;

    private ModelSettingsFields() {
        // Nothing is changed at first.
    }

    static ModelSettingsFields empty() {
        return new ModelSettingsFields();
    }

    void developmentBranch(final String name) {
        development = development(OptionalNull.of(requireNotBlank(name, "name")), false);
    }

    // Bitbucket refuses the change from a named branch to the main branch unless the name is sent, as null.
    void useMainBranchForDevelopment() {
        development = development(OptionalNull.ofNull(), true);
    }

    void productionBranch(final String name) {
        production = production(OptionalNull.of(requireNotBlank(name, "name")), false);
    }

    void useMainBranchForProduction() {
        production = production(OptionalNull.ofNull(), true);
    }

    void disableProduction() {
        production = BitbucketBranchingModelSettingsProductionBuilder.builder()
                .enabled(false)
                .build();
    }

    void branchType(final BitbucketBranchingModelSettingsBranchTypeKind kind, final String prefix) {
        requireKnown(kind);
        add(BitbucketBranchingModelSettingsBranchTypeBuilder.builder()
                .kind(kind)
                .enabled(true)
                .prefix(requireNotBlank(prefix, "prefix"))
                .build());
    }

    void disableBranchType(final BitbucketBranchingModelSettingsBranchTypeKind kind) {
        requireKnown(kind);
        add(BitbucketBranchingModelSettingsBranchTypeBuilder.builder()
                .kind(kind)
                .enabled(false)
                .build());
    }

    BitbucketUpdateBranchingModelConfigForRepositoryPayload repositoryPayload() {
        return BitbucketUpdateBranchingModelConfigForRepositoryPayloadBuilder.builder()
                .branchTypes(sentTypes())
                .development(development)
                .production(production)
                .build();
    }

    BitbucketUpdateBranchingModelConfigForProjectPayload projectPayload() {
        return BitbucketUpdateBranchingModelConfigForProjectPayloadBuilder.builder()
                .branchTypes(sentTypes())
                .development(development)
                .production(production)
                .build();
    }

    private @Nullable List<BitbucketBranchingModelSettingsBranchType> sentTypes() {
        return types.isEmpty() ? null : List.copyOf(types.values());
    }

    private void add(final BitbucketBranchingModelSettingsBranchType type) {
        if (types.putIfAbsent(type.kind(), type) != null) {
            throw new IllegalArgumentException("The branch type " + type.kind() + " is already set");
        }
    }

    private static void requireKnown(final BitbucketBranchingModelSettingsBranchTypeKind kind) {
        if (requireNonNull(kind, "kind") == BitbucketBranchingModelSettingsBranchTypeKind.UNRECOGNIZED) {
            throw new IllegalArgumentException("kind must not be UNRECOGNIZED");
        }
    }

    private static BitbucketBranchingModelSettingsDevelopment development(
            final OptionalNull<String> name, final boolean useMainBranch) {
        return BitbucketBranchingModelSettingsDevelopmentBuilder.builder()
                .name(name)
                .useMainbranch(useMainBranch)
                .build();
    }

    private static BitbucketBranchingModelSettingsProduction production(
            final OptionalNull<String> name, final boolean useMainBranch) {
        return BitbucketBranchingModelSettingsProductionBuilder.builder()
                .name(name)
                .useMainbranch(useMainBranch)
                .enabled(true)
                .build();
    }
}
