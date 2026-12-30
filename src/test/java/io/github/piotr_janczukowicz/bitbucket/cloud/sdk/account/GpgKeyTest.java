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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketGpgAccountKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketGpgAccountKeyBuilder;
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
class GpgKeyTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final User user = new User(
            BitbucketSdk.of(bitbucket),
            BitbucketAccountBuilder.builder().uuid("{u-1}").build());

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2026-01-01T10:00:00Z");
        final Instant added = Instant.parse("2026-01-03T10:00:00Z");
        final Instant expires = Instant.parse("2027-01-01T10:00:00Z");
        final Instant used = Instant.parse("2026-01-02T10:00:00Z");
        final BitbucketGpgAccountKey response = BitbucketGpgAccountKeyBuilder.builder()
                .fingerprint("ABC123")
                .name("laptop")
                .keyId("C123")
                .key("-----BEGIN PGP PUBLIC KEY BLOCK-----")
                .createdOn(created)
                .addedOn(added)
                .expiresOn(expires)
                .lastUsed(used)
                .build();

        final GpgKey sut = new GpgKey(user, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.user()).isSameAs(user);
            softly.assertThat(sut.id()).isEqualTo("ABC123");
            softly.assertThat(sut.name()).contains("laptop");
            softly.assertThat(sut.keyId()).contains("C123");
            softly.assertThat(sut.key()).contains("-----BEGIN PGP PUBLIC KEY BLOCK-----");
            softly.assertThat(sut.createdAt()).contains(created);
            softly.assertThat(sut.expiresAt()).contains(expires);
            softly.assertThat(sut.lastUsedAt()).contains(used);
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void key_shouldBeEmpty_whenBitbucketLeavesItOut() {
        final GpgKey sut = key();

        assertSoftly(softly -> {
            softly.assertThat(sut.key()).isEmpty();
            softly.assertThat(sut.name()).isEmpty();
            softly.assertThat(sut.keyId()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.expiresAt()).isEmpty();
            softly.assertThat(sut.lastUsedAt()).isEmpty();
        });
    }

    @Test
    void delete_shouldSendOneRequest_whenTheKeyIsHeld() throws IOException {
        key().delete();

        verify(bitbucket.gpg()).deleteGpgKey("{u-1}", "ABC123");
        verify(bitbucket.users(), never()).getCurrentUser();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoFingerprint(
            final @Nullable String fingerprint) {
        final BitbucketGpgAccountKey response =
                BitbucketGpgAccountKeyBuilder.builder().fingerprint(fingerprint).build();

        final Throwable thrown = catchThrowable(() -> new GpgKey(user, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refresh_shouldTakeTheIdOfTheAnswer_whenItNamesOne() throws IOException {
        when(bitbucket.gpg().getGpgKey("{u-1}", "ABC123"))
                .thenReturn(Optional.of(BitbucketGpgAccountKeyBuilder.builder()
                        .fingerprint("DEF456")
                        .build()));

        final GpgKey result = key().refresh();

        assertThat(result.id()).isEqualTo("DEF456");
        verify(bitbucket.users(), never()).getCurrentUser();
    }

    private GpgKey key() {
        return new GpgKey(
                user,
                BitbucketGpgAccountKeyBuilder.builder().fingerprint("ABC123").build());
    }
}
