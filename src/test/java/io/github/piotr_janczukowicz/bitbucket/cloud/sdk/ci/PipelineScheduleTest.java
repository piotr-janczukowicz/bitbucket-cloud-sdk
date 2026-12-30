package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SCHEDULE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.pipeline;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.schedule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecutionExecutedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class PipelineScheduleTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PipelineSchedule sut = new PipelineSchedule(repository, schedule(SCHEDULE));

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final String uuid) {
        final BitbucketPipelineSchedule response = schedule(uuid);

        final Throwable thrown = catchThrowable(() -> new PipelineSchedule(repository, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no UUID");
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2026-01-01T10:00:00Z");
        final Instant updated = Instant.parse("2026-01-02T10:00:00Z");
        final BitbucketPipelineSchedule response = BitbucketPipelineScheduleBuilder.builder()
                .uuid(SCHEDULE)
                .enabled(true)
                .target(BitbucketPipelineRefTargetBuilder.builder()
                        .refName("main")
                        .build())
                .cronPattern("0 0 12 * * ? *")
                .createdOn(created)
                .updatedOn(updated)
                .build();

        final PipelineSchedule result = new PipelineSchedule(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(result.id()).isEqualTo(SCHEDULE);
            softly.assertThat(result.ref()).contains("main");
            softly.assertThat(result.cron()).contains("0 0 12 * * ? *");
            softly.assertThat(result.isActive()).isTrue();
            softly.assertThat(result.createdAt()).contains(created);
            softly.assertThat(result.updatedAt()).contains(updated);
            softly.assertThat(result.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheUuid() {
        assertSoftly(softly -> {
            softly.assertThat(sut.ref()).isEmpty();
            softly.assertThat(sut.cron()).isEmpty();
            softly.assertThat(sut.isActive()).isFalse();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void ref_shouldBeEmpty_whenTheTargetNamesNone() {
        final PipelineSchedule result = new PipelineSchedule(
                repository,
                BitbucketPipelineScheduleBuilder.builder()
                        .uuid(SCHEDULE)
                        .target(BitbucketPipelineRefTargetBuilder.builder().build())
                        .build());

        assertThat(result.ref()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"true, true", "false, false"})
    void isActive_shouldFollowTheResponse_whenItSaysSo(final boolean enabled, final boolean expected) {
        final PipelineSchedule result = new PipelineSchedule(
                repository,
                BitbucketPipelineScheduleBuilder.builder()
                        .uuid(SCHEDULE)
                        .enabled(enabled)
                        .build());

        assertThat(result.isActive()).isEqualTo(expected);
    }

    @Test
    void executions_shouldKeepEveryEntry_whenOnePipelineHasNoUuid() throws IOException {
        when(bitbucket.pipelines().listRepositoryPipelineScheduleExecutions(WORKSPACE, SLUG, SCHEDULE).stream())
                .thenReturn(Stream.of(
                        BitbucketPipelineScheduleExecutionExecutedBuilder.builder()
                                .pipeline(pipeline((String) null))
                                .build(),
                        BitbucketPipelineScheduleExecutionExecutedBuilder.builder()
                                .pipeline(pipeline("{p-1}"))
                                .build()));

        final var result = sut.executions().toList();

        assertThat(result)
                .extracting(execution -> execution.pipeline().map(Pipeline::id))
                .containsExactly(Optional.empty(), Optional.of("{p-1}"));
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pipelines()).deleteRepositoryPipelineSchedule(WORKSPACE, SLUG, SCHEDULE);
    }

    @Test
    void refresh_shouldLoadTheScheduleByUuid_whenCalled() throws IOException {
        final BitbucketPipelineSchedule fresh = schedule(SCHEDULE);
        when(bitbucket.pipelines().getRepositoryPipelineSchedule(WORKSPACE, SLUG, SCHEDULE))
                .thenReturn(Optional.of(fresh));

        final PipelineSchedule result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheScheduleIsGone() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineSchedule(WORKSPACE, SLUG, SCHEDULE))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Pipeline schedule {c-1} is gone");
    }
}
