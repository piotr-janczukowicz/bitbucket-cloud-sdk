package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhooksFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhooksFixtures.URL;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhooksFixtures.held;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhooksFixtures.subscription;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscription;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketUpdateWorkspaceHookPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class WorkspaceWebhookUpdateTest {

    private static final BitbucketWebhookSubscriptionEvent PUSH = BitbucketWebhookSubscriptionEvent.REPO_PUSH;
    private static final BitbucketWebhookSubscriptionEvent ISSUE = BitbucketWebhookSubscriptionEvent.ISSUE_CREATED;
    private static final BitbucketWebhookSubscriptionEvent FORK = BitbucketWebhookSubscriptionEvent.REPO_FORK;
    private static final BitbucketWebhookSubscriptionEvent UNKNOWN = BitbucketWebhookSubscriptionEvent.UNRECOGNIZED;

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = WebhooksFixtures.workspace(bitbucket);

    @Test
    void send_shouldReturnTheWebhook_whenBitbucketAnswers() throws IOException {
        final BitbucketWebhookSubscription answer = subscription(ID);
        answers(answer);

        final WorkspaceWebhook result = sut(held().build()).active(true).send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(ID);
            softly.assertThat(result.response()).isSameAs(answer);
        });
    }

    @Test
    void send_shouldSendTheHeldFields_whenOneChanged() throws IOException {
        answers(subscription(ID));

        sut(held().secret("never-sent").build()).active(false).send();

        final BitbucketUpdateWorkspaceHookPayload sent = sent();
        assertSoftly(softly -> {
            softly.assertThat(sent.url()).isEqualTo(URL);
            softly.assertThat(sent.description()).isEqualTo("CI");
            softly.assertThat(sent.active()).isFalse();
            softly.assertThat(sent.events()).containsExactly(ISSUE, PUSH);
            softly.assertThat(sent.skipCertVerification()).isTrue();
            softly.assertThat(sent.secret()).isNull();
        });
    }

    @Test
    void send_shouldSendWhatWasSet_whenEveryFieldIsReplaced() throws IOException {
        answers(subscription(ID));

        sut(held().build())
                .url("https://example.com/other")
                .description("")
                .secret("s3cret")
                .active(false)
                .events(List.of(FORK))
                .send();

        final BitbucketUpdateWorkspaceHookPayload sent = sent();
        assertSoftly(softly -> {
            softly.assertThat(sent.url()).isEqualTo("https://example.com/other");
            softly.assertThat(sent.description()).isEmpty();
            softly.assertThat(sent.secret()).isEqualTo("s3cret");
            softly.assertThat(sent.active()).isFalse();
            softly.assertThat(sent.events()).containsExactly(FORK);
        });
    }

    @Test
    void send_shouldLeaveOutWhatIsMissing_whenBitbucketDoesNotNeedIt() throws IOException {
        answers(subscription(ID));

        sut(held().description(null).skipCertVerification(null).build())
                .url(URL)
                .send();

        final BitbucketUpdateWorkspaceHookPayload sent = sent();
        assertSoftly(softly -> {
            softly.assertThat(sent.description()).isNull();
            softly.assertThat(sent.skipCertVerification()).isNull();
        });
    }

    @Test
    void send_shouldThrowIllegalStateException_whenTheActiveFlagIsMissingAndNotSet() {
        final WorkspaceWebhookUpdate sut = sut(held().active(null).build()).url(URL);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("active(...)");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendTheSetFlag_whenTheActiveFlagIsMissing() throws IOException {
        answers(subscription(ID));

        sut(held().active(null).build()).active(true).send();

        assertThat(sent().active()).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void send_shouldThrowIllegalStateException_whenTheHeldUrlCannotBeSent(final String url) {
        final WorkspaceWebhookUpdate sut = sut(held().url(url).build()).active(false);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("url(...)");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenAHeldEventIsUnrecognizedAndNoneChanged() {
        final WorkspaceWebhookUpdate sut =
                sut(held().events(List.of(PUSH, UNKNOWN)).build()).active(false);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNoEventsAreHeldAndNoneSet() {
        final WorkspaceWebhookUpdate sut = sut(held().events(null).build()).active(false);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendTheSetEvents_whenAHeldEventIsUnrecognized() throws IOException {
        answers(subscription(ID));

        sut(held().events(List.of(UNKNOWN)).build())
                .events(List.of(PUSH))
                .addEvents(FORK)
                .send();

        assertThat(sent().events()).containsExactly(PUSH, FORK);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingWasSet() {
        final WorkspaceWebhookUpdate sut = sut(held().build());

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void addEvents_shouldAddToTheHeldEventsOnce_whenCombinedWithRemoveEvents() throws IOException {
        answers(subscription(ID));

        sut(held().build())
                .addEvents(FORK, PUSH, FORK)
                .removeEvents(ISSUE, BitbucketWebhookSubscriptionEvent.REPO_UPDATED)
                .addEvents(ISSUE)
                .send();

        assertThat(sent().events()).containsExactly(PUSH, FORK, ISSUE);
    }

    @Test
    void events_shouldReplaceEverythingSetBefore_whenCalled() throws IOException {
        answers(subscription(ID));
        final List<BitbucketWebhookSubscriptionEvent> events = new ArrayList<>(List.of(FORK, FORK));
        final WorkspaceWebhookUpdate sut = sut(held().build()).addEvents(ISSUE).events(events);
        events.add(PUSH);

        sut.send();

        assertThat(sent().events()).containsExactly(FORK);
    }

    @Test
    void addEvents_shouldThrowIllegalStateException_whenAHeldEventIsUnrecognized() {
        final WorkspaceWebhookUpdate sut = sut(held().events(List.of(UNKNOWN)).build());

        final Throwable added = catchThrowable(() -> sut.addEvents(PUSH));
        final Throwable removed = catchThrowable(() -> sut.removeEvents(PUSH));

        assertSoftly(softly -> {
            softly.assertThat(added).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
            softly.assertThat(removed).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
        });
    }

    @Test
    void addEvents_shouldThrowIllegalStateException_whenNoEventsAreHeld() {
        final WorkspaceWebhookUpdate sut = sut(held().events(null).build());

        final Throwable thrown = catchThrowable(() -> sut.addEvents(PUSH));

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
    }

    @Test
    void send_shouldThrowIllegalArgumentException_whenNoEventIsLeft() {
        final WorkspaceWebhookUpdate sut = sut(held().build()).removeEvents(PUSH, ISSUE);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("events");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendTheAddedEvent_whenTheOnlyEventIsRemovedFirst() throws IOException {
        answers(subscription(ID));

        sut(held().events(List.of(PUSH)).build())
                .removeEvents(PUSH)
                .addEvents(FORK)
                .send();

        assertThat(sent().events()).containsExactly(FORK);
    }

    @Test
    void send_shouldSendTheAddedEvent_whenTheOnlyEventIsRemovedLast() throws IOException {
        answers(subscription(ID));

        sut(held().events(List.of(PUSH)).build())
                .addEvents(FORK)
                .removeEvents(PUSH)
                .send();

        assertThat(sent().events()).containsExactly(FORK);
    }

    @Test
    void addEvents_shouldRefuseTheEvents_whenNoneOrNullOrUnrecognized() {
        final WorkspaceWebhookUpdate sut = sut(held().build());

        final Throwable none = catchThrowable(() -> sut.addEvents());
        final Throwable unknown = catchThrowable(() -> sut.removeEvents(UNKNOWN));
        final Throwable missing = catchThrowable(() -> sut.addEvents((BitbucketWebhookSubscriptionEvent[]) null));
        final Throwable holed = catchThrowable(() -> sut.removeEvents(PUSH, null));

        assertSoftly(softly -> {
            softly.assertThat(none).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(unknown).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(missing).isInstanceOf(NullPointerException.class);
            softly.assertThat(holed).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void events_shouldThrowIllegalArgumentException_whenEmptyOrUnrecognized() {
        final WorkspaceWebhookUpdate sut = sut(held().build());

        final Throwable empty = catchThrowable(() -> sut.events(List.of()));
        final Throwable unknown = catchThrowable(() -> sut.events(List.of(PUSH, UNKNOWN)));

        assertSoftly(softly -> {
            softly.assertThat(empty).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(unknown).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void url_shouldRefuseTheText_whenItIsNullOrBlank() {
        final WorkspaceWebhookUpdate sut = sut(held().build());

        final Throwable missing = catchThrowable(() -> sut.url(null));
        final Throwable blank = catchThrowable(() -> sut.url(" "));
        final Throwable description = catchThrowable(() -> sut.description(null));

        assertSoftly(softly -> {
            softly.assertThat(missing).isInstanceOf(NullPointerException.class);
            softly.assertThat(blank).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(description).isInstanceOf(NullPointerException.class);
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void secret_shouldRefuseTheText_whenItIsNullOrBlank(final String secret) {
        final WorkspaceWebhookUpdate sut = sut(held().build());

        final Throwable thrown = catchThrowable(() -> sut.secret(secret));

        assertThat(thrown).isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class);
    }

    @Test
    void clearSecret_shouldSendEmptyText_whenCalled() throws IOException {
        answers(subscription(ID));

        sut(held().build()).clearSecret().clearSecret().send();

        assertThat(sent().secret()).isEmpty();
    }

    @Test
    void secret_shouldThrowIllegalStateException_whenItIsAlsoCleared() {
        final WorkspaceWebhookUpdate cleared = sut(held().build()).clearSecret();
        final WorkspaceWebhookUpdate set = sut(held().build()).secret("s3cret").secret("s3cret-2");

        final Throwable setAfter = catchThrowable(() -> cleared.secret("s3cret"));
        final Throwable clearedAfter = catchThrowable(set::clearSecret);

        assertSoftly(softly -> {
            softly.assertThat(setAfter).isInstanceOf(IllegalStateException.class);
            softly.assertThat(clearedAfter).isInstanceOf(IllegalStateException.class);
            softly.assertThat(String.valueOf(setAfter) + clearedAfter).doesNotContain("s3cret");
        });
    }

    @Test
    void events_shouldReplaceTheEvents_whenSeveralHeldOnesAreUnrecognized() throws IOException {
        answers(subscription(ID));
        final WorkspaceWebhookUpdate sut =
                sut(held().events(List.of(UNKNOWN, UNKNOWN)).build()).active(false);

        final Throwable sent = catchThrowable(sut::send);
        final Throwable added = catchThrowable(() -> sut.addEvents(PUSH));
        final Throwable removed = catchThrowable(() -> sut.removeEvents(PUSH));
        sut.events(List.of(FORK)).send();

        assertSoftly(softly -> {
            softly.assertThat(sent).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
            softly.assertThat(added).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
            softly.assertThat(removed).isInstanceOf(IllegalStateException.class).hasMessageContaining("events(...)");
        });
        assertThat(sent().events()).containsExactly(FORK);
    }

    private WorkspaceWebhookUpdate sut(final BitbucketWebhookSubscription response) {
        return new WorkspaceWebhook(workspace, response).update();
    }

    private void answers(final BitbucketWebhookSubscription answer) throws IOException {
        when(bitbucket.workspaces().updateWorkspaceHook(eq(WebhooksFixtures.WORKSPACE), eq(ID), any()))
                .thenReturn(answer);
    }

    private BitbucketUpdateWorkspaceHookPayload sent() throws IOException {
        final ArgumentCaptor<BitbucketUpdateWorkspaceHookPayload> captor =
                ArgumentCaptor.forClass(BitbucketUpdateWorkspaceHookPayload.class);
        verify(bitbucket.workspaces()).updateWorkspaceHook(eq(WebhooksFixtures.WORKSPACE), eq(ID), captor.capture());
        return captor.getValue();
    }
}
