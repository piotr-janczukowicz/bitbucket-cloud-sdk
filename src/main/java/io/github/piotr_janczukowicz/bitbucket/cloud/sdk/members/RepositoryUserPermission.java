package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryUserPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryUserPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitGroupPermissionForRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;

/**
 * What was granted to a user on a repository directly, identified by the user. The object is immutable: it keeps the
 * state of the moment it was loaded, so call {@link #refresh()} to load the permission again. {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class RepositoryUserPermission {

    private final Repository repository;
    private final User user;
    private final BitbucketRepositoryUserPermission response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the permission is on
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response names no user with an id
     */
    public RepositoryUserPermission(final Repository repository, final BitbucketRepositoryUserPermission response) {
        this.user = Handles.user(
                        Internals.sdk(repository),
                        requireNonNull(response, "response").user())
                .orElseThrow(() -> new IllegalArgumentException("response names no user"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the permission is on.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the user the permission was granted to, as a handle; call {@link User#find()} to load it.
     *
     * @return the user
     */
    public User user() {
        return user;
    }

    /**
     * Returns the level of the permission. Bitbucket can give {@code NONE}.
     *
     * @return the level, or empty when Bitbucket gives none
     */
    public Optional<BitbucketRepositoryUserPermissionLevel> permission() {
        return Optional.ofNullable(response.permission());
    }

    /**
     * Replaces the level of the permission ({@code PUT
     * /repositories/{workspace}/{repo_slug}/permissions-config/users/{selected_user_id}}). The user must be a member of
     * the workspace and cannot be its owner. This object is not changed. Bitbucket allows the call only with admin
     * permission on the repository. Bitbucket documents that the call works only with app passwords.
     *
     * @param permission the new level
     * @return the permission as Bitbucket returned it
     * @throws NullPointerException if {@code permission} is {@code null}
     * @throws IOException if the transport fails
     */
    public RepositoryUserPermission updatePermission(
            final BitbucketUpdateExplicitGroupPermissionForRepositoryPermission permission) throws IOException {
        return repository.grantUserPermission(user.id(), permission);
    }

    /**
     * Removes the permission ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/permissions-config/users/{selected_user_id}}). Bitbucket allows it only
     * with admin permission on the repository. Bitbucket documents that it works only with app passwords.
     *
     * @throws IOException if the transport fails
     */
    public void remove() throws IOException {
        Internals.bitbucket(repository)
                .repositories()
                .deleteExplicitUserPermissionForRepository(
                        repository.workspace().slug(), repository.id(), user.id());
    }

    /**
     * Loads the permission again ({@code GET
     * /repositories/{workspace}/{repo_slug}/permissions-config/users/{selected_user_id}}). This object is not changed.
     *
     * @return the permission as Bitbucket holds it now
     * @throws IllegalStateException if the permission is gone
     * @throws IOException if the transport fails
     */
    public RepositoryUserPermission refresh() throws IOException {
        return requirePresent(repository.userPermission(user.id()), "Repository user permission " + user.id());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketRepositoryUserPermission response() {
        return response;
    }
}
