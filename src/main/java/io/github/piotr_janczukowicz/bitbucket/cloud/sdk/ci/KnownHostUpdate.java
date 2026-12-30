package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSshPublicKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSshPublicKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineKnownHostPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;
import java.util.Optional;

/**
 * Collects changes to a {@link KnownHost} and sends them in one request. The request also carries the hostname and the
 * public key that the known host this update was made from holds, unless {@link #hostname} and {@link #publicKey} set
 * others. A hostname that Bitbucket did not send, or a public key without its type or its text, is not sent. Nothing is
 * sent until {@link #send()}.
 */
public final class KnownHostUpdate {

    private final KnownHost knownHost;
    private final BitbucketUpdateRepositoryPipelineKnownHostPayloadBuilder payload =
            BitbucketUpdateRepositoryPipelineKnownHostPayloadBuilder.builder();
    private final UpdateState changes = new UpdateState();

    KnownHostUpdate(final KnownHost knownHost) {
        this.knownHost = requireNonNull(knownHost, "knownHost");
        knownHost.hostname().ifPresent(payload::hostname);
        final Optional<String> keyType = knownHost.keyType();
        final Optional<String> key = knownHost.key();
        if (keyType.isPresent() && key.isPresent()) {
            payload.publicKey(payloadKey(keyType.get(), key.get()));
        }
    }

    /**
     * Sets the name of the host.
     *
     * @param hostname the name
     * @return this update
     * @throws NullPointerException if {@code hostname} is {@code null}
     * @throws IllegalArgumentException if {@code hostname} is blank
     */
    public KnownHostUpdate hostname(final String hostname) {
        payload.hostname(requireNotBlank(hostname, "hostname"));
        return changed();
    }

    /**
     * Sets the public key of the host.
     *
     * @param keyType the type of the key, such as {@code ssh-ed25519}
     * @param key the key in base64, without its type
     * @return this update
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     */
    public KnownHostUpdate publicKey(final String keyType, final String key) {
        payload.publicKey(sshKey(keyType, key));
        return changed();
    }

    /**
     * Sends the changes ({@code PUT
     * /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/known_hosts/{known_host_uuid}}). The known host this
     * update was made from is not changed. The hostname and the public key it holds replace newer ones that another
     * client has set since, when they were not set here.
     *
     * @return the known host as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public KnownHost send() throws IOException {
        changes.requireChange();
        final Repository repository = knownHost.repository();
        return new KnownHost(
                repository,
                Internals.bitbucket(repository)
                        .pipelines()
                        .updateRepositoryPipelineKnownHost(
                                repository.workspace().slug(), repository.id(), knownHost.id(), payload.build()));
    }

    static BitbucketPipelineSshPublicKey sshKey(final String keyType, final String key) {
        return payloadKey(requireNotBlank(keyType, "keyType"), requireNotBlank(key, "key"));
    }

    private static BitbucketPipelineSshPublicKey payloadKey(final String keyType, final String key) {
        return BitbucketPipelineSshPublicKeyBuilder.builder()
                .keyType(keyType)
                .key(key)
                .build();
    }

    private KnownHostUpdate changed() {
        changes.mark();
        return this;
    }
}
