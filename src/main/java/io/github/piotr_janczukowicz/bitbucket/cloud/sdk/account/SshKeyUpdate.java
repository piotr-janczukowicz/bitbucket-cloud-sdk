package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketUpdateSshKeyPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/** A change of the title of an {@link SshKey}. Only the title is sent, and Bitbucket empties the comment of the key. */
public final class SshKeyUpdate {

    private final SshKey sshKey;
    private final BitbucketUpdateSshKeyPayloadBuilder payload = BitbucketUpdateSshKeyPayloadBuilder.builder();
    private final UpdateState changes = new UpdateState();

    SshKeyUpdate(final SshKey sshKey) {
        this.sshKey = requireNonNull(sshKey, "sshKey");
    }

    /**
     * Sets the title, which Bitbucket calls the label.
     *
     * @param title the title
     * @return this update
     * @throws NullPointerException if {@code title} is {@code null}
     * @throws IllegalArgumentException if {@code title} is blank
     */
    public SshKeyUpdate title(final String title) {
        payload.label(requireNotBlank(title, "title"));
        changes.mark();
        return this;
    }

    /**
     * Sends the change ({@code PUT /users/{selected_user}/ssh-keys/{key_id}}).
     *
     * @return the key as Bitbucket returned it
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public SshKey send() throws IOException {
        changes.requireChange();
        final User user = sshKey.user();
        return new SshKey(user, Internals.bitbucket(user).ssh().updateSshKey(user.id(), sshKey.id(), payload.build()));
    }
}
