package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketSshAccountKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketSshAccountKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class SshKeyTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final User user = new User(
            BitbucketSdk.of(bitbucket),
            BitbucketAccountBuilder.builder().uuid("{u-1}").build());

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2026-01-01T10:00:00Z");
        final Instant expires = Instant.parse("2027-01-01T10:00:00Z");
        final Instant used = Instant.parse("2026-01-02T10:00:00Z");
        final BitbucketSshAccountKey response = BitbucketSshAccountKeyBuilder.builder()
                .uuid("{k-1}")
                .label("Work key")
                .key("ssh-ed25519 AAAA")
                .comment("me@host")
                .fingerprint("SHA256:abc")
                .createdOn(created)
                .expiresOn(expires)
                .lastUsed(used)
                .build();

        final SshKey sut = new SshKey(user, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.user()).isSameAs(user);
            softly.assertThat(sut.id()).isEqualTo("{k-1}");
            softly.assertThat(sut.title()).contains("Work key");
            softly.assertThat(sut.key()).contains("ssh-ed25519 AAAA");
            softly.assertThat(sut.comment()).contains("me@host");
            softly.assertThat(sut.fingerprint()).contains("SHA256:abc");
            softly.assertThat(sut.createdAt()).contains(created);
            softly.assertThat(sut.expiresAt()).contains(expires);
            softly.assertThat(sut.lastUsedAt()).contains(used);
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheUuid() {
        final SshKey sut = key();

        assertSoftly(softly -> {
            softly.assertThat(sut.title()).isEmpty();
            softly.assertThat(sut.key()).isEmpty();
            softly.assertThat(sut.comment()).isEmpty();
            softly.assertThat(sut.fingerprint()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.expiresAt()).isEmpty();
            softly.assertThat(sut.lastUsedAt()).isEmpty();
        });
    }

    @Test
    void delete_shouldSendOneRequest_whenTheKeyIsHeld() throws IOException {
        key().delete();

        verify(bitbucket.ssh()).deleteSshKey("{u-1}", "{k-1}");
        verify(bitbucket.users(), never()).getCurrentUser();
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheKeyIsGone() throws IOException {
        when(bitbucket.ssh().getSshKey("{u-1}", "{k-1}")).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> key().refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("SSH key {k-1} is gone");
    }

    private SshKey key() {
        return new SshKey(
                user, BitbucketSshAccountKeyBuilder.builder().uuid("{k-1}").build());
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final @Nullable String uuid) {
        final BitbucketSshAccountKey response =
                BitbucketSshAccountKeyBuilder.builder().uuid(uuid).build();

        final Throwable thrown = catchThrowable(() -> new SshKey(user, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refresh_shouldTakeTheIdOfTheAnswer_whenItNamesOne() throws IOException {
        when(bitbucket.ssh().getSshKey("{u-1}", "{k-1}"))
                .thenReturn(Optional.of(
                        BitbucketSshAccountKeyBuilder.builder().uuid("{k-2}").build()));

        final SshKey result = key().refresh();

        assertThat(result.id()).isEqualTo("{k-2}");
        verify(bitbucket.users(), never()).getCurrentUser();
    }
}
