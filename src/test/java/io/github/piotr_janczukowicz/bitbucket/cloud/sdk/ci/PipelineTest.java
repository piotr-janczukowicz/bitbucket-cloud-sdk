package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.PIPELINE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.STEP;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.completed;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.pipeline;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.step;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineCommitTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelinePullRequestTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedErrorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedExpiredBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedFailedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedResultUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedStoppedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedSuccessfulBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateInProgressBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStatePendingBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineTargetUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketListPipelinesForRepositoryFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

@UnitTest
class PipelineTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final String uuid) {
        final BitbucketPipeline response = pipeline(uuid);

        final Throwable thrown = catchThrowable(() -> new Pipeline(repository, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no UUID");
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2026-01-01T10:00:00Z");
        final Instant completed = Instant.parse("2026-01-01T11:00:00Z");
        final BitbucketPipelineState state = completed((BitbucketPipelineStateCompletedResult) null);
        final BitbucketPipeline response = BitbucketPipelineBuilder.builder()
                .uuid(PIPELINE)
                .buildNumber(7)
                .state(state)
                .creator(BitbucketAccountBuilder.builder().uuid("{u-1}").build())
                .createdOn(created)
                .completedOn(completed)
                .build();

        final Pipeline sut = new Pipeline(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.id()).isEqualTo(PIPELINE);
            softly.assertThat(sut.buildNumber()).hasValue(7);
            softly.assertThat(sut.status()).containsSame(state);
            softly.assertThat(sut.creator().map(User::id)).contains("{u-1}");
            softly.assertThat(sut.createdAt()).contains(created);
            softly.assertThat(sut.completedAt()).contains(completed);
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheUuid() {
        final Pipeline sut = new Pipeline(repository, pipeline(PIPELINE));

        assertSoftly(softly -> {
            softly.assertThat(sut.buildNumber()).isEmpty();
            softly.assertThat(sut.status()).isEmpty();
            softly.assertThat(sut.ref()).isEmpty();
            softly.assertThat(sut.commit()).isEmpty();
            softly.assertThat(sut.creator()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.completedAt()).isEmpty();
        });
    }

    @Test
    void isSuccessful_shouldBeTrue_whenTheResultIsSuccessful() {
        final Pipeline sut = new Pipeline(
                repository,
                pipeline(completed(BitbucketPipelineStateCompletedSuccessfulBuilder.builder()
                        .build())));

        assertSoftly(softly -> {
            softly.assertThat(sut.isSuccessful()).isTrue();
            softly.assertThat(sut.isCompleted()).isTrue();
        });
    }

    static Stream<BitbucketPipelineState> statesThatAreNotDone() {
        return Stream.of(
                null,
                BitbucketPipelineStatePendingBuilder.builder().build(),
                BitbucketPipelineStateInProgressBuilder.builder().build(),
                new BitbucketPipelineStateUnknown(Map.of("type", "pipeline_state_new")));
    }

    @ParameterizedTest
    @MethodSource("statesThatAreNotDone")
    void isSuccessful_shouldBeFalse_whenThePipelineIsNotDone(final BitbucketPipelineState state) {
        final Pipeline sut = new Pipeline(repository, pipeline(state));

        assertSoftly(softly -> {
            softly.assertThat(sut.isSuccessful()).isFalse();
            softly.assertThat(sut.isCompleted()).isFalse();
        });
    }

    static Stream<BitbucketPipelineStateCompletedResult> resultsThatAreNotSuccessful() {
        return Stream.of(
                null,
                BitbucketPipelineStateCompletedFailedBuilder.builder().build(),
                BitbucketPipelineStateCompletedErrorBuilder.builder().build(),
                BitbucketPipelineStateCompletedStoppedBuilder.builder().build(),
                BitbucketPipelineStateCompletedExpiredBuilder.builder().build(),
                new BitbucketPipelineStateCompletedResultUnknown(Map.of("type", "result_new")));
    }

    @ParameterizedTest
    @MethodSource("resultsThatAreNotSuccessful")
    void isCompleted_shouldBeTrue_whenTheResultIsAFailure(final BitbucketPipelineStateCompletedResult result) {
        final Pipeline sut = new Pipeline(repository, pipeline(completed(result)));

        assertSoftly(softly -> {
            softly.assertThat(sut.isCompleted()).isTrue();
            softly.assertThat(sut.isSuccessful()).isFalse();
        });
    }

    @Test
    void ref_shouldBeTheBranch_whenTheTargetIsARef() {
        final Pipeline sut = new Pipeline(
                repository,
                pipeline(BitbucketPipelineRefTargetBuilder.builder()
                        .refName("main")
                        .build()));

        final Optional<String> ref = sut.ref();

        assertThat(ref).contains("main");
    }

    @Test
    void ref_shouldBeTheSourceBranch_whenTheTargetIsAPullRequest() {
        final Pipeline sut = new Pipeline(
                repository,
                pipeline(BitbucketPipelinePullRequestTargetBuilder.builder()
                        .source("feature/login")
                        .destination("main")
                        .build()));

        final Optional<String> ref = sut.ref();

        assertThat(ref).contains("feature/login");
    }

    @Test
    void ref_shouldBeEmpty_whenTheTargetIsACommit() {
        final Pipeline sut = new Pipeline(
                repository,
                pipeline(BitbucketPipelineCommitTargetBuilder.builder().build()));

        assertSoftly(softly -> {
            softly.assertThat(sut.ref()).isEmpty();
            softly.assertThat(sut.commit()).isEmpty();
        });
    }

    static Stream<BitbucketPipelineTarget> targetsWithACommit() {
        return Stream.of(
                BitbucketPipelineRefTargetBuilder.builder().commit(commit(HASH)).build(),
                BitbucketPipelineCommitTargetBuilder.builder()
                        .commit(commit(HASH))
                        .build(),
                BitbucketPipelinePullRequestTargetBuilder.builder()
                        .commit(commit(HASH))
                        .destinationCommit(commit("0000000"))
                        .build());
    }

    @ParameterizedTest
    @MethodSource("targetsWithACommit")
    void commit_shouldBeAHandle_whenTheTargetNamesOne(final BitbucketPipelineTarget target) {
        final Pipeline sut = new Pipeline(repository, pipeline(target));

        final Optional<Commit> commit = sut.commit();

        assertThat(commit.map(Commit::sha)).contains(HASH);
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "{r-2}")
    void commit_shouldBelongToTheRepositoryItNames_whenItIsAFork(final String uuid) {
        final Pipeline sut = new Pipeline(
                repository,
                pipeline(BitbucketPipelinePullRequestTargetBuilder.builder()
                        .commit(BitbucketCommitBuilder.builder()
                                .hash(HASH)
                                .repository(BitbucketRepositoryBuilder.builder()
                                        .fullName("other/fork")
                                        .uuid(uuid)
                                        .build())
                                .build())
                        .build()));

        final Commit commit = sut.commit().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(commit.repository().workspace().slug()).isEqualTo("other");
            softly.assertThat(commit.repository().id()).isEqualTo(uuid == null ? "fork" : uuid);
        });
    }

