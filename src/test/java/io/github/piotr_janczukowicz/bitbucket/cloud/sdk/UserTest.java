package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class UserTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);

    @Test
    void id_shouldBeTheUuid_whenTheAccountHasBoth() {
        final User sut = new User(sdk, account("{u-1}", "557058:1"));

        final String id = sut.id();

        assertThat(id).isEqualTo("{u-1}");
    }

    @Test
    void id_shouldBeTheAccountId_whenTheUuidIsMissing() {
        final User sut = new User(sdk, account(null, "557058:1"));

        final String id = sut.id();

        assertThat(id).isEqualTo("557058:1");
    }

    @Test
    void id_shouldBeTheAccountId_whenTheUuidIsBlank() {
        final User sut = new User(sdk, account(" ", "557058:1"));

        final String id = sut.id();

        assertThat(id).isEqualTo("557058:1");
    }

    @Test
    void constructor_shouldThrow_whenTheAccountHasNoId() {
        final BitbucketAccount account = account(null, " ");

        final Throwable thrown = catchThrowable(() -> new User(sdk, account));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("uuid");
    }

    @Test
    void constructor_shouldThrowNullPointerException_whenTheResponseIsNull() {
        final Throwable thrown = catchThrowable(() -> new User(sdk, null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("response");
    }

    @Test
    void names_shouldBeReadFromTheResponse_whenTheUserIsLoaded() {
        final BitbucketAccount account = account("{u-1}", null);
        when(account.displayName()).thenReturn("Ada Lovelace");
        when(account.nickname()).thenReturn("ada");

        final User sut = new User(sdk, account);

        assertSoftly(softly -> {
            softly.assertThat(sut.displayName()).contains("Ada Lovelace");
            softly.assertThat(sut.nickname()).contains("ada");
            softly.assertThat(sut.response()).isSameAs(account);
        });
    }

    @Test
    void names_shouldBeThoseOfTheSummary_whenTheUserIsAHandle() {
        final User sut = Internals.userHandle(sdk, "{u-1}", "Ada Lovelace", "ada");

        assertSoftly(softly -> {
            softly.assertThat(sut.id()).isEqualTo("{u-1}");
            softly.assertThat(sut.displayName()).contains("Ada Lovelace");
            softly.assertThat(sut.nickname()).contains("ada");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void names_shouldBeEmpty_whenBitbucketSentNone() {
        final User sut = Internals.userHandle(sdk, "{u-1}", null, null);

        assertSoftly(softly -> {
            softly.assertThat(sut.displayName()).isEmpty();
            softly.assertThat(sut.nickname()).isEmpty();
        });
    }

    @Test
    void createdAt_shouldReturnTheCreationTime_whenTheResponseHasIt() {
        final BitbucketAccount account = account("{u-1}", null);
        when(account.createdOn()).thenReturn(Instant.parse("2020-01-02T03:04:05Z"));

        final Optional<Instant> createdAt = new User(sdk, account).createdAt();

        assertThat(createdAt).contains(Instant.parse("2020-01-02T03:04:05Z"));
    }

    @Test
    void createdAt_shouldBeEmpty_whenTheResponseHasNone() {
        final Optional<Instant> createdAt = new User(sdk, account("{u-1}", null)).createdAt();

        assertThat(createdAt).isEmpty();
    }

    @Test
    void createdAt_shouldThrowIllegalStateException_whenTheUserIsAHandle() {
        final User sut = Internals.userHandle(sdk, "{u-1}", null, null);

        final Throwable thrown = catchThrowable(sut::createdAt);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("User {u-1} is not loaded; call find()");
    }

    @Test
    void response_shouldThrowIllegalStateException_whenTheUserIsAHandle() {
        final User sut = Internals.userHandle(sdk, "{u-1}", null, null);

        final Throwable thrown = catchThrowable(sut::response);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("User {u-1} is not loaded; call find()");
    }

    @Test
    void find_shouldLoadTheUser_whenCalledOnAHandle() throws IOException {
        final BitbucketAccount account = account("{u-1}", null);
        when(bitbucket.users().getUser("{u-1}")).thenReturn(Optional.of(account));
        final User sut = Internals.userHandle(sdk, "{u-1}", null, null);

        final Optional<User> found = sut.find();

        assertThat(found.map(User::response)).containsSame(account);
    }

    @Test
    void refresh_shouldReturnTheLoadedUser_whenBitbucketHasIt() throws IOException {
        final BitbucketAccount account = account("{u-1}", null);
        when(bitbucket.users().getUser("{u-1}")).thenReturn(Optional.of(account));
        final User sut = Internals.userHandle(sdk, "{u-1}", null, null);

        final User refreshed = sut.refresh();

        assertThat(refreshed.response()).isSameAs(account);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheUserIsGone() throws IOException {
        when(bitbucket.users().getUser("{u-1}")).thenReturn(Optional.empty());
        final User sut = Internals.userHandle(sdk, "{u-1}", null, null);

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("User {u-1} is gone");
    }

    @Test
    void userHandle_shouldThrowIllegalArgumentException_whenTheIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> Internals.userHandle(sdk, " ", null, null));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("id");
    }

    private static BitbucketAccount account(final String uuid, final String accountId) {
        final BitbucketAccount account = mock(BitbucketAccount.class);
        when(account.uuid()).thenReturn(uuid);
        when(account.accountId()).thenReturn(accountId);
        return account;
    }
}
