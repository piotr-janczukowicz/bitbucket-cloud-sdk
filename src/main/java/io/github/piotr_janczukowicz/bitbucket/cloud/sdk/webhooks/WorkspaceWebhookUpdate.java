package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketUpdateWorkspaceHookPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;
import java.util.Collection;

/**
 * Collects changes to a {@link WorkspaceWebhook} and sends them in one request. Bitbucket replaces the webhook with
 * what the request carries, so it also carries what the webhook this update was made from holds, for what is not set
 * here:
 *
 * <ul>
 *   <li>the URL, whether the webhook is active and the events, which every request needs: {@link #send()} refuses to go
 *       without one of them;
 *   <li>the description and whether the certificate of the URL is checked, which are left out when the webhook holds
 *       none: Bitbucket then has an empty description and checks the certificate.
 * </ul>
 *
 * <p>The secret is sent only when {@link #secret} or {@link #clearSecret} is called: Bitbucket keeps it otherwise.
 * Nothing is sent until {@link #send()}.
 */
public final class WorkspaceWebhookUpdate {

    private final WorkspaceWebhook webhook;
    private final WebhookFields fields = WebhookFields.empty();
    private final UpdateState changes = new UpdateState();

    WorkspaceWebhookUpdate(final WorkspaceWebhook webhook) {
        this.webhook = requireNonNull(webhook, "webhook");
    }

    /**
     * Sets the address the events are sent to.
     *
     * @param url the URL
     * @return this update
     * @throws NullPointerException if {@code url} is {@code null}
     * @throws IllegalArgumentException if {@code url} is blank
     */
    public WorkspaceWebhookUpdate url(final String url) {
        fields.url(url);
        return changed();
    }

    /**
     * Sets the description.
     *
     * @param description the description, which can be empty
     * @return this update
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public WorkspaceWebhookUpdate description(final String description) {
        fields.description(description);
        return changed();
    }

    /**
     * Sets the secret, in place of one set before. It cannot be read again.
     *
     * @param secret the secret, at most 128 characters
     * @return this update
     * @throws NullPointerException if {@code secret} is {@code null}
     * @throws IllegalArgumentException if {@code secret} is blank or longer than 128 characters
     * @throws IllegalStateException if this update also clears the secret
     */
    public WorkspaceWebhookUpdate secret(final String secret) {
        fields.secret(secret);
        return changed();
    }

    /**
     * Removes the secret.
     *
     * @return this update
     * @throws IllegalStateException if this update also sets a secret
     */
    public WorkspaceWebhookUpdate clearSecret() {
        fields.clearSecret();
        return changed();
    }

    /**
     * Sets whether the webhook delivers events.
     *
     * @param isActive {@code true} to deliver events
     * @return this update
     */
    public WorkspaceWebhookUpdate active(final boolean isActive) {
        fields.active(isActive);
        return changed();
    }

    /**
     * Replaces the events the webhook is subscribed to, and what was added or removed before.
     *
     * @param events the events; duplicates are dropped
     * @return this update
     * @throws NullPointerException if {@code events} or one of them is {@code null}
     * @throws IllegalArgumentException if {@code events} is empty or includes
     *     {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}
     */
    public WorkspaceWebhookUpdate events(final Collection<BitbucketWebhookSubscriptionEvent> events) {
        fields.events(events);
        return changed();
    }

    /**
     * Adds events to those set here, or else to those the webhook holds. The event calls of one update apply in order.
     *
     * @param events the events to add; one that is already there is not added again
     * @return this update
     * @throws NullPointerException if {@code events} or one of them is {@code null}
     * @throws IllegalArgumentException if no event is given or one of them is
     *     {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}
     * @throws IllegalStateException if no events were set here and those of the webhook are missing or include one the
     *     client does not know; set them with {@link #events}
     */
    public WorkspaceWebhookUpdate addEvents(final BitbucketWebhookSubscriptionEvent... events) {
        fields.addEvents(webhook.response(), events);
        return changed();
    }

    /**
     * Removes events from those set here, or else from those the webhook holds. The event calls of one update apply in
     * order.
     *
     * @param events the events to remove; one that is not there is ignored. {@link #send()} needs at least one event to
     *     be left
     * @return this update
     * @throws NullPointerException if {@code events} or one of them is {@code null}
     * @throws IllegalArgumentException if no event is given or one of them is
     *     {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}
     * @throws IllegalStateException if no events were set here and those of the webhook are missing or include one the
     *     client does not know; set them with {@link #events}
     */
    public WorkspaceWebhookUpdate removeEvents(final BitbucketWebhookSubscriptionEvent... events) {
        fields.removeEvents(webhook.response(), events);
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /workspaces/{workspace}/hooks/{uid}}). The webhook this update was made from is not
     * changed. What it holds goes along when it was not set here, so a change made between loading the webhook and
     * sending is overwritten. A missing description or certificate flag is left out: Bitbucket then has an empty
     * description and checks the certificate. Bitbucket refuses a request it finds invalid, such as one with a URL that
     * is not publicly routable, so the call throws then.
     *
     * @return the webhook as Bitbucket returned it after the update
     * @throws IllegalArgumentException if {@link #removeEvents} left no event
     * @throws IllegalStateException if nothing was set, or if the URL, the active flag or the events are not set here
     *     and the webhook holds none that can be sent
     * @throws IOException if the transport fails
     */
    public WorkspaceWebhook send() throws IOException {
        changes.requireChange();
        final Workspace workspace = webhook.workspace();
        final BitbucketUpdateWorkspaceHookPayload payload =
                fields.over(webhook.response()).workspaceUpdatePayload();
        return new WorkspaceWebhook(
                workspace,
                Internals.bitbucket(Internals.sdk(workspace))
                        .workspaces()
                        .updateWorkspaceHook(workspace.slug(), webhook.id(), payload));
    }

    private WorkspaceWebhookUpdate changed() {
        changes.mark();
        return this;
    }
}