    @Test
    void commit_shouldBelongToThePipelinesRepository_whenItNamesNone() {
        final Pipeline sut = new Pipeline(
                repository,
                pipeline(BitbucketPipelineCommitTargetBuilder.builder()
                        .commit(commit(HASH))
                        .build()));

        final Commit commit = sut.commit().orElseThrow();

        assertThat(commit.repository()).isSameAs(repository);
    }

    @Test
    void ref_shouldBeEmpty_whenTheTargetIsUnknown() {
        final Pipeline sut =
                new Pipeline(repository, pipeline(new BitbucketPipelineTargetUnknown(Map.of("type", "target_new"))));

        assertSoftly(softly -> {
            softly.assertThat(sut.ref()).isEmpty();
            softly.assertThat(sut.commit()).isEmpty();
        });
    }

    @Test
    void steps_shouldLeaveOutAnEntryWithoutAUuid_whenListed() throws IOException {
        when(bitbucket.pipelines().listPipelineStepsForRepository(WORKSPACE, SLUG, PIPELINE).stream())
                .thenReturn(Stream.of(step((String) null), step(" "), step(STEP)));
        final Pipeline sut = new Pipeline(repository, pipeline(PIPELINE));

        final List<PipelineStep> steps = sut.steps().toList();

        assertSoftly(softly -> {
            softly.assertThat(steps).extracting(PipelineStep::id).containsExactly(STEP);
            softly.assertThat(steps).extracting(PipelineStep::pipeline).containsExactly(sut);
        });
    }

