package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SCHEDULE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.schedule;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineSchedulePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;

@UnitTest
class PipelineScheduleUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PipelineSchedule schedule = new PipelineSchedule(repository, schedule(SCHEDULE));

    @Test
    void send_shouldReturnTheScheduleBitbucketAnswers_whenItIsSwitched() throws IOException {
        final BitbucketPipelineSchedule answer = schedule(SCHEDULE);
        when(bitbucket
                        .pipelines()
                        .updateRepositoryPipelineSchedule(
                                eq(WORKSPACE),
                                eq(SLUG),
                                eq(SCHEDULE),
                                any(BitbucketUpdateRepositoryPipelineSchedulePayload.class)))
                .thenReturn(answer);

        final PipelineSchedule result = schedule.update().active(false).send();

        assertThat(result.response()).isSameAs(answer);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenTheUpdateHasNothingSet() {
        final PipelineScheduleUpdate sut = schedule.update();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }
}
