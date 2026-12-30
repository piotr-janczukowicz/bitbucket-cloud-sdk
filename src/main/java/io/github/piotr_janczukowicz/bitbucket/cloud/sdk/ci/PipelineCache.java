package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineCache;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineCacheContentUri;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * One version of a cache that the builds of a {@link Repository} have saved, identified by its UUID. The object is
 * immutable, and {@link #response()} gives Bitbucket's complete response for every field the accessors here do not
 * cover. Bitbucket has no operation that loads one cache, so there is no {@code refresh()}.
 */
public final class PipelineCache {

    private final Repository repository;
    private final String id;
    private final BitbucketPipelineCache response;

    /**
     * Wraps a response. Applications normally get this object from {@link PipelineSettings}; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the cache belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public PipelineCache(final Repository repository, final BitbucketPipelineCache response) {
        this.repository = requireNonNull(repository, "repository");
        this.response = requireNonNull(response, "response");
        this.id = idOf(response);
    }

    /**
     * Returns the repository the cache belongs to.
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
     * Returns the name of the cache. Several versions can have the same name.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> name() {
        return Optional.ofNullable(response.name());
    }

    /**
     * Returns the path the contents of the cache were taken from.
     *
     * @return the path, or empty when Bitbucket gives none
     */
    public Optional<String> path() {
        return Optional.ofNullable(response.path());
    }

    /**
     * Returns the size of the cache's archive in bytes.
     *
     * @return the size, or empty when Bitbucket gives none
     */
    public OptionalLong size() {
        final Long bytes = response.fileSizeBytes();
        return bytes == null ? OptionalLong.empty() : OptionalLong.of(bytes);
    }

    /**
     * Returns the time the cache was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the address the archive of the cache can be downloaded from ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines-config/caches/{cache_uuid}/content-uri}). Load the content soon
     * after asking for the address. Treat the address as a secret, since it may give access by itself: do not store or
     * log it. The SDK does not download the content.
     *
     * @return the address, or empty when Bitbucket answers HTTP 404 or gives none
     * @throws IllegalStateException if Bitbucket's address is no URI; the message does not repeat it
     * @throws IOException if the transport fails
     */
    public Optional<URI> requestContentUri() throws IOException {
        return pipelines()
                .getRepositoryPipelineCacheContentUri(repository.workspace().slug(), repository.id(), id)
                .map(BitbucketPipelineCacheContentUri::uri)
                .filter(address -> !address.isBlank())
                .map(this::parse);
    }

    /**
     * Deletes this version of the cache ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pipelines-config/caches/{cache_uuid}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        pipelines().deleteRepositoryPipelineCache(repository.workspace().slug(), repository.id(), id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipelineCache response() {
        return response;
    }

    private URI parse(final String address) {
        return uriOf(address)
                .orElseThrow(() -> new IllegalStateException("The content address of cache " + id + " is no URI"));
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(repository).pipelines();
    }

    private static String idOf(final BitbucketPipelineCache response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }

    // The parser's exception is not kept, because its message repeats the address.
    private static Optional<URI> uriOf(final String address) {
        try {
            return Optional.of(URI.create(address));
        } catch (final IllegalArgumentException malformed) {
            return Optional.empty();
        }
    }
}
