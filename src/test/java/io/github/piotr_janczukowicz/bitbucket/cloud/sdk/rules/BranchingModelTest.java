package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBranchTypeBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelDevelopmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelProductionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettings;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelBranchTypeBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelDevelopmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelProductionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Branch;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class BranchingModelTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketBranchingModel response = BitbucketBranchingModelBuilder.builder()
                .development(BitbucketBranchingModelDevelopmentBuilder.builder()
                        .name("develop")
                        .branch(branch("develop"))
                        .build())
                .production(BitbucketBranchingModelProductionBuilder.builder()
                        .name("main")
                        .branch(branch("main"))
                        .build())
                .branchTypes(List.of(BitbucketBranchingModelBranchTypeBuilder.builder()
                        .kind(BitbucketBranchingModelBranchTypeKind.FEATURE)
                        .prefix("feature/")
                        .build()))
                .build();

        final BranchingModel sut = new BranchingModel(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.developmentBranch()).map(Branch::name).contains("develop");
            softly.assertThat(sut.productionBranch()).map(Branch::name).contains("main");
            softly.assertThat(sut.prefix(BitbucketBranchingModelBranchTypeKind.FEATURE))
                    .contains("feature/");
            softly.assertThat(sut.prefix(BitbucketBranchingModelBranchTypeKind.HOTFIX))
                    .isEmpty();
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasNoOptionalField() {
        final BranchingModel sut = new BranchingModel(
                repository, BitbucketBranchingModelBuilder.builder().build());

        assertSoftly(softly -> {
            softly.assertThat(sut.developmentBranch()).isEmpty();
            softly.assertThat(sut.productionBranch()).isEmpty();
            softly.assertThat(sut.prefix(BitbucketBranchingModelBranchTypeKind.FEATURE))
                    .isEmpty();
        });
    }

    @Test
    void developmentBranch_shouldBeEmpty_whenTheBranchIsMissing() {
        final BranchingModel sut = new BranchingModel(
                repository,
                BitbucketBranchingModelBuilder.builder()
                        .development(BitbucketBranchingModelDevelopmentBuilder.builder()
                                .name("develop")
                                .build())
                        .production(BitbucketBranchingModelProductionBuilder.builder()
                                .name("main")
                                .build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(sut.developmentBranch()).isEmpty();
            softly.assertThat(sut.productionBranch()).isEmpty();
        });
    }

    @Test
    void developmentBranch_shouldBeEmpty_whenTheBranchHasNoName() {
        final BranchingModel sut = new BranchingModel(
                repository,
                BitbucketBranchingModelBuilder.builder()
                        .development(BitbucketBranchingModelDevelopmentBuilder.builder()
                                .name("develop")
                                .branch(branch(null))
                                .build())
                        .production(BitbucketBranchingModelProductionBuilder.builder()
                                .name("main")
                                .branch(branch(" "))
                                .build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(sut.developmentBranch()).isEmpty();
            softly.assertThat(sut.productionBranch()).isEmpty();
        });
    }

    @Test
    void prefix_shouldThrowNullPointerException_whenTheKindIsNull() {
        final BranchingModel sut = new BranchingModel(
                repository, BitbucketBranchingModelBuilder.builder().build());

        final Throwable thrown = catchThrowable(() -> sut.prefix(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }

    @Test
    void branchingModel_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.empty());

        final Optional<BranchingModel> result = repository.branchingModel();

        assertThat(result).isEmpty();
    }

    @Test
    void effectiveBranchingModel_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.branchingModel().getEffectiveBranchingModelForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.empty());

        final Optional<BranchingModel> result = repository.effectiveBranchingModel();

        assertThat(result).isEmpty();
    }

    @Test
    void effectiveBranchingModel_shouldGiveTheSameObject_whenRead() throws IOException {
        final BitbucketEffectiveRepoBranchingModel effective = BitbucketEffectiveRepoBranchingModelBuilder.builder()
                .type("effective_repo_branching_model")
                .development(BitbucketEffectiveRepoBranchingModelDevelopmentBuilder.builder()
                        .name("develop")
                        .branch(branch("develop"))
                        .useMainbranch(true)
                        .build())
                .production(BitbucketEffectiveRepoBranchingModelProductionBuilder.builder()
                        .name("main")
                        .branch(branch("main"))
                        .useMainbranch(true)
                        .build())
                .branchTypes(List.of(BitbucketEffectiveRepoBranchingModelBranchTypeBuilder.builder()
                        .kind(BitbucketEffectiveRepoBranchingModelBranchTypeKind.BUGFIX)
                        .prefix("bugfix/")
                        .build()))
                .additionalProperties(Map.of("links", "x"))
                .build();
        when(bitbucket.branchingModel().getEffectiveBranchingModelForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.of(effective));

        final BranchingModel result = repository.effectiveBranchingModel().orElseThrow();

        assertThat(result.response())
                .isEqualTo(BitbucketBranchingModelBuilder.builder()
                        .type("effective_repo_branching_model")
                        .development(BitbucketBranchingModelDevelopmentBuilder.builder()
                                .name("develop")
                                .branch(branch("develop"))
                                .useMainbranch(true)
                                .build())
                        .production(BitbucketBranchingModelProductionBuilder.builder()
                                .name("main")
                                .branch(branch("main"))
                                .useMainbranch(true)
                                .build())
                        .branchTypes(List.of(BitbucketBranchingModelBranchTypeBuilder.builder()
                                .kind(BitbucketBranchingModelBranchTypeKind.BUGFIX)
                                .prefix("bugfix/")
                                .build()))
                        .additionalProperties(Map.of("links", "x"))
                        .build());
    }

    @Test
    void effectiveBranchingModel_shouldLeaveOutWhatIsMissing_whenTheAnswerHasNoParts() throws IOException {
        when(bitbucket.branchingModel().getEffectiveBranchingModelForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.of(
                        BitbucketEffectiveRepoBranchingModelBuilder.builder().build()));

        final BranchingModel result = repository.effectiveBranchingModel().orElseThrow();

        assertThat(result.response())
                .isEqualTo(BitbucketBranchingModelBuilder.builder().build());
    }

    @Test
    void refresh_shouldReadTheRepositoryModel_whenTheModelCameFromIt() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.of(
                        BitbucketBranchingModelBuilder.builder().type("own").build()));

        final BranchingModel result = new BranchingModel(
                        repository, BitbucketBranchingModelBuilder.builder().build())
                .refresh();

        assertThat(result.response().type()).isEqualTo("own");
    }

    @Test
    void refresh_shouldReadTheKindItCameFrom_whenTheModelIsEffective() throws IOException {
        when(bitbucket.branchingModel().getEffectiveBranchingModelForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.of(BitbucketEffectiveRepoBranchingModelBuilder.builder()
                        .type("first")
                        .build()))
                .thenReturn(Optional.of(BitbucketEffectiveRepoBranchingModelBuilder.builder()
                        .type("second")
                        .build()));
        final BranchingModel sut = repository.effectiveBranchingModel().orElseThrow();

        final BranchingModel result = sut.refresh();

        assertThat(result.response().type()).isEqualTo("second");
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheModelIsGone() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.empty());
        final BranchingModel sut = new BranchingModel(
                repository, BitbucketBranchingModelBuilder.builder().build());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void branchingModelSettings_shouldReturnTheRecord_whenBitbucketHasIt() throws IOException {
        final BitbucketBranchingModelSettings settings =
                BitbucketBranchingModelSettingsBuilder.builder().build();
        when(bitbucket.branchingModel().getBranchingModelConfigForRepository("my-workspace", "my-repo"))
                .thenReturn(Optional.of(settings));

        final Optional<BitbucketBranchingModelSettings> result = repository.branchingModelSettings();

        assertThat(result).containsSame(settings);
    }

    private static BitbucketBranch branch(final String name) {
        return BitbucketBranchBuilder.builder().name(name).build();
    }
}
