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
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class WebhookTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = WebhooksFixtures.repository(bitbucket);

    @Test
    void constructor_shouldGiveTheFieldsOfTheResponse_whenTheyArePresent() {
        final BitbucketWebhookSubscription response =
                held().createdAt(Instant.EPOCH).build();

        final Webhook sut = new Webhook(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.id()).isEqualTo(ID);
            softly.assertThat(sut.url()).contains(URL);
            softly.assertThat(sut.description()).contains("CI");
            softly.assertThat(sut.isActive()).isTrue();
            softly.assertThat(sut.isSecretSet()).isTrue();
            softly.assertThat(sut.events())
                    .containsExactly(
                            BitbucketWebhookSubscriptionEvent.ISSUE_CREATED,
                            BitbucketWebhookSubscriptionEvent.REPO_PUSH);
            softly.assertThat(sut.createdAt()).contains(Instant.EPOCH);
            softly.assertThat(sut.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyAnId() {
        final Webhook sut = new Webhook(repository, subscription(ID));

        assertSoftly(softly -> {
            softly.assertThat(sut.url()).isEmpty();
            softly.assertThat(sut.description()).isEmpty();
            softly.assertThat(sut.isActive()).isFalse();
            softly.assertThat(sut.isSecretSet()).isFalse();
            softly.assertThat(sut.events()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
        });
    }

    @Test
    void accessors_shouldBeEmptyOrFalse_whenTheResponseHasEmptyTextsAndFalseFlags() {
        final Webhook sut = new Webhook(
                repository,
                held().url("").description("").active(false).secretSet(false).build());

        assertSoftly(softly -> {
            softly.assertThat(sut.url()).isEmpty();
            softly.assertThat(sut.description()).isEmpty();
            softly.assertThat(sut.isActive()).isFalse();
            softly.assertThat(sut.isSecretSet()).isFalse();
        });
    }

    @Test
    void events_shouldThrowUnsupportedOperationException_whenModified() {
        final Webhook sut = new Webhook(repository, held().build());

        final Throwable thrown = catchThrowable(() -> sut.events().clear());

        assertThat(thrown).isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId(final String uuid) {
        final Throwable thrown = catchThrowable(() -> new Webhook(repository, subscription(uuid)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void webhooks_shouldLeaveOutEntries_whenTheyHaveNoId() throws IOException {
        when(bitbucket.repositories().listRepositoryHooks(WebhooksFixtures.WORKSPACE, WebhooksFixtures.SLUG).stream())
                .thenReturn(Stream.of(subscription(null), subscription(" "), subscription(ID)));

        final Stream<Webhook> listed = repository.webhooks();

        assertThat(listed).extracting(Webhook::id).containsExactly(ID);
    }

    @Test
    void webhook_shouldReturnTheWebhook_whenItExists() throws IOException {
        when(bitbucket
                        .repositories()
                        .getRepositoryHook(eq(WebhooksFixtures.WORKSPACE), eq(WebhooksFixtures.SLUG), eq("w-1")))
                .thenReturn(Optional.of(subscription("w-1")));

        final Optional<Webhook> found = repository.webhook("w-1");

        assertThat(found).map(Webhook::id).contains("w-1");
    }

    @Test
    void webhook_shouldBeEmpty_whenThereIsNone() throws IOException {
        when(bitbucket
                        .repositories()
                        .getRepositoryHook(eq(WebhooksFixtures.WORKSPACE), eq(WebhooksFixtures.SLUG), eq(ID)))
                .thenReturn(Optional.empty());

        final Optional<Webhook> found = repository.webhook(ID);

        assertThat(found).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void webhook_shouldRefuseTheId_whenItIsNullOrBlank(final String id) {
        final Throwable thrown = catchThrowable(() -> repository.webhook(id));

        assertThat(thrown).isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createWebhook_shouldGiveTheCreatedWebhook_whenTheAnswerNamesIt() throws IOException {
        when(bitbucket
                        .repositories()
                        .createRepositoryHook(eq(WebhooksFixtures.WORKSPACE), eq(WebhooksFixtures.SLUG), any()))
                .thenReturn(subscription(ID));

        final Webhook created = repository.createWebhook(URL, List.of(BitbucketWebhookSubscriptionEvent.REPO_PUSH));

        assertThat(created.id()).isEqualTo(ID);
    }

    @Test
    void delete_shouldDeleteById_whenCalled() throws IOException {
        final Webhook sut = new Webhook(repository, subscription(ID));

        sut.delete();

        verify(bitbucket.repositories()).deleteRepositoryHook(WebhooksFixtures.WORKSPACE, WebhooksFixtures.SLUG, ID);
    }

    @Test
    void refresh_shouldGiveTheReloadedWebhook_whenItExists() throws IOException {
        when(bitbucket
                        .repositories()
                        .getRepositoryHook(eq(WebhooksFixtures.WORKSPACE), eq(WebhooksFixtures.SLUG), eq(ID)))
                .thenReturn(Optional.of(held().build()));

        final Webhook reloaded = new Webhook(repository, subscription(ID)).refresh();

        assertSoftly(softly -> {
            softly.assertThat(reloaded.id()).isEqualTo(ID);
            softly.assertThat(reloaded.url()).contains(URL);
        });
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheWebhookIsGone() throws IOException {
        when(bitbucket
                        .repositories()
                        .getRepositoryHook(eq(WebhooksFixtures.WORKSPACE), eq(WebhooksFixtures.SLUG), eq(ID)))
                .thenReturn(Optional.empty());
        final Webhook sut = new Webhook(repository, subscription(ID));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Webhook " + ID + " is gone");
    }
}
