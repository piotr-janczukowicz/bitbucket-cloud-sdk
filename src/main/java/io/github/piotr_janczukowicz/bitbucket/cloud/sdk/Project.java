package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettings;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUser;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketCreateProjectDeployKeyPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketCreateProjectDeployKeyPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitUserPermissionForProjectPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateProjectPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys.ProjectDeployKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.ProjectGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.ProjectUserPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.ProjectBranchingModel;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A project of a workspace, identified by its key. The object is immutable and is either loaded or a handle. A handle
 * from {@link Workspace#project(String)} holds only the key: {@link #workspace()}, {@link #key()}, {@link #find()},
 * {@link #refresh()}, the operations on the default reviewers, the deploy keys, the branching model and the
 * permissions, {@link #update()} and {@link #delete()} work on it, and the accessors of the project's fields and
 * {@link #response()} throw {@link IllegalStateException} until {@link #find()} loads the project.
 */
public final class Project {

    private static final String USER_ID = "userId";
    private static final String GROUP_SLUG = "groupSlug";
    private static final String PERMISSION = "permission";

    private final Workspace workspace;
    private final String key;
    private final @Nullable BitbucketProject response;

    Project(final Workspace workspace, final String key, final @Nullable BitbucketProject response) {
        this.workspace = requireNonNull(workspace, "workspace");
        this.key = requireNotBlank(key, "key");
        this.response = response;
    }

    /**
     * Returns the workspace the project belongs to.
     *
     * @return the workspace
     */
    public Workspace workspace() {
        return workspace;
    }

    /**
     * Returns the key.
     *
     * @return the key
     */
    public String key() {
        return key;
    }

    /**
     * Loads the project ({@code GET /workspaces/{workspace}/projects/{project_key}}). This object is not changed. The
     * result carries the key as Bitbucket returns it.
     *
     * @return the loaded project, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<Project> find() throws IOException {
        return projects().getProject(workspace.slug(), key).map(found -> loaded(workspace, found));
    }

    /**
     * Loads the project again ({@code GET /workspaces/{workspace}/projects/{project_key}}), or for the first time when
     * this is a handle. This object is not changed.
     *
     * @return the loaded project
     * @throws IllegalStateException if Bitbucket no longer has the project
     * @throws IOException if the transport fails
     */
    public Project refresh() throws IOException {
        return requirePresent(find(), "Project " + key);
    }

    /**
     * Returns the name.
     *
     * @return the name, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> name() {
        return Optional.ofNullable(response().name());
    }

    /**
     * Returns the description.
     *
     * @return the description, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> description() {
        return Optional.ofNullable(response().description());
    }

    /**
     * Returns whether the project is private.
     *
     * @return {@code true} only when Bitbucket says the project is private
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public boolean isPrivate() {
        return Boolean.TRUE.equals(response().isPrivate());
    }

    /**
     * Returns the time the project was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response().createdOn());
    }

    /**
     * Returns the time the project was last updated.
     *
     * @return the time of the last update, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response().updatedOn());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public BitbucketProject response() {
        if (response == null) {
            throw new IllegalStateException("Project " + key + " is not loaded; call find()");
        }
        return response;
    }

    /**
     * Starts a change of the name, key, description or visibility. Nothing is sent until {@link ProjectUpdate#send()},
     * which can create a project when the workspace has none with this key.
     *
     * @return the update builder
     */
    public ProjectUpdate update() {
        return new ProjectUpdate(this);
    }

    /**
     * Deletes the project ({@code DELETE /workspaces/{workspace}/projects/{project_key}}). Bitbucket refuses a project
     * that still has repositories, so the call throws then.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        projects().deleteProject(workspace.slug(), key);
    }

    /**
     * Lists the default reviewers ({@code GET /workspaces/{workspace}/projects/{project_key}/default-reviewers}). The
     * users are handles; call {@link User#find()} to load one. An entry without a user is left out. The stream is lazy
     * and can be used once.
     *
     * @return the default reviewers
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<User> defaultReviewers() throws IOException {
        return Handles.reviewers(
                workspace.sdk(), projects().listProjectDefaultReviewers(workspace.slug(), key).stream());
    }

    /**
     * Loads one default reviewer ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/default-reviewers/{selected_user}}). Bitbucket refuses a user who
     * exists but is no default reviewer, so the call throws then; {@link #defaultReviewers()} lists who is one.
     *
     * @param userId the UUID of the user, with its curly braces
     * @return a handle of the user, or empty when Bitbucket answers HTTP 404 because the user, the project or the
     *     workspace does not exist
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<User> defaultReviewer(final String userId) throws IOException {
        return projects()
                .getProjectDefaultReviewer(workspace.slug(), key, requireNotBlank(userId, USER_ID))
                .map(reviewer -> Handles.user(workspace.sdk(), reviewer).orElseThrow());
    }

    /**
     * Makes a user a default reviewer ({@code PUT
     * /workspaces/{workspace}/projects/{project_key}/default-reviewers/{selected_user}}).
     *
     * @param userId the UUID of the user, with its curly braces
     * @return a handle of the user
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public User addDefaultReviewer(final String userId) throws IOException {
        final BitbucketUser added =
                projects().addProjectDefaultReviewer(workspace.slug(), key, requireNotBlank(userId, USER_ID));
        return Handles.user(workspace.sdk(), added).orElseThrow();
    }

    /**
     * Removes a default reviewer ({@code DELETE
     * /workspaces/{workspace}/projects/{project_key}/default-reviewers/{selected_user}}). Bitbucket refuses a user who
     * is no default reviewer, so the call throws then.
     *
     * @param userId the UUID of the user, with its curly braces
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public void removeDefaultReviewer(final String userId) throws IOException {
        projects().deleteProjectDefaultReviewer(workspace.slug(), key, requireNotBlank(userId, USER_ID));
    }

    /**
     * Lists the deploy keys ({@code GET /workspaces/{workspace}/projects/{project_key}/deploy-keys}). An entry without
     * an id is left out. The stream is lazy and can be used once.
     *
     * @return the deploy keys
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<ProjectDeployKey> deployKeys() throws IOException {
        return deploymentsApi().listProjectDeployKeys(workspace.slug(), key).stream()
                .filter(entry -> entry.id() != null)
                .map(entry -> new ProjectDeployKey(this, entry));
    }

    /**
     * Loads a deploy key ({@code GET /workspaces/{workspace}/projects/{project_key}/deploy-keys/{key_id}}).
     *
     * @param id the number of the key
     * @return the key, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<ProjectDeployKey> deployKey(final long id) throws IOException {
        return deploymentsApi()
                .getProjectDeployKey(workspace.slug(), key, String.valueOf(id))
                .map(found -> new ProjectDeployKey(this, found));
    }

    /**
     * Adds a deploy key ({@code POST /workspaces/{workspace}/projects/{project_key}/deploy-keys}).
     *
     * @param title the title, which Bitbucket calls the label
     * @param key the public key
     * @return the key as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public ProjectDeployKey addDeployKey(final String title, final String key) throws IOException {
        final BitbucketCreateProjectDeployKeyPayload payload = BitbucketCreateProjectDeployKeyPayloadBuilder.builder()
                .label(requireNotBlank(title, "title"))
                .key(requireNotBlank(key, "key"))
                .build();
        return new ProjectDeployKey(this, deploymentsApi().createProjectDeployKey(workspace.slug(), this.key, payload));
    }

    /**
     * Loads the branching model ({@code GET /workspaces/{workspace}/projects/{project_key}/branching-model}).
     *
     * @return the model, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<ProjectBranchingModel> branchingModel() throws IOException {
        return branchingModelApi()
                .getBranchingModelForProject(workspace.slug(), key)
                .map(found -> new ProjectBranchingModel(this, found));
    }

    /**
     * Loads the settings the branching model is made from ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/branching-model/settings}).
     *
     * @return the settings, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<BitbucketBranchingModelSettings> branchingModelSettings() throws IOException {
        return branchingModelApi().getBranchingModelConfigForProject(workspace.slug(), key);
    }

    /**
     * Lists what was granted to users on the project directly ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/users}). What a user has through a group or
     * another way is not listed here. An entry without a user with an id is left out. The stream is lazy and can be
     * used once.
     *
     * @return the permissions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<ProjectUserPermission> userPermissions() throws IOException {
        return projects().listExplicitUserPermissionsForProject(workspace.slug(), key).stream()
                .filter(entry -> Handles.user(workspace.sdk(), entry.user()).isPresent())
                .map(entry -> new ProjectUserPermission(this, entry));
    }

    /**
     * Loads what was granted to a user on the project directly ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/users/{selected_user_id}}). Bitbucket can also
     * answer with a permission of {@code NONE}. Bitbucket allows the call only with admin permission on the project.
     *
     * @param userId the UUID of the user, with its curly braces, or the account id
     * @return the permission, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<ProjectUserPermission> userPermission(final String userId) throws IOException {
        requireNotBlank(userId, USER_ID);
        return projects()
                .getExplicitUserPermissionForProject(workspace.slug(), key, userId)
                .map(found -> new ProjectUserPermission(this, found));
    }

    /**
     * Grants a user a permission on the project ({@code PUT
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/users/{selected_user_id}}), which replaces the
     * permission the user was granted directly before. The user must be a member of the workspace and cannot be its
     * owner. Bitbucket allows the call only with admin permission on the project. Bitbucket documents that the call
     * does not work with JWT or OAuth authentication, and that it answers HTTP 403 to a login that is not an app
     * password.
     *
     * @param userId the UUID of the user, with its curly braces, or the account id
     * @param permission the level
     * @return the permission as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public ProjectUserPermission grantUserPermission(
            final String userId, final BitbucketUpdateExplicitGroupPermissionForProjectPermission permission)
            throws IOException {
        requireNotBlank(userId, USER_ID);
        final BitbucketUpdateExplicitUserPermissionForProjectPayload payload =
                new BitbucketUpdateExplicitUserPermissionForProjectPayload(requireNonNull(permission, PERMISSION));
        return new ProjectUserPermission(
                this, projects().updateExplicitUserPermissionForProject(workspace.slug(), key, userId, payload));
    }

    /**
     * Lists what was granted to groups on the project directly ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/groups}). An entry without the slug of a group
     * is left out. The stream is lazy and can be used once.
     *
     * @return the permissions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<ProjectGroupPermission> groupPermissions() throws IOException {
        return projects().listExplicitGroupPermissionsForProject(workspace.slug(), key).stream()
                .filter(entry -> Handles.groupSlug(entry.group()).isPresent())
                .map(entry -> new ProjectGroupPermission(this, entry));
    }

    /**
     * Loads what was granted to a group on the project directly ({@code GET
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/groups/{group_slug}}). Bitbucket can also
     * answer with a permission of {@code NONE}. Bitbucket allows the call only with admin permission on the project.
     * Some workspaces take only the UUID of the group, with its curly braces, and answer HTTP 400 to anything else, so
     * the call throws then.
     *
     * @param groupSlug the slug of the group, as Bitbucket gives it, which can be a UUID
     * @return the permission, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code groupSlug} is {@code null}
     * @throws IllegalArgumentException if {@code groupSlug} is blank
     * @throws IOException if the transport fails
     */
    public Optional<ProjectGroupPermission> groupPermission(final String groupSlug) throws IOException {
        requireNotBlank(groupSlug, GROUP_SLUG);
        return projects()
                .getExplicitGroupPermissionForProject(workspace.slug(), key, groupSlug)
                .map(found -> Internals.PROJECT_GROUP_PERMISSIONS.create(this, found, groupSlug));
    }

    /**
     * Grants a group a permission on the project ({@code PUT
     * /workspaces/{workspace}/projects/{project_key}/permissions-config/groups/{group_slug}}), which replaces the
     * permission the group was granted directly before. Some workspaces take only the UUID of the group, with its curly
     * braces, and answer HTTP 400 to anything else, so the call throws then. Bitbucket allows the call only with admin
     * permission on the project. Bitbucket documents that the call does not work with JWT or OAuth authentication, and
     * that it answers HTTP 403 to a login that is not an app password.
     *
     * @param groupSlug the slug of the group, as Bitbucket gives it, which can be a UUID
     * @param permission the level
     * @return the permission as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code groupSlug} is blank
     * @throws IOException if the transport fails
     */
    public ProjectGroupPermission grantGroupPermission(
            final String groupSlug, final BitbucketUpdateExplicitGroupPermissionForProjectPermission permission)
            throws IOException {
        requireNotBlank(groupSlug, GROUP_SLUG);
        final BitbucketUpdateExplicitGroupPermissionForProjectPayload payload =
                new BitbucketUpdateExplicitGroupPermissionForProjectPayload(requireNonNull(permission, PERMISSION));
        return Internals.PROJECT_GROUP_PERMISSIONS.create(
                this,
                projects().updateExplicitGroupPermissionForProject(workspace.slug(), key, groupSlug, payload),
                groupSlug);
    }

    static Project loaded(final Workspace workspace, final BitbucketProject response) {
        return new Project(workspace, requireNonNull(response.key(), "key"), response);
    }

    Project apply(final BitbucketUpdateProjectPayload payload) throws IOException {
        final BitbucketProject updated = projects().updateProject(workspace.slug(), key, payload);
        return loaded(workspace, updated);
    }

    private BitbucketBranchingModelApi branchingModelApi() {
        return workspace.sdk().bitbucket().branchingModel();
    }

    private BitbucketDeploymentsApi deploymentsApi() {
        return workspace.sdk().bitbucket().deployments();
    }

    private BitbucketProjectsApi projects() {
        return workspace.sdk().bitbucket().projects();
    }
}
