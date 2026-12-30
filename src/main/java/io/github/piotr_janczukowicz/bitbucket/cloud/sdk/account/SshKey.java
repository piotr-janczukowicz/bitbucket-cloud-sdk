package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketSshAccountKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * An SSH key of the account, identified by its UUID. The object is immutable: it keeps the state of the moment it was
 * loaded, so call {@link #refresh()} to load the key again. {@link #response()} gives Bitbucket's complete response for
 * every field the accessors here do not cover.
 */
public final class SshKey {

    private final User user;
    private final String id;
    private final BitbucketSshAccountKey response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param user the account the key belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public SshKey(final User user, final BitbucketSshAccountKey response) {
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
     * Returns the UUID, with its curly braces.
     *
     * @return the UUID
     */
    public String id() {
        return id;
    }

    /**
     * Returns the title, which Bitbucket calls the label.
     *
     * @return the title, or empty when Bitbucket gives none
     */
    public Optional<String> title() {
        return Optional.ofNullable(response.label());
    }

    /**
     * Returns the public key.
     *
     * @return the key text, or empty when Bitbucket gives none
     */
    public Optional<String> key() {
        return Optional.ofNullable(response.key());
    }

    /**
     * Returns the comment.
     *
     * @return the comment, or empty when Bitbucket gives none
     */
    public Optional<String> comment() {
        return Optional.ofNullable(response.comment());
    }

    /**
     * Returns the fingerprint of the key.
     *
     * @return the fingerprint, or empty when Bitbucket gives none
     */
    public Optional<String> fingerprint() {
        return Optional.ofNullable(response.fingerprint());
    }

    /**
     * Returns the time the key was created.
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
     * Starts a change of the title. Nothing is sent until {@link SshKeyUpdate#send()}.
     *
     * @return the update builder
     */
    public SshKeyUpdate update() {
        return new SshKeyUpdate(this);
    }

    /**
     * Deletes the key ({@code DELETE /users/{selected_user}/ssh-keys/{key_id}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        Internals.bitbucket(user).ssh().deleteSshKey(user.id(), id);
    }

    /**
     * Loads the key again ({@code GET /users/{selected_user}/ssh-keys/{key_id}}). This object is not changed.
     *
     * @return the key as Bitbucket holds it now
     * @throws IllegalStateException if the key is gone
     * @throws IOException if the transport fails
     */
    public SshKey refresh() throws IOException {
        return requirePresent(
                Internals.bitbucket(user).ssh().getSshKey(user.id(), id).map(found -> new SshKey(user, found)),
                "SSH key " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketSshAccountKey response() {
        return response;
    }

    private static String idOf(final BitbucketSshAccountKey response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
