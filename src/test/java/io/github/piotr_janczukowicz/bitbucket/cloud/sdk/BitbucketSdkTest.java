package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketAuthenticationProviders;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketCaller;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClients;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketFlavor;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.webhooks.BitbucketHookEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.webhooks.BitbucketListHookEventsForResourceSubjectType;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketSdkTest {

    @Test
    void of_shouldThrowNullPointerException_whenBitbucketIsNull() {
        final Throwable thrown = catchThrowable(() -> BitbucketSdk.of((Bitbucket) null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("bitbucket");
    }

    @Test
    void of_shouldThrowNullPointerException_whenCallerIsNull() {
        final Throwable thrown = catchThrowable(() -> BitbucketSdk.of((BitbucketCaller) null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("caller");
    }

    @Test
    void of_shouldThrowNullPointerException_whenClientIsNull() {
        final Throwable thrown = catchThrowable(() -> BitbucketSdk.of((BitbucketClient) null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("client");
    }

    @Test
    void of_shouldReturnAnEntryPoint_whenCalledWithAClient() {
        try (BitbucketClient client =
                BitbucketClients.create(BitbucketAuthenticationProviders.accessToken("token-for-a-test"), "app/1.0")) {

            final BitbucketSdk sdk = BitbucketSdk.of(client);

            assertThat(sdk.bitbucket()).isNotNull();
        }
    }

    @Test
    void of_shouldSendTheRequestsThroughTheCaller_whenCalledWithACaller() throws IOException {
        final BitbucketCaller caller = mock(BitbucketCaller.class);
        final BitbucketAccount account = mock(BitbucketAccount.class);
        when(account.uuid()).thenReturn("{u-1}");
        when(caller.flavor()).thenReturn(BitbucketFlavor.CLOUD);
        when(caller.find(any(), eq(BitbucketAccount.class))).thenReturn(Optional.of(account));

        final Optional<User> user = BitbucketSdk.of(caller).user("{u-1}");

        assertThat(user.map(User::response)).containsSame(account);
    }

    @Test
    void me_shouldMakeNoRequest_whenCalled() {
        final Bitbucket bitbucket = mock(Bitbucket.class);
        final BitbucketSdk sut = BitbucketSdk.of(bitbucket);

        final Me me = sut.me();

        assertThat(me).isNotNull();
        verifyNoInteractions(bitbucket);
    }

    @Test
    void user_shouldReturnTheLoadedUser_whenBitbucketHasIt() throws IOException {
        final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
        final BitbucketAccount account = mock(BitbucketAccount.class);
        when(account.uuid()).thenReturn("{u-1}");
        when(bitbucket.users().getUser("{u-1}")).thenReturn(Optional.of(account));

        final Optional<User> user = BitbucketSdk.of(bitbucket).user("{u-1}");

        assertThat(user.map(User::response)).containsSame(account);
    }

    @Test
    void user_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
        when(bitbucket.users().getUser("{u-1}")).thenReturn(Optional.empty());

        final Optional<User> user = BitbucketSdk.of(bitbucket).user("{u-1}");

        assertThat(user).isEmpty();
    }

    @Test
    void user_shouldThrowIllegalArgumentException_whenIdIsBlank() {
        final Bitbucket bitbucket = mock(Bitbucket.class);
        final BitbucketSdk sut = BitbucketSdk.of(bitbucket);

        final Throwable thrown = catchThrowable(() -> sut.user(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("id");
    }

    @Test
    void user_shouldThrowNullPointerException_whenIdIsNull() {
        final Bitbucket bitbucket = mock(Bitbucket.class);
        final BitbucketSdk sut = BitbucketSdk.of(bitbucket);

        final Throwable thrown = catchThrowable(() -> sut.user(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("id");
    }

    @Test
    void repository_shouldReturnAHandleWithoutARequest_whenCalled() {
        final Bitbucket bitbucket = mock(Bitbucket.class);

        final Repository repository = BitbucketSdk.of(bitbucket).repository("my-workspace", "my-repo");

        assertSoftly(softly -> {
            softly.assertThat(repository.workspace().slug()).isEqualTo("my-workspace");
            softly.assertThat(repository.id()).isEqualTo("my-repo");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void repository_shouldThrowIllegalArgumentException_whenAnArgumentIsBlank() {
        final BitbucketSdk sut = BitbucketSdk.of(mock(Bitbucket.class));

        final Throwable workspace = catchThrowable(() -> sut.repository(" ", "my-repo"));
        final Throwable slug = catchThrowable(() -> sut.repository("my-workspace", " "));

        assertSoftly(softly -> {
            softly.assertThat(workspace)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("workspace");
            softly.assertThat(slug).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("slug");
        });
    }

    @Test
    void hookEvents_shouldGiveTheListedEvents_whenCalled() throws IOException {
        final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
        final BitbucketHookEvent event = new BitbucketHookEvent(null, null, null, null);
        when(bitbucket
                        .webhooks()
                        .listHookEventsForResource(BitbucketListHookEventsForResourceSubjectType.WORKSPACE)
                        .stream())
                .thenReturn(Stream.of(event));

        final Stream<BitbucketHookEvent> events =
                BitbucketSdk.of(bitbucket).hookEvents(BitbucketListHookEventsForResourceSubjectType.WORKSPACE);

        assertThat(events).containsExactly(event);
    }

    @Test
    void hookEvents_shouldThrowNullPointerException_whenTheTypeIsNull() {
        final Bitbucket bitbucket = mock(Bitbucket.class);

        final Throwable thrown = catchThrowable(() -> BitbucketSdk.of(bitbucket).hookEvents(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("type");
        verifyNoInteractions(bitbucket);
    }
}
