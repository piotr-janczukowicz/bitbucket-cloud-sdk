package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlankElements;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippet;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWorkspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreatePipelineVariableForWorkspacePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreatePipelineVariableForWorkspacePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateWorkspaceRunnerPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateWorkspaceRunnerPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcConfigurationResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcKeysResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcKeysResponseKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketListRepositoriesInWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketListRepositoryPermissionsInWorkspaceForUserFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketListSnippetsInWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketGetWorkspaceSystemGpgPublicKeyResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListAllRepositoryPermissionsForWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListUserPermissionsInWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListWorkspacePullRequestsForUserFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseMatchedFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceMembership;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.CodeSearch;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ListedPullRequests;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ListedVariables;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.Member;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.RepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.WorkspaceRunner;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.Snippet;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.WorkspaceVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WorkspaceWebhook;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WorkspaceWebhookDraft;
import java.io.IOException;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A workspace, identified by its slug. The object is immutable and is either loaded or a handle. A handle from
 * {@link BitbucketSdk#workspace(String)} or {@link BitbucketSdk#workspaces()} holds only the slug: {@link #slug()},
 * {@link #find()}, {@link #refresh()} and the operations on the projects, repositories, variables, runners, pull
 * requests, members, repository permissions, webhooks and snippets work on it, as do the code search, the OpenID
 * Connect documents and the system GPG keys. The accessors of the workspace's fields and {@link #response()} throw
 * {@link IllegalStateException} until {@link #find()} loads the workspace.
 */
public final class Workspace {

    static {
        Internals.registerWorkspaceAccess(workspace -> workspace.sdk);
    }

    private static final String FILTER = "filter";

    private final BitbucketSdk sdk;
    private final String slug;
    private final @Nullable BitbucketWorkspace response;

    Workspace(final BitbucketSdk sdk, final String slug, final @Nullable BitbucketWorkspace response) {
        this.sdk = requireNonNull(sdk, "sdk");
        this.slug = requireNotBlank(slug, "slug");
        this.response = response;
    }

    /**
     * Returns the slug.
     *
     * @return the slug
     */
    public String slug() {
        return slug;
    }

    /**
     * Loads the workspace ({@code GET /workspaces/{workspace}}). This object is not changed. The result carries the
     * slug as Bitbucket returns it.
     *
     * @return the loaded workspace, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<Workspace> find() throws IOException {
        return sdk.bitbucket()
                .workspaces()
                .getWorkspace(slug)
                .map(loaded -> new Workspace(sdk, requireNonNull(loaded.slug(), "slug"), loaded));
    }

    /**
     * Loads the workspace again ({@code GET /workspaces/{workspace}}), or for the first time when this is a handle.
     * This object is not changed.
     *
     * @return the loaded workspace
     * @throws IllegalStateException if Bitbucket no longer has the workspace
     * @throws IOException if the transport fails
     */
    public Workspace refresh() throws IOException {
        return requirePresent(find(), "Workspace " + slug);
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
     * Returns the UUID, with its curly braces.
     *
     * @return the UUID, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> uuid() {
        return Optional.ofNullable(response().uuid());
    }

    /**
     * Returns whether the workspace is private.
     *
     * @return {@code true} only when Bitbucket says the workspace is private
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public boolean isPrivate() {
        return Boolean.TRUE.equals(response().isPrivate());
    }

    /**
     * Returns the time the workspace was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response().createdOn());
    }

    /**
     * Returns the time the workspace was last updated.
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
    public BitbucketWorkspace response() {
        if (response == null) {
            throw new IllegalStateException("Workspace " + slug + " is not loaded; call find()");
        }
        return response;
    }

    /**
     * Returns a handle of a project of the workspace. Nothing is requested until a method of the result is called.
     *
     * @param key the project key
     * @return the handle
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     */
    public Project project(final String key) {
        return new Project(this, key, null);
    }

    /**
     * Lists the projects ({@code GET /workspaces/{workspace}/projects}). The projects are loaded with what the list
     * holds; a listed project without a key is left out. The stream is lazy and can be used once.
     *
     * @return the projects
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Project> projects() throws IOException {
        return sdk.bitbucket().workspaces().listProjects(slug).stream().flatMap(this::listedProject);
    }

    /**
     * Starts a new project. Nothing is sent until {@link ProjectDraft#send()}.
     *
     * @param key the key of the new project
     * @param name the name of the new project
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     */
    public ProjectDraft newProject(final String key, final String name) {
        return new ProjectDraft(this, key, name);
    }

    /**
     * Returns a handle of a repository of the workspace. Nothing is requested until a method of the result is called.
     *
     * @param slug the repository slug, or its UUID with the curly braces
     * @return the handle
     * @throws NullPointerException if {@code slug} is {@code null}
     * @throws IllegalArgumentException if {@code slug} is blank
     */
    public Repository repository(final String slug) {
        return new Repository(this, slug, null);
    }

    /**
     * Lists the repositories ({@code GET /repositories/{workspace}}). The repositories are loaded with what the list
     * holds; an entry without a full name is left out. The stream is lazy and can be used once.
     *
     * @return the repositories
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Repository> repositories() throws IOException {
        return sdk.bitbucket().repositories().listRepositoriesInWorkspace(slug).stream()
                .flatMap(entry -> Repository.listed(this, entry).stream());
    }

    /**
     * Lists the repositories that a filter selects ({@code GET /repositories/{workspace}}). The repositories are loaded
     * with what the list holds; an entry without a full name is left out. The stream is lazy and can be used once.
     *
     * @param filter the role, query and sort order of the list
     * @return the repositories
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Repository> repositories(final BitbucketListRepositoriesInWorkspaceFilter filter) throws IOException {
        return sdk.bitbucket().repositories().listRepositoriesInWorkspace(slug, requireNonNull(filter, FILTER)).stream()
                .flatMap(entry -> Repository.listed(this, entry).stream());
    }

    /**
     * Starts a new repository. Nothing is sent until {@link RepositoryDraft#send()}.
     *
     * @param slug the slug of the new repository
     * @return the draft
     * @throws NullPointerException if {@code slug} is {@code null}
     * @throws IllegalArgumentException if {@code slug} is blank
     */
    public RepositoryDraft newRepository(final String slug) {
        return new RepositoryDraft(this, slug);
    }

    /**
     * Lists the open pull requests a user wrote in the repositories of the workspace ({@code GET
     * /workspaces/{workspace}/pullrequests/{selected_user}}). Bitbucket's list leaves out the reviewers and the
     * participants, so every listed pull request is loaded with one more request ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}) as the stream reaches it; a {@code limit}
     * on the stream bounds the cost. Each is loaded from the repository it is merged into, and belongs to it. A
     * transport failure during iteration is an {@link java.io.UncheckedIOException}. A listed pull request is left out
     * when it is gone before it is loaded, has no id, or lacks the full name of the repository it is merged into. A
     * user who does not exist makes the call throw. The stream is lazy and can be used once.
     *
     * @param userId the UUID of the user, with its curly braces, or the account id
     * @return the open pull requests of the user
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequest> pullRequestsOf(final String userId) throws IOException {
        return pullRequestsOf(userId, BitbucketListWorkspacePullRequestsForUserFilter.empty());
    }

    /**
     * Lists the pull requests that a user wrote in the repositories of the workspace and that a filter selects
     * ({@code GET /workspaces/{workspace}/pullrequests/{selected_user}}); without a state only open ones are listed.
     * Bitbucket's list leaves out the reviewers and the participants, so every listed pull request is loaded with one
     * more request ({@code GET /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}) as the stream
     * reaches it; a {@code limit} on the stream bounds the cost. Each is loaded from the repository it is merged into,
     * and belongs to it. A transport failure during iteration is an {@link java.io.UncheckedIOException}. A listed pull
     * request is left out when it is gone before it is loaded, has no id, or lacks the full name of the repository it
     * is merged into. A user who does not exist makes the call throw. The stream is lazy and can be used once.
     *
     * @param userId the UUID of the user, with its curly braces, or the account id
     * @param filter the states, query and sort order of the list
     * @return the pull requests of the user
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequest> pullRequestsOf(
            final String userId, final BitbucketListWorkspacePullRequestsForUserFilter filter) throws IOException {
        requireNotBlank(userId, "userId");
        requireNonNull(filter, FILTER);
        return ListedPullRequests.load(
                sdk.bitbucket().workspaces().listWorkspacePullRequestsForUser(slug, userId, filter).stream(),
                summary -> Handles.repository(sdk, summary));
    }

    /**
     * Lists the pipeline variables of the workspace ({@code GET /workspaces/{workspace}/pipelines-config/variables}).
     * An entry without a UUID or a key is left out. The stream is lazy and can be used once.
     *
     * @return the variables
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<WorkspaceVariable> variables() throws IOException {
        return sdk.bitbucket().pipelines().listPipelineVariablesForWorkspace(slug).stream()
                .filter(entry -> ListedVariables.isNamed(entry.uuid(), entry.key()))
                .map(entry -> new WorkspaceVariable(this, entry));
    }

    /**
     * Finds a pipeline variable by its key. Bitbucket looks a variable up only by its UUID, so this reads the list
     * ({@code GET /workspaces/{workspace}/pipelines-config/variables}) page by page until it finds the key. The key is
     * compared exactly, with its case. The call throws when Bitbucket refuses the list. An entry without a UUID is not
     * found.
     *
     * @param key the key
     * @return the variable, or empty when the workspace has none with that key
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public Optional<WorkspaceVariable> variable(final String key) throws IOException {
        requireNotBlank(key, "key");
        return ListedVariables.find(variables(), WorkspaceVariable::key, key);
    }

    /**
     * Creates a pipeline variable whose value everyone who sees the variables can read ({@code POST
     * /workspaces/{workspace}/pipelines-config/variables}). Create a secret with {@link #createVariable(String, String,
     * boolean)} and {@code true}. Bitbucket refuses a key that is already in use, so the call throws then.
     *
     * @param key the key
     * @param value the value, which can be empty
     * @return the variable as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public WorkspaceVariable createVariable(final String key, final String value) throws IOException {
        return createVariable(key, value, false);
    }

    /**
     * Creates a pipeline variable ({@code POST /workspaces/{workspace}/pipelines-config/variables}). Bitbucket refuses
     * a key that is already in use, so the call throws then.
     *
     * @param key the key
     * @param value the value, which can be empty
     * @param isSecured whether the value is hidden
     * @return the variable as Bitbucket returned it
     * @throws NullPointerException if {@code key} or {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public WorkspaceVariable createVariable(final String key, final String value, final boolean isSecured)
            throws IOException {
        return postVariable(variablePayload(key, value).secured(isSecured).build());
    }

    /**
     * Lists the self-hosted runners of the workspace ({@code GET /workspaces/{workspace}/pipelines-config/runners}). An
     * entry without a UUID is left out. The stream is lazy and can be used once.
     *
     * @return the runners
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<WorkspaceRunner> runners() throws IOException {
        return sdk.bitbucket().pipelines().listWorkspaceRunners(slug).stream()
                .filter(runner -> isNamed(runner.uuid()))
                .map(runner -> new WorkspaceRunner(this, runner));
    }

    /**
     * Loads a self-hosted runner ({@code GET /workspaces/{workspace}/pipelines-config/runners/{runner_uuid}}).
     *
     * @param runnerId the UUID of the runner, with its curly braces
     * @return the runner, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code runnerId} is {@code null}
     * @throws IllegalArgumentException if {@code runnerId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<WorkspaceRunner> runner(final String runnerId) throws IOException {
        requireNotBlank(runnerId, "runnerId");
        return sdk.bitbucket()
                .pipelines()
                .getWorkspaceRunner(slug, runnerId)
                .map(found -> new WorkspaceRunner(this, found));
    }

    /**
     * Creates a self-hosted runner ({@code POST /workspaces/{workspace}/pipelines-config/runners}). The secret of its
     * OAuth client is only in the result: store it from {@link WorkspaceRunner#oauthClient()}, as it cannot be read
     * again. Bitbucket refuses the call with HTTP 400 when a value is not valid or the limit of runners is reached, so
     * the call throws then.
     *
     * @param name the name
     * @param labels the labels; an empty collection is sent as an empty list
     * @return the runner as Bitbucket returned it
     * @throws NullPointerException if an argument or a label is {@code null}
     * @throws IllegalArgumentException if {@code name} or a label is blank
     * @throws IOException if the transport fails
     */
    public WorkspaceRunner createRunner(final String name, final Collection<String> labels) throws IOException {
        final BitbucketCreateWorkspaceRunnerPayload payload = BitbucketCreateWorkspaceRunnerPayloadBuilder.builder()
                .name(requireNotBlank(name, "name"))
                .labels(requireNotBlankElements(labels, "labels"))
                .build();
        return new WorkspaceRunner(this, sdk.bitbucket().pipelines().createWorkspaceRunner(slug, payload));
    }

    /**
     * Lists the members with their permission on the workspace ({@code GET /workspaces/{workspace}/permissions}). An
     * entry without a user is left out. The stream is lazy and can be used once.
     *
     * @return the members
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Member> members() throws IOException {
        return loadedMembers(sdk.bitbucket().workspaces().listUserPermissionsInWorkspace(slug).stream());
    }

    /**
     * Lists the members that a filter selects, with their permission on the workspace ({@code GET
     * /workspaces/{workspace}/permissions}). An entry without a user is left out. The stream is lazy and can be used
     * once.
     *
     * @param filter the query of the list
     * @return the members
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Member> members(final BitbucketListUserPermissionsInWorkspaceFilter filter) throws IOException {
        requireNonNull(filter, FILTER);
        return loadedMembers(sdk.bitbucket().workspaces().listUserPermissionsInWorkspace(slug, filter).stream());
    }

    /**
     * Loads a member ({@code GET /workspaces/{workspace}/members/{member}}). Bitbucket's answer carries no permission,
     * so {@link Member#permission()} of the result is empty.
     *
     * @param userId the UUID of the user, with its curly braces, or the account id
     * @return the member, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Member> member(final String userId) throws IOException {
        requireNotBlank(userId, "userId");
        return sdk.bitbucket()
                .workspaces()
                .getUserMembershipForWorkspace(slug, userId)
                .map(found -> new Member(this, found));
    }

    /**
     * Loads the membership of the account the client authenticates as, with its highest permission on the workspace
     * ({@code GET /user/workspaces/{workspace}/permission}).
     *
     * @return the membership, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<Member> myMembership() throws IOException {
        return sdk.bitbucket().workspaces().getUserPermissionOnWorkspace(slug).map(found -> new Member(this, found));
    }

    /**
     * Lists what users have on the repositories of the workspace through any way, the highest level for each user and
     * repository ({@code GET /workspaces/{workspace}/permissions/repositories}). Bitbucket allows the call only with
     * admin permission on the workspace. The stream is lazy and can be used once.
     *
     * @return the permissions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryPermission> repositoryPermissions() throws IOException {
        return loadedPermissions(sdk.bitbucket().workspaces().listAllRepositoryPermissionsForWorkspace(slug).stream());
    }

    /**
     * Lists what users have on the repositories of the workspace, selected and ordered by a filter ({@code GET
     * /workspaces/{workspace}/permissions/repositories}). Bitbucket allows the call only with admin permission on the
     * workspace. The stream is lazy and can be used once.
     *
     * @param filter the query and the order
     * @return the permissions
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryPermission> repositoryPermissions(
            final BitbucketListAllRepositoryPermissionsForWorkspaceFilter filter) throws IOException {
        requireNonNull(filter, FILTER);
        return loadedPermissions(
                sdk.bitbucket().workspaces().listAllRepositoryPermissionsForWorkspace(slug, filter).stream());
    }

    /**
     * Lists what the account the client authenticates as has on the repositories of the workspace ({@code GET
     * /user/workspaces/{workspace}/permissions/repositories}). Bitbucket leaves out public repositories that the
     * account was not granted a permission on. The stream is lazy and can be used once.
     *
     * @return the permissions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryPermission> myRepositoryPermissions() throws IOException {
        return loadedPermissions(
                sdk.bitbucket().repositories().listRepositoryPermissionsInWorkspaceForUser(slug).stream());
    }

    /**
     * Lists what the account the client authenticates as has on the repositories of the workspace, selected and ordered
     * by a filter ({@code GET /user/workspaces/{workspace}/permissions/repositories}). The stream is lazy and can be
     * used once.
     *
     * @param filter the query and the order
     * @return the permissions
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryPermission> myRepositoryPermissions(
            final BitbucketListRepositoryPermissionsInWorkspaceForUserFilter filter) throws IOException {
        requireNonNull(filter, FILTER);
        return loadedPermissions(
                sdk.bitbucket().repositories().listRepositoryPermissionsInWorkspaceForUser(slug, filter).stream());
    }

    /**
     * Lists the webhooks of the workspace ({@code GET /workspaces/{workspace}/hooks}). An entry without a UUID is left
     * out. The stream is lazy and can be used once.
     *
     * @return the webhooks
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<WorkspaceWebhook> webhooks() throws IOException {
        return sdk.bitbucket().workspaces().listWorkspaceHooks(slug).stream()
                .filter(webhook -> isNamed(webhook.uuid()))
                .map(webhook -> new WorkspaceWebhook(this, webhook));
    }

    /**
     * Loads a webhook ({@code GET /workspaces/{workspace}/hooks/{uid}}). Bitbucket refuses a text that is no UUID, so
     * the call throws then.
     *
     * @param webhookId the UUID of the webhook, with or without its curly braces
     * @return the webhook, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code webhookId} is {@code null}
     * @throws IllegalArgumentException if {@code webhookId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<WorkspaceWebhook> webhook(final String webhookId) throws IOException {
        requireNotBlank(webhookId, "webhookId");
        return sdk.bitbucket()
                .workspaces()
                .getWorkspaceHook(slug, webhookId)
                .map(found -> new WorkspaceWebhook(this, found));
    }

    /**
     * Creates an active webhook without a description and a secret ({@code POST /workspaces/{workspace}/hooks}).
     * Bitbucket refuses a URL that has no scheme or is not publicly routable, so the call throws then. Two webhooks can
     * have the same URL and events.
     *
     * @param url the address the events are sent to
     * @param events the events to subscribe to; duplicates are dropped
     * @return the webhook as Bitbucket returned it
     * @throws NullPointerException if an argument or an event is {@code null}
     * @throws IllegalArgumentException if {@code url} is blank, or {@code events} is empty or includes
     *     {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}
     * @throws IOException if the transport fails
     */
    public WorkspaceWebhook createWebhook(final String url, final Collection<BitbucketWebhookSubscriptionEvent> events)
            throws IOException {
        return newWebhook(url, events).send();
    }

    /**
     * Starts a new webhook, for one with a description, a secret or without delivering yet. Nothing is sent until
     * {@link WorkspaceWebhookDraft#send()}.
     *
     * @param url the address the events are sent to
     * @param events the events to subscribe to; duplicates are dropped
     * @return the draft
     * @throws NullPointerException if an argument or an event is {@code null}
     * @throws IllegalArgumentException if {@code url} is blank, or {@code events} is empty or includes
     *     {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}
     */
    public WorkspaceWebhookDraft newWebhook(
            final String url, final Collection<BitbucketWebhookSubscriptionEvent> events) {
        return Internals.newWorkspaceWebhookDraft(this, url, events);
    }

    /**
     * Lists the snippets of the workspace that the authenticated user may see ({@code GET /snippets/{workspace}}). A
     * listed snippet has no files and names no author; {@link #snippet} loads them. An entry without an id is left out.
     * The workspace needs a Standard or Premium plan, and the call throws otherwise. The stream is lazy and can be used
     * once.
     *
     * @return the snippets
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Snippet> snippets() throws IOException {
        return listedSnippets(sdk.bitbucket().snippets().listSnippetsInWorkspace(slug).stream());
    }

    /**
     * Lists the snippets of the workspace that match a filter, as {@link #snippets()} does.
     *
     * @param filter the role the authenticated user has for the snippets
     * @return the snippets
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Snippet> snippets(final BitbucketListSnippetsInWorkspaceFilter filter) throws IOException {
        requireNonNull(filter, FILTER);
        return listedSnippets(sdk.bitbucket().snippets().listSnippetsInWorkspace(slug, filter).stream());
    }

    /**
     * Loads a snippet ({@code GET /snippets/{workspace}/{encoded_id}}).
     *
     * @param snippetId the id of the snippet
     * @return the snippet, or empty when Bitbucket answers HTTP 404 or 410
     * @throws NullPointerException if {@code snippetId} is {@code null}
     * @throws IllegalArgumentException if {@code snippetId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Snippet> snippet(final String snippetId) throws IOException {
        requireNotBlank(snippetId, "snippetId");
        return Resources.emptyIfGone(() -> sdk.bitbucket().snippets().getSnippet(slug, snippetId))
                .map(found -> new Snippet(this, found));
    }

    /**
     * Starts a new snippet. Nothing is sent until {@link SnippetDraft#send()}. The workspace needs a Standard or
     * Premium plan, and {@code send()} throws otherwise.
     *
     * @param title the title of the snippet
     * @return the draft
     * @throws NullPointerException if {@code title} is {@code null}
     * @throws IllegalArgumentException if {@code title} is blank
     */
    public SnippetDraft newSnippet(final String title) {
        return Internals.newSnippetDraft(this, title);
    }

    /**
     * Searches the code of the repositories of the workspace that the authenticated user can access, as
     * {@link #searchCode(String, Map)} does, without filters.
     *
     * @param query the search term; Bitbucket refuses one of more than 1024 characters
     * @return the matching files
     * @throws NullPointerException if {@code query} is {@code null}
     * @throws IllegalArgumentException if {@code query} is blank
     */
    public Stream<BitbucketSearchCodeResponseMatchedFile> searchCode(final String query) {
        return searchCode(query, Map.of());
    }

    /**
     * Searches the code of the repositories of the workspace that the authenticated user can access ({@code POST
     * /workspaces/{workspace}/codesearch}). Only default branches are searched unless the filters say otherwise.
     * Bitbucket answers without files for a workspace whose code it has not indexed yet, or that it cannot search, so
     * an empty stream does not prove that there is no match.
     *
     * <p>A filter is a map such as {@code Map.of("attribute", "language", "eq", "go")}, with one operator. The
     * attributes are {@code repository}, {@code path}, {@code language}, {@code extension}, {@code project},
     * {@code scm}, {@code branches} and {@code forks}; Bitbucket refuses {@code namespace}. The operator {@code eq}
     * works with each attribute, and {@code wildcard} with {@code path} and {@code repository}. {@code and} and
     * {@code or} take a list of filters and {@code not} takes one, at most three levels of them around a filter.
     * {@code branches} and {@code forks} work only alone: {@code branches} {@code "true"} searches all indexed
     * branches, and {@code forks} {@code "true"} only forks, {@code "false"} none. The maps and lists are copied when
     * this is called.
     *
     * <p>Nothing is sent until the stream is read, and each page takes one request as the stream reaches it; a
     * {@code limit} on the stream bounds the cost. The default limit of pages of the client's lists,
     * {@code PaginationConfiguration.DEFAULT_MAX_PAGES}, applies whatever the client is configured with. While the
     * stream is read, a refusal by Bitbucket, such as of an unknown attribute, is a {@code BitbucketApiException}, a
     * transport failure is an {@link java.io.UncheckedIOException}, a repeated page is a
     * {@link io.github.piotr_janczukowicz.pagination.PaginationLoopException}, a page over the limit is a
     * {@link io.github.piotr_janczukowicz.pagination.PaginationLimitExceededException} and a {@code null} file is an
     * {@link IllegalArgumentException}. The stream is lazy and can be used once.
     *
     * @param query the search term; Bitbucket refuses one of more than 1024 characters
     * @param filters the filters; an empty map filters nothing
     * @return the matching files
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code query} is blank
     */
    public Stream<BitbucketSearchCodeResponseMatchedFile> searchCode(
            final String query, final Map<String, Object> filters) {
        return CodeSearch.files(sdk.bitbucket(), slug, query, filters);
    }

    /**
     * Loads the OpenID Connect configuration of the workspace's pipelines ({@code GET
     * /workspaces/{workspace}/pipelines-config/identity/oidc/.well-known/openid-configuration}). The document is
     * public: a client whose {@code AuthenticationProvider} gives no credentials can read it, while Bitbucket answers
     * HTTP 403 to a call with an API token, so the call throws then.
     *
     * @return the configuration, or empty when Bitbucket answers HTTP 404, as for an unknown workspace
     * @throws IOException if the transport fails
     */
    public Optional<BitbucketGetOidcConfigurationResponse> oidcConfiguration() throws IOException {
        return sdk.bitbucket().pipelines().getOidcConfiguration(slug);
    }

    /**
     * Loads the public keys that verify the OpenID Connect tokens of the workspace's pipelines ({@code GET
     * /workspaces/{workspace}/pipelines-config/identity/oidc/keys.json}). The document is public: a client whose
     * {@code AuthenticationProvider} gives no credentials can read it, while Bitbucket answers HTTP 403 to a call with
     * an API token, so the call throws then.
     *
     * @return an unmodifiable list of the keys; empty when Bitbucket answers HTTP 404, as for an unknown workspace, or
     *     names none
     * @throws IOException if the transport fails
     */
    public List<BitbucketGetOidcKeysResponseKey> oidcKeys() throws IOException {
        return sdk.bitbucket()
                .pipelines()
                .getOidcKeys(slug)
                .map(BitbucketGetOidcKeysResponse::keys)
                .map(Collections::unmodifiableList)
                .orElseGet(List::of);
    }

    /**
     * Loads the public GPG keys of Bitbucket for the workspace ({@code GET
     * /workspaces/{workspace}/settings/gpg/public-key}). There is more than one during a key rotation.
     *
     * @return an unmodifiable list of the keys; empty when Bitbucket answers HTTP 404 or names none
     * @throws IOException if the transport fails
     */
    public List<BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue> systemGpgKeys() throws IOException {
        return sdk.bitbucket()
                .workspaces()
                .getWorkspaceSystemGpgPublicKey(slug)
                .map(BitbucketGetWorkspaceSystemGpgPublicKeyResponse::values)
                .map(Collections::unmodifiableList)
                .orElseGet(List::of);
    }

    BitbucketSdk sdk() {
        return sdk;
    }

    private Stream<Snippet> listedSnippets(final Stream<BitbucketSnippet> listed) {
        return listed.filter(snippet -> isNamed(snippet.id())).map(snippet -> new Snippet(this, snippet));
    }

    private Stream<Member> loadedMembers(final Stream<BitbucketWorkspaceMembership> listed) {
        return listed.filter(entry -> Handles.user(sdk, entry.user()).isPresent())
                .map(entry -> new Member(this, entry));
    }

    private Stream<RepositoryPermission> loadedPermissions(final Stream<BitbucketRepositoryPermission> listed) {
        return listed.map(entry -> new RepositoryPermission(this, entry));
    }

    private Stream<Project> listedProject(final BitbucketProject listed) {
        final String key = listed.key();
        return key == null || key.isBlank() ? Stream.empty() : Stream.of(new Project(this, key, listed));
    }

    private static boolean isNamed(final @Nullable String identity) {
        return identity != null && !identity.isBlank();
    }

    private WorkspaceVariable postVariable(final BitbucketCreatePipelineVariableForWorkspacePayload payload)
            throws IOException {
        return new WorkspaceVariable(
                this, sdk.bitbucket().pipelines().createPipelineVariableForWorkspace(slug, payload));
    }

    private static BitbucketCreatePipelineVariableForWorkspacePayloadBuilder variablePayload(
            final String key, final String value) {
        return BitbucketCreatePipelineVariableForWorkspacePayloadBuilder.builder()
                .key(requireNotBlank(key, "key"))
                .value(requireNonNull(value, "value"));
    }
}
