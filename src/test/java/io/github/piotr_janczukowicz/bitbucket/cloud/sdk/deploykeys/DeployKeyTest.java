package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeployKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeployKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class DeployKeyTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository("my-workspace", "my-repo");

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant added = Instant.parse("2026-01-01T10:00:00Z");
        final Instant used = Instant.parse("2026-01-02T10:00:00Z");
        final BitbucketDeployKey response = BitbucketDeployKeyBuilder.builder()
                .id(7L)
                .label("ci")
                .key("ssh-ed25519 AAAA")
                .comment("me@host")
                .addedOn(added)
                .lastUsed(used)
                .build();

        final DeployKey sut = new DeployKey(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.id()).isEqualTo(7L);
            softly.assertThat(sut.title()).contains("ci");
            softly.assertThat(sut.key()).contains("ssh-ed25519 AAAA");
            softly.assertThat(sut.comment()).contains("me@host");
            softly.assertThat(sut.createdAt()).contains(added);
            softly.assertThat(sut.lastUsedAt()).contains(used);
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheId() {
        final DeployKey sut = key(7L);

        assertSoftly(softly -> {
            softly.assertThat(sut.title()).isEmpty();
            softly.assertThat(sut.key()).isEmpty();
            softly.assertThat(sut.comment()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.lastUsedAt()).isEmpty();
        });
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final BitbucketDeployKey response = BitbucketDeployKeyBuilder.builder().build();

        final Throwable thrown = catchThrowable(() -> new DeployKey(repository, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void delete_shouldDeleteByTheId_whenCalled() throws IOException {
        key(7L).delete();

        verify(bitbucket.deployments()).deleteRepositoryDeployKey("my-workspace", "my-repo", "7");
    }

    @Test
    void refresh_shouldLoadTheKeyAgain_whenItExists() throws IOException {
        when(bitbucket.deployments().getRepositoryDeployKey("my-workspace", "my-repo", "7"))
                .thenReturn(
                        Optional.of(BitbucketDeployKeyBuilder.builder().id(7L).build()));

        final DeployKey result = key(7L).refresh();

        assertThat(result.id()).isEqualTo(7L);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheKeyIsGone() throws IOException {
        when(bitbucket.deployments().getRepositoryDeployKey("my-workspace", "my-repo", "7"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> key(7L).refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Deploy key 7 is gone");
    }

    private DeployKey key(final long id) {
        return new DeployKey(
                repository, BitbucketDeployKeyBuilder.builder().id(id).build());
    }
}
