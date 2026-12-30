package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketCreateGpgKeyPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketGpgAccountKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketCreateSshKeyPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketSshAccountKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account.GpgKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account.SshKey;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class MeTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Me sut = BitbucketSdk.of(bitbucket).me();

    @Test
    void profile_shouldLoadTheSignedInAccount_whenCalled() throws IOException {
        final BitbucketAccount account = mock(BitbucketAccount.class);
        when(account.uuid()).thenReturn("{u-1}");
        when(bitbucket.users().getCurrentUser()).thenReturn(account);

        final User profile = sut.profile();

        assertThat(profile.response()).isSameAs(account);
    }

    @Test
    void forSdk_shouldThrowNullPointerException_whenTheSdkIsNull() {
        final Throwable thrown = catchThrowable(() -> Me.forSdk(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("sdk");
    }

    @Test
    void sshKeys_shouldLoadTheAccountFirst_whenCalled() throws IOException {
        signedIn();
        when(bitbucket.ssh().listSshKeys("{u-1}").stream())
                .thenReturn(Stream.of(
                        BitbucketSshAccountKeyBuilder.builder().build(),
                        BitbucketSshAccountKeyBuilder.builder().uuid("{k-1}").build()));

        final List<SshKey> keys = sut.sshKeys().toList();

        assertSoftly(softly -> {
            softly.assertThat(keys).map(SshKey::id).containsExactly("{k-1}");
            softly.assertThat(keys).map(key -> key.user().id()).containsExactly("{u-1}");
        });
        verify(bitbucket.users()).getCurrentUser();
    }

    @Test
    void gpgKeys_shouldLeaveOutAnEntryWithoutAFingerprint_whenListed() throws IOException {
        signedIn();
        when(bitbucket.gpg().listGpgKeys("{u-1}").stream())
                .thenReturn(Stream.of(
                        BitbucketGpgAccountKeyBuilder.builder().keyId("C123").build(),
                        BitbucketGpgAccountKeyBuilder.builder()
                                .fingerprint("ABC123")
                                .build()));

        final List<String> ids = sut.gpgKeys().map(GpgKey::id).toList();

        assertThat(ids).containsExactly("ABC123");
    }

    @Test
    void sshKey_shouldReturnTheKey_whenBitbucketHasIt() throws IOException {
        signedIn();
        when(bitbucket.ssh().getSshKey("{u-1}", "{k-1}"))
                .thenReturn(Optional.of(
                        BitbucketSshAccountKeyBuilder.builder().uuid("{k-1}").build()));
        when(bitbucket.gpg().getGpgKey("{u-1}", "ABC123"))
                .thenReturn(Optional.of(BitbucketGpgAccountKeyBuilder.builder()
                        .fingerprint("ABC123")
                        .build()));

        final Optional<SshKey> ssh = sut.sshKey("{k-1}");
        final Optional<GpgKey> gpg = sut.gpgKey("ABC123");

        assertSoftly(softly -> {
            softly.assertThat(ssh).map(SshKey::id).contains("{k-1}");
            softly.assertThat(gpg).map(GpgKey::id).contains("ABC123");
        });
    }

    @Test
    void sshKeys_shouldThrowIllegalArgumentException_whenTheAccountHasNoId() throws IOException {
        when(bitbucket.users().getCurrentUser())
                .thenReturn(BitbucketAccountBuilder.builder().build());

        final Throwable thrown = catchThrowable(sut::sshKeys);

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void addSshKey_shouldSendNoRequest_whenAnArgumentIsBlankOrNull() {
        final Throwable title = catchThrowable(() -> sut.addSshKey(" ", "ssh-ed25519 AAAA"));
        final Throwable key = catchThrowable(() -> sut.addSshKey("Work key", " "));
        final Throwable expiry = catchThrowable(() -> sut.addSshKey("Work key", "ssh-ed25519 AAAA", null));
        final Throwable name = catchThrowable(() -> sut.addGpgKey(" ", "armored"));
        final Throwable armored = catchThrowable(() -> sut.addGpgKey(" "));
        final Throwable sshId = catchThrowable(() -> sut.sshKey(" "));
        final Throwable fingerprint = catchThrowable(() -> sut.gpgKey(" "));

        assertSoftly(softly -> {
            softly.assertThat(title).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(key).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(expiry).isInstanceOf(NullPointerException.class);
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(armored).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(sshId).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(fingerprint).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    private void signedIn() throws IOException {
        when(bitbucket.users().getCurrentUser())
                .thenReturn(BitbucketAccountBuilder.builder().uuid("{u-1}").build());
    }

    @Test
    void addSshKey_shouldReturnTheKeyOfTheAccount_whenBitbucketCreatesIt() throws IOException {
        signedIn();
        when(bitbucket.ssh().createSshKey(eq("{u-1}"), any(BitbucketCreateSshKeyPayload.class)))
                .thenReturn(
                        BitbucketSshAccountKeyBuilder.builder().uuid("{k-1}").build());

        final SshKey plain = sut.addSshKey("Work key", "ssh-ed25519 AAAA");
        final SshKey expiring = sut.addSshKey("Work key", "ssh-ed25519 AAAA", Instant.parse("2027-01-01T10:00:00Z"));

        assertSoftly(softly -> {
            softly.assertThat(plain.id()).isEqualTo("{k-1}");
            softly.assertThat(plain.user().id()).isEqualTo("{u-1}");
            softly.assertThat(expiring.id()).isEqualTo("{k-1}");
        });
    }

    @Test
    void addGpgKey_shouldReturnTheKeyOfTheAccount_whenBitbucketCreatesIt() throws IOException {
        signedIn();
        when(bitbucket.gpg().createGpgKey(eq("{u-1}"), any(BitbucketCreateGpgKeyPayload.class)))
                .thenReturn(BitbucketGpgAccountKeyBuilder.builder()
                        .fingerprint("ABC123")
                        .build());

        final GpgKey unnamed = sut.addGpgKey("armored");
        final GpgKey named = sut.addGpgKey("laptop", "armored");

        assertSoftly(softly -> {
            softly.assertThat(unnamed.id()).isEqualTo("ABC123");
            softly.assertThat(unnamed.user().id()).isEqualTo("{u-1}");
            softly.assertThat(named.id()).isEqualTo("ABC123");
        });
    }

    @Test
    void sshKey_shouldBeEmpty_whenBitbucketHasNoSuchKey() throws IOException {
        signedIn();
        when(bitbucket.ssh().getSshKey("{u-1}", "{k-1}")).thenReturn(Optional.empty());
        when(bitbucket.gpg().getGpgKey("{u-1}", "ABC123")).thenReturn(Optional.empty());

        final Optional<SshKey> ssh = sut.sshKey("{k-1}");
        final Optional<GpgKey> gpg = sut.gpgKey("ABC123");

        assertSoftly(softly -> {
            softly.assertThat(ssh).isEmpty();
            softly.assertThat(gpg).isEmpty();
        });
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void sshKeys_shouldLeaveOutAnEntry_whenItNamesNoIdentity(final @Nullable String identity) throws IOException {
        signedIn();
        when(bitbucket.ssh().listSshKeys("{u-1}").stream())
                .thenReturn(Stream.of(
                        BitbucketSshAccountKeyBuilder.builder().uuid(identity).build()));
        when(bitbucket.gpg().listGpgKeys("{u-1}").stream())
                .thenReturn(Stream.of(BitbucketGpgAccountKeyBuilder.builder()
                        .fingerprint(identity)
                        .build()));

        final List<SshKey> ssh = sut.sshKeys().toList();
        final List<GpgKey> gpg = sut.gpgKeys().toList();

        assertSoftly(softly -> {
            softly.assertThat(ssh).isEmpty();
            softly.assertThat(gpg).isEmpty();
        });
    }
}
