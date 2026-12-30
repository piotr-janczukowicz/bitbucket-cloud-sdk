package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.SECRET;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.UUID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.created;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.runner;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryRunnerPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunner;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerStateBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerStateStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class RunnerTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    private final Runner sut = new Runner(repository, runner("linux-1", List.of("linux")));

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant createdOn = Instant.parse("2026-01-01T10:00:00Z");
        final Instant updatedOn = Instant.parse("2026-01-02T10:00:00Z");
        final BitbucketPipelineRunner response = BitbucketPipelineRunnerBuilder.builder()
                .uuid(UUID)
                .name("linux-1")
                .labels(List.of("self.hosted", "linux"))
                .state(BitbucketPipelineRunnerStateBuilder.builder()
                        .status(BitbucketPipelineRunnerStateStatus.ONLINE)
                        .build())
                .createdOn(createdOn)
                .updatedOn(updatedOn)
                .build();

        final Runner loaded = new Runner(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.repository()).isSameAs(repository);
            softly.assertThat(loaded.id()).isEqualTo(UUID);
            softly.assertThat(loaded.name()).contains("linux-1");
            softly.assertThat(loaded.labels()).containsExactly("self.hosted", "linux");
            softly.assertThat(loaded.status()).contains(BitbucketPipelineRunnerStateStatus.ONLINE);
            softly.assertThat(loaded.createdAt()).contains(createdOn);
            softly.assertThat(loaded.updatedAt()).contains(updatedOn);
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenBitbucketSendsOnlyTheUuid() {
        final Runner bare = new Runner(repository, runner(UUID));

        assertSoftly(softly -> {
            softly.assertThat(bare.name()).isEmpty();
            softly.assertThat(bare.status()).isEmpty();
            softly.assertThat(bare.isOnline()).isFalse();
            softly.assertThat(bare.oauthClient()).isEmpty();
            softly.assertThat(bare.createdAt()).isEmpty();
            softly.assertThat(bare.updatedAt()).isEmpty();
        });
    }

    @Test
    void labels_shouldBeEmpty_whenBitbucketSendsNone() {
        final Runner bare = new Runner(repository, runner(UUID));

        final List<String> labels = bare.labels();

        assertThat(labels).isEmpty();
    }

    @Test
    void isOnline_shouldBeTrue_whenTheStatusIsOnline() {
        final Runner online = new Runner(repository, runner(BitbucketPipelineRunnerStateStatus.ONLINE));

        final boolean result = online.isOnline();

        assertThat(result).isTrue();
    }

    @ParameterizedTest
    @EnumSource(value = BitbucketPipelineRunnerStateStatus.class, mode = EnumSource.Mode.EXCLUDE, names = "ONLINE")
    void isOnline_shouldBeFalse_whenTheStatusIsAnother(final BitbucketPipelineRunnerStateStatus status) {
        final Runner other = new Runner(repository, runner(status));

        final boolean result = other.isOnline();

        assertThat(result).isFalse();
    }

    @Test
    void status_shouldBeEmpty_whenTheStateNamesNone() {
        final Runner unstated = new Runner(repository, runner((BitbucketPipelineRunnerStateStatus) null));

        assertSoftly(softly -> {
            softly.assertThat(unstated.status()).isEmpty();
            softly.assertThat(unstated.isOnline()).isFalse();
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseNamesNoUuid(final String uuid) {
        final Throwable thrown = catchThrowable(() -> new Runner(repository, runner(uuid)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no UUID");
    }

    @Test
    void runners_shouldLeaveOutEntries_whenTheyHaveNoUuid() throws IOException {
        when(bitbucket.pipelines().listRepositoryRunners(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(runner((String) null), runner(" "), runner(UUID)));

        final List<Runner> runners = repository.runners().toList();

        assertThat(runners).extracting(Runner::id).containsExactly(UUID);
    }

    @Test
    void runner_shouldWrapTheResponse_whenItIsFound() throws IOException {
        when(bitbucket.pipelines().getRepositoryRunner(WORKSPACE, SLUG, UUID)).thenReturn(Optional.of(runner(UUID)));

        final Optional<Runner> result = repository.runner(UUID);

        assertThat(result).map(Runner::id).contains(UUID);
    }

    @Test
    void runner_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.pipelines().getRepositoryRunner(WORKSPACE, SLUG, UUID)).thenReturn(Optional.empty());

        final Optional<Runner> result = repository.runner(UUID);

        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void runner_shouldThrowBeforeARequest_whenTheIdIsMissing(final String runnerId) {
        final Throwable thrown = catchThrowable(() -> repository.runner(runnerId));

        assertThat(thrown).hasMessageContaining("runnerId");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createRunner_shouldSendNameAndLabels_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryRunnerPayload> payload = answered(created(UUID));

        final Runner result = repository.createRunner("linux-1", List.of("self.hosted", "linux"));

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(UUID);
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(payload.getValue().name()).isEqualTo("linux-1");
            softly.assertThat(payload.getValue().labels()).containsExactly("self.hosted", "linux");
        });
    }

    @Test
    void createRunner_shouldSendNoLabels_whenGivenNone() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryRunnerPayload> payload = answered(created(UUID));

        repository.createRunner("linux-1", List.of());

        assertThat(payload.getValue().labels()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, linux, name", "' ', linux, name", "linux-1, ' ', labels", "linux-1, null, labels"},
            nullValues = "null")
    void createRunner_shouldThrowBeforeARequest_whenAnArgumentIsMissing(
            final String name, final String label, final String named) {
        final Throwable thrown =
                catchThrowable(() -> repository.createRunner(name, Arrays.asList("self.hosted", label)));

        assertThat(thrown)
                .isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class)
                .hasMessageContaining(named);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createRunner_shouldThrowBeforeARequest_whenTheLabelsAreNull() {
        final Throwable thrown = catchThrowable(() -> repository.createRunner("linux-1", null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("labels");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void oauthClient_shouldHoldTheSecret_whenTheRunnerWasCreated() throws IOException {
        answered(created(UUID));
        when(bitbucket.pipelines().getRepositoryRunner(WORKSPACE, SLUG, UUID)).thenReturn(Optional.of(runner(UUID)));
        final Runner result = repository.createRunner("linux-1", List.of("linux"));

        final Runner reloaded = result.refresh();

        assertSoftly(softly -> {
            softly.assertThat(result.oauthClient())
                    .hasValueSatisfying(client -> assertThat(client.secret()).isEqualTo(SECRET));
            softly.assertThat(reloaded.oauthClient()).isEmpty();
        });
    }

    @Test
    void toString_shouldNotHoldTheSecret_whenTheRunnerWasCreated() throws IOException {
        answered(created(UUID));

        final Runner result = repository.createRunner("linux-1", List.of("linux"));

        assertSoftly(softly -> {
            softly.assertThat(result.toString()).doesNotContain(SECRET);
            softly.assertThat(result.response().toString()).doesNotContain(SECRET);
            softly.assertThat(result.oauthClient().orElseThrow().toString()).doesNotContain(SECRET);
        });
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheRunnerIsGone() throws IOException {
        when(bitbucket.pipelines().getRepositoryRunner(WORKSPACE, SLUG, UUID)).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Runner {r-1} is gone");
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pipelines()).deleteRepositoryRunner(WORKSPACE, SLUG, UUID);
    }

    private ArgumentCaptor<BitbucketCreateRepositoryRunnerPayload> answered(final BitbucketPipelineRunner response)
            throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryRunnerPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateRepositoryRunnerPayload.class);
        when(bitbucket.pipelines().createRepositoryRunner(eq(WORKSPACE), eq(SLUG), payload.capture()))
                .thenReturn(response);
        return payload;
    }
}
