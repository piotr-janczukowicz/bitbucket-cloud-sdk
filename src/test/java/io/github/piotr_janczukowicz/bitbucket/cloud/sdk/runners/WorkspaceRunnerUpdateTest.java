package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.UUID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.runner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunner;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateWorkspaceRunnerPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class WorkspaceRunnerUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = BitbucketSdk.of(bitbucket).workspace(WORKSPACE);
    private final WorkspaceRunner sut = new WorkspaceRunner(workspace, runner("linux-1", List.of("linux")));

    @Test
    void send_shouldReturnTheRunner_whenBitbucketAnswers() throws IOException {
        final BitbucketPipelineRunner answer = runner(UUID);
        when(bitbucket.pipelines().updateWorkspaceRunner(eq(WORKSPACE), eq(UUID), any()))
                .thenReturn(answer);

        final WorkspaceRunner result = sut.update().name("linux-2").send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(UUID);
            softly.assertThat(result.response()).isSameAs(answer);
        });
    }

    @Test
    void send_shouldSendTheHeldNameAlong_whenOnlyTheLabelsAreSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateWorkspaceRunnerPayload> payload = updated();

        final WorkspaceRunner result =
                sut.update().labels(List.of("self.hosted", "arm")).send();

        assertSoftly(softly -> {
            softly.assertThat(result.workspace()).isSameAs(workspace);
            softly.assertThat(payload.getValue().name()).isEqualTo("linux-1");
            softly.assertThat(payload.getValue().labels()).containsExactly("self.hosted", "arm");
            softly.assertThat(payload.getValue().state()).isNull();
            softly.assertThat(payload.getValue().uuid()).isNull();
        });
    }

    @Test
    void send_shouldSendTheHeldLabelsAlong_whenOnlyTheNameIsSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateWorkspaceRunnerPayload> payload = updated();

        sut.update().name("linux-2").send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().name()).isEqualTo("linux-2");
            softly.assertThat(payload.getValue().labels()).containsExactly("linux");
        });
    }

    @Test
    void send_shouldLeaveOutTheLabels_whenNoneAreHeldAndOnlyTheNameIsSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateWorkspaceRunnerPayload> payload = updated();

        new WorkspaceRunner(workspace, runner(UUID)).update().name("linux-2").send();

        assertThat(payload.getValue().labels()).isNull();
    }

    @Test
    void send_shouldLeaveOutTheName_whenNoneIsHeldAndOnlyTheLabelsAreSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateWorkspaceRunnerPayload> payload = updated();

        new WorkspaceRunner(workspace, runner(UUID)).update().labels(List.of()).send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().name()).isNull();
            softly.assertThat(payload.getValue().labels()).isEmpty();
        });
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingIsSet() {
        final WorkspaceRunnerUpdate update = sut.update();

        final Throwable thrown = catchThrowable(update::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("There is nothing to update");
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void name_shouldThrowBeforeARequest_whenItIsMissing(final String name) {
        final Throwable thrown = catchThrowable(() -> sut.update().name(name));

        assertThat(thrown).hasMessageContaining("name");
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void labels_shouldThrowBeforeARequest_whenOneIsMissing(final String label) {
        final Throwable thrown = catchThrowable(() -> sut.update().labels(Arrays.asList("linux", label)));

        assertThat(thrown).hasMessageContaining("labels");
        verifyNoInteractions(bitbucket);
    }

    private ArgumentCaptor<BitbucketUpdateWorkspaceRunnerPayload> updated() throws IOException {
        final ArgumentCaptor<BitbucketUpdateWorkspaceRunnerPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateWorkspaceRunnerPayload.class);
        final BitbucketPipelineRunner answer = runner(UUID);
        when(bitbucket.pipelines().updateWorkspaceRunner(eq(WORKSPACE), eq(UUID), payload.capture()))
                .thenReturn(answer);
        return payload;
    }
}
