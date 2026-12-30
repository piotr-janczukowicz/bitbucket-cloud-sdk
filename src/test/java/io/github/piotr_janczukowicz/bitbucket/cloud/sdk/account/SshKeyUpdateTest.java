package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketSshAccountKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketUpdateSshKeyPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketUpdateSshKeyPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class SshKeyUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final User user = new User(
            BitbucketSdk.of(bitbucket),
            BitbucketAccountBuilder.builder().uuid("{u-1}").build());
    private final SshKey key = new SshKey(
            user,
            BitbucketSshAccountKeyBuilder.builder()
                    .uuid("{k-1}")
                    .key("ssh-ed25519 AAAA")
                    .comment("me@host")
                    .label("Old")
                    .build());

    @Test
    void send_shouldSendOnlyTheTitle_whenItChanged() throws IOException {
        final ArgumentCaptor<BitbucketUpdateSshKeyPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateSshKeyPayload.class);
        when(bitbucket.ssh().updateSshKey(eq("{u-1}"), eq("{k-1}"), payload.capture()))
                .thenReturn(
                        BitbucketSshAccountKeyBuilder.builder().uuid("{k-1}").build());

        final SshKey result = key.update().title("Work key").send();

        assertThat(result.id()).isEqualTo("{k-1}");
        assertThat(payload.getValue())
                .isEqualTo(BitbucketUpdateSshKeyPayloadBuilder.builder()
                        .label("Work key")
                        .build());
        verify(bitbucket.users(), never()).getCurrentUser();
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingIsSet() {
        final SshKeyUpdate sut = key.update();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("There is nothing to update");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void title_shouldThrowIllegalArgumentException_whenBlank() {
        final SshKeyUpdate sut = key.update();

        final Throwable thrown = catchThrowable(() -> sut.title(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("title");
    }
}
