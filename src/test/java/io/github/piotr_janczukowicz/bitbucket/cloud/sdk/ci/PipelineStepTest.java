package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.PIPELINE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.STEP;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.pipeline;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.step;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStep;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedErrorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedExpiredBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedFailedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedNotRunBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedResultUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedStoppedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedSuccessfulBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateInProgressBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStatePendingBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStatePendingStageBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStatePendingStageName;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateReadyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateUnknown;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class PipelineStepTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Pipeline pipeline = new Pipeline(repository(bitbucket), pipeline(PIPELINE));

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final String uuid) {
        final BitbucketPipelineStep response = step(uuid);

        final Throwable thrown = catchThrowable(() -> new PipelineStep(pipeline, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no UUID");
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant started = Instant.parse("2026-01-01T10:00:00Z");
        final Instant completed = Instant.parse("2026-01-01T11:00:00Z");
        final BitbucketPipelineStepState state =
                BitbucketPipelineStepStateReadyBuilder.builder().build();
        final BitbucketPipelineStep response = BitbucketPipelineStepBuilder.builder()
                .uuid(STEP)
                .name("Build")
                .state(state)
                .startedOn(started)
                .completedOn(completed)
                .build();

        final PipelineStep sut = new PipelineStep(pipeline, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.pipeline()).isSameAs(pipeline);
            softly.assertThat(sut.id()).isEqualTo(STEP);
            softly.assertThat(sut.name()).contains("Build");
            softly.assertThat(sut.status()).containsSame(state);
            softly.assertThat(sut.startedAt()).contains(started);
            softly.assertThat(sut.completedAt()).contains(completed);
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheUuid() {
        final PipelineStep sut = new PipelineStep(pipeline, step(STEP));

        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEmpty();
            softly.assertThat(sut.status()).isEmpty();
            softly.assertThat(sut.startedAt()).isEmpty();
            softly.assertThat(sut.completedAt()).isEmpty();
            softly.assertThat(sut.isCompleted()).isFalse();
            softly.assertThat(sut.isSuccessful()).isFalse();
            softly.assertThat(sut.isPaused()).isFalse();
        });
    }

    @ParameterizedTest
    @EnumSource(
            value = BitbucketPipelineStepStatePendingStageName.class,
            names = {"PAUSED", "HALTED"})
    void isPaused_shouldBeTrue_whenTheStageIsPausedOrHalted(final BitbucketPipelineStepStatePendingStageName name) {
        final PipelineStep sut = new PipelineStep(pipeline, step(pending(name)));

        assertSoftly(softly -> {
            softly.assertThat(sut.isPaused()).isTrue();
            softly.assertThat(sut.isCompleted()).isFalse();
        });
    }

    static Stream<BitbucketPipelineStepState> statesThatAreNotPaused() {
        return Stream.of(
                BitbucketPipelineStepStatePendingBuilder.builder().build(),
                pending(null),
                pending(BitbucketPipelineStepStatePendingStageName.UNRECOGNIZED),
                BitbucketPipelineStepStateReadyBuilder.builder().build(),
                BitbucketPipelineStepStateInProgressBuilder.builder().build(),
                new BitbucketPipelineStepStateUnknown(Map.of("type", "step_state_new")));
    }

    @ParameterizedTest
    @MethodSource("statesThatAreNotPaused")
    void isPaused_shouldBeFalse_whenTheStepIsNotPaused(final BitbucketPipelineStepState state) {
        final PipelineStep sut = new PipelineStep(pipeline, step(state));

        assertSoftly(softly -> {
            softly.assertThat(sut.isPaused()).isFalse();
            softly.assertThat(sut.isCompleted()).isFalse();
            softly.assertThat(sut.isSuccessful()).isFalse();
        });
    }

    @Test
    void isSuccessful_shouldBeTrue_whenTheResultIsSuccessful() {
        final PipelineStep sut = new PipelineStep(
                pipeline,
                step(completed(BitbucketPipelineStepStateCompletedSuccessfulBuilder.builder()
                        .build())));

        assertSoftly(softly -> {
            softly.assertThat(sut.isSuccessful()).isTrue();
            softly.assertThat(sut.isCompleted()).isTrue();
        });
    }

    @Test
    void isSuccessful_shouldBeFalse_whenTheStepWasNotRun() {
        final PipelineStep sut = new PipelineStep(
                pipeline,
                step(completed(BitbucketPipelineStepStateCompletedNotRunBuilder.builder()
                        .build())));

        assertSoftly(softly -> {
            softly.assertThat(sut.isSuccessful()).isFalse();
            softly.assertThat(sut.isCompleted()).isTrue();
        });
    }

    static Stream<BitbucketPipelineStepStateCompletedResult> resultsThatAreNotSuccessful() {
        return Stream.of(
                null,
                BitbucketPipelineStepStateCompletedFailedBuilder.builder().build(),
                BitbucketPipelineStepStateCompletedErrorBuilder.builder().build(),
                BitbucketPipelineStepStateCompletedStoppedBuilder.builder().build(),
                BitbucketPipelineStepStateCompletedExpiredBuilder.builder().build(),
                new BitbucketPipelineStepStateCompletedResultUnknown(Map.of("type", "result_new")));
    }

    @ParameterizedTest
    @MethodSource("resultsThatAreNotSuccessful")
    void isCompleted_shouldBeTrue_whenTheResultIsNotSuccessful(final BitbucketPipelineStepStateCompletedResult result) {
        final PipelineStep sut = new PipelineStep(pipeline, step(completed(result)));

        assertSoftly(softly -> {
            softly.assertThat(sut.isCompleted()).isTrue();
            softly.assertThat(sut.isSuccessful()).isFalse();
        });
    }

    @Test
    void log_shouldReturnTheTextOfTheStepLog_whenCalled() throws IOException {
        when(bitbucket.pipelines().getPipelineStepLogForRepository(WORKSPACE, SLUG, PIPELINE, STEP))
                .thenReturn("step log");

        final String log = new PipelineStep(pipeline, step(STEP)).log();

        assertThat(log).isEqualTo("step log");
    }

    @Test
    void log_shouldReturnTheTextOfTheContainerLog_whenGivenAContainer() throws IOException {
        when(bitbucket.pipelines().getPipelineContainerLog(WORKSPACE, SLUG, PIPELINE, STEP, "{c-1}"))
                .thenReturn("container log");

        final String log = new PipelineStep(pipeline, step(STEP)).log("{c-1}");

        assertThat(log).isEqualTo("container log");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void log_shouldSendNoRequest_whenTheContainerIdIsMissing(final String containerId) {
        final PipelineStep sut = new PipelineStep(pipeline, step(STEP));

        final Throwable thrown = catchThrowable(() -> sut.log(containerId));

        assertThat(thrown).hasMessageContaining("containerId");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void start_shouldStartTheStep_whenCalled() throws IOException {
        new PipelineStep(pipeline, step(STEP)).start();

        verify(bitbucket.pipelines()).startPipelineStepForRepository(WORKSPACE, SLUG, PIPELINE, STEP);
    }

    @Test
    void refresh_shouldLoadTheStepById_whenCalled() throws IOException {
        final BitbucketPipelineStep fresh = step(STEP);
        when(bitbucket.pipelines().getPipelineStepForRepository(WORKSPACE, SLUG, PIPELINE, STEP))
                .thenReturn(Optional.of(fresh));

        final PipelineStep result = new PipelineStep(pipeline, step(STEP)).refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheStepIsGone() throws IOException {
        when(bitbucket.pipelines().getPipelineStepForRepository(WORKSPACE, SLUG, PIPELINE, STEP))
                .thenReturn(Optional.empty());
        final PipelineStep sut = new PipelineStep(pipeline, step(STEP));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Step {s-1} is gone");
    }

    private static BitbucketPipelineStepState pending(final BitbucketPipelineStepStatePendingStageName name) {
        return BitbucketPipelineStepStatePendingBuilder.builder()
                .stage(BitbucketPipelineStepStatePendingStageBuilder.builder()
                        .name(name)
                        .build())
                .build();
    }

    private static BitbucketPipelineStepState completed(final BitbucketPipelineStepStateCompletedResult result) {
        return BitbucketPipelineStepStateCompletedBuilder.builder()
                .result(result)
                .build();
    }
}
