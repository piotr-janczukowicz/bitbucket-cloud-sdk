package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requirePositive;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineKnownHostPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineKnownHostPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeleteRepositoryPipelineCachesFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSshKeyPair;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryBuildNumberPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineConfigPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineKeyPairPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineKeyPairPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * The Pipelines settings of a {@link Repository}: whether pipelines are switched on, the next build number, the SSH key
 * pair and the known hosts of the builds, and the caches. Nothing is requested until a method is called.
 */
public final class PipelineSettings {

    static {
        Internals.registerPipelineSettingsFactory(PipelineSettings::new);
    }

    private final Repository repository;

    PipelineSettings(final Repository repository) {
        this.repository = requireNonNull(repository, "repository");
    }

    /**
     * Returns whether pipelines are switched on. Every call asks Bitbucket again ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config}).
     *
     * @return {@code true} only when Bitbucket says they are; {@code false} also when it answers HTTP 404, so a
     *     repository that does not exist reads as switched off
     * @throws IOException if the transport fails
     */
    public boolean isEnabled() throws IOException {
        return pipelines()
                .getRepositoryPipelineConfig(repository.workspace().slug(), repository.id())
                .map(config -> Boolean.TRUE.equals(config.enabled()))
                .orElse(false);
    }

    /**
     * Switches pipelines on ({@code PUT /repositories/{workspace}/{repo_slug}/pipelines_config}).
     *
     * @throws IOException if the transport fails
     */
    public void enable() throws IOException {
        setEnabled(true);
    }

    /**
     * Switches pipelines off ({@code PUT /repositories/{workspace}/{repo_slug}/pipelines_config}).
     *
     * @throws IOException if the transport fails
     */
    public void disable() throws IOException {
        setEnabled(false);
    }

    /**
     * Sets the number the next pipeline gets ({@code PUT
     * /repositories/{workspace}/{repo_slug}/pipelines_config/build_number}). It must be higher than the number of the
     * last pipeline, or Bitbucket refuses the call with HTTP 400, so the call throws then.
     *
     * @param next the number
     * @return the next build number as Bitbucket returned it
     * @throws IllegalArgumentException if {@code next} is not positive
     * @throws IllegalStateException if Bitbucket set the number but its answer names none
     * @throws IOException if the transport fails
     */
    public int updateNextBuildNumber(final int next) throws IOException {
        requirePositive(next, "next");
        final Integer set = pipelines()
                .updateRepositoryBuildNumber(
                        repository.workspace().slug(),
                        repository.id(),
                        BitbucketUpdateRepositoryBuildNumberPayloadBuilder.builder()
                                .next(next)
                                .build())
                .next();
        if (set == null) {
            throw new IllegalStateException("Bitbucket set the next build number but its answer names none");
        }
        return set;
    }

    /**
     * Returns the public key of the SSH key pair of the builds ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/key_pair}). The private key cannot be read.
     *
     * @return the public key, or empty when there is no key pair or Bitbucket gives no public key
     * @throws IOException if the transport fails
     */
    public Optional<String> sshPublicKey() throws IOException {
        return pipelines()
                .getRepositoryPipelineSshKeyPair(repository.workspace().slug(), repository.id())
                .map(BitbucketPipelineSshKeyPair::publicKey)
                .filter(publicKey -> !publicKey.isBlank());
    }

    /**
     * Sets the SSH key pair of the builds, in place of the one there is ({@code PUT
     * /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/key_pair}). The private key is the default SSH
     * identity of a build; it cannot be read back.
     *
     * @param privateKey the private key
     * @param publicKey the public key that belongs to it
     * @return the public key as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IllegalStateException if Bitbucket stored the key pair but its answer names no public key
     * @throws IOException if the transport fails
     */
    public String updateSshKeyPair(final String privateKey, final String publicKey) throws IOException {
        final BitbucketUpdateRepositoryPipelineKeyPairPayload payload =
                BitbucketUpdateRepositoryPipelineKeyPairPayloadBuilder.builder()
                        .privateKey(requireNotBlank(privateKey, "privateKey"))
                        .publicKey(requireNotBlank(publicKey, "publicKey"))
                        .build();
        final String stored = pipelines()
                .updateRepositoryPipelineKeyPair(repository.workspace().slug(), repository.id(), payload)
                .publicKey();
        if (stored == null || stored.isBlank()) {
            throw new IllegalStateException("Bitbucket stored the SSH key pair but its answer names no public key");
        }
        return stored;
    }

