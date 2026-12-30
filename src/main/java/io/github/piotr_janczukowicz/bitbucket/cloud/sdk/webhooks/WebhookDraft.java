package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Collection;

/**
 * Collects the settings of a new webhook of a {@link Repository} and creates it with one request. The webhook is active
 * unless {@link #active} says otherwise. Nothing is sent until {@link #send()}.
 */
public final class WebhookDraft {

    static {
        Internals.registerWebhookDraftFactory(WebhookDraft::new);
    }

    private final Repository repository;
    private final WebhookFields fields;

    WebhookDraft(
            final Repository repository, final String url, final Collection<BitbucketWebhookSubscriptionEvent> events) {
        this.repository = requireNonNull(repository, "repository");
        this.fields = WebhookFields.draft(url, events);
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this draft
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public WebhookDraft description(final String description) {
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
    public WebhookDraft secret(final String secret) {
        fields.secret(secret);
        return this;
    }

    /**
     * Sets whether the webhook delivers events.
     *
     * @param isActive {@code true} to deliver events
     * @return this draft
     */
    public WebhookDraft active(final boolean isActive) {
        fields.active(isActive);
        return this;
    }

    /**
     * Creates the webhook ({@code POST /repositories/{workspace}/{repo_slug}/hooks}). Bitbucket refuses a URL that has
     * no scheme or is not publicly routable, so the call throws then. Two webhooks can have the same URL and events, so
     * sending again creates another one.
     *
     * @return the webhook as Bitbucket returned it
     * @throws IOException if the transport fails
     */
    public Webhook send() throws IOException {
        return new Webhook(
                repository,
                Internals.bitbucket(repository)
                        .repositories()
                        .createRepositoryHook(
                                repository.workspace().slug(), repository.id(), fields.repositoryCreatePayload()));
    }
}
