package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireMaxLength;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscription;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryHookPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryHookPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositoryHookPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositoryHookPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketCreateWorkspaceHookPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketCreateWorkspaceHookPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketUpdateWorkspaceHookPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketUpdateWorkspaceHookPayloadBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * The fields of a request that creates or changes a webhook, and what the webhooks of repositories and of workspaces
 * read from a response. What is not set is not sent.
 */
final class WebhookFields {

    private static final int SECRET_LENGTH = 128;

    // Bitbucket removes the secret for an empty text.
    private static final String NO_SECRET = "";

    private static final String EVENTS = "events";

    private @Nullable String url;
    private @Nullable String description;
    private @Nullable String secret;
    private @Nullable Boolean active;
    private @Nullable List<BitbucketWebhookSubscriptionEvent> events;
    private @Nullable Boolean skipCertVerification;

    private WebhookFields() {
        // Every field starts unset.
    }

    static WebhookFields empty() {
        return new WebhookFields();
    }

    // Bitbucket creates an inactive webhook when the flag is left out.
    static WebhookFields draft(final String url, final Collection<BitbucketWebhookSubscriptionEvent> events) {
        final WebhookFields fields = empty();
        fields.url(url);
        fields.events(events);
        fields.active(true);
        return fields;
    }

    void url(final String url) {
        this.url = requireNotBlank(url, "url");
    }

    void description(final String description) {
        this.description = requireNonNull(description, "description");
    }

    void secret(final String secret) {
        requireNotBlank(secret, "secret");
        requireMaxLength(secret, SECRET_LENGTH, "secret");
        if (NO_SECRET.equals(this.secret)) {
            throw new IllegalStateException("The secret is already cleared, so it cannot be set");
        }
        this.secret = secret;
    }

    void clearSecret() {
        if (secret != null && !NO_SECRET.equals(secret)) {
            throw new IllegalStateException("The secret is already set, so it cannot be cleared");
        }
        this.secret = NO_SECRET;
    }

    void active(final boolean isActive) {
        this.active = isActive;
    }

    void events(final Collection<BitbucketWebhookSubscriptionEvent> events) {
        this.events = checked(requireNonNull(events, EVENTS));
    }

    void addEvents(final BitbucketWebhookSubscription held, final BitbucketWebhookSubscriptionEvent... added) {
        final List<BitbucketWebhookSubscriptionEvent> named = named(added);
        final List<BitbucketWebhookSubscriptionEvent> changed = new ArrayList<>(current(held));
        changed.addAll(named);
        this.events = distinct(changed);
    }

    void removeEvents(final BitbucketWebhookSubscription held, final BitbucketWebhookSubscriptionEvent... removed) {
        final List<BitbucketWebhookSubscriptionEvent> named = named(removed);
        final List<BitbucketWebhookSubscriptionEvent> changed = new ArrayList<>(current(held));
        changed.removeAll(named);
        // A later call can add an event again, so an empty result is refused only when the request is made.
        this.events = distinct(changed);
    }

    /**
     * Returns these fields completed with what a webhook holds for every field that is not set here, apart from the
     * secret, which Bitbucket keeps when it is left out. These fields are not changed.
     *
     * @param held the webhook as Bitbucket returned it
     * @return the complete fields
     * @throws IllegalStateException if the held URL, active flag or events have to be sent and cannot be
     * @throws IllegalArgumentException if no event is left
     */
    WebhookFields over(final BitbucketWebhookSubscription held) {
        final WebhookFields fields = empty();
        fields.url = url == null ? heldUrl(held) : url;
        fields.description = description == null ? held.description() : description;
        fields.secret = secret;
        fields.active = active == null ? heldActive(held) : active;
        fields.events = requireSome(current(held));
        fields.skipCertVerification = held.skipCertVerification();
        return fields;
    }

    BitbucketCreateRepositoryHookPayload repositoryCreatePayload() {
        return BitbucketCreateRepositoryHookPayloadBuilder.builder()
                .url(url)
                .description(description)
                .secret(secret)
                .active(active)
                .events(events)
                .build();
    }

    BitbucketCreateWorkspaceHookPayload workspaceCreatePayload() {
        return BitbucketCreateWorkspaceHookPayloadBuilder.builder()
                .url(url)
                .description(description)
                .secret(secret)
                .active(active)
                .events(events)
                .build();
    }

    BitbucketUpdateRepositoryHookPayload repositoryUpdatePayload() {
        return BitbucketUpdateRepositoryHookPayloadBuilder.builder()
                .url(url)
                .description(description)
                .secret(secret)
                .active(active)
                .events(events)
                .skipCertVerification(skipCertVerification)
                .build();
    }

    BitbucketUpdateWorkspaceHookPayload workspaceUpdatePayload() {
        return BitbucketUpdateWorkspaceHookPayloadBuilder.builder()
                .url(url)
                .description(description)
                .secret(secret)
                .active(active)
                .events(events)
                .skipCertVerification(skipCertVerification)
                .build();
    }

    static String idOf(final BitbucketWebhookSubscription response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }

    static Optional<String> text(final @Nullable String value) {
        return Optional.ofNullable(value).filter(text -> !text.isBlank());
    }

    static List<BitbucketWebhookSubscriptionEvent> eventsOf(final BitbucketWebhookSubscription response) {
        final List<BitbucketWebhookSubscriptionEvent> held = response.events();
        return held == null ? List.of() : held;
    }

    private List<BitbucketWebhookSubscriptionEvent> current(final BitbucketWebhookSubscription held) {
        if (events != null) {
            return events;
        }
        final List<BitbucketWebhookSubscriptionEvent> kept = eventsOf(held);
        if (kept.isEmpty() || kept.contains(BitbucketWebhookSubscriptionEvent.UNRECOGNIZED)) {
            throw new IllegalStateException(
                    "The events of the webhook are missing or include one the client does not know; set them with "
                            + "events(...)");
        }
        return kept;
    }

    private static String heldUrl(final BitbucketWebhookSubscription held) {
        return text(held.url())
                .orElseThrow(() -> new IllegalStateException("The webhook has no URL; set one with url(...)"));
    }

    // Bitbucket switches the webhook off when the flag is left out.
    private static Boolean heldActive(final BitbucketWebhookSubscription held) {
        final Boolean isActive = held.active();
        if (isActive == null) {
            throw new IllegalStateException("The webhook does not say whether it is active; set it with active(...)");
        }
        return isActive;
    }

    private static List<BitbucketWebhookSubscriptionEvent> named(final BitbucketWebhookSubscriptionEvent... events) {
        return checked(Arrays.asList(requireNonNull(events, EVENTS)));
    }

    private static List<BitbucketWebhookSubscriptionEvent> checked(
            final Collection<BitbucketWebhookSubscriptionEvent> events) {
        for (final BitbucketWebhookSubscriptionEvent event : events) {
            if (requireNonNull(event, EVENTS) == BitbucketWebhookSubscriptionEvent.UNRECOGNIZED) {
                throw new IllegalArgumentException("events must not include UNRECOGNIZED");
            }
        }
        return requireSome(distinct(events));
    }

    private static List<BitbucketWebhookSubscriptionEvent> distinct(
            final Collection<BitbucketWebhookSubscriptionEvent> events) {
        return List.copyOf(new LinkedHashSet<>(events));
    }

    private static List<BitbucketWebhookSubscriptionEvent> requireSome(
            final List<BitbucketWebhookSubscriptionEvent> events) {
        if (events.isEmpty()) {
            throw new IllegalArgumentException("events must not be empty");
        }
        return events;
    }
}
