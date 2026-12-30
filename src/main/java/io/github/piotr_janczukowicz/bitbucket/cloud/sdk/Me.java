package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketCreateGpgKeyPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketCreateGpgKeyPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketCreateSshKeyPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketCreateSshKeyPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account.GpgKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account.SshKey;
import io.github.piotr_janczukowicz.json.OptionalNull;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The account the client authenticates as. Operations that only make sense for one's own account live here and nowhere
 * else. The object holds no state and makes no request until a method is called. Bitbucket names the keys of an account
 * by its id, so the key methods load the account first.
 */
public final class Me {

    private final BitbucketSdk sdk;

    private Me(final BitbucketSdk sdk) {
        this.sdk = requireNonNull(sdk, "sdk");
    }

    /**
     * Loads the profile of the account ({@code GET /user}).
     *
     * @return the profile
     * @throws IOException if the transport fails
     */
    public User profile() throws IOException {
        return new User(sdk, sdk.bitbucket().users().getCurrentUser());
    }

    /**
     * Lists the SSH keys of the account. Sends two requests: it loads the account ({@code GET /user}) and then lists
     * its keys ({@code GET /users/{selected_user}/ssh-keys}). An entry without a UUID is left out. The stream is lazy
     * and can be used once.
     *
     * @return the SSH keys
     * @throws IOException if the account or the first page cannot be loaded
     */
    public Stream<SshKey> sshKeys() throws IOException {
        final User account = account();
        return sdk.bitbucket().ssh().listSshKeys(account.id()).stream()
                .filter(entry -> isNamed(entry.uuid()))
                .map(entry -> new SshKey(account, entry));
    }

    /**
     * Loads an SSH key of the account. Sends two requests: it loads the account ({@code GET /user}) and then the key
     * ({@code GET /users/{selected_user}/ssh-keys/{key_id}}).
     *
     * @param id the UUID of the key, with its curly braces
     * @return the key, or empty when Bitbucket answers HTTP 404 for it
     * @throws NullPointerException if {@code id} is {@code null}
     * @throws IllegalArgumentException if {@code id} is blank
     * @throws IOException if the transport fails
     */
    public Optional<SshKey> sshKey(final String id) throws IOException {
        requireNotBlank(id, "id");
        final User account = account();
        return sdk.bitbucket().ssh().getSshKey(account.id(), id).map(found -> new SshKey(account, found));
    }

    /**
     * Adds an SSH key to the account. Sends two requests: it loads the account ({@code GET /user}) and then creates the
     * key ({@code POST /users/{selected_user}/ssh-keys}).
     *
     * @param title the title, which Bitbucket calls the label
     * @param key the public key
     * @return the key as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public SshKey addSshKey(final String title, final String key) throws IOException {
        return postSshKey(sshKeyPayload(title, key).build());
    }

    /**
     * Adds an SSH key that expires to the account. Sends two requests: it loads the account ({@code GET /user}) and
     * then creates the key ({@code POST /users/{selected_user}/ssh-keys}).
     *
     * @param title the title, which Bitbucket calls the label
     * @param key the public key
     * @param expiresAt the time the key expires
     * @return the key as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code title} or {@code key} is blank
     * @throws IOException if the transport fails
     */
    public SshKey addSshKey(final String title, final String key, final Instant expiresAt) throws IOException {
        return postSshKey(sshKeyPayload(title, key)
                .expiresOn(OptionalNull.of(requireNonNull(expiresAt, "expiresAt")))
                .build());
    }

    /**
     * Lists the GPG keys of the account. Sends two requests: it loads the account ({@code GET /user}) and then lists
     * its keys ({@code GET /users/{selected_user}/gpg-keys}). An entry without a fingerprint is left out. The stream is
     * lazy and can be used once.
     *
     * @return the GPG keys
     * @throws IOException if the account or the first page cannot be loaded
     */
    public Stream<GpgKey> gpgKeys() throws IOException {
        final User account = account();
        return sdk.bitbucket().gpg().listGpgKeys(account.id()).stream()
                .filter(entry -> isNamed(entry.fingerprint()))
                .map(entry -> new GpgKey(account, entry));
    }

    /**
     * Loads a GPG key of the account. Sends two requests: it loads the account ({@code GET /user}) and then the key
     * ({@code GET /users/{selected_user}/gpg-keys/{fingerprint}}).
     *
     * @param fingerprint the fingerprint of the key
     * @return the key, or empty when Bitbucket answers HTTP 404 for it
     * @throws NullPointerException if {@code fingerprint} is {@code null}
     * @throws IllegalArgumentException if {@code fingerprint} is blank
     * @throws IOException if the transport fails
     */
    public Optional<GpgKey> gpgKey(final String fingerprint) throws IOException {
        requireNotBlank(fingerprint, "fingerprint");
        final User account = account();
        return sdk.bitbucket().gpg().getGpgKey(account.id(), fingerprint).map(found -> new GpgKey(account, found));
    }

    /**
     * Adds a GPG key to the account without saying what it is called. Sends two requests: it loads the account
     * ({@code GET /user}) and then creates the key ({@code POST /users/{selected_user}/gpg-keys}). Bitbucket refuses a
     * key without an email address of the account, so the call throws then.
     *
     * @param armoredPublicKey the public key in ASCII armor
     * @return the key as Bitbucket returned it
     * @throws NullPointerException if {@code armoredPublicKey} is {@code null}
     * @throws IllegalArgumentException if {@code armoredPublicKey} is blank
     * @throws IOException if the transport fails
     */
    public GpgKey addGpgKey(final String armoredPublicKey) throws IOException {
        return postGpgKey(gpgKeyPayload(armoredPublicKey).build());
    }

    /**
     * Adds a named GPG key to the account. Sends two requests: it loads the account ({@code GET /user}) and then
     * creates the key ({@code POST /users/{selected_user}/gpg-keys}). Bitbucket refuses a key without an email address
     * of the account, so the call throws then.
     *
     * @param name the name of the key
     * @param armoredPublicKey the public key in ASCII armor
     * @return the key as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public GpgKey addGpgKey(final String name, final String armoredPublicKey) throws IOException {
        requireNotBlank(name, "name");
        return postGpgKey(gpgKeyPayload(armoredPublicKey).name(name).build());
    }

    static Me forSdk(final BitbucketSdk sdk) {
        return new Me(sdk);
    }

    private User account() throws IOException {
        return new User(sdk, sdk.bitbucket().users().getCurrentUser());
    }

    private SshKey postSshKey(final BitbucketCreateSshKeyPayload payload) throws IOException {
        final User account = account();
        return new SshKey(account, sdk.bitbucket().ssh().createSshKey(account.id(), payload));
    }

    private GpgKey postGpgKey(final BitbucketCreateGpgKeyPayload payload) throws IOException {
        final User account = account();
        return new GpgKey(account, sdk.bitbucket().gpg().createGpgKey(account.id(), payload));
    }

    private static boolean isNamed(final @Nullable String identity) {
        return identity != null && !identity.isBlank();
    }

    private static BitbucketCreateSshKeyPayloadBuilder sshKeyPayload(final String title, final String key) {
        return BitbucketCreateSshKeyPayloadBuilder.builder()
                .label(requireNotBlank(title, "title"))
                .key(requireNotBlank(key, "key"));
    }

    private static BitbucketCreateGpgKeyPayloadBuilder gpgKeyPayload(final String armoredPublicKey) {
        return BitbucketCreateGpgKeyPayloadBuilder.builder().key(requireNotBlank(armoredPublicKey, "armoredPublicKey"));
    }
}
