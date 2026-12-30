package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscription;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoriesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * A webhook of a {@link Repository}, identified by its UUID. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class Webhook {

    private final Repository repository;
    private final String id;
    private final BitbucketWebhookSubscription response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the webhook belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public Webhook(final Repository repository, final BitbucketWebhookSubscription response) {
        this.id = WebhookFields.idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the webhook belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the UUID, with its curly braces.
     *
     * @return the UUID
     */
    public String id() {
        return id;
    }

    /**
     * Returns the address the events are sent to.
     *
     * @return the URL, or empty when Bitbucket gives none
     */
    public Optional<String> url() {
        return WebhookFields.text(response.url());
    }

    /**
     * Returns the description.
     *
     * @return the description, or empty when the webhook has none
     */
    public Optional<String> description() {
        return WebhookFields.text(response.description());
    }

    /**
     * Returns whether the webhook delivers events.
     *
     * @return {@code true} only when Bitbucket says the webhook is active
     */
    public boolean isActive() {
        return Boolean.TRUE.equals(response.active());
    }

    /**
     * Returns whether the webhook has a secret. The secret itself cannot be read.
     *
     * @return {@code true} only when Bitbucket says a secret is set
     */
    public boolean isSecretSet() {
        return Boolean.TRUE.equals(response.secretSet());
    }

    /**
     * Returns the events the webhook is subscribed to. An event the client does not know is
     * {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}.
     *
     * @return the events, which cannot be modified; empty when Bitbucket gives none
     */
    public List<BitbucketWebhookSubscriptionEvent> events() {
        return WebhookFields.eventsOf(response);
    }

    /**
     * Returns when the webhook was created.
     *
     * @return the time of creation, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdAt());
    }

    /**
     * Starts a change of the webhook. Nothing is sent until {@link WebhookUpdate#send()}. The update sends every field
     * this object holds along, unless it sets others, and they replace newer ones that another client has set since.
     *
     * @return the update builder
     */
    public WebhookUpdate update() {
        return new WebhookUpdate(this);
    }

    /**
     * Deletes the webhook ({@code DELETE /repositories/{workspace}/{repo_slug}/hooks/{uid}}). Bitbucket answers HTTP
     * 404 for a webhook that is already gone, so the call throws then.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        repositoriesApi().deleteRepositoryHook(repository.workspace().slug(), repository.id(), id);
    }

    /**
     * Loads the webhook again ({@code GET /repositories/{workspace}/{repo_slug}/hooks/{uid}}). This object is not
     * changed.
     *
     * @return the webhook as Bitbucket holds it now
     * @throws IllegalStateException if the webhook is gone
     * @throws IOException if the transport fails
     */
    public Webhook refresh() throws IOException {
        return requirePresent(
                repositoriesApi()
                        .getRepositoryHook(repository.workspace().slug(), repository.id(), id)
                        .map(reloaded -> new Webhook(repository, reloaded)),
                "Webhook " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketWebhookSubscription response() {
        return response;
    }

    private BitbucketRepositoriesApi repositoriesApi() {
        return Internals.bitbucket(repository).repositories();
    }
}
