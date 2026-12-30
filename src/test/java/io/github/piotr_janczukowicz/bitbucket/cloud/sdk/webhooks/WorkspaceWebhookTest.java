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
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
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
class WorkspaceWebhookTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = WebhooksFixtures.workspace(bitbucket);

    @Test
    void constructor_shouldGiveTheFieldsOfTheResponse_whenTheyArePresent() {
        final BitbucketWebhookSubscription response =
                held().createdAt(Instant.EPOCH).build();

        final WorkspaceWebhook sut = new WorkspaceWebhook(workspace, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.workspace()).isSameAs(workspace);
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
        final WorkspaceWebhook sut = new WorkspaceWebhook(workspace, subscription(ID));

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
        final WorkspaceWebhook sut = new WorkspaceWebhook(
                workspace,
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
        final WorkspaceWebhook sut = new WorkspaceWebhook(workspace, held().build());

        final Throwable thrown = catchThrowable(() -> sut.events().clear());

        assertThat(thrown).isInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId(final String uuid) {
        final Throwable thrown = catchThrowable(() -> new WorkspaceWebhook(workspace, subscription(uuid)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void webhooks_shouldLeaveOutEntries_whenTheyHaveNoId() throws IOException {
        when(bitbucket.workspaces().listWorkspaceHooks(WebhooksFixtures.WORKSPACE).stream())
                .thenReturn(Stream.of(subscription(null), subscription(" "), subscription(ID)));

        final Stream<WorkspaceWebhook> listed = workspace.webhooks();

        assertThat(listed).extracting(WorkspaceWebhook::id).containsExactly(ID);
    }

    @Test
    void webhook_shouldReturnTheWebhook_whenItExists() throws IOException {
        when(bitbucket.workspaces().getWorkspaceHook(eq(WebhooksFixtures.WORKSPACE), eq("w-1")))
                .thenReturn(Optional.of(subscription("w-1")));

        final Optional<WorkspaceWebhook> found = workspace.webhook("w-1");

        assertThat(found).map(WorkspaceWebhook::id).contains("w-1");
    }

    @Test
    void webhook_shouldBeEmpty_whenThereIsNone() throws IOException {
        when(bitbucket.workspaces().getWorkspaceHook(eq(WebhooksFixtures.WORKSPACE), eq(ID)))
                .thenReturn(Optional.empty());

        final Optional<WorkspaceWebhook> found = workspace.webhook(ID);

        assertThat(found).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void webhook_shouldRefuseTheId_whenItIsNullOrBlank(final String id) {
        final Throwable thrown = catchThrowable(() -> workspace.webhook(id));

        assertThat(thrown).isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createWebhook_shouldGiveTheCreatedWebhook_whenTheAnswerNamesIt() throws IOException {
        when(bitbucket.workspaces().createWorkspaceHook(eq(WebhooksFixtures.WORKSPACE), any()))
                .thenReturn(subscription(ID));

        final WorkspaceWebhook created =
                workspace.createWebhook(URL, List.of(BitbucketWebhookSubscriptionEvent.REPO_PUSH));

        assertThat(created.id()).isEqualTo(ID);
    }

    @Test
    void delete_shouldDeleteById_whenCalled() throws IOException {
        final WorkspaceWebhook sut = new WorkspaceWebhook(workspace, subscription(ID));

        sut.delete();

        verify(bitbucket.workspaces()).deleteWorkspaceHook(WebhooksFixtures.WORKSPACE, ID);
    }

    @Test
    void refresh_shouldGiveTheReloadedWebhook_whenItExists() throws IOException {
        when(bitbucket.workspaces().getWorkspaceHook(eq(WebhooksFixtures.WORKSPACE), eq(ID)))
                .thenReturn(Optional.of(held().build()));

        final WorkspaceWebhook reloaded = new WorkspaceWebhook(workspace, subscription(ID)).refresh();

        assertSoftly(softly -> {
            softly.assertThat(reloaded.id()).isEqualTo(ID);
            softly.assertThat(reloaded.url()).contains(URL);
        });
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheWebhookIsGone() throws IOException {
        when(bitbucket.workspaces().getWorkspaceHook(eq(WebhooksFixtures.WORKSPACE), eq(ID)))
                .thenReturn(Optional.empty());
        final WorkspaceWebhook sut = new WorkspaceWebhook(workspace, subscription(ID));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Webhook " + ID + " is gone");
    }
}