    @Test
    void step_shouldBeTheFoundStep_whenBitbucketHasIt() throws IOException {
        when(bitbucket.pipelines().getPipelineStepForRepository(WORKSPACE, SLUG, PIPELINE, STEP))
                .thenReturn(Optional.of(step(STEP)));

        final Optional<PipelineStep> step = new Pipeline(repository, pipeline(PIPELINE)).step(STEP);

        assertThat(step.map(PipelineStep::id)).contains(STEP);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void step_shouldSendNoRequest_whenTheIdIsMissing(final String stepId) {
        final Pipeline sut = new Pipeline(repository, pipeline(PIPELINE));

        final Throwable thrown = catchThrowable(() -> sut.step(stepId));

        assertThat(thrown).hasMessageContaining("stepId");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void cancel_shouldLoadThePipelineAfterTheCall_whenCalled() throws IOException {
        final BitbucketPipeline stopped = pipeline(PIPELINE);
        when(bitbucket.pipelines().getPipelineForRepository(WORKSPACE, SLUG, PIPELINE))
                .thenReturn(Optional.of(stopped));

        final Pipeline result = new Pipeline(repository, pipeline(PIPELINE)).cancel();

        final InOrder order = inOrder(bitbucket.pipelines());
        order.verify(bitbucket.pipelines()).stopPipeline(WORKSPACE, SLUG, PIPELINE);
        order.verify(bitbucket.pipelines()).getPipelineForRepository(WORKSPACE, SLUG, PIPELINE);
        assertThat(result.response()).isSameAs(stopped);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenThePipelineIsGone() throws IOException {
        when(bitbucket.pipelines().getPipelineForRepository(WORKSPACE, SLUG, PIPELINE))
                .thenReturn(Optional.empty());
        final Pipeline sut = new Pipeline(repository, pipeline(PIPELINE));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Pipeline {p-1} is gone");
    }

    @Test
    void pipelines_shouldLeaveOutAnEntryWithoutAUuid_whenListed() throws IOException {
        when(bitbucket.pipelines().listPipelinesForRepository(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(pipeline((String) null), pipeline(" "), pipeline(PIPELINE)));

        final List<String> ids = repository.pipelines().map(Pipeline::id).toList();

        assertThat(ids).containsExactly(PIPELINE);
    }

    @Test
    void pipelines_shouldPassTheFilter_whenGivenOne() throws IOException {
        final BitbucketListPipelinesForRepositoryFilter filter = BitbucketListPipelinesForRepositoryFilter.empty();
        when(bitbucket.pipelines().listPipelinesForRepository(WORKSPACE, SLUG, filter).stream())
                .thenReturn(Stream.of(pipeline(PIPELINE)));

        final List<String> ids = repository.pipelines(filter).map(Pipeline::id).toList();

        assertThat(ids).containsExactly(PIPELINE);
    }

    @Test
    void pipelines_shouldSendNoRequest_whenTheFilterIsNull() {
        final Throwable thrown = catchThrowable(() -> repository.pipelines(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void pipeline_shouldSendNoRequest_whenTheIdIsMissing(final String pipelineId) {
        final Throwable thrown = catchThrowable(() -> repository.pipeline(pipelineId));

        assertThat(thrown).hasMessageContaining("pipelineId");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void refresh_shouldLoadThePipelineById_whenCalled() throws IOException {
        final BitbucketPipeline fresh = pipeline(PIPELINE);
        when(bitbucket.pipelines().getPipelineForRepository(WORKSPACE, SLUG, PIPELINE))
                .thenReturn(Optional.of(fresh));

        final Pipeline result = new Pipeline(repository, pipeline(PIPELINE)).refresh();

        assertThat(result.response()).isSameAs(fresh);
        verify(bitbucket.pipelines()).getPipelineForRepository(WORKSPACE, SLUG, PIPELINE);
    }
}
