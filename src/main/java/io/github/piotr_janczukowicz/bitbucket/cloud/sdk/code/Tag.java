package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketTag;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketRefsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A tag of a {@link Repository}, identified by its name. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class Tag {

    private final Repository repository;
    private final String name;
    private final BitbucketTag response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the tag belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no name
     */
    public Tag(final Repository repository, final BitbucketTag response) {
        this.name = nameOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the tag belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the name, without the {@code refs/} prefix.
     *
     * @return the name
     */
    public String name() {
        return name;
    }

    /**
     * Returns the commit the tag points at, as a handle; call {@link Commit#find()} to load it.
     *
     * @return the commit, or empty when Bitbucket names none
     */
    public Optional<Commit> commit() {
        return Handles.commit(repository, response.target());
    }

    /**
     * Returns the message of the tag.
     *
     * @return the message, or empty when Bitbucket gives none
     */
    public Optional<String> message() {
        return Optional.ofNullable(response.message());
    }

    /**
     * Returns the time the tag was made.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> date() {
        return Optional.ofNullable(response.date());
    }

    /**
     * Returns the user who made the tag, as a handle.
     *
     * @return the tagger, or empty when Bitbucket names no account for it
     */
    public Optional<User> tagger() {
        return Optional.ofNullable(response.tagger())
                .flatMap(tagger -> Handles.user(Internals.sdk(repository), tagger.user()));
    }

    /**
     * Loads the tag again ({@code GET /repositories/{workspace}/{repo_slug}/refs/tags/{name}}). This object is not
     * changed. Bitbucket refuses a private repository that the account has no access to, so the call throws then.
     *
     * @return the tag as Bitbucket holds it now
     * @throws IllegalStateException if the tag is gone
     * @throws IOException if the transport fails
     */
    public Tag refresh() throws IOException {
        return requirePresent(repository.tag(name), "Tag " + name);
    }

    /**
     * Deletes the tag ({@code DELETE /repositories/{workspace}/{repo_slug}/refs/tags/{name}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        refs().deleteTag(repository.workspace().slug(), repository.id(), name);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketTag response() {
        return response;
    }

    private BitbucketRefsApi refs() {
        return Internals.bitbucket(repository).refs();
    }

    private static String nameOf(final BitbucketTag response) {
        final String name = response.name();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("response has no name");
        }
        return name;
    }
}
