package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhooksFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhooksFixtures.URL;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryHookPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class WebhookDraftTest {

    private static final BitbucketWebhookSubscriptionEvent PUSH = BitbucketWebhookSubscriptionEvent.REPO_PUSH;
    private static final BitbucketWebhookSubscriptionEvent ISSUE = BitbucketWebhookSubscriptionEvent.ISSUE_CREATED;

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = WebhooksFixtures.repository(bitbucket);

    @Test
    void createWebhook_shouldSendActive_whenCalled() throws IOException {
        answers(subscription(ID));

        repository.createWebhook(URL, List.of(PUSH));

        final BitbucketCreateRepositoryHookPayload sent = sent();
        assertSoftly(softly -> {
            softly.assertThat(sent.url()).isEqualTo(URL);
            softly.assertThat(sent.events()).containsExactly(PUSH);
            softly.assertThat(sent.active()).isTrue();
            softly.assertThat(sent.description()).isNull();
            softly.assertThat(sent.secret()).isNull();
            softly.assertThat(sent.skipCertVerification()).isNull();
        });
    }

    @Test
    void send_shouldSendWhatWasSet_whenEverySetterIsCalled() throws IOException {
        answers(subscription(ID));

        repository
                .newWebhook(URL, List.of(PUSH))
                .description("CI")
                .secret("s3cret")
                .active(false)
                .send();

        final BitbucketCreateRepositoryHookPayload sent = sent();
        assertSoftly(softly -> {
            softly.assertThat(sent.description()).isEqualTo("CI");
            softly.assertThat(sent.secret()).isEqualTo("s3cret");
            softly.assertThat(sent.active()).isFalse();
        });
    }

    @Test
    void newWebhook_shouldCopyTheEventsWithoutDuplicates_whenGiven() throws IOException {
        answers(subscription(ID));
        final List<BitbucketWebhookSubscriptionEvent> events = new ArrayList<>(List.of(PUSH, ISSUE, PUSH));

        final WebhookDraft sut = repository.newWebhook(URL, events);
        events.clear();
        sut.send();

        assertThat(sent().events()).containsExactly(PUSH, ISSUE);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void newWebhook_shouldRefuseTheUrl_whenItIsNullOrBlank(final String url) {
        final Throwable thrown = catchThrowable(() -> repository.newWebhook(url, List.of(PUSH)));

        assertThat(thrown).isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void newWebhook_shouldThrowNullPointerException_whenTheEventsOrOneOfThemIsNull() {
        final Throwable missing = catchThrowable(() -> repository.newWebhook(URL, null));
        final Throwable holed = catchThrowable(() -> repository.newWebhook(URL, Arrays.asList(PUSH, null)));

        assertSoftly(softly -> {
            softly.assertThat(missing).isInstanceOf(NullPointerException.class);
            softly.assertThat(holed).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void newWebhook_shouldThrowIllegalArgumentException_whenEventsAreEmptyOrUnrecognized() {
        final Throwable empty = catchThrowable(() -> repository.newWebhook(URL, List.of()));
        final Throwable unknown = catchThrowable(
                () -> repository.newWebhook(URL, List.of(BitbucketWebhookSubscriptionEvent.UNRECOGNIZED)));

        assertSoftly(softly -> {
            softly.assertThat(empty).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(unknown).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void description_shouldThrowNullPointerException_whenNull() {
        final WebhookDraft sut = repository.newWebhook(URL, List.of(PUSH));

        final Throwable thrown = catchThrowable(() -> sut.description(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void secret_shouldRefuseTheText_whenItIsNullOrBlank(final String secret) {
        final WebhookDraft sut = repository.newWebhook(URL, List.of(PUSH));

        final Throwable thrown = catchThrowable(() -> sut.secret(secret));

        assertThat(thrown).isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class);
    }

    @Test
    void secret_shouldAcceptAtMost128Characters_whenSet() {
        final WebhookDraft sut = repository.newWebhook(URL, List.of(PUSH));

        final Throwable accepted = catchThrowable(() -> sut.secret("x".repeat(128)));
        final Throwable refused = catchThrowable(() -> sut.secret("y".repeat(129)));

        assertSoftly(softly -> {
            softly.assertThat(accepted).isNull();
            softly.assertThat(refused).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(String.valueOf(refused)).doesNotContain("yyy");
        });
    }

    private void answers(final BitbucketWebhookSubscription answer) throws IOException {
        when(bitbucket
                        .repositories()
                        .createRepositoryHook(eq(WebhooksFixtures.WORKSPACE), eq(WebhooksFixtures.SLUG), any()))
                .thenReturn(answer);
    }

    private BitbucketCreateRepositoryHookPayload sent() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryHookPayload> captor =
                ArgumentCaptor.forClass(BitbucketCreateRepositoryHookPayload.class);
        verify(bitbucket.repositories())
                .createRepositoryHook(eq(WebhooksFixtures.WORKSPACE), eq(WebhooksFixtures.SLUG), captor.capture());
        return captor.getValue();
    }
}