    /**
     * Deletes the SSH key pair ({@code DELETE /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/key_pair}).
     * The call throws when there is none.
     *
     * @throws IOException if the transport fails
     */
    public void deleteSshKeyPair() throws IOException {
        pipelines().deleteRepositoryPipelineKeyPair(repository.workspace().slug(), repository.id());
    }

    /**
     * Lists the hosts the builds know the public keys of ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/known_hosts}). An entry without a UUID is left out.
     * The stream is lazy and can be used once.
     *
     * @return the known hosts
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<KnownHost> knownHosts() throws IOException {
        return pipelines()
                .listRepositoryPipelineKnownHosts(repository.workspace().slug(), repository.id())
                .stream()
                .filter(host -> isNamed(host.uuid()))
                .map(host -> new KnownHost(repository, host));
    }

    /**
     * Loads a known host ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/known_hosts/{known_host_uuid}}).
     *
     * @param hostId the UUID of the known host, with its curly braces
     * @return the known host, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code hostId} is {@code null}
     * @throws IllegalArgumentException if {@code hostId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<KnownHost> knownHost(final String hostId) throws IOException {
        requireNotBlank(hostId, "hostId");
        return pipelines()
                .getRepositoryPipelineKnownHost(repository.workspace().slug(), repository.id(), hostId)
                .map(host -> new KnownHost(repository, host));
    }

    /**
     * Adds a known host ({@code POST /repositories/{workspace}/{repo_slug}/pipelines_config/ssh/known_hosts}).
     * Bitbucket refuses a hostname that is already known with HTTP 409, so the call throws then.
     *
     * @param hostname the name of the host
     * @param keyType the type of its public key, such as {@code ssh-ed25519}
     * @param key the public key in base64, without its type
     * @return the known host as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public KnownHost createKnownHost(final String hostname, final String keyType, final String key) throws IOException {
        final BitbucketCreateRepositoryPipelineKnownHostPayload payload =
                BitbucketCreateRepositoryPipelineKnownHostPayloadBuilder.builder()
                        .hostname(requireNotBlank(hostname, "hostname"))
                        .publicKey(KnownHostUpdate.sshKey(keyType, key))
                        .build();
        return new KnownHost(
                repository,
                pipelines()
                        .createRepositoryPipelineKnownHost(
                                repository.workspace().slug(), repository.id(), payload));
    }

    /**
     * Lists the caches the builds have saved ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines-config/caches}). An entry without a UUID is left out. The stream
     * is lazy and can be used once.
     *
     * @return the caches
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PipelineCache> caches() throws IOException {
        return pipelines().listRepositoryPipelineCaches(repository.workspace().slug(), repository.id()).stream()
                .filter(cache -> isNamed(cache.uuid()))
                .map(cache -> new PipelineCache(repository, cache));
    }

    /**
     * Deletes every version of the caches with a name ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pipelines-config/caches?name={name}}). The call throws when there is no
     * cache with that name.
     *
     * @param name the name of the cache, such as {@code maven}
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     * @throws IOException if the transport fails
     */
    public void deleteCaches(final String name) throws IOException {
        final BitbucketDeleteRepositoryPipelineCachesFilter filter =
                BitbucketDeleteRepositoryPipelineCachesFilter.of(requireNotBlank(name, "name"));
        pipelines().deleteRepositoryPipelineCaches(repository.workspace().slug(), repository.id(), filter);
    }

    private void setEnabled(final boolean isEnabled) throws IOException {
        pipelines()
                .updateRepositoryPipelineConfig(
                        repository.workspace().slug(),
                        repository.id(),
                        BitbucketUpdateRepositoryPipelineConfigPayloadBuilder.builder()
                                .enabled(isEnabled)
                                .build());
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(repository).pipelines();
    }

    private static boolean isNamed(final @Nullable String uuid) {
        return uuid != null && !uuid.isBlank();
    }
}
