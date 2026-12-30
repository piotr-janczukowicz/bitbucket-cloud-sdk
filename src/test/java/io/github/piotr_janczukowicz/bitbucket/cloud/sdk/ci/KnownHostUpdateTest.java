package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.HOST;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.knownHost;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineKnownHost;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineKnownHostPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class KnownHostUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final KnownHost sut = new KnownHost(repository, knownHost("ssh-ed25519", "AAAA"));

    @Test
    void send_shouldReturnTheHost_whenBitbucketAnswers() throws IOException {
        final BitbucketPipelineKnownHost answer = knownHost(HOST);
        when(bitbucket.pipelines().updateRepositoryPipelineKnownHost(eq(WORKSPACE), eq(SLUG), eq(HOST), any()))
                .thenReturn(answer);

        final KnownHost result = sut.update().hostname("other.com").send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(HOST);
            softly.assertThat(result.response()).isSameAs(answer);
        });
    }

    @Test
    void send_shouldKeepTheHeldKey_whenOnlyTheHostnameChanged() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineKnownHostPayload> payload = updated();

        final KnownHost result = sut.update().hostname("other.com").send();

        assertSoftly(softly -> {
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(payload.getValue().hostname()).isEqualTo("other.com");
            softly.assertThat(payload.getValue().publicKey().keyType()).isEqualTo("ssh-ed25519");
            softly.assertThat(payload.getValue().publicKey().key()).isEqualTo("AAAA");
            softly.assertThat(payload.getValue().publicKey().sha256Fingerprint())
                    .isNull();
            softly.assertThat(payload.getValue().publicKey().md5Fingerprint()).isNull();
        });
    }

    @Test
    void send_shouldKeepTheHeldHostname_whenOnlyTheKeyChanged() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineKnownHostPayload> payload = updated();

        sut.update().publicKey("ssh-rsa", "BBBB").send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().hostname()).isEqualTo("example.com");
            softly.assertThat(payload.getValue().publicKey().keyType()).isEqualTo("ssh-rsa");
            softly.assertThat(payload.getValue().publicKey().key()).isEqualTo("BBBB");
        });
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, AAAA", "ssh-ed25519, null"},
            nullValues = "null")
    void send_shouldLeaveOutTheKey_whenTheHeldOneIsIncomplete(final String keyType, final String key)
            throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineKnownHostPayload> payload = updated();

        new KnownHost(repository, knownHost(keyType, key))
                .update()
                .hostname("other.com")
                .send();

        assertThat(payload.getValue().publicKey()).isNull();
    }

    @Test
    void send_shouldSendOnlyWhatIsSet_whenTheObjectHoldsNothing() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineKnownHostPayload> payload = updated();

        new KnownHost(repository, knownHost(HOST))
                .update()
                .hostname("other.com")
                .send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().hostname()).isEqualTo("other.com");
            softly.assertThat(payload.getValue().publicKey()).isNull();
        });
    }

    @Test
    void send_shouldLeaveOutTheHostname_whenTheHeldOneIsMissingAndOnlyTheKeyIsSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineKnownHostPayload> payload = updated();

        new KnownHost(repository, knownHost(HOST))
                .update()
                .publicKey("ssh-rsa", "BBBB")
                .send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().hostname()).isNull();
            softly.assertThat(payload.getValue().publicKey().key()).isEqualTo("BBBB");
        });
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingIsSet() {
        final KnownHostUpdate update = sut.update();

        final Throwable thrown = catchThrowable(update::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("There is nothing to update");
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void hostname_shouldThrowIllegalArgumentException_whenItIsBlank(final String hostname) {
        final Throwable thrown = catchThrowable(() -> sut.update().hostname(hostname));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith("hostname");
    }

    @ParameterizedTest
    @CsvSource({"' ', key, keyType", "type, ' ', key"})
    void publicKey_shouldThrowIllegalArgumentException_whenAnArgumentIsBlank(
            final String keyType, final String key, final String argument) {
        final Throwable thrown = catchThrowable(() -> sut.update().publicKey(keyType, key));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageStartingWith(argument);
    }

    private ArgumentCaptor<BitbucketUpdateRepositoryPipelineKnownHostPayload> updated() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPipelineKnownHostPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateRepositoryPipelineKnownHostPayload.class);
        final BitbucketPipelineKnownHost answer = knownHost(HOST);
        when(bitbucket
                        .pipelines()
                        .updateRepositoryPipelineKnownHost(eq(WORKSPACE), eq(SLUG), eq(HOST), payload.capture()))
                .thenReturn(answer);
        return payload;
    }
}
