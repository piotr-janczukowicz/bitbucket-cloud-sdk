package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectUserPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectUserPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;

/**
 * What was granted to a user on a project directly, identified by the user. The object is immutable: it keeps the state
 * of the moment it was loaded, so call {@link #refresh()} to load the permission again. {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class ProjectUserPermission {

    private final Project project;
    private final User user;
    private final BitbucketProjectUserPermission response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param project the project the permission is on
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response names no user with an id
     */
    public ProjectUserPermission(final Project project, final BitbucketProjectUserPermission response) {
        this.user = Handles.user(
                        Internals.sdk(requireNonNull(project, "project").workspace()),
                        requireNonNull(response, "response").user())
                .orElseThrow(() -> new IllegalArgumentException("response names no user"));
        this.project = requireNonNull(project, "project");
        this.response = response;
    }

    /**
     * Returns the project the permission is on.
     *
     * @return the project
     */
    public Project project() {
        return project;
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
    public Optional<BitbucketProjectUserPermissionLevel> permission() {
        return Optional.ofNullable(response.permission());
    }

    /**
     * Replaces the level of the permission ({@code PUT
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/users/{selected_user_id}}). The user must be a
     * member of the workspace and cannot be its owner. This object is not changed. Bitbucket allows the call only with
     * admin permission on the project. Bitbucket documents that the call does not work with JWT or OAuth
     * authentication, and that it answers HTTP 403 to a login that is not an app password.
     *
     * @param permission the new level
     * @return the permission as Bitbucket returned it
     * @throws NullPointerException if {@code permission} is {@code null}
     * @throws IOException if the transport fails
     */
    public ProjectUserPermission updatePermission(
            final BitbucketUpdateExplicitGroupPermissionForProjectPermission permission) throws IOException {
        return project.grantUserPermission(user.id(), permission);
    }

    /**
     * Removes the permission ({@code DELETE
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/users/{selected_user_id}}). Bitbucket allows it
     * only with admin permission on the project. Bitbucket documents that it does not work with JWT or OAuth
     * authentication, and that it answers HTTP 403 to a login that is not an app password.
     *
     * @throws IOException if the transport fails
     */
    public void remove() throws IOException {
        Internals.bitbucket(Internals.sdk(project.workspace()))
                .projects()
                .deleteExplicitUserPermissionForProject(project.workspace().slug(), project.key(), user.id());
    }

    /**
     * Loads the permission again ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/users/{selected_user_id}}). This object is not
     * changed.
     *
     * @return the permission as Bitbucket holds it now
     * @throws IllegalStateException if the permission is gone
     * @throws IOException if the transport fails
     */
    public ProjectUserPermission refresh() throws IOException {
        return requirePresent(project.userPermission(user.id()), "Project user permission " + user.id());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketProjectUserPermission response() {
        return response;
    }
}
