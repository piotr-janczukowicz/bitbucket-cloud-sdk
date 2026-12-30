package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SCHEDULE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.pipeline;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.schedule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.mock;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineError;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineErrorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecution;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecutionErroredBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecutionExecutedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecutionUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class PipelineScheduleExecutionTest {

    private final Repository repository = repository(mock(Bitbucket.class));
    private final PipelineSchedule owner = new PipelineSchedule(repository, schedule(SCHEDULE));

    @Test
    void pipeline_shouldBeOfTheRepository_whenTheExecutionStartedOne() {
        final BitbucketPipelineScheduleExecution response = BitbucketPipelineScheduleExecutionExecutedBuilder.builder()
                .pipeline(pipeline("{p-1}"))
                .build();

        final PipelineScheduleExecution result = new PipelineScheduleExecution(owner, response);

        assertSoftly(softly -> {
            softly.assertThat(result.pipeline().map(Pipeline::id)).contains("{p-1}");
            softly.assertThat(result.schedule()).isSameAs(owner);
            softly.assertThat(result.pipeline().map(Pipeline::repository)).containsSame(repository);
            softly.assertThat(result.isFailed()).isFalse();
            softly.assertThat(result.errorMessage()).isEmpty();
            softly.assertThat(result.response()).isSameAs(response);
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void pipeline_shouldBeEmpty_whenItHasNoUuid(final String uuid) {
        final PipelineScheduleExecution result = new PipelineScheduleExecution(
                owner,
                BitbucketPipelineScheduleExecutionExecutedBuilder.builder()
                        .pipeline(pipeline(uuid))
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(result.pipeline()).isEmpty();
            softly.assertThat(result.isFailed()).isFalse();
        });
    }

    @Test
    void pipeline_shouldBeEmpty_whenTheExecutionNamesNone() {
        final PipelineScheduleExecution result = new PipelineScheduleExecution(
                owner,
                BitbucketPipelineScheduleExecutionExecutedBuilder.builder().build());

        assertThat(result.pipeline()).isEmpty();
    }

    @Test
    void errorMessage_shouldBeTheMessageOfTheError_whenTheExecutionFailed() {
        final BitbucketPipelineError error =
                BitbucketPipelineErrorBuilder.builder().message("No YAML file").build();

        final PipelineScheduleExecution result = new PipelineScheduleExecution(
                owner,
                BitbucketPipelineScheduleExecutionErroredBuilder.builder()
                        .error(error)
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(result.isFailed()).isTrue();
            softly.assertThat(result.errorMessage()).contains("No YAML file");
            softly.assertThat(result.pipeline()).isEmpty();
        });
    }

    @Test
    void errorMessage_shouldBeEmpty_whenTheFailureNamesNoError() {
        final PipelineScheduleExecution result = new PipelineScheduleExecution(
                owner,
                BitbucketPipelineScheduleExecutionErroredBuilder.builder().build());

        assertSoftly(softly -> {
            softly.assertThat(result.isFailed()).isTrue();
            softly.assertThat(result.errorMessage()).isEmpty();
        });
    }

    @Test
    void errorMessage_shouldBeEmpty_whenTheErrorHasNoMessage() {
        final PipelineScheduleExecution result = new PipelineScheduleExecution(
                owner,
                BitbucketPipelineScheduleExecutionErroredBuilder.builder()
                        .error(BitbucketPipelineErrorBuilder.builder().build())
                        .build());

        assertThat(result.errorMessage()).isEmpty();
    }

    @Test
    void pipeline_shouldBeEmpty_whenTheExecutionIsUnknown() {
        final PipelineScheduleExecution result = new PipelineScheduleExecution(
                owner, new BitbucketPipelineScheduleExecutionUnknown(Map.of("type", "new")));

        assertSoftly(softly -> {
            softly.assertThat(result.pipeline()).isEmpty();
            softly.assertThat(result.isFailed()).isFalse();
            softly.assertThat(result.errorMessage()).isEmpty();
        });
    }
}
