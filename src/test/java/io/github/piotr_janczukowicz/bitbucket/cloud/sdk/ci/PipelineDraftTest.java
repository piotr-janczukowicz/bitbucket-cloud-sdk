package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.PIPELINE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.pipeline;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelinePullRequestTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetRefType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreatePipelineForRepositoryPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class PipelineDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void send_shouldReturnThePipelineOfTheRepository_whenBitbucketStartsIt() throws IOException {
        when(bitbucket.pipelines().createPipelineForRepository(eq(WORKSPACE), eq(SLUG), any(payload())))
                .thenReturn(pipeline(PIPELINE));

        final Pipeline result = repository.newPipeline("main").send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(PIPELINE);
            softly.assertThat(result.repository()).isSameAs(repository);
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void createPipeline_shouldSendNoRequest_whenTheRefIsMissing(final String ref) {
        final Throwable thrown = catchThrowable(() -> repository.createPipeline(ref));

        assertThat(thrown).hasMessageContaining("ref");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void newPipeline_shouldThrowNullPointerException_whenTheRefTypeIsNull() {
        final Throwable thrown = catchThrowable(() -> repository.newPipeline("main", null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("type");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void commit_shouldThrow_whenTheHashIsMissing(final String sha) {
        final PipelineDraft sut = repository.newPipeline("main", BitbucketPipelineRefTargetRefType.TAG);

        final Throwable thrown = catchThrowable(() -> sut.commit(sha));

        assertThat(thrown).hasMessageContaining("sha");
    }

    @Test
    void commit_shouldThrowIllegalArgumentException_whenTheShaIsNoHash() {
        final PipelineDraft sut = repository.newPipeline("main");

        final Throwable thrown = catchThrowable(() -> sut.commit("main"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("hash");
    }

    @Test
    void commit_shouldThrowIllegalStateException_whenTheTargetIsACommit() {
        final PipelineDraft sut = new Commit(repository, commit(HASH)).newCustomPipeline("smoke");

        final Throwable thrown = catchThrowable(() -> sut.commit(HASH));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A commit can be set only on a pipeline of a branch or tag; "
                        + "this draft starts a pipeline of a commit");
    }

    @Test
    void commit_shouldThrowIllegalStateException_whenTheTargetIsAPullRequest() {
        final PipelineDraft sut = Internals.newPipelineDraft(
                repository, BitbucketPipelinePullRequestTargetBuilder.builder().build());

        final Throwable thrown = catchThrowable(() -> sut.commit(HASH));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("A commit can be set only on a pipeline of a branch or tag; "
                        + "this draft starts a pipeline of a pull request");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void newCustomPipeline_shouldThrow_whenTheNameIsMissing(final String name) {
        final Commit sut = new Commit(repository, commit(HASH));

        final Throwable thrown = catchThrowable(() -> sut.newCustomPipeline(name));

        assertThat(thrown).hasMessageContaining("name");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void custom_shouldThrow_whenTheNameIsMissing(final String name) {
        final PipelineDraft sut = repository.newPipeline("main");

        final Throwable thrown = catchThrowable(() -> sut.custom(name));

        assertThat(thrown).hasMessageContaining("name");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void selector_shouldThrow_whenThePatternIsMissing(final String pattern) {
        final PipelineDraft sut = repository.newPipeline("main");

        final Throwable thrown = catchThrowable(() -> sut.selector(BitbucketPipelineSelectorType.BRANCHES, pattern));

        assertThat(thrown).hasMessageContaining("pattern");
    }

    @Test
    void selector_shouldThrowNullPointerException_whenTheTypeIsNull() {
        final PipelineDraft sut = repository.newPipeline("main");

        final Throwable thrown = catchThrowable(() -> sut.selector(null, "main"));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("type");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void variable_shouldThrow_whenTheKeyIsMissing(final String key) {
        final PipelineDraft sut = repository.newPipeline("main");

        final Throwable thrown = catchThrowable(() -> sut.variable(key, "hidden-text"));

        assertSoftly(softly -> {
            softly.assertThat(thrown).hasMessageContaining("key");
            softly.assertThat(thrown.toString()).doesNotContain("hidden-text");
        });
    }

    @Test
    void variable_shouldThrowNullPointerException_whenTheValueIsNull() {
        final PipelineDraft sut = repository.newPipeline("main");

        final Throwable thrown = catchThrowable(() -> sut.variable("KEY", null, true));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("value");
    }

    @Test
    void variable_shouldThrowIllegalArgumentException_whenTheKeyIsSetTwice() {
        final PipelineDraft sut = repository.newPipeline("main").variable("KEY", "first-hidden", true);

        final Throwable thrown = catchThrowable(() -> sut.variable("KEY", "second-hidden"));

        assertSoftly(softly -> {
            softly.assertThat(thrown)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Variable KEY is set twice");
            softly.assertThat(sut.toString()).doesNotContain("first-hidden", "second-hidden");
        });
    }

    private static Class<BitbucketCreatePipelineForRepositoryPayload> payload() {
        return BitbucketCreatePipelineForRepositoryPayload.class;
    }
}
