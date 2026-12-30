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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketProjectDeployKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketProjectDeployKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class ProjectDeployKeyTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Project project =
            BitbucketSdk.of(bitbucket).workspace("my-workspace").project("KEY");

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant added = Instant.parse("2026-01-01T10:00:00Z");
        final Instant used = Instant.parse("2026-01-02T10:00:00Z");
        final BitbucketProjectDeployKey response = BitbucketProjectDeployKeyBuilder.builder()
                .id(7L)
                .label("ci")
                .key("ssh-ed25519 AAAA")
                .comment("me@host")
                .addedOn(added)
                .lastUsed(used)
                .build();

        final ProjectDeployKey sut = new ProjectDeployKey(project, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.project()).isSameAs(project);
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
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final BitbucketProjectDeployKey response =
                BitbucketProjectDeployKeyBuilder.builder().build();

        final Throwable thrown = catchThrowable(() -> new ProjectDeployKey(project, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void delete_shouldDeleteByTheId_whenCalled() throws IOException {
        key().delete();

        verify(bitbucket.deployments()).deleteProjectDeployKey("my-workspace", "KEY", "7");
    }

    @Test
    void refresh_shouldLoadTheKeyAgain_whenItExists() throws IOException {
        when(bitbucket.deployments().getProjectDeployKey("my-workspace", "KEY", "7"))
                .thenReturn(Optional.of(
                        BitbucketProjectDeployKeyBuilder.builder().id(7L).build()));

        final ProjectDeployKey result = key().refresh();

        assertThat(result.id()).isEqualTo(7L);
    }

    private ProjectDeployKey key() {
        return new ProjectDeployKey(
                project, BitbucketProjectDeployKeyBuilder.builder().id(7L).build());
    }
}
