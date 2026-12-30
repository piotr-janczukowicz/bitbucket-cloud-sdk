package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketGpgAccountKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A GPG key of the account, identified by its fingerprint. The object is immutable: it keeps the state of the moment it
 * was loaded, so call {@link #refresh()} to load the key again. {@link #response()} gives Bitbucket's complete response
 * for every field the accessors here do not cover.
 */
public final class GpgKey {

    private final User user;
    private final String id;
    private final BitbucketGpgAccountKey response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param user the account the key belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no fingerprint
     */
    public GpgKey(final User user, final BitbucketGpgAccountKey response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.user = requireNonNull(user, "user");
        this.response = response;
    }

    /**
     * Returns the account the key belongs to.
     *
     * @return the account
     */
    public User user() {
        return user;
    }

    /**
     * Returns the fingerprint of the key.
     *
     * @return the fingerprint
     */
    public String id() {
        return id;
    }

    /**
     * Returns the name.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> name() {
        return Optional.ofNullable(response.name());
    }

    /**
     * Returns the key id.
     *
     * @return the key id, or empty when Bitbucket gives none
     */
    public Optional<String> keyId() {
        return Optional.ofNullable(response.keyId());
    }

    /**
     * Returns the public key. Bitbucket leaves the key text out unless a request asks for that field, which this SDK's
     * requests do not, so this is usually empty.
     *
     * @return the key text, or empty when Bitbucket gives none
     */
    public Optional<String> key() {
        return Optional.ofNullable(response.key());
    }

    /**
     * Returns the time the key was made, which can be before it was added to the account.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the key expires.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> expiresAt() {
        return Optional.ofNullable(response.expiresOn());
    }

    /**
     * Returns the time the key was last used.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> lastUsedAt() {
        return Optional.ofNullable(response.lastUsed());
    }

    /**
     * Deletes the key ({@code DELETE /users/{selected_user}/gpg-keys/{fingerprint}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        Internals.bitbucket(user).gpg().deleteGpgKey(user.id(), id);
    }

    /**
     * Loads the key again ({@code GET /users/{selected_user}/gpg-keys/{fingerprint}}). This object is not changed.
     *
     * @return the key as Bitbucket holds it now
     * @throws IllegalStateException if the key is gone
     * @throws IOException if the transport fails
     */
    public GpgKey refresh() throws IOException {
        return requirePresent(
                Internals.bitbucket(user).gpg().getGpgKey(user.id(), id).map(found -> new GpgKey(user, found)),
                "GPG key " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketGpgAccountKey response() {
        return response;
    }

    private static String idOf(final BitbucketGpgAccountKey response) {
        final String fingerprint = response.fingerprint();
        if (fingerprint == null || fingerprint.isBlank()) {
            throw new IllegalArgumentException("response has no fingerprint");
        }
        return fingerprint;
    }
}
