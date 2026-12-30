package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A Bitbucket user. The object is immutable and is either loaded or a handle. A loaded user holds Bitbucket's account,
 * and {@link #response()} gives the complete response for every field the accessors here do not cover. A handle holds
 * only the id and, when Bitbucket sent them, the display name and the nickname: {@link #id()}, {@link #displayName()},
 * {@link #nickname()}, {@link #find()} and {@link #refresh()} work on it, and {@link #createdAt()} and
 * {@link #response()} throw {@link IllegalStateException} until {@link #find()} loads the user.
 */
public final class User {

    static {
        Internals.registerUserAccess(user -> user.sdk);
        Internals.registerUserFactory((sdk, id, displayName, nickname) ->
                new User(sdk, requireNotBlank(id, "id"), displayName, nickname, null));
    }

    private final BitbucketSdk sdk;
    private final String id;
    private final @Nullable String displayName;
    private final @Nullable String nickname;
    private final @Nullable BitbucketAccount response;

    /**
     * Wraps a response. Applications normally get this object from {@link BitbucketSdk#user(String)} or
     * {@link Me#profile()}; call the constructor only to wrap a response that was loaded some other way.
     *
     * @param sdk the SDK that makes the calls
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has neither a UUID nor an account id
     */
    public User(final BitbucketSdk sdk, final BitbucketAccount response) {
        this(sdk, idOf(requireNonNull(response, "response")), response.displayName(), response.nickname(), response);
    }

    private User(
            final BitbucketSdk sdk,
            final String id,
            final @Nullable String displayName,
            final @Nullable String nickname,
            final @Nullable BitbucketAccount response) {
        this.sdk = requireNonNull(sdk, "sdk");
        this.id = id;
        this.displayName = displayName;
        this.nickname = nickname;
        this.response = response;
    }

    /**
     * Returns the id that names the user: the UUID, or the account id when there is no UUID.
     *
     * @return the id
     */
    public String id() {
        return id;
    }

    /**
     * Returns the display name.
     *
     * @return the display name, or empty when Bitbucket sent none
     */
    public Optional<String> displayName() {
        return Optional.ofNullable(displayName);
    }

    /**
     * Returns the nickname.
     *
     * @return the nickname, or empty when Bitbucket sent none
     */
    public Optional<String> nickname() {
        return Optional.ofNullable(nickname);
    }

    /**
     * Loads the user ({@code GET /users/{selected_user}}). This object is not changed.
     *
     * @return the loaded user, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<User> find() throws IOException {
        return sdk.user(id);
    }

    /**
     * Loads the user again ({@code GET /users/{selected_user}}), or for the first time when this is a handle. This
     * object is not changed.
     *
     * @return the loaded user
     * @throws IllegalStateException if Bitbucket no longer has the user
     * @throws IOException if the transport fails
     */
    public User refresh() throws IOException {
        return requirePresent(find(), "User " + id);
    }

    /**
     * Returns the time the account was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response().createdOn());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public BitbucketAccount response() {
        if (response == null) {
            throw new IllegalStateException("User " + id + " is not loaded; call find()");
        }
        return response;
    }

    private static String idOf(final BitbucketAccount response) {
        return Handles.userId(response.uuid(), response.accountId())
                .orElseThrow(() -> new IllegalArgumentException("response has neither a uuid nor an accountId"));
    }
}
