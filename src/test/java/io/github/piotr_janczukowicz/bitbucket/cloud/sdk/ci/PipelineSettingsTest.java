package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.CACHE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.HOST;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.cache;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.knownHost;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineKnownHostPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeleteRepositoryPipelineCachesFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineBuildNumberBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSshKeyPairBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesConfigBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryBuildNumberPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineConfigPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineKeyPairPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class PipelineSettingsTest {

    private static final String SECRET = "PRIVATE-KEY-TEXT";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PipelineSettings sut = repository.pipelineSettings();

    @Test
    void pipelineSettings_shouldSendNothing_whenCalled() {
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @CsvSource(
            value = {"true, true", "false, false", "null, false"},
            nullValues = "null")
    void isEnabled_shouldFollowTheResponse_whenBitbucketAnswers(final Boolean enabled, final boolean expected)
            throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineConfig(WORKSPACE, SLUG))
                .thenReturn(Optional.of(BitbucketPipelinesConfigBuilder.builder()
                        .enabled(enabled)
                        .build()));

        final boolean result = sut.isEnabled();

        assertThat(result).isEqualTo(expected);
    }

    @Test
    void isEnabled_shouldBeFalse_whenBitbucketAnswers404() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineConfig(WORKSPACE, SLUG)).thenReturn(Optional.empty());

        final boolean result = sut.isEnabled();

        assertThat(result).isFalse();
    }

    @Test
    void enable_shouldSendEnabled_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineConfigPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateRepositoryPipelineConfigPayload.class);

        sut.enable();

        verify(bitbucket.pipelines()).updateRepositoryPipelineConfig(eq(WORKSPACE), eq(SLUG), payload.capture());
        assertThat(payload.getValue().enabled()).isTrue();
    }

    @Test
    void disable_shouldSendNotEnabled_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineConfigPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateRepositoryPipelineConfigPayload.class);

        sut.disable();

        verify(bitbucket.pipelines()).updateRepositoryPipelineConfig(eq(WORKSPACE), eq(SLUG), payload.capture());
        assertThat(payload.getValue().enabled()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1})
    void updateNextBuildNumber_shouldThrowIllegalArgumentException_whenItIsNotPositive(final int next) {
        final Throwable thrown = catchThrowable(() -> sut.updateNextBuildNumber(next));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("next");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void updateNextBuildNumber_shouldReturnTheNumberBitbucketNames_whenItIsSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryBuildNumberPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateRepositoryBuildNumberPayload.class);
        when(bitbucket.pipelines().updateRepositoryBuildNumber(eq(WORKSPACE), eq(SLUG), payload.capture()))
                .thenReturn(
                        BitbucketPipelineBuildNumberBuilder.builder().next(43).build());

        final int result = sut.updateNextBuildNumber(42);

        assertSoftly(softly -> {
            softly.assertThat(result).isEqualTo(43);
            softly.assertThat(payload.getValue().next()).isEqualTo(42);
        });
    }

    @Test
    void updateNextBuildNumber_shouldThrowIllegalStateException_whenTheAnswerNamesNone() throws IOException {
        when(bitbucket.pipelines().updateRepositoryBuildNumber(eq(WORKSPACE), eq(SLUG), any()))
                .thenReturn(BitbucketPipelineBuildNumberBuilder.builder().build());

        final Throwable thrown = catchThrowable(() -> sut.updateNextBuildNumber(42));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bitbucket set the next build number but its answer names none");
    }

    @Test
    void sshPublicKey_shouldReturnTheKey_whenThereIsAKeyPair() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineSshKeyPair(WORKSPACE, SLUG))
                .thenReturn(Optional.of(BitbucketPipelineSshKeyPairBuilder.builder()
                        .publicKey("ssh-ed25519 AAAA")
                        .build()));

        final Optional<String> result = sut.sshPublicKey();

        assertThat(result).contains("ssh-ed25519 AAAA");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void sshPublicKey_shouldBeEmpty_whenTheAnswerNamesNone(final String publicKey) throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineSshKeyPair(WORKSPACE, SLUG))
                .thenReturn(Optional.of(BitbucketPipelineSshKeyPairBuilder.builder()
                        .publicKey(publicKey)
                        .build()));

        final Optional<String> result = sut.sshPublicKey();

        assertThat(result).isEmpty();
    }

    @Test
    void sshPublicKey_shouldBeEmpty_whenThereIsNoKeyPair() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineSshKeyPair(WORKSPACE, SLUG))
                .thenReturn(Optional.empty());

        final Optional<String> result = sut.sshPublicKey();

        assertThat(result).isEmpty();
    }

    @Test
    void updateSshKeyPair_shouldSendBothKeysAndReturnThePublicOne_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineKeyPairPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateRepositoryPipelineKeyPairPayload.class);
        when(bitbucket.pipelines().updateRepositoryPipelineKeyPair(eq(WORKSPACE), eq(SLUG), payload.capture()))
                .thenReturn(BitbucketPipelineSshKeyPairBuilder.builder()
                        .publicKey("stored")
                        .build());

        final String result = sut.updateSshKeyPair(SECRET, "public");

        assertSoftly(softly -> {
            softly.assertThat(result).isEqualTo("stored");
            softly.assertThat(payload.getValue().privateKey()).isEqualTo(SECRET);
            softly.assertThat(payload.getValue().publicKey()).isEqualTo("public");
        });
    }

    @ParameterizedTest
    @CsvSource(
            value = {
                "null, public, privateKey",
                "' ', public, privateKey",
                "PRIVATE-KEY-TEXT, null, publicKey",
                "PRIVATE-KEY-TEXT, ' ', publicKey"
            },
            nullValues = "null")
    void updateSshKeyPair_shouldNotNameTheKey_whenAnArgumentIsBlank(
            final String privateKey, final String publicKey, final String argument) {
        final Throwable thrown = catchThrowable(() -> sut.updateSshKeyPair(privateKey, publicKey));

        assertSoftly(softly -> {
            softly.assertThat(thrown)
                    .isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class)
                    .hasMessageContaining(argument);
            softly.assertThat(thrown.toString()).doesNotContain(SECRET);
        });
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void updateSshKeyPair_shouldNotNameTheKey_whenTheAnswerNamesNoPublicKey(final String publicKey) throws IOException {
        when(bitbucket.pipelines().updateRepositoryPipelineKeyPair(eq(WORKSPACE), eq(SLUG), any()))
                .thenReturn(BitbucketPipelineSshKeyPairBuilder.builder()
                        .privateKey(SECRET)
                        .publicKey(publicKey)
                        .build());

        final Throwable thrown = catchThrowable(() -> sut.updateSshKeyPair(SECRET, "public"));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bitbucket stored the SSH key pair but its answer names no public key");
    }

    @Test
    void deleteSshKeyPair_shouldDeleteTheKeyPair_whenCalled() throws IOException {
        sut.deleteSshKeyPair();

        verify(bitbucket.pipelines()).deleteRepositoryPipelineKeyPair(WORKSPACE, SLUG);
    }

    @Test
    void knownHosts_shouldLeaveOutAnEntry_whenItHasNoUuid() throws IOException {
        when(bitbucket.pipelines().listRepositoryPipelineKnownHosts(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(knownHost((String) null), knownHost(" "), knownHost(HOST)));

        final var result = sut.knownHosts().toList();

        assertThat(result).extracting(KnownHost::id).containsExactly(HOST);
    }

    @Test
    void knownHost_shouldWrapTheResponse_whenItIsFound() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineKnownHost(WORKSPACE, SLUG, HOST))
                .thenReturn(Optional.of(knownHost(HOST)));

        final Optional<KnownHost> result = sut.knownHost(HOST);

        assertThat(result).map(KnownHost::id).contains(HOST);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void knownHost_shouldThrowIllegalArgumentException_whenTheIdIsBlank(final String hostId) {
        final Throwable thrown = catchThrowable(() -> sut.knownHost(hostId));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("hostId");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createKnownHost_shouldSendTypeAndKey_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryPipelineKnownHostPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateRepositoryPipelineKnownHostPayload.class);
        when(bitbucket.pipelines().createRepositoryPipelineKnownHost(eq(WORKSPACE), eq(SLUG), payload.capture()))
                .thenReturn(knownHost(HOST));

        final KnownHost result = sut.createKnownHost("example.com", "ssh-ed25519", "AAAA");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(HOST);
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(payload.getValue().hostname()).isEqualTo("example.com");
            softly.assertThat(payload.getValue().publicKey().keyType()).isEqualTo("ssh-ed25519");
            softly.assertThat(payload.getValue().publicKey().key()).isEqualTo("AAAA");
        });
    }

    @ParameterizedTest
    @CsvSource({"' ', type, key, hostname", "host, ' ', key, keyType", "host, type, ' ', key"})
    void createKnownHost_shouldThrowIllegalArgumentException_whenAnArgumentIsBlank(
            final String hostname, final String keyType, final String key, final String argument) {
        final Throwable thrown = catchThrowable(() -> sut.createKnownHost(hostname, keyType, key));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith(argument);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void caches_shouldLeaveOutAnEntry_whenItHasNoUuid() throws IOException {
        when(bitbucket.pipelines().listRepositoryPipelineCaches(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(cache(null), cache(" "), cache(CACHE)));

        final var result = sut.caches().toList();

        assertThat(result).extracting(PipelineCache::id).containsExactly(CACHE);
    }

    @Test
    void deleteCaches_shouldDeleteByName_whenCalled() throws IOException {
        sut.deleteCaches("maven");

        verify(bitbucket.pipelines())
                .deleteRepositoryPipelineCaches(
                        WORKSPACE, SLUG, BitbucketDeleteRepositoryPipelineCachesFilter.of("maven"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void deleteCaches_shouldThrowIllegalArgumentException_whenTheNameIsBlank(final String name) {
        final Throwable thrown = catchThrowable(() -> sut.deleteCaches(name));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
        verifyNoInteractions(bitbucket);
    }
}
