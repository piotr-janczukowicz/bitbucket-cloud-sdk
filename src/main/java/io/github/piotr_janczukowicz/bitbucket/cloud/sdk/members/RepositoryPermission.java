package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.util.Optional;

/**
 * What a user has on a repository of a workspace, as Bitbucket's lists of repository permissions give it: the highest
 * level through any way. Bitbucket's lists do not say whether it was granted to the user directly or through a group.
 * The object is immutable.
 */
public final class RepositoryPermission {

    private final Workspace workspace;
    private final BitbucketRepositoryPermission response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param workspace the workspace of the repository
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     */
    public RepositoryPermission(final Workspace workspace, final BitbucketRepositoryPermission response) {
        this.workspace = requireNonNull(workspace, "workspace");
        this.response = requireNonNull(response, "response");
    }

    /**
     * Returns the workspace the permission was listed for.
     *
     * @return the workspace
     */
    public Workspace workspace() {
        return workspace;
    }

    /**
     * Returns the repository, as a handle; call {@link Repository#find()} to load it.
     *
     * @return the repository, or empty when Bitbucket names none or gives no full name
     */
    public Optional<Repository> repository() {
        return Handles.repository(Internals.sdk(workspace), response.repository());
    }

    /**
     * Returns the user, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when Bitbucket names none
     */
    public Optional<User> user() {
        return Handles.user(Internals.sdk(workspace), response.user());
    }

    /**
     * Returns the level of the permission.
     *
     * @return the level, or empty when Bitbucket gives none
     */
    public Optional<BitbucketRepositoryPermissionLevel> permission() {
        return Optional.ofNullable(response.permission());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketRepositoryPermission response() {
        return response;
    }
}
