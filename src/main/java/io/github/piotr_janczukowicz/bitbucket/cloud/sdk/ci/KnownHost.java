package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineKnownHost;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSshPublicKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;

/**
 * A host the builds of a {@link Repository} know the public key of, identified by its UUID. The object is immutable,
 * and {@link #response()} gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class KnownHost {

    private final Repository repository;
    private final String id;
    private final BitbucketPipelineKnownHost response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the known host belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public KnownHost(final Repository repository, final BitbucketPipelineKnownHost response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the known host belongs to.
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
     * Returns the name of the host.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> hostname() {
        return Optional.ofNullable(response.hostname());
    }

    /**
     * Returns the type of the public key, such as {@code ssh-ed25519}.
     *
     * @return the type, or empty when Bitbucket gives none
     */
    public Optional<String> keyType() {
        return publicKey().map(BitbucketPipelineSshPublicKey::keyType);
    }

    /**
     * Returns the public key in base64.
     *
     * @return the key, or empty when Bitbucket gives none
     */
    public Optional<String> key() {
        return publicKey().map(BitbucketPipelineSshPublicKey::key);
    }

    /**
     * Returns the SHA-256 fingerprint of the public key.
     *
     * @return the fingerprint, or empty when Bitbucket gives none
     */
    public Optional<String> sha256Fingerprint() {
        return publicKey().map(BitbucketPipelineSshPublicKey::sha256Fingerprint);
    }

    /**
     * Starts a change of the known host. Nothing is sent until {@link KnownHostUpdate#send()}. The request also carries
     * the hostname and the public key this object holds, unless the update sets others, and they replace newer ones
     * that another client has set since. A hostname that Bitbucket did not send, or a public key without its type or
     * its text, is not sent.
     *
     * @return the update builder
     */
    public KnownHostUpdate update() {
        return new KnownHostUpdate(this);
    }

    /**
     * Deletes the known host ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/known_hosts/{known_host_uuid}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        Internals.bitbucket(repository)
                .pipelines()
                .deleteRepositoryPipelineKnownHost(repository.workspace().slug(), repository.id(), id);
    }

    /**
     * Loads the known host again ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/known_hosts/{known_host_uuid}}). This object is not
     * changed.
     *
     * @return the known host as Bitbucket holds it now
     * @throws IllegalStateException if the known host is gone
     * @throws IOException if the transport fails
     */
    public KnownHost refresh() throws IOException {
        return requirePresent(repository.pipelineSettings().knownHost(id), "Known host " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipelineKnownHost response() {
        return response;
    }

    private Optional<BitbucketPipelineSshPublicKey> publicKey() {
        return Optional.ofNullable(response.publicKey());
    }

    private static String idOf(final BitbucketPipelineKnownHost response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
