package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettings;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelBranchTypeBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelDevelopmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelProductionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class ProjectBranchingModelTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Project project =
            BitbucketSdk.of(bitbucket).workspace("my-workspace").project("PRJ");

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketProjectBranchingModel response = BitbucketProjectBranchingModelBuilder.builder()
                .development(BitbucketProjectBranchingModelDevelopmentBuilder.builder()
                        .name("develop")
                        .build())
                .production(BitbucketProjectBranchingModelProductionBuilder.builder()
                        .name("main")
                        .build())
                .branchTypes(List.of(BitbucketProjectBranchingModelBranchTypeBuilder.builder()
                        .kind(BitbucketProjectBranchingModelBranchTypeKind.FEATURE)
                        .prefix("feature/")
                        .build()))
                .build();

        final ProjectBranchingModel sut = new ProjectBranchingModel(project, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.project()).isSameAs(project);
            softly.assertThat(sut.developmentBranch()).contains("develop");
            softly.assertThat(sut.productionBranch()).contains("main");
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
        final ProjectBranchingModel sut = new ProjectBranchingModel(
                project, BitbucketProjectBranchingModelBuilder.builder().build());

        assertSoftly(softly -> {
            softly.assertThat(sut.developmentBranch()).isEmpty();
            softly.assertThat(sut.productionBranch()).isEmpty();
            softly.assertThat(sut.prefix(BitbucketBranchingModelBranchTypeKind.FEATURE))
                    .isEmpty();
        });
    }

    @Test
    void developmentBranch_shouldBeEmpty_whenTheNameIsBlank() {
        final ProjectBranchingModel sut = new ProjectBranchingModel(
                project,
                BitbucketProjectBranchingModelBuilder.builder()
                        .development(BitbucketProjectBranchingModelDevelopmentBuilder.builder()
                                .name("")
                                .build())
                        .production(BitbucketProjectBranchingModelProductionBuilder.builder()
                                .name(" ")
                                .build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(sut.developmentBranch()).isEmpty();
            softly.assertThat(sut.productionBranch()).isEmpty();
        });
    }

    @Test
    void developmentBranch_shouldBeEmpty_whenItFollowsTheMainBranch() {
        final ProjectBranchingModel sut = new ProjectBranchingModel(
                project,
                BitbucketProjectBranchingModelBuilder.builder()
                        .development(BitbucketProjectBranchingModelDevelopmentBuilder.builder()
                                .useMainbranch(true)
                                .build())
                        .production(BitbucketProjectBranchingModelProductionBuilder.builder()
                                .useMainbranch(true)
                                .build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(sut.developmentBranch()).isEmpty();
            softly.assertThat(sut.productionBranch()).isEmpty();
        });
    }

    @Test
    void prefix_shouldThrowNullPointerException_whenTheKindIsNull() {
        final ProjectBranchingModel sut = new ProjectBranchingModel(
                project, BitbucketProjectBranchingModelBuilder.builder().build());

        final Throwable thrown = catchThrowable(() -> sut.prefix(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }

    @Test
    void branchingModel_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForProject("my-workspace", "PRJ"))
                .thenReturn(Optional.empty());

        final Optional<ProjectBranchingModel> result = project.branchingModel();

        assertThat(result).isEmpty();
    }

    @Test
    void refresh_shouldReturnTheReloadedModel_whenItExists() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForProject("my-workspace", "PRJ"))
                .thenReturn(Optional.of(BitbucketProjectBranchingModelBuilder.builder()
                        .type("again")
                        .build()));

        final ProjectBranchingModel result = new ProjectBranchingModel(
                        project, BitbucketProjectBranchingModelBuilder.builder().build())
                .refresh();

        assertThat(result.response().type()).isEqualTo("again");
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheModelIsGone() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForProject("my-workspace", "PRJ"))
                .thenReturn(Optional.empty());
        final ProjectBranchingModel sut = new ProjectBranchingModel(
                project, BitbucketProjectBranchingModelBuilder.builder().build());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void branchingModelSettings_shouldReturnTheRecord_whenBitbucketHasIt() throws IOException {
        final BitbucketBranchingModelSettings settings =
                BitbucketBranchingModelSettingsBuilder.builder().build();
        when(bitbucket.branchingModel().getBranchingModelConfigForProject("my-workspace", "PRJ"))
                .thenReturn(Optional.of(settings));

        final Optional<BitbucketBranchingModelSettings> result = project.branchingModelSettings();

        assertThat(result).containsSame(settings);
    }
}
