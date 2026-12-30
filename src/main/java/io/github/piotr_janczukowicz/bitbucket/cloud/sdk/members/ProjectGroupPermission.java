package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroup;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectGroupPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;

/**
 * What was granted to a group on a project directly, identified by what it was asked for by, or for a listed one by the
 * slug of the group. The object is immutable: it keeps the state of the moment it was loaded, so call
 * {@link #refresh()} to load the permission again. {@link #response()} gives Bitbucket's complete response for every
 * field the accessors here do not cover.
 */
public final class ProjectGroupPermission {

    static {
        Internals.PROJECT_GROUP_PERMISSIONS.register(ProjectGroupPermission::new);
    }

    private final Project project;
    private final String identifier;
    private final BitbucketProjectGroupPermission response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param project the project the permission is on
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response names no group slug
     */
    public ProjectGroupPermission(final Project project, final BitbucketProjectGroupPermission response) {
        this(
                project,
                response,
                Handles.groupSlug(requireNonNull(response, "response").group())
                        .orElseThrow(() -> new IllegalArgumentException("response names no group slug")));
    }

    private ProjectGroupPermission(
            final Project project, final BitbucketProjectGroupPermission response, final String identifier) {
        this.project = requireNonNull(project, "project");
        this.identifier = identifier;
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
     * Returns the slug of the group as Bitbucket gives it, or what the permission was asked for by when Bitbucket gives
     * none. {@link #refresh()}, {@link #updatePermission} and {@link #remove()} keep using what the permission was
     * asked for by, which can differ from this slug.
     *
     * @return the slug
     */
    public String groupSlug() {
        return Handles.groupSlug(response.group()).orElse(identifier);
    }

    /**
     * Returns the name of the group.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> groupName() {
        return Optional.ofNullable(response.group()).map(BitbucketGroup::name);
    }

    /**
     * Returns the level of the permission. Bitbucket can give {@code NONE}.
     *
     * @return the level, or empty when Bitbucket gives none
     */
    public Optional<BitbucketProjectGroupPermissionLevel> permission() {
        return Optional.ofNullable(response.permission());
    }

    /**
     * Replaces the level of the permission ({@code PUT
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/groups/{group_slug}}). Bitbucket grants the
     * permission again when it is gone. This object is not changed. Bitbucket allows the call only with admin
     * permission on the project. Bitbucket documents that the call does not work with JWT or OAuth authentication, and
     * that it answers HTTP 403 to a login that is not an app password. Some workspaces take only the UUID of the group,
     * with its curly braces, and answer HTTP 400 to anything else, so the call throws then.
     *
     * @param permission the new level
     * @return the permission as Bitbucket returned it
     * @throws NullPointerException if {@code permission} is {@code null}
     * @throws IOException if the transport fails
     */
    public ProjectGroupPermission updatePermission(
            final BitbucketUpdateExplicitGroupPermissionForProjectPermission permission) throws IOException {
        return project.grantGroupPermission(identifier, permission);
    }

    /**
     * Removes the permission ({@code DELETE
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/groups/{group_slug}}). Bitbucket allows it only
     * with admin permission on the project. Bitbucket documents that it answers HTTP 403 to a login that is not an app
     * password. Some workspaces take only the UUID of the group, with its curly braces, and answer HTTP 400 to anything
     * else, so the call throws then.
     *
     * @throws IOException if the transport fails
     */
    public void remove() throws IOException {
        Internals.bitbucket(Internals.sdk(project.workspace()))
                .projects()
                .deleteExplicitGroupPermissionForProject(project.workspace().slug(), project.key(), identifier);
    }

    /**
     * Loads the permission again ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/groups/{group_slug}}). This object is not
     * changed. Some workspaces take only the UUID of the group, with its curly braces, and answer HTTP 400 to anything
     * else, so the call throws then.
     *
     * @return the permission as Bitbucket holds it now
     * @throws IllegalStateException if the permission is gone
     * @throws IOException if the transport fails
     */
    public ProjectGroupPermission refresh() throws IOException {
        return requirePresent(project.groupPermission(identifier), "Project group permission " + identifier);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketProjectGroupPermission response() {
        return response;
    }
}
