package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.HOST;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.knownHost;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineKnownHost;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class KnownHostTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final KnownHost sut = new KnownHost(repository, knownHost(HOST));

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final String uuid) {
        final BitbucketPipelineKnownHost response = knownHost(uuid);

        final Throwable thrown = catchThrowable(() -> new KnownHost(repository, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no UUID");
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketPipelineKnownHost response = knownHost("ssh-ed25519", "AAAA");

        final KnownHost result = new KnownHost(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(result.id()).isEqualTo(HOST);
            softly.assertThat(result.hostname()).contains("example.com");
            softly.assertThat(result.keyType()).contains("ssh-ed25519");
            softly.assertThat(result.key()).contains("AAAA");
            softly.assertThat(result.sha256Fingerprint()).contains("SHA256:abc");
            softly.assertThat(result.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheUuid() {
        assertSoftly(softly -> {
            softly.assertThat(sut.hostname()).isEmpty();
            softly.assertThat(sut.keyType()).isEmpty();
            softly.assertThat(sut.key()).isEmpty();
            softly.assertThat(sut.sha256Fingerprint()).isEmpty();
        });
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pipelines()).deleteRepositoryPipelineKnownHost(WORKSPACE, SLUG, HOST);
    }

    @Test
    void refresh_shouldLoadTheHostByUuid_whenCalled() throws IOException {
        final BitbucketPipelineKnownHost fresh = knownHost(HOST);
        when(bitbucket.pipelines().getRepositoryPipelineKnownHost(WORKSPACE, SLUG, HOST))
                .thenReturn(Optional.of(fresh));

        final KnownHost result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheHostIsGone() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineKnownHost(WORKSPACE, SLUG, HOST))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Known host {h-1} is gone");
    }
}
