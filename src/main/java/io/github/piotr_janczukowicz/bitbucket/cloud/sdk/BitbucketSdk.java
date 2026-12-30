package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketCaller;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.webhooks.BitbucketHookEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.webhooks.BitbucketListHookEventsForResourceSubjectType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceAccess;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceBase;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Entry point of the object layer. It wraps an existing {@link Bitbucket} client, so authentication and limits are
 * configured on the client as usual; the SDK has no configuration of its own.
 */
public final class BitbucketSdk {

    static {
        Internals.registerSdkAccess(BitbucketSdk::bitbucket);
    }

    private final Bitbucket bitbucket;

    private BitbucketSdk(final Bitbucket bitbucket) {
        this.bitbucket = requireNonNull(bitbucket, "bitbucket");
    }

    /**
     * Wraps a client.
     *
     * @param bitbucket the client every object of this SDK calls
     * @return the entry point
     * @throws NullPointerException if {@code bitbucket} is {@code null}
     */
    public static BitbucketSdk of(final Bitbucket bitbucket) {
        return new BitbucketSdk(bitbucket);
    }

    /**
     * Wraps a caller, so every object of this SDK calls the resources of {@code new Bitbucket(caller)}.
     *
     * @param caller the caller that executes the requests of every object of this SDK
     * @return the entry point
     * @throws NullPointerException if {@code caller} is {@code null}
     */
    public static BitbucketSdk of(final BitbucketCaller caller) {
        return of(new Bitbucket(requireNonNull(caller, "caller")));
    }

    /**
     * Wraps a client, the shortest way to start: it is the same as {@code of(Bitbucket.of(client))}. The client stays
     * yours; closing it is up to you.
     *
     * @param client the client that sends the requests of every object of this SDK
     * @return the entry point
     * @throws NullPointerException if {@code client} is {@code null}
     */
    public static BitbucketSdk of(final BitbucketClient client) {
        return of(BitbucketCaller.of(requireNonNull(client, "client")));
    }

    /**
     * Returns the account the client authenticates as, for the operations that only make sense for one's own account.
     * Nothing is requested until a method of the result is called.
     *
     * @return the authenticated account
     */
    public Me me() {
        return Me.forSdk(this);
    }

    /**
     * Returns a handle of a workspace. Nothing is requested until a method of the result is called.
     *
     * @param slug the workspace slug
     * @return the handle
     * @throws NullPointerException if {@code slug} is {@code null}
     * @throws IllegalArgumentException if {@code slug} is blank
     */
    public Workspace workspace(final String slug) {
        return new Workspace(this, slug, null);
    }

    /**
     * Returns a handle of a repository. Nothing is requested until a method of the result is called.
     *
     * @param workspace the workspace slug
     * @param slug the repository slug, or its UUID with the curly braces
     * @return the handle
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     */
    public Repository repository(final String workspace, final String slug) {
        return workspace(requireNotBlank(workspace, "workspace")).repository(slug);
    }

    /**
     * Lists the workspaces of the authenticated account ({@code GET /user/workspaces}). The workspaces are handles;
     * call {@link Workspace#find()} to load one. An entry without a slug is left out. The stream is lazy and can be
     * used once.
     *
     * @return the workspaces
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Workspace> workspaces() throws IOException {
        return bitbucket.workspaces().listWorkspacesForCurrentUser().stream().flatMap(this::listedWorkspace);
    }

    /**
     * Loads a user ({@code GET /users/{selected_user}}).
     *
     * @param id the UUID of the user, with its curly braces, or the account id
     * @return the user, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code id} is {@code null}
     * @throws IllegalArgumentException if {@code id} is blank
     * @throws IOException if the transport fails
     */
    public Optional<User> user(final String id) throws IOException {
        return bitbucket.users().getUser(requireNotBlank(id, "id")).map(account -> new User(this, account));
    }

    /**
     * Lists the events a webhook of a repository or of a workspace can subscribe to ({@code GET
     * /hook_events/{subject_type}}). The values of {@link BitbucketWebhookSubscriptionEvent} are the events of a
     * workspace; a repository has 24 of the 29. Bitbucket refuses an API token on this request, so the call throws
     * then. The stream is lazy and can be used once.
     *
     * @param type whose webhooks the events are for
     * @return the events
     * @throws NullPointerException if {@code type} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketHookEvent> hookEvents(final BitbucketListHookEventsForResourceSubjectType type)
            throws IOException {
        requireNonNull(type, "type");
        return bitbucket.webhooks().listHookEventsForResource(type).stream();
    }

    Bitbucket bitbucket() {
        return bitbucket;
    }

    private Stream<Workspace> listedWorkspace(final BitbucketWorkspaceAccess entry) {
        final BitbucketWorkspaceBase listed = entry.workspace();
        final String slug = listed == null ? null : listed.slug();
        return slug == null || slug.isBlank() ? Stream.empty() : Stream.of(workspace(slug));
    }
}
