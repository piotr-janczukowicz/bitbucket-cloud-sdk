package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketRefsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;

/**
 * A branch of a {@link Repository}, identified by its name. The object is immutable, and {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class Branch {

    private final Repository repository;
    private final String name;
    private final BitbucketBranch response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the branch belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no name
     */
    public Branch(final Repository repository, final BitbucketBranch response) {
        this.name = nameOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the branch belongs to.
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
     * Returns the commit the branch points at, as a handle; call {@link Commit#find()} to load it.
     *
     * @return the commit, or empty when Bitbucket names none
     */
    public Optional<Commit> commit() {
        return Handles.commit(repository, response.target());
    }

    /**
     * Loads the branch again ({@code GET /repositories/{workspace}/{repo_slug}/refs/branches/{name}}). This object is
     * not changed. Bitbucket refuses a private repository that the account has no access to, so the call throws then.
     *
     * @return the branch as Bitbucket holds it now
     * @throws IllegalStateException if the branch is gone
     * @throws IOException if the transport fails
     */
    public Branch refresh() throws IOException {
        return requirePresent(repository.branch(name), "Branch " + name);
    }

    /**
     * Deletes the branch ({@code DELETE /repositories/{workspace}/{repo_slug}/refs/branches/{name}}). Bitbucket refuses
     * to delete the default branch, so the call throws then.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        refs().deleteBranch(repository.workspace().slug(), repository.id(), name);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketBranch response() {
        return response;
    }

    private BitbucketRefsApi refs() {
        return Internals.bitbucket(repository).refs();
    }

    private static String nameOf(final BitbucketBranch response) {
        final String name = response.name();
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("response has no name");
        }
        return name;
    }
}
