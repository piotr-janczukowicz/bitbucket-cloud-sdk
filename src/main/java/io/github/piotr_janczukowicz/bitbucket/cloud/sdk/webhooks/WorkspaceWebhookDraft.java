package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Collection;

/**
 * Collects the settings of a new webhook of a {@link Workspace} and creates it with one request. The webhook is active
 * unless {@link #active} says otherwise. Nothing is sent until {@link #send()}.
 */
public final class WorkspaceWebhookDraft {

    static {
        Internals.registerWorkspaceWebhookDraftFactory(WorkspaceWebhookDraft::new);
    }

    private final Workspace workspace;
    private final WebhookFields fields;

    WorkspaceWebhookDraft(
            final Workspace workspace, final String url, final Collection<BitbucketWebhookSubscriptionEvent> events) {
        this.workspace = requireNonNull(workspace, "workspace");
        this.fields = WebhookFields.draft(url, events);
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this draft
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public WorkspaceWebhookDraft description(final String description) {
        fields.description(description);
        return this;
    }

    /**
     * Sets the secret. It cannot be read again.
     *
     * @param secret the secret, at most 128 characters
     * @return this draft
     * @throws NullPointerException if {@code secret} is {@code null}
     * @throws IllegalArgumentException if {@code secret} is blank or longer than 128 characters
     */
    public WorkspaceWebhookDraft secret(final String secret) {
        fields.secret(secret);
        return this;
    }

    /**
     * Sets whether the webhook delivers events.
     *
     * @param isActive {@code true} to deliver events
     * @return this draft
     */
    public WorkspaceWebhookDraft active(final boolean isActive) {
        fields.active(isActive);
        return this;
    }

    /**
     * Creates the webhook ({@code POST /workspaces/{workspace}/hooks}). Bitbucket refuses a URL that has no scheme or
     * is not publicly routable, so the call throws then. Two webhooks can have the same URL and events, so sending
     * again creates another one.
     *
     * @return the webhook as Bitbucket returned it
     * @throws IOException if the transport fails
     */
    public WorkspaceWebhook send() throws IOException {
        return new WorkspaceWebhook(
                workspace,
                Internals.bitbucket(Internals.sdk(workspace))
                        .workspaces()
                        .createWorkspaceHook(workspace.slug(), fields.workspaceCreatePayload()));
    }
}
