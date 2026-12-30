package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsDevelopment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsProduction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketUpdateBranchingModelConfigForProjectPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.json.OptionalNull;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

@UnitTest
class ProjectBranchingModelUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final ProjectBranchingModel model = new ProjectBranchingModel(
            BitbucketSdk.of(bitbucket).workspace("my-workspace").project("PRJ"),
            BitbucketProjectBranchingModelBuilder.builder().build());

    @Test
    void send_shouldReadTheModelAfterTheChange_whenCalled() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForProject("my-workspace", "PRJ"))
                .thenReturn(Optional.of(BitbucketProjectBranchingModelBuilder.builder()
                        .type("after")
                        .build()));

        final ProjectBranchingModel result =
                model.update().developmentBranch("develop").send();

        final InOrder order = inOrder(bitbucket.branchingModel());
        order.verify(bitbucket.branchingModel())
                .updateBranchingModelConfigForProject(
                        eq("my-workspace"), eq("PRJ"), any(BitbucketUpdateBranchingModelConfigForProjectPayload.class));
        order.verify(bitbucket.branchingModel()).getBranchingModelForProject("my-workspace", "PRJ");
        assertThat(result.response().type()).isEqualTo("after");
    }

    @Test
    void send_shouldThrowIllegalStateException_whenTheModelIsGoneAfterTheChange() throws IOException {
        when(bitbucket.branchingModel().getBranchingModelForProject("my-workspace", "PRJ"))
                .thenReturn(Optional.empty());
        final ProjectBranchingModelUpdate sut = model.update().disableProduction();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingIsSet() {
        final ProjectBranchingModelUpdate sut = model.update();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void developmentBranch_shouldSendTheName_whenSet() throws IOException {
        final var result = sent(model.update().developmentBranch("develop"));

        assertSoftly(softly -> {
            softly.assertThat(result.development())
                    .isEqualTo(new BitbucketBranchingModelSettingsDevelopment(null, OptionalNull.of("develop"), false));
            softly.assertThat(result.production()).isNull();
            softly.assertThat(result.branchTypes()).isNull();
        });
    }

    @Test
    void useMainBranchForDevelopment_shouldSendANullName_whenCalledAfterABranch() throws IOException {
        final var result = sent(model.update().developmentBranch("develop").useMainBranchForDevelopment());

        assertThat(result.development())
                .isEqualTo(new BitbucketBranchingModelSettingsDevelopment(null, OptionalNull.ofNull(), true));
    }

    @Test
    void productionBranch_shouldAlsoEnableIt_whenSet() throws IOException {
        final var named = sent(model.update().productionBranch("main"));
        final var main = sent(model.update().useMainBranchForProduction());

        assertSoftly(softly -> {
            softly.assertThat(named.production())
                    .isEqualTo(
                            new BitbucketBranchingModelSettingsProduction(null, OptionalNull.of("main"), false, true));
            softly.assertThat(main.production())
                    .isEqualTo(new BitbucketBranchingModelSettingsProduction(null, OptionalNull.ofNull(), true, true));
        });
    }

    @Test
    void disableProduction_shouldSendEnabledFalse_whenCalled() throws IOException {
        final var result = sent(model.update().productionBranch("main").disableProduction());

        assertThat(result.production())
                .isEqualTo(new BitbucketBranchingModelSettingsProduction(null, null, null, false));
    }

    @Test
    void branchType_shouldNameItsKind_whenSet() throws IOException {
        final var result = sent(model.update()
                .branchType(BitbucketBranchingModelSettingsBranchTypeKind.FEATURE, "feature/")
                .disableBranchType(BitbucketBranchingModelSettingsBranchTypeKind.HOTFIX));

        assertThat(result.branchTypes())
                .isEqualTo(List.of(
                        new BitbucketBranchingModelSettingsBranchType(
                                true, BitbucketBranchingModelSettingsBranchTypeKind.FEATURE, "feature/"),
                        new BitbucketBranchingModelSettingsBranchType(
                                false, BitbucketBranchingModelSettingsBranchTypeKind.HOTFIX, null)));
    }

    @Test
    void branchType_shouldThrowIllegalArgumentException_whenAKindIsSetTwice() {
        final ProjectBranchingModelUpdate sut =
                model.update().branchType(BitbucketBranchingModelSettingsBranchTypeKind.FEATURE, "feature/");

        final Throwable again =
                catchThrowable(() -> sut.branchType(BitbucketBranchingModelSettingsBranchTypeKind.FEATURE, "other/"));
        final Throwable disabled =
                catchThrowable(() -> sut.disableBranchType(BitbucketBranchingModelSettingsBranchTypeKind.FEATURE));

        assertSoftly(softly -> {
            softly.assertThat(again).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(disabled).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void arguments_shouldBeRefused_whenNotUsable() {
        final ProjectBranchingModelUpdate sut = model.update();

        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> sut.developmentBranch(null)))
                    .isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> sut.developmentBranch(" ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.productionBranch(" ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.branchType(null, "x/")))
                    .isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(
                            () -> sut.branchType(BitbucketBranchingModelSettingsBranchTypeKind.UNRECOGNIZED, "x/")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(
                            () -> sut.branchType(BitbucketBranchingModelSettingsBranchTypeKind.RELEASE, " ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(
                            () -> sut.disableBranchType(BitbucketBranchingModelSettingsBranchTypeKind.UNRECOGNIZED)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(sut::send)).isInstanceOf(IllegalStateException.class);
        });
    }

    private BitbucketUpdateBranchingModelConfigForProjectPayload sent(final ProjectBranchingModelUpdate update)
            throws IOException {
        clearInvocations(bitbucket.branchingModel());
        when(bitbucket.branchingModel().getBranchingModelForProject("my-workspace", "PRJ"))
                .thenReturn(Optional.of(
                        BitbucketProjectBranchingModelBuilder.builder().build()));
        update.send();
        final ArgumentCaptor<BitbucketUpdateBranchingModelConfigForProjectPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateBranchingModelConfigForProjectPayload.class);
        verify(bitbucket.branchingModel())
                .updateBranchingModelConfigForProject(eq("my-workspace"), eq("PRJ"), payload.capture());
        return payload.getValue();
    }
}
