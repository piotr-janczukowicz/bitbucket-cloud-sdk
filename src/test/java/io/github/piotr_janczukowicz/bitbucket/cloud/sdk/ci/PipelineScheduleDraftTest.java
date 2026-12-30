package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SCHEDULE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.schedule;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineSchedulePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class PipelineScheduleDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void send_shouldReturnTheScheduleOfTheRepository_whenBitbucketCreatesIt() throws IOException {
        when(bitbucket.pipelines().createRepositoryPipelineSchedule(eq(WORKSPACE), eq(SLUG), any(payload())))
                .thenReturn(schedule(SCHEDULE));

        final PipelineSchedule result = repository.createPipelineSchedule("main", "0 0 12 * * ? *");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(SCHEDULE);
            softly.assertThat(result.repository()).isSameAs(repository);
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void createPipelineSchedule_shouldSendNoRequest_whenTheRefIsMissing(final String ref) {
        final Throwable thrown = catchThrowable(() -> repository.createPipelineSchedule(ref, "0 0 12 * * ? *"));

        assertThat(thrown).hasMessageContaining("ref");
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void createPipelineSchedule_shouldSendNoRequest_whenTheCronIsMissing(final String cron) {
        final Throwable thrown = catchThrowable(() -> repository.createPipelineSchedule("main", cron));

        assertThat(thrown).hasMessageContaining("cron");
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void custom_shouldThrow_whenTheNameIsMissing(final String name) {
        final PipelineScheduleDraft sut = repository.newPipelineSchedule("main", "0 0 12 * * ? *");

        final Throwable thrown = catchThrowable(() -> sut.custom(name));

        assertThat(thrown).hasMessageContaining("name");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void selector_shouldThrow_whenThePatternIsMissing(final String pattern) {
        final PipelineScheduleDraft sut = repository.newPipelineSchedule("main", "0 0 12 * * ? *");

        final Throwable thrown = catchThrowable(() -> sut.selector(BitbucketPipelineSelectorType.BRANCHES, pattern));

        assertThat(thrown).hasMessageContaining("pattern");
    }

    @Test
    void selector_shouldThrowNullPointerException_whenTheTypeIsNull() {
        final PipelineScheduleDraft sut = repository.newPipelineSchedule("main", "0 0 12 * * ? *");

        final Throwable thrown = catchThrowable(() -> sut.selector(null, "main"));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("type");
    }

    private static Class<BitbucketCreateRepositoryPipelineSchedulePayload> payload() {
        return BitbucketCreateRepositoryPipelineSchedulePayload.class;
    }
}
