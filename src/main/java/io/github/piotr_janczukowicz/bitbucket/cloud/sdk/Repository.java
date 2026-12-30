package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlankElements;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettings;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestriction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketListBranchRestrictionsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCommitsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketListCommitsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueue;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetRefType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryForkPolicy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketTag;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWorkspaceBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketCreateEnvironmentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketCreateEnvironmentPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketCreateRepositoryDeployKeyPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketCreateRepositoryDeployKeyPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentTypeBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.downloads.BitbucketDownloadsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.mergequeues.BitbucketListMergeQueuesFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.mergequeues.BitbucketMergeQueuesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineVariablePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineVariablePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryRunnerPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryRunnerPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketListPipelinesForRepositoryFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketListRepositoryPullRequestsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestActivity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketCreateBranchPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketCreateBranchPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketCreateBranchTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketCreateTagPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketCreateTagPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketListBranchesFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketListTagsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketRefsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryForkPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryForkPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoriesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryInheritanceState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitGroupPermissionForRepositoryPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitGroupPermissionForRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitUserPermissionForRepositoryPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositoryPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositorySettingsInheritancePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.source.BitbucketSourceApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.source.BitbucketTreeEntry;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListRepositoryPermissionsForWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspacesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.Pipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineScheduleDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineSettings;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Branch;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CommitDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CommitRange;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.SourceFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Tag;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys.DeployKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Deployment;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Environment;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ListedPullRequests;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ListedVariables;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.RepositoryGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.RepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.RepositoryUserPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.BranchRestriction;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.BranchRestrictionDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.BranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.MergeQueue;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.Runner;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.Variable;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.Webhook;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhookDraft;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.util.Collection;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A repository, identified by its workspace and by its slug or UUID. The object is immutable and is either loaded or a
 * handle. A handle from {@link BitbucketSdk#repository(String, String)}, {@link Workspace#repository(String)} or
 * {@link #parent()} holds only the workspace and the id: {@link #workspace()}, {@link #id()}, {@link #find()},
 * {@link #refresh()}, {@link #update()}, {@link #delete()} and the operations on the forks, watchers, default
 * reviewers, downloads, deploy keys, branch restrictions, the branching model, merge queues, variables, pipelines,
 * pipeline schedules, pipeline settings, runners, environments, deployments, branches, tags, commits, files,
 * comparisons, pull requests, permissions and inherited settings work on it, and the accessors of the repository's
 * fields and {@link #response()} throw {@link IllegalStateException} until {@link #find()} loads the repository.
 *
 * <p>A repository that Bitbucket returned is addressed by its UUID, so a rename does not break the object. When
 * Bitbucket sent no UUID, it is addressed by its slug.
 */
public final class Repository {

    private static final String USER_ID = "userId";
    private static final String FILENAME = "filename";
    private static final String FILTER = "filter";
    private static final String REF = "ref";
    private static final String NAME = "name";
    private static final String TARGET = "target";
    private static final String GROUP_SLUG = "groupSlug";
    private static final String PERMISSION = "permission";

    private final Workspace workspace;
    private final String id;
    private final @Nullable BitbucketRepository response;

    Repository(final Workspace workspace, final String id, final @Nullable BitbucketRepository response) {
        this.workspace = requireNonNull(workspace, "workspace");
        this.id = requireNotBlank(id, "slug");
        this.response = response;
    }

    /**
     * Returns the workspace the repository belongs to.
     *
     * @return the workspace
     */
    public Workspace workspace() {
        return workspace;
    }

    /**
     * Returns what the calls name the repository by: the slug or UUID the handle was made with, or for a repository
     * that Bitbucket returned its UUID, or its slug when Bitbucket sent no UUID.
     *
     * @return the slug or the UUID
     */
    public String id() {
        return id;
    }

    /**
     * Loads the repository ({@code GET /repositories/{workspace}/{repo_slug}}). This object is not changed. Bitbucket
     * refuses a private repository that the account has no access to, so the call throws then.
     *
     * @return the loaded repository, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<Repository> find() throws IOException {
        return repositories().getRepository(workspace.slug(), id).map(found -> loaded(workspace, found));
    }

    /**
     * Loads the repository again ({@code GET /repositories/{workspace}/{repo_slug}}), or for the first time when this
     * is a handle. This object is not changed. Bitbucket refuses a private repository that the account has no access
     * to, so the call throws then.
     *
     * @return the loaded repository
     * @throws IllegalStateException if Bitbucket no longer has the repository
     * @throws IOException if the transport fails
     */
    public Repository refresh() throws IOException {
        return requirePresent(find(), "Repository " + workspace.slug() + "/" + id);
    }

    /**
     * Returns the full name: the workspace slug, a slash and the repository slug.
     *
     * @return the full name, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> fullName() {
        return Optional.ofNullable(response().fullName());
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
     * Returns the programming language.
     *
     * @return the language, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> language() {
        return Optional.ofNullable(response().language());
    }

    /**
     * Returns whether the repository is private.
     *
     * @return {@code true} only when Bitbucket says the repository is private
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public boolean isPrivate() {
        return Boolean.TRUE.equals(response().isPrivate());
    }

    /**
     * Returns the size.
     *
     * @return the size, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public OptionalLong size() {
        final Long size = response().size();
        return size == null ? OptionalLong.empty() : OptionalLong.of(size);
    }

    /**
     * Returns who may fork the repository.
     *
     * @return the fork policy, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<BitbucketRepositoryForkPolicy> forkPolicy() {
        return Optional.ofNullable(response().forkPolicy());
    }

    /**
     * Returns the name of the default branch.
     *
     * @return the name of the default branch, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> defaultBranch() {
        return Optional.ofNullable(response().mainbranch()).map(BitbucketBranch::name);
    }

    /**
     * Returns the project the repository belongs to, as a handle; call {@link Project#find()} to load it.
     *
     * @return the project, or empty when Bitbucket names none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Project> project() {
        return Optional.ofNullable(response().project())
                .map(BitbucketProject::key)
                .filter(key -> !key.isBlank())
                .map(workspace::project);
    }

    /**
     * Returns the repository this one was forked from, as a handle; call {@link #find()} on it to load it.
     *
     * @return the parent, or empty when Bitbucket names none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Repository> parent() {
        return Handles.repository(workspace.sdk(), response().parent());
    }

    /**
     * Returns the time the repository was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response().createdOn());
    }

    /**
     * Returns the time the repository was last updated.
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
    public BitbucketRepository response() {
        if (response == null) {
            throw new IllegalStateException(
                    "Repository " + workspace.slug() + "/" + id + " is not loaded; call find()");
        }
        return response;
    }

    /**
     * Starts a change of the repository's settings. Nothing is sent until {@link RepositoryUpdate#send()}, which can
     * create a repository when Bitbucket has none here.
     *
     * @return the update builder
     */
    public RepositoryUpdate update() {
        return new RepositoryUpdate(this);
    }

    /**
     * Deletes the repository ({@code DELETE /repositories/{workspace}/{repo_slug}}). This cannot be undone. Its forks
     * are not affected. Bitbucket refuses the call without admin access to the repository, or when the repository is
     * read-only.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        repositories().deleteRepository(workspace.slug(), id);
    }

    /**
     * Forks the repository into its own workspace ({@code POST /repositories/{workspace}/{repo_slug}/forks}). Bitbucket
     * derives the slug of the fork from its name, so the name must differ from the names in the workspace.
     *
     * @param name the name of the fork
     * @return the fork, loaded with what Bitbucket returned
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     * @throws IOException if the transport fails
     */
    public Repository fork(final String name) throws IOException {
        return fork(workspace.slug(), name);
    }

    /**
     * Forks the repository into a workspace ({@code POST /repositories/{workspace}/{repo_slug}/forks}). Bitbucket
     * requires contributor access to the target workspace.
     *
     * @param workspace the slug of the workspace the fork goes to
     * @param name the name of the fork
     * @return the fork, loaded with what Bitbucket returned
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public Repository fork(final String workspace, final String name) throws IOException {
        final Workspace target = sameOr(this.workspace, requireNotBlank(workspace, "workspace"));
        final BitbucketCreateRepositoryForkPayload payload = BitbucketCreateRepositoryForkPayloadBuilder.builder()
                .name(requireNotBlank(name, NAME))
                .workspace(BitbucketWorkspaceBuilder.builder().slug(workspace).build())
                .build();
        final BitbucketRepository forked = repositories().createRepositoryFork(this.workspace.slug(), id, payload);
        return loaded(target, forked);
    }

    /**
     * Lists the forks ({@code GET /repositories/{workspace}/{repo_slug}/forks}). The repositories are loaded with what
     * the list holds; an entry without a full name is left out. The stream is lazy and can be used once.
     *
     * @return the forks
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Repository> forks() throws IOException {
        return repositories().listRepositoryForks(workspace.slug(), id).stream()
                .flatMap(entry -> listed(workspace, entry).stream());
    }

    /**
     * Lists the users who watch the repository ({@code GET /repositories/{workspace}/{repo_slug}/watchers}). The users
     * are handles; call {@link User#find()} to load one. An entry without an id is left out. The stream is lazy and can
     * be used once.
     *
     * @return the watchers
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<User> watchers() throws IOException {
        return Handles.users(workspace.sdk(), repositories().listRepositoryWatchers(workspace.slug(), id).stream());
    }

    /**
     * Lists the default reviewers set on the repository itself ({@code GET
     * /repositories/{workspace}/{repo_slug}/default-reviewers}). The users are handles; call {@link User#find()} to
     * load one. An entry without an id is left out. The stream is lazy and can be used once.
     *
     * @return the default reviewers of the repository
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<User> defaultReviewers() throws IOException {
        return Handles.users(workspace.sdk(), pullRequestsApi().listDefaultReviewers(workspace.slug(), id).stream());
    }

    /**
     * Lists the users who are added as reviewers to a new pull request: the default reviewers of the repository and
     * those of its project ({@code GET /repositories/{workspace}/{repo_slug}/effective-default-reviewers}). The users
     * are handles; call {@link User#find()} to load one. An entry without a user is left out. The stream is lazy and
     * can be used once.
     *
     * @return the effective default reviewers
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<User> effectiveDefaultReviewers() throws IOException {
        return Handles.reviewers(
                workspace.sdk(), pullRequestsApi().listEffectiveDefaultReviewers(workspace.slug(), id).stream());
    }

    /**
     * Loads one default reviewer of the repository ({@code GET
     * /repositories/{workspace}/{repo_slug}/default-reviewers/{target_username}}). Reviewers that only the project
     * names are not found here.
     *
     * @param userId the UUID of the user, with its curly braces
     * @return a handle of the user, or empty when Bitbucket answers HTTP 404 because the user is no default reviewer or
     *     does not exist, or the repository is missing
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<User> defaultReviewer(final String userId) throws IOException {
        return pullRequestsApi()
                .getDefaultReviewer(workspace.slug(), id, requireNotBlank(userId, USER_ID))
                .map(reviewer -> Handles.user(workspace.sdk(), reviewer).orElseThrow());
    }

    /**
     * Makes a user a default reviewer ({@code PUT
     * /repositories/{workspace}/{repo_slug}/default-reviewers/{target_username}}). Adding a user twice has no effect.
     * Bitbucket refuses a team, a bot user and a user without access to the repository, so the call throws then.
     *
     * @param userId the UUID of the user, with its curly braces
     * @return a handle of the user
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public User addDefaultReviewer(final String userId) throws IOException {
        final BitbucketAccount added =
                pullRequestsApi().addDefaultReviewer(workspace.slug(), id, requireNotBlank(userId, USER_ID));
        return Handles.user(workspace.sdk(), added).orElseThrow();
    }

    /**
     * Removes a default reviewer ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/default-reviewers/{target_username}}). Bitbucket refuses a user who does
     * not exist, so the call throws then.
     *
     * @param userId the UUID of the user, with its curly braces
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public void removeDefaultReviewer(final String userId) throws IOException {
        pullRequestsApi().deleteDefaultReviewer(workspace.slug(), id, requireNotBlank(userId, USER_ID));
    }

    /**
     * Uploads a file to the repository's downloads ({@code POST /repositories/{workspace}/{repo_slug}/downloads}). A
     * download of the same name is replaced. A name with a double quote is refused, because the request cannot carry it
     * unchanged.
     *
     * @param filename the name of the download
     * @param content the bytes of the file
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code filename} is blank or has a double quote
     * @throws IOException if the transport fails
     */
    public void uploadDownload(final String filename, final byte[] content) throws IOException {
        if (requireNotBlank(filename, FILENAME).indexOf('"') >= 0) {
            throw new IllegalArgumentException("filename must not have a double quote: " + filename);
        }
        final MultipartFormData form = MultipartFormData.builder()
                .file("files", filename, "application/octet-stream", requireNonNull(content, "content"))
                .build();
        downloads().createDownloadArtifact(workspace.slug(), id, form);
    }

    /**
     * Writes the content of a download to a stream ({@code GET
     * /repositories/{workspace}/{repo_slug}/downloads/{filename}}), following Bitbucket's redirect to the file. The
     * stream is not closed. A download that does not exist makes the call throw.
     *
     * @param filename the name of the download
     * @param out the stream the content goes to
     * @return the number of bytes written
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code filename} is blank
     * @throws IOException if the transport fails or {@code out} cannot be written; {@code out} may then hold a part of
     *     the file
     */
    public long download(final String filename, final OutputStream out) throws IOException {
        return downloads()
                .getDownloadArtifactLink(
                        workspace.slug(), id, requireNotBlank(filename, FILENAME), requireNonNull(out, "out"));
    }

    /**
     * Deletes a download ({@code DELETE /repositories/{workspace}/{repo_slug}/downloads/{filename}}). A download that
     * does not exist makes the call throw.
     *
     * @param filename the name of the download
     * @throws NullPointerException if {@code filename} is {@code null}
     * @throws IllegalArgumentException if {@code filename} is blank
     * @throws IOException if the transport fails
     */
    public void deleteDownload(final String filename) throws IOException {
        downloads().deleteDownloadArtifact(workspace.slug(), id, requireNotBlank(filename, FILENAME));
    }

    /**
     * Lists the pipeline variables of the repository ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/variables}). An entry without a UUID or a key is left out.
     * The stream is lazy and can be used once.
     *
     * @return the variables
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Variable> variables() throws IOException {
        return workspace.sdk().bitbucket().pipelines().listRepositoryPipelineVariables(workspace.slug(), id).stream()
                .filter(entry -> ListedVariables.isNamed(entry.uuid(), entry.key()))
                .map(entry -> new Variable(this, entry));
    }

    /**
     * Finds a pipeline variable by its key. Bitbucket looks a variable up only by its UUID, so this reads the list
     * ({@code GET /repositories/{workspace}/{repo_slug}/pipelines_config/variables}) page by page until it finds the
     * key. The key is compared exactly, with its case. The call throws when Bitbucket refuses the list. An entry
     * without a UUID is not found.
     *
     * @param key the key
     * @return the variable, or empty when the repository has none with that key
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Variable> variable(final String key) throws IOException {
        requireNotBlank(key, "key");
        return ListedVariables.find(variables(), Variable::key, key);
    }

    /**
     * Creates a pipeline variable whose value everyone who sees the variables can read ({@code POST
     * /repositories/{workspace}/{repo_slug}/pipelines_config/variables}). Create a secret with
     * {@link #createVariable(String, String, boolean)} and {@code true}. Bitbucket refuses a key that is already in
     * use, so the call throws then.
     *
     * @param key the key
     * @param value the value, which can be empty
     * @return the variable as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public Variable createVariable(final String key, final String value) throws IOException {
        return createVariable(key, value, false);
    }

    /**
     * Creates a pipeline variable ({@code POST /repositories/{workspace}/{repo_slug}/pipelines_config/variables}).
     * Bitbucket refuses a key that is already in use, so the call throws then.
     *
     * @param key the key
     * @param value the value, which can be empty
     * @param isSecured whether the value is hidden
     * @return the variable as Bitbucket returned it
     * @throws NullPointerException if {@code key} or {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public Variable createVariable(final String key, final String value, final boolean isSecured) throws IOException {
        return postVariable(variablePayload(key, value).secured(isSecured).build());
    }

    /**
     * Starts the pipeline of a branch ({@code POST /repositories/{workspace}/{repo_slug}/pipelines}), as
     * {@code newPipeline(ref).send()} does. Bitbucket refuses the call with HTTP 400 when the account or the repository
     * is not enabled for pipelines, or the branch has no YAML file, so the call throws then.
     *
     * @param ref the name of the branch, without the {@code refs/heads/} prefix
     * @return the new pipeline
     * @throws NullPointerException if {@code ref} is {@code null}
     * @throws IllegalArgumentException if {@code ref} is blank
     * @throws IOException if the transport fails
     */
    public Pipeline createPipeline(final String ref) throws IOException {
        return newPipeline(ref).send();
    }

    /**
     * Starts a new pipeline of a branch, to which a commit, another definition of the YAML file and variables can be
     * added. Nothing is sent until {@link PipelineDraft#send()}.
     *
     * @param ref the name of the branch, without the {@code refs/heads/} prefix
     * @return the draft
     * @throws NullPointerException if {@code ref} is {@code null}
     * @throws IllegalArgumentException if {@code ref} is blank
     */
    public PipelineDraft newPipeline(final String ref) {
        return newPipeline(ref, BitbucketPipelineRefTargetRefType.BRANCH);
    }

    /**
     * Starts a new pipeline of a branch, a tag or another kind of ref. Nothing is sent until
     * {@link PipelineDraft#send()}.
     *
     * @param ref the name of the ref, without a {@code refs/} prefix
     * @param type the kind of the ref
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code ref} is blank
     */
    public PipelineDraft newPipeline(final String ref, final BitbucketPipelineRefTargetRefType type) {
        return Internals.newPipelineDraft(
                this,
                BitbucketPipelineRefTargetBuilder.builder()
                        .type("pipeline_ref_target")
                        .refType(requireNonNull(type, "type"))
                        .refName(requireNotBlank(ref, "ref"))
                        .build());
    }

    /**
     * Lists the pipelines of the repository ({@code GET /repositories/{workspace}/{repo_slug}/pipelines}), in
     * Bitbucket's order. An entry without a UUID is left out. The stream is lazy and can be used once.
     *
     * @return the pipelines
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Pipeline> pipelines() throws IOException {
        return loadedPipelines(pipelinesApi().listPipelinesForRepository(workspace.slug(), id).stream());
    }

    /**
     * Lists the pipelines that match a filter ({@code GET /repositories/{workspace}/{repo_slug}/pipelines}). An entry
     * without a UUID is left out. The stream is lazy and can be used once.
     *
     * @param filter the query and the order
     * @return the matching pipelines
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Pipeline> pipelines(final BitbucketListPipelinesForRepositoryFilter filter) throws IOException {
        requireNonNull(filter, FILTER);
        return loadedPipelines(pipelinesApi().listPipelinesForRepository(workspace.slug(), id, filter).stream());
    }

    /**
     * Loads a pipeline ({@code GET /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}}).
     *
     * @param pipelineId the UUID of the pipeline, with its curly braces
     * @return the pipeline, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code pipelineId} is {@code null}
     * @throws IllegalArgumentException if {@code pipelineId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Pipeline> pipeline(final String pipelineId) throws IOException {
        requireNotBlank(pipelineId, "pipelineId");
        return pipelinesApi()
                .getPipelineForRepository(workspace.slug(), id, pipelineId)
                .map(found -> new Pipeline(this, found));
    }

    /**
     * Lists the pipeline schedules of the repository ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/schedules}). An entry without a UUID is left out. The
     * stream is lazy and can be used once.
     *
     * @return the schedules
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PipelineSchedule> pipelineSchedules() throws IOException {
        return pipelinesApi().listRepositoryPipelineSchedules(workspace.slug(), id).stream()
                .filter(schedule -> hasName(schedule.uuid()))
                .map(schedule -> new PipelineSchedule(this, schedule));
    }

    /**
     * Loads a pipeline schedule ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/schedules/{schedule_uuid}}).
     *
     * @param scheduleId the UUID of the schedule, with its curly braces
     * @return the schedule, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code scheduleId} is {@code null}
     * @throws IllegalArgumentException if {@code scheduleId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<PipelineSchedule> pipelineSchedule(final String scheduleId) throws IOException {
        requireNotBlank(scheduleId, "scheduleId");
        final Optional<BitbucketPipelineSchedule> found =
                pipelinesApi().getRepositoryPipelineSchedule(workspace.slug(), id, scheduleId);
        return found.map(schedule -> new PipelineSchedule(this, schedule));
    }

    /**
     * Creates a schedule that runs the pipeline of a branch ({@code POST
     * /repositories/{workspace}/{repo_slug}/pipelines_config/schedules}), as {@code newPipelineSchedule(ref,
     * cron).send()} does. It runs the definition of the {@code branches} section of the YAML file that is named exactly
     * like the branch; {@link PipelineScheduleDraft#selector} of {@link #newPipelineSchedule} chooses another.
     * Bitbucket refuses the call with HTTP 400 for a request it finds invalid, and with HTTP 401 when the repository
     * already has as many schedules as it may have, so the call throws then.
     *
     * @param ref the name of the branch, without the {@code refs/heads/} prefix
     * @param cron the cron expression, as {@link #newPipelineSchedule(String, String)} takes it
     * @return the new schedule
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public PipelineSchedule createPipelineSchedule(final String ref, final String cron) throws IOException {
        return newPipelineSchedule(ref, cron).send();
    }

    /**
     * Starts a new schedule that runs a pipeline of a branch, to which the state of the schedule can be added. It runs
     * the definition of the {@code branches} section of the YAML file that is named exactly like the branch, unless
     * {@link PipelineScheduleDraft#selector} chooses another. Nothing is sent until
     * {@link PipelineScheduleDraft#send()}.
     *
     * @param ref the name of the branch, without the {@code refs/heads/} prefix
     * @param cron the cron expression: seven fields starting with seconds, in UTC, such as {@code 0 0 12 * * ? *} for
     *     noon every day
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     */
    public PipelineScheduleDraft newPipelineSchedule(final String ref, final String cron) {
        return Internals.newPipelineScheduleDraft(this, ref, cron);
    }

    /**
     * Lists the branch restrictions ({@code GET /repositories/{workspace}/{repo_slug}/branch-restrictions}). An entry
     * without an id is left out. The stream is lazy and can be used once.
     *
     * @return the restrictions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BranchRestriction> branchRestrictions() throws IOException {
        return restrictions(branchRestrictionsApi().listBranchRestrictions(workspace.slug(), id).stream());
    }

    /**
     * Lists the branch restrictions that a filter selects ({@code GET
     * /repositories/{workspace}/{repo_slug}/branch-restrictions}). An entry without an id is left out. The stream is
     * lazy and can be used once.
     *
     * @param filter the kind and the pattern to list
     * @return the restrictions
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BranchRestriction> branchRestrictions(final BitbucketListBranchRestrictionsFilter filter)
            throws IOException {
        requireNonNull(filter, FILTER);
        return restrictions(branchRestrictionsApi().listBranchRestrictions(workspace.slug(), id, filter).stream());
    }

    /**
     * Loads a branch restriction ({@code GET /repositories/{workspace}/{repo_slug}/branch-restrictions/{id}}).
     *
     * @param id the number of the restriction
     * @return the restriction, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<BranchRestriction> branchRestriction(final long id) throws IOException {
        return branchRestrictionsApi()
                .getBranchRestrictionRule(workspace.slug(), this.id, String.valueOf(id))
                .map(found -> new BranchRestriction(this, found));
    }

    /**
     * Starts a branch restriction for the branches that match a pattern. Nothing is sent until
     * {@link BranchRestrictionDraft#send()}.
     *
     * @param kind what is restricted or required
     * @param pattern the pattern
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code kind} is {@link BitbucketBranchRestrictionKind#UNRECOGNIZED} or
     *     {@code pattern} is blank
     */
    public BranchRestrictionDraft newBranchRestriction(
            final BitbucketBranchRestrictionKind kind, final String pattern) {
        return Internals.newBranchRestrictionDraft(this, kind, requireNonNull(pattern, "pattern"), null);
    }

    /**
     * Starts a branch restriction for the branches of a type of the branching model. Nothing is sent until
     * {@link BranchRestrictionDraft#send()}.
     *
     * @param kind what is restricted or required
     * @param branchType the branch type
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is {@code UNRECOGNIZED}
     */
    public BranchRestrictionDraft newBranchRestriction(
            final BitbucketBranchRestrictionKind kind, final BitbucketBranchRestrictionBranchType branchType) {
        return Internals.newBranchRestrictionDraft(this, kind, null, requireNonNull(branchType, "branchType"));
    }

    /**
     * Loads the repository's own branching model ({@code GET /repositories/{workspace}/{repo_slug}/branching-model}),
     * also while the repository inherits the project's; {@link #effectiveBranchingModel()} gives the one in use.
     *
     * @return the model, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<BranchingModel> branchingModel() throws IOException {
        return branchingModelApi()
                .getBranchingModelForRepository(workspace.slug(), id)
                .map(found -> new BranchingModel(this, found));
    }

    /**
     * Loads the branching model in use ({@code GET /repositories/{workspace}/{repo_slug}/effective-branching-model}):
     * the project's while the repository inherits it, and the repository's own otherwise.
     *
     * @return the model, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<BranchingModel> effectiveBranchingModel() throws IOException {
        return branchingModelApi()
                .getEffectiveBranchingModelForRepository(workspace.slug(), id)
                .map(found -> Internals.effectiveBranchingModel(this, found));
    }

    /**
     * Loads the settings the repository's own branching model is made from ({@code GET
     * /repositories/{workspace}/{repo_slug}/branching-model/settings}).
     *
     * @return the settings, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<BitbucketBranchingModelSettings> branchingModelSettings() throws IOException {
        return branchingModelApi().getBranchingModelConfigForRepository(workspace.slug(), id);
    }

    /**
     * Lists the merge queues ({@code GET /repositories/{workspace}/{repo_slug}/merge-queues}). An entry without a UUID
     * is left out. The stream is lazy and can be used once.
     *
     * @return the merge queues
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<MergeQueue> mergeQueues() throws IOException {
        return loadedMergeQueues(mergeQueuesApi().listMergeQueues(workspace.slug(), id).stream());
    }

    /**
     * Lists the merge queues that a filter selects ({@code GET /repositories/{workspace}/{repo_slug}/merge-queues}). An
     * entry without a UUID is left out. The stream is lazy and can be used once.
     *
     * @param filter the target branch to list
     * @return the matching merge queues
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<MergeQueue> mergeQueues(final BitbucketListMergeQueuesFilter filter) throws IOException {
        requireNonNull(filter, FILTER);
        return loadedMergeQueues(mergeQueuesApi().listMergeQueues(workspace.slug(), id, filter).stream());
    }

    /**
     * Loads a merge queue ({@code GET /repositories/{workspace}/{repo_slug}/merge-queues/{merge_queue_uuid}}).
     *
     * @param mergeQueueId the UUID of the merge queue
     * @return the merge queue, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code mergeQueueId} is {@code null}
     * @throws IllegalArgumentException if {@code mergeQueueId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<MergeQueue> mergeQueue(final String mergeQueueId) throws IOException {
        requireNotBlank(mergeQueueId, "mergeQueueId");
        return mergeQueuesApi()
                .getMergeQueue(workspace.slug(), id, mergeQueueId)
                .map(found -> new MergeQueue(this, found));
    }

    /**
     * Returns the Pipelines settings of the repository: the switch, the next build number, the SSH key pair, the known
     * hosts and the caches. Nothing is requested until a method of the result is called.
     *
     * @return the settings
     */
    public PipelineSettings pipelineSettings() {
        return Internals.pipelineSettings(this);
    }

    /**
     * Lists the self-hosted runners of the repository ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines-config/runners}). An entry without a UUID is left out. The stream
     * is lazy and can be used once.
     *
     * @return the runners
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Runner> runners() throws IOException {
        return pipelinesApi().listRepositoryRunners(workspace.slug(), id).stream()
                .filter(runner -> hasName(runner.uuid()))
                .map(runner -> new Runner(this, runner));
    }

    /**
     * Loads a self-hosted runner ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines-config/runners/{runner_uuid}}).
     *
     * @param runnerId the UUID of the runner, with its curly braces
     * @return the runner, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code runnerId} is {@code null}
     * @throws IllegalArgumentException if {@code runnerId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Runner> runner(final String runnerId) throws IOException {
        requireNotBlank(runnerId, "runnerId");
        return pipelinesApi()
                .getRepositoryRunner(workspace.slug(), id, runnerId)
                .map(found -> new Runner(this, found));
    }

    /**
     * Creates a self-hosted runner ({@code POST /repositories/{workspace}/{repo_slug}/pipelines-config/runners}). The
     * secret of its OAuth client is only in the result: store it from {@link Runner#oauthClient()}, as it cannot be
     * read again. Bitbucket refuses the call with HTTP 400 when a value is not valid or the limit of runners is
     * reached, so the call throws then.
     *
     * @param name the name
     * @param labels the labels; an empty collection is sent as an empty list
     * @return the runner as Bitbucket returned it
     * @throws NullPointerException if an argument or a label is {@code null}
     * @throws IllegalArgumentException if {@code name} or a label is blank
     * @throws IOException if the transport fails
     */
    public Runner createRunner(final String name, final Collection<String> labels) throws IOException {
        final BitbucketCreateRepositoryRunnerPayload payload = BitbucketCreateRepositoryRunnerPayloadBuilder.builder()
                .name(requireNotBlank(name, "name"))
                .labels(requireNotBlankElements(labels, "labels"))
                .build();
        return new Runner(this, pipelinesApi().createRepositoryRunner(workspace.slug(), id, payload));
    }

    /**
     * Lists the webhooks of the repository ({@code GET /repositories/{workspace}/{repo_slug}/hooks}). An entry without
     * a UUID is left out. The stream is lazy and can be used once.
     *
     * @return the webhooks
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Webhook> webhooks() throws IOException {
        return Internals.bitbucket(this).repositories().listRepositoryHooks(workspace.slug(), id).stream()
                .filter(webhook -> hasName(webhook.uuid()))
                .map(webhook -> new Webhook(this, webhook));
    }

    /**
     * Loads a webhook ({@code GET /repositories/{workspace}/{repo_slug}/hooks/{uid}}). Bitbucket refuses a text that is
     * no UUID, so the call throws then.
     *
     * @param webhookId the UUID of the webhook, with or without its curly braces
     * @return the webhook, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code webhookId} is {@code null}
     * @throws IllegalArgumentException if {@code webhookId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Webhook> webhook(final String webhookId) throws IOException {
        requireNotBlank(webhookId, "webhookId");
        return Internals.bitbucket(this)
                .repositories()
                .getRepositoryHook(workspace.slug(), id, webhookId)
                .map(found -> new Webhook(this, found));
    }

    /**
     * Creates an active webhook without a description and a secret ({@code POST
     * /repositories/{workspace}/{repo_slug}/hooks}). Bitbucket refuses a URL that has no scheme or is not publicly
     * routable, so the call throws then. Two webhooks can have the same URL and events. Bitbucket offers
     * {@code project:updated}, {@code repo:created}, {@code repo:deleted}, {@code repo:imported} and
     * {@code repo:transfer} only to a workspace, and refuses them here; the SDK does not check it.
     *
     * @param url the address the events are sent to
     * @param events the events to subscribe to; duplicates are dropped
     * @return the webhook as Bitbucket returned it
     * @throws NullPointerException if an argument or an event is {@code null}
     * @throws IllegalArgumentException if {@code url} is blank, or {@code events} is empty or includes
     *     {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}
     * @throws IOException if the transport fails
     */
    public Webhook createWebhook(final String url, final Collection<BitbucketWebhookSubscriptionEvent> events)
            throws IOException {
        return newWebhook(url, events).send();
    }

    /**
     * Starts a new webhook, for one with a description, a secret or without delivering yet. Nothing is sent until
     * {@link WebhookDraft#send()}. Bitbucket offers {@code project:updated}, {@code repo:created},
     * {@code repo:deleted}, {@code repo:imported} and {@code repo:transfer} only to a workspace, and refuses them here;
     * the SDK does not check it.
     *
     * @param url the address the events are sent to
     * @param events the events to subscribe to; duplicates are dropped
     * @return the draft
     * @throws NullPointerException if an argument or an event is {@code null}
     * @throws IllegalArgumentException if {@code url} is blank, or {@code events} is empty or includes
     *     {@link BitbucketWebhookSubscriptionEvent#UNRECOGNIZED}
     */
    public WebhookDraft newWebhook(final String url, final Collection<BitbucketWebhookSubscriptionEvent> events) {
        return Internals.newWebhookDraft(this, url, events);
    }

    /**
     * Lists the deployment environments ({@code GET /repositories/{workspace}/{repo_slug}/environments}). An entry
     * without a UUID is left out. The stream is lazy and can be used once.
     *
     * @return the environments
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Environment> environments() throws IOException {
        return deploymentsApi().listEnvironmentsForRepository(workspace.slug(), id).stream()
                .filter(environment -> hasName(environment.uuid()))
                .map(environment -> new Environment(this, environment));
    }

    /**
     * Loads a deployment environment ({@code GET
     * /repositories/{workspace}/{repo_slug}/environments/{environment_uuid}}).
     *
     * @param environmentId the UUID of the environment, with its curly braces
     * @return the environment, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code environmentId} is {@code null}
     * @throws IllegalArgumentException if {@code environmentId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Environment> environment(final String environmentId) throws IOException {
        requireNotBlank(environmentId, "environmentId");
        return deploymentsApi()
                .getEnvironmentForRepository(workspace.slug(), id, environmentId)
                .map(found -> new Environment(this, found));
    }

    /**
     * Creates a deployment environment ({@code POST /repositories/{workspace}/{repo_slug}/environments}). Bitbucket
     * needs a type: {@code Test}, {@code Staging} or {@code Production}. The text is sent as given. Bitbucket refuses a
     * name that is already in use, so the call throws then.
     *
     * @param name the name of the environment
     * @param type the name of the environment type
     * @return the environment as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public Environment createEnvironment(final String name, final String type) throws IOException {
        final BitbucketCreateEnvironmentPayload payload = BitbucketCreateEnvironmentPayloadBuilder.builder()
                .name(requireNotBlank(name, NAME))
                .environmentType(BitbucketDeploymentEnvironmentTypeBuilder.builder()
                        .name(requireNotBlank(type, "type"))
                        .build())
                .build();
        return new Environment(this, deploymentsApi().createEnvironment(workspace.slug(), id, payload));
    }

    /**
     * Lists the deploy keys ({@code GET /repositories/{workspace}/{repo_slug}/deploy-keys}). An entry without an id is
     * left out. The stream is lazy and can be used once.
     *
     * @return the deploy keys
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<DeployKey> deployKeys() throws IOException {
        return deploymentsApi().listRepositoryDeployKeys(workspace.slug(), id).stream()
                .filter(entry -> entry.id() != null)
                .map(entry -> new DeployKey(this, entry));
    }

    /**
     * Loads a deploy key ({@code GET /repositories/{workspace}/{repo_slug}/deploy-keys/{key_id}}).
     *
     * @param id the number of the key
     * @return the key, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<DeployKey> deployKey(final long id) throws IOException {
        return deploymentsApi()
                .getRepositoryDeployKey(workspace.slug(), this.id, String.valueOf(id))
                .map(found -> new DeployKey(this, found));
    }

    /**
     * Adds a deploy key ({@code POST /repositories/{workspace}/{repo_slug}/deploy-keys}).
     *
     * @param title the title, which Bitbucket calls the label
     * @param key the public key
     * @return the key as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public DeployKey addDeployKey(final String title, final String key) throws IOException {
        final BitbucketCreateRepositoryDeployKeyPayload payload =
                BitbucketCreateRepositoryDeployKeyPayloadBuilder.builder()
                        .label(requireNotBlank(title, "title"))
                        .key(requireNotBlank(key, "key"))
                        .build();
        return new DeployKey(this, deploymentsApi().createRepositoryDeployKey(workspace.slug(), id, payload));
    }

    /**
     * Lists the deployments of the repository ({@code GET /repositories/{workspace}/{repo_slug}/deployments}). An entry
     * without a UUID is left out. The stream is lazy and can be used once.
     *
     * @return the deployments
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Deployment> deployments() throws IOException {
        return deploymentsApi().listDeploymentsForRepository(workspace.slug(), id).stream()
                .filter(deployment -> hasName(deployment.uuid()))
                .map(deployment -> new Deployment(this, deployment));
    }

    /**
     * Loads a deployment ({@code GET /repositories/{workspace}/{repo_slug}/deployments/{deployment_uuid}}).
     *
     * @param deploymentId the UUID of the deployment, with its curly braces
     * @return the deployment, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code deploymentId} is {@code null}
     * @throws IllegalArgumentException if {@code deploymentId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Deployment> deployment(final String deploymentId) throws IOException {
        requireNotBlank(deploymentId, "deploymentId");
        return deploymentsApi()
                .getDeploymentForRepository(workspace.slug(), id, deploymentId)
                .map(found -> new Deployment(this, found));
    }

    /**
     * Lists the branches ({@code GET /repositories/{workspace}/{repo_slug}/refs/branches}). An entry without a name is
     * left out. The stream is lazy and can be used once.
     *
     * @return the branches
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Branch> branches() throws IOException {
        return loadedBranches(refs().listBranches(workspace.slug(), id).stream());
    }

    /**
     * Lists the branches that match a filter ({@code GET /repositories/{workspace}/{repo_slug}/refs/branches}). An
     * entry without a name is left out. The stream is lazy and can be used once.
     *
     * @param filter the query and the order
     * @return the matching branches
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Branch> branches(final BitbucketListBranchesFilter filter) throws IOException {
        return loadedBranches(refs().listBranches(workspace.slug(), id, requireNonNull(filter, FILTER)).stream());
    }

    /**
     * Loads a branch ({@code GET /repositories/{workspace}/{repo_slug}/refs/branches/{name}}). Bitbucket refuses a
     * private repository that the account has no access to, so the call throws then.
     *
     * @param name the name of the branch, without the {@code refs/heads/} prefix
     * @return the branch, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Branch> branch(final String name) throws IOException {
        return refs().getBranch(workspace.slug(), id, requireNotBlank(name, NAME))
                .map(found -> new Branch(this, found));
    }

    /**
     * Creates a branch ({@code POST /repositories/{workspace}/{repo_slug}/refs/branches}).
     *
     * @param name the name of the branch, without the {@code refs/heads/} prefix
     * @param target the commit the branch starts at: a hash, or a name that Bitbucket resolves, such as a branch name.
     *     It is sent as given; Bitbucket refuses a short hash that is ambiguous
     * @return the new branch
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     * @throws IOException if the transport fails
     */
    public Branch createBranch(final String name, final String target) throws IOException {
        final BitbucketCreateBranchPayload payload = BitbucketCreateBranchPayloadBuilder.builder()
                .name(requireNotBlank(name, NAME))
                .target(new BitbucketCreateBranchTarget(requireNotBlank(target, TARGET)))
                .build();
        return new Branch(this, refs().createBranch(workspace.slug(), id, payload));
    }

    /**
     * Lists the tags ({@code GET /repositories/{workspace}/{repo_slug}/refs/tags}). An entry without a name is left
     * out. The stream is lazy and can be used once.
     *
     * @return the tags
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Tag> tags() throws IOException {
        return loadedTags(refs().listTags(workspace.slug(), id).stream());
    }

    /**
     * Lists the tags that match a filter ({@code GET /repositories/{workspace}/{repo_slug}/refs/tags}). An entry
     * without a name is left out. The stream is lazy and can be used once.
     *
     * @param filter the query and the order
     * @return the matching tags
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Tag> tags(final BitbucketListTagsFilter filter) throws IOException {
        return loadedTags(refs().listTags(workspace.slug(), id, requireNonNull(filter, FILTER)).stream());
    }

    /**
     * Loads a tag ({@code GET /repositories/{workspace}/{repo_slug}/refs/tags/{name}}). Bitbucket refuses a private
     * repository that the account has no access to, so the call throws then.
     *
     * @param name the name of the tag, without the {@code refs/tags/} prefix
     * @return the tag, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Tag> tag(final String name) throws IOException {
        return refs().getTag(workspace.slug(), id, requireNotBlank(name, NAME)).map(found -> new Tag(this, found));
    }

    /**
     * Creates an annotated tag with Bitbucket's default message ({@code POST
     * /repositories/{workspace}/{repo_slug}/refs/tags}).
     *
     * @param name the name of the tag, without the {@code refs/tags/} prefix
     * @param target the hash of the commit, at least seven lowercase hexadecimal digits and not a branch name;
     *     Bitbucket refuses a short hash that is ambiguous
     * @return the new tag
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank, or {@code target} has no run of at least seven
     *     lowercase hexadecimal digits
     * @throws IOException if the transport fails
     */
    public Tag createTag(final String name, final String target) throws IOException {
        return postTag(tagPayload(name, target).build());
    }

    /**
     * Creates an annotated tag with a message ({@code POST /repositories/{workspace}/{repo_slug}/refs/tags}). Bitbucket
     * replaces an empty message with its default one.
     *
     * @param name the name of the tag, without the {@code refs/tags/} prefix
     * @param target the hash of the commit, at least seven lowercase hexadecimal digits and not a branch name;
     *     Bitbucket refuses a short hash that is ambiguous
     * @param message the message of the tag
     * @return the new tag
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code name} or {@code target} is blank, or {@code target} has no run of at
     *     least seven lowercase hexadecimal digits
     * @throws IOException if the transport fails
     */
    public Tag createTag(final String name, final String target, final String message) throws IOException {
        return postTag(tagPayload(name, target)
                .message(requireNonNull(message, "message"))
                .build());
    }

    /**
     * Lists the commits of all branches and tags ({@code GET /repositories/{workspace}/{repo_slug}/commits}). An entry
     * without a hash is left out. The stream is lazy and can be used once.
     *
     * @return the commits, newest first
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Commit> commits() throws IOException {
        return loadedCommits(commitsApi().listCommits(workspace.slug(), id).stream());
    }

    /**
     * Lists the commits that match a filter ({@code GET /repositories/{workspace}/{repo_slug}/commits}). An entry
     * without a hash is left out. The stream is lazy and can be used once.
     *
     * @param filter the refs to include and to exclude, and the path
     * @return the matching commits, newest first
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Commit> commits(final BitbucketListCommitsFilter filter) throws IOException {
        return loadedCommits(commitsApi().listCommits(workspace.slug(), id, requireNonNull(filter, FILTER)).stream());
    }

    /**
     * Lists the commits that are reachable from a revision ({@code GET
     * /repositories/{workspace}/{repo_slug}/commits/{revision}}). An entry without a hash is left out. A revision that
     * does not exist makes the call throw. The stream is lazy and can be used once.
     *
     * @param revision a branch name, a tag name or a commit hash
     * @return the commits, newest first
     * @throws NullPointerException if {@code revision} is {@code null}
     * @throws IllegalArgumentException if {@code revision} is blank
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Commit> commitsOf(final String revision) throws IOException {
        return loadedCommits(
                commitsApi()
                        .listCommitsForRevision(workspace.slug(), id, requireNotBlank(revision, "revision"))
                        .stream());
    }

    /**
     * Loads a commit ({@code GET /repositories/{workspace}/{repo_slug}/commit/{commit}}).
     *
     * @param hash the commit hash
     * @return the commit, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code hash} is {@code null}
     * @throws IllegalArgumentException if {@code hash} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Commit> commit(final String hash) throws IOException {
        return commitsApi()
                .getCommit(workspace.slug(), id, requireNotBlank(hash, "hash"))
                .map(found -> new Commit(this, found));
    }

    /**
     * Lists the files and directories at the root of the default branch ({@code GET
     * /repositories/{workspace}/{repo_slug}/src}). Subdirectories are not walked. An entry without a path is left out.
     * The stream is lazy and can be used once.
     *
     * @return the entries of the root directory
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<SourceFile> files() throws IOException {
        return loadedFiles(null, source().listRootDirectoryOfMainBranch(workspace.slug(), id).stream());
    }

    /**
     * Lists the files and directories at the root of a branch, tag or commit ({@code GET
     * /repositories/{workspace}/{repo_slug}/src/{commit}/}). Subdirectories are not walked. An entry without a path is
     * left out. A ref that does not exist makes the call throw. The stream is lazy and can be used once.
     *
     * @param ref a branch name, a tag name or a commit hash; for a name with a slash one more request finds its commit
     *     first
     * @return the entries of the root directory
     * @throws NullPointerException if {@code ref} is {@code null}
     * @throws IllegalArgumentException if {@code ref} is blank
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<SourceFile> files(final String ref) throws IOException {
        final String revision = revisionOf(requireNotBlank(ref, REF));
        return loadedFiles(revision, source().listDirectoryContents(workspace.slug(), id, revision).stream());
    }

    /**
     * Lists the files and directories in a directory at a branch, tag or commit ({@code GET
     * /repositories/{workspace}/{repo_slug}/src/{commit}/{path}}). Subdirectories are not walked. An entry without a
     * path is left out. A ref or a directory that does not exist makes the call throw. The path must name a directory,
     * because for a file Bitbucket answers with its content instead of a listing. The stream is lazy and can be used
     * once.
     *
     * @param directory the path of the directory from the root of the repository
     * @param ref a branch name, a tag name or a commit hash; for a name with a slash one more request finds its commit
     *     first
     * @return the entries of the directory
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank, or the path has a {@code .}, {@code ..}, blank or empty
     *     segment or is only slashes; {@link #files(String)} lists the root directory
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<SourceFile> files(final String directory, final String ref) throws IOException {
        requireNotBlank(directory, "directory");
        final String revision = revisionOf(requireNotBlank(ref, REF));
        return loadedFiles(
                revision, source().listDirectoryContents(workspace.slug(), id, revision, directory).stream());
    }

    /**
     * Writes the content of a file at a branch, tag or commit to a stream ({@code GET
     * /repositories/{workspace}/{repo_slug}/src/{commit}/{path}}). The stream is not closed. A file that does not exist
     * makes the call throw. For a directory Bitbucket answers with its listing, which is then what is written.
     *
     * @param path the path of the file from the root of the repository
     * @param ref a branch name, a tag name or a commit hash; for a name with a slash one more request finds its commit
     *     first
     * @param out the stream to write the content to
     * @return the number of bytes written
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code path} or {@code ref} is blank, or the path has a {@code .},
     *     {@code ..}, blank or empty segment or is only slashes; {@link #files(String)} lists the root directory
     * @throws IOException if the transport fails
     */
    public long downloadFile(final String path, final String ref, final OutputStream out) throws IOException {
        requireNotBlank(path, "path");
        requireNotBlank(ref, REF);
        requireNonNull(out, "out");
        return source().getRawContent(workspace.slug(), id, revisionOf(ref), path, out);
    }

    /**
     * Starts a commit that writes or deletes files on a branch. Nothing is sent until {@link CommitDraft#send()}, which
     * creates the branch when it does not exist.
     *
     * @param branch the branch of the new commit
     * @param message the commit message
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code branch} or {@code message} is blank
     */
    public CommitDraft newCommit(final String branch, final String message) {
        return Internals.newCommitDraft(this, branch, message);
    }

    /**
     * Compares two refs, like {@code compare(base, head)}: the range shows what the source adds to the destination. The
     * order is that of {@code git diff destination...source}. No request is made.
     *
     * @param destination the branch, tag or commit to compare with
     * @param source the branch, tag or commit whose changes are shown
     * @return the range
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code destination} or {@code source} is blank
     */
    public CommitRange compare(final String destination, final String source) {
        return Internals.commitRange(this, source, destination);
    }

    /**
     * Loads a pull request into this repository ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}). Bitbucket refuses an unauthenticated
     * request for a private repository, so the call throws then.
     *
     * @param id the id of the pull request
     * @return the pull request, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<PullRequest> pullRequest(final long id) throws IOException {
        return pullRequestsApi()
                .getPullRequest(workspace.slug(), this.id, id)
                .map(found -> new PullRequest(this, found));
    }

    /**
     * Lists the open pull requests into this repository ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests}), and loads each with one more request ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}) as the stream reaches it. See
     * {@link #pullRequests(BitbucketListRepositoryPullRequestsFilter)}, which can also list the others. The stream is
     * lazy and can be used once.
     *
     * @return the open pull requests
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequest> pullRequests() throws IOException {
        return pullRequests(BitbucketListRepositoryPullRequestsFilter.empty());
    }

    /**
     * Lists the pull requests into this repository that match a filter ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests}). Bitbucket's list leaves out the reviewers and the
     * participants, so every listed pull request is loaded with one more request ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}) as the stream reaches it; a {@code limit}
     * on the stream bounds the cost. Each belongs to the repository Bitbucket names as its destination, or to this one
     * when it names none. A transport failure during iteration is an {@link java.io.UncheckedIOException}, and a listed
     * pull request that is gone before it is loaded, or has no id, is left out. The stream is lazy and can be used
     * once.
     *
     * @param filter the states, the query and the order; without a state Bitbucket lists only open pull requests
     * @return the matching pull requests
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequest> pullRequests(final BitbucketListRepositoryPullRequestsFilter filter) throws IOException {
        return ListedPullRequests.load(
                pullRequestsApi()
                        .listRepositoryPullRequests(workspace.slug(), id, requireNonNull(filter, FILTER))
                        .stream(),
                summary -> Optional.of(Handles.repositoryOr(this, summary)));
    }

    /**
     * Starts a new pull request into this repository. Nothing is sent until {@link PullRequestDraft#send()}.
     *
     * @param title the title
     * @param sourceBranch the name of the branch to merge; it is in this repository unless
     *     {@link PullRequestDraft#sourceRepository(String)} names another one
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if an argument is blank
     */
    public PullRequestDraft newPullRequest(final String title, final String sourceBranch) {
        return Internals.newPullRequestDraft(this, title, sourceBranch);
    }

    /**
     * Lists the comments, updates, approvals and change requests of all pull requests into this repository ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/activity}). The stream is lazy and can be used once.
     *
     * @return the entries of the activity log
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketPullRequestActivity> pullRequestActivity() throws IOException {
        return pullRequestsApi().listRepositoryPullRequestActivityLog(workspace.slug(), id).stream();
    }

    /**
     * Lists what was granted to users on the repository directly ({@code GET
     * /repositories/{workspace}/{repo_slug}/permissions-config/users}). What a user has through a group or another way
     * is not listed here; {@link #effectivePermissions()} gives it. An entry without a user with an id is left out. The
     * stream is lazy and can be used once.
     *
     * @return the permissions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryUserPermission> userPermissions() throws IOException {
        return repositories().listExplicitUserPermissionsForRepository(workspace.slug(), id).stream()
                .filter(entry -> Handles.user(workspace.sdk(), entry.user()).isPresent())
                .map(entry -> new RepositoryUserPermission(this, entry));
    }

    /**
     * Loads what was granted to a user on the repository directly ({@code GET
     * /repositories/{workspace}/{repo_slug}/permissions-config/users/{selected_user_id}}). Bitbucket can also answer
     * with a permission of {@code NONE}. Bitbucket allows the call only with admin permission on the repository.
     *
     * @param userId the UUID of the user, with its curly braces, or the account id
     * @return the permission, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code userId} is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<RepositoryUserPermission> userPermission(final String userId) throws IOException {
        requireNotBlank(userId, USER_ID);
        return repositories()
                .getExplicitUserPermissionForRepository(workspace.slug(), id, userId)
                .map(found -> new RepositoryUserPermission(this, found));
    }

    /**
     * Grants a user a permission on the repository ({@code PUT
     * /repositories/{workspace}/{repo_slug}/permissions-config/users/{selected_user_id}}), which replaces the
     * permission the user was granted directly before. The user must be a member of the workspace and cannot be its
     * owner. Bitbucket allows the call only with admin permission on the repository. Bitbucket documents that the call
     * works only with app passwords.
     *
     * @param userId the UUID of the user, with its curly braces, or the account id
     * @param permission the level
     * @return the permission as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code userId} is blank
     * @throws IOException if the transport fails
     */
    public RepositoryUserPermission grantUserPermission(
            final String userId, final BitbucketUpdateExplicitGroupPermissionForRepositoryPermission permission)
            throws IOException {
        requireNotBlank(userId, USER_ID);
        final BitbucketUpdateExplicitUserPermissionForRepositoryPayload payload =
                new BitbucketUpdateExplicitUserPermissionForRepositoryPayload(requireNonNull(permission, PERMISSION));
        return new RepositoryUserPermission(
                this, repositories().updateExplicitUserPermissionForRepository(workspace.slug(), id, userId, payload));
    }

    /**
     * Lists what was granted to groups on the repository directly ({@code GET
     * /repositories/{workspace}/{repo_slug}/permissions-config/groups}). An entry without the slug of a group is left
     * out. The stream is lazy and can be used once.
     *
     * @return the permissions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryGroupPermission> groupPermissions() throws IOException {
        return repositories().listExplicitGroupPermissionsForRepository(workspace.slug(), id).stream()
                .filter(entry -> Handles.groupSlug(entry.group()).isPresent())
                .map(entry -> new RepositoryGroupPermission(this, entry));
    }

    /**
     * Loads what was granted to a group on the repository directly ({@code GET
     * /repositories/{workspace}/{repo_slug}/permissions-config/groups/{group_slug}}). Bitbucket can also answer with a
     * permission of {@code NONE}. Bitbucket allows the call only with admin permission on the repository. Some
     * workspaces take only the UUID of the group, with its curly braces, and answer HTTP 400 to anything else, so the
     * call throws then.
     *
     * @param groupSlug the slug of the group, as Bitbucket gives it, which can be a UUID
     * @return the permission, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code groupSlug} is {@code null}
     * @throws IllegalArgumentException if {@code groupSlug} is blank
     * @throws IOException if the transport fails
     */
    public Optional<RepositoryGroupPermission> groupPermission(final String groupSlug) throws IOException {
        requireNotBlank(groupSlug, GROUP_SLUG);
        return repositories()
                .getExplicitGroupPermissionForRepository(workspace.slug(), id, groupSlug)
                .map(found -> Internals.REPOSITORY_GROUP_PERMISSIONS.create(this, found, groupSlug));
    }

    /**
     * Grants a group a permission on the repository ({@code PUT
     * /repositories/{workspace}/{repo_slug}/permissions-config/groups/{group_slug}}), which replaces the permission the
     * group was granted directly before. Some workspaces take only the UUID of the group, with its curly braces, and
     * answer HTTP 400 to anything else, so the call throws then. Bitbucket allows the call only with admin permission
     * on the repository. Bitbucket documents that the call works only with app passwords.
     *
     * @param groupSlug the slug of the group, as Bitbucket gives it, which can be a UUID
     * @param permission the level
     * @return the permission as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code groupSlug} is blank
     * @throws IOException if the transport fails
     */
    public RepositoryGroupPermission grantGroupPermission(
            final String groupSlug, final BitbucketUpdateExplicitGroupPermissionForRepositoryPermission permission)
            throws IOException {
        requireNotBlank(groupSlug, GROUP_SLUG);
        final BitbucketUpdateExplicitGroupPermissionForRepositoryPayload payload =
                new BitbucketUpdateExplicitGroupPermissionForRepositoryPayload(requireNonNull(permission, PERMISSION));
        return Internals.REPOSITORY_GROUP_PERMISSIONS.create(
                this,
                repositories().updateExplicitGroupPermissionForRepository(workspace.slug(), id, groupSlug, payload),
                groupSlug);
    }

    /**
     * Lists what users have on the repository through any way, the highest level of each ({@code GET
     * /workspaces/{workspace}/permissions/repositories/{repo_slug}}). Bitbucket does not say whether a level was
     * granted directly or through a group, and allows the call only with admin permission on the repository. The stream
     * is lazy and can be used once.
     *
     * @return the permissions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryPermission> effectivePermissions() throws IOException {
        return permissionsOfUsers(workspacesApi().listRepositoryPermissionsForWorkspace(workspace.slug(), id).stream());
    }

    /**
     * Lists what users have on the repository through any way, selected and ordered by a filter ({@code GET
     * /workspaces/{workspace}/permissions/repositories/{repo_slug}}). Bitbucket allows the call only with admin
     * permission on the repository. The stream is lazy and can be used once.
     *
     * @param filter the query and the order
     * @return the permissions
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<RepositoryPermission> effectivePermissions(
            final BitbucketListRepositoryPermissionsForWorkspaceFilter filter) throws IOException {
        requireNonNull(filter, FILTER);
        return permissionsOfUsers(
                workspacesApi().listRepositoryPermissionsForWorkspace(workspace.slug(), id, filter).stream());
    }

    /**
     * Loads which settings the repository inherits from its project ({@code GET
     * /repositories/{workspace}/{repo_slug}/override-settings}): the default merge strategy and the branching model. A
     * flag that is {@code true} means that the repository inherits the project's setting, {@code false} that the
     * repository's own setting applies, and {@code null} that Bitbucket did not say.
     *
     * @return the flags, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<BitbucketRepositoryInheritanceState> settingsInheritance() throws IOException {
        return repositories().getRepositorySettingsInheritance(workspace.slug(), id);
    }

    /**
     * Changes which settings the repository inherits from its project ({@code PUT
     * /repositories/{workspace}/{repo_slug}/override-settings}). A flag set to {@code true} makes the project's setting
     * apply in place of the repository's own. A change of the repository's branching model sets the flag of the
     * branching model to {@code false}.
     *
     * @param settings the flags to set; a flag that is not set is not sent and keeps its value. Bitbucket answers HTTP
     *     400 to settings without any flag, so the call throws then
     * @throws NullPointerException if {@code settings} is {@code null}
     * @throws IOException if the transport fails
     */
    public void updateSettingsInheritance(final BitbucketUpdateRepositorySettingsInheritancePayload settings)
            throws IOException {
        repositories().updateRepositorySettingsInheritance(workspace.slug(), id, requireNonNull(settings, "settings"));
    }

    static Repository loaded(final Workspace workspace, final BitbucketRepository response) {
        final Workspace owner = Handles.workspaceSlug(response.fullName())
                .map(slug -> sameOr(workspace, slug))
                .orElse(workspace);
        final String id = Optional.ofNullable(response.uuid())
                .filter(uuid -> !uuid.isBlank())
                .or(() -> Handles.repositorySlug(response.fullName()))
                .orElseThrow(() -> new IllegalArgumentException("response has no id"));
        return new Repository(owner, id, response);
    }

    static Optional<Repository> listed(final Workspace workspace, final BitbucketRepository entry) {
        return Handles.repository(workspace.sdk(), entry).map(named -> loaded(workspace, entry));
    }

    Repository apply(final BitbucketUpdateRepositoryPayload payload) throws IOException {
        return loaded(workspace, repositories().updateRepository(workspace.slug(), id, payload));
    }

    private static Workspace sameOr(final Workspace workspace, final String slug) {
        return workspace.slug().equals(slug) ? workspace : workspace.sdk().workspace(slug);
    }

    private Tag postTag(final BitbucketCreateTagPayload payload) throws IOException {
        return new Tag(this, refs().createTag(workspace.slug(), id, payload));
    }

    private Stream<Pipeline> loadedPipelines(final Stream<BitbucketPipeline> listed) {
        return listed.filter(pipeline -> hasName(pipeline.uuid())).map(pipeline -> new Pipeline(this, pipeline));
    }

    private Stream<Branch> loadedBranches(final Stream<BitbucketBranch> listed) {
        return listed.filter(branch -> hasName(branch.name())).map(branch -> new Branch(this, branch));
    }

    private Stream<Tag> loadedTags(final Stream<BitbucketTag> listed) {
        return listed.filter(tag -> hasName(tag.name())).map(tag -> new Tag(this, tag));
    }

    private Stream<Commit> loadedCommits(final Stream<BitbucketCommit> listed) {
        return listed.filter(commit -> commit.hash() != null).map(commit -> new Commit(this, commit));
    }

    // Bitbucket finds no file at a ref whose name has a slash, but it finds the commits of that ref.
    private String revisionOf(final String ref) throws IOException {
        return ref.contains("/") ? commitsOf(ref).findFirst().map(Commit::sha).orElse(ref) : ref;
    }

    private Stream<SourceFile> loadedFiles(final @Nullable String ref, final Stream<BitbucketTreeEntry> listed) {
        return listed.filter(entry -> hasName(entry.path())).map(entry -> new SourceFile(this, ref, entry));
    }

    private BitbucketBranchRestrictionsApi branchRestrictionsApi() {
        return Internals.bitbucket(this).branchRestrictions();
    }

    private Stream<BranchRestriction> restrictions(final Stream<BitbucketBranchRestriction> entries) {
        return entries.filter(entry -> entry.id() != null).map(entry -> new BranchRestriction(this, entry));
    }

    private Stream<MergeQueue> loadedMergeQueues(final Stream<BitbucketMergeQueue> listed) {
        return listed.filter(queue -> hasName(queue.uuid())).map(queue -> new MergeQueue(this, queue));
    }

    private BitbucketBranchingModelApi branchingModelApi() {
        return Internals.bitbucket(this).branchingModel();
    }

    private BitbucketMergeQueuesApi mergeQueuesApi() {
        return Internals.bitbucket(this).mergeQueues();
    }

    private static boolean hasName(final @Nullable String name) {
        return name != null && !name.isBlank();
    }

    private static BitbucketCreateTagPayloadBuilder tagPayload(final String name, final String target) {
        return BitbucketCreateTagPayloadBuilder.builder()
                .name(requireNotBlank(name, NAME))
                .target(BitbucketCommitBuilder.builder()
                        .hash(requireNotBlank(target, TARGET))
                        .build());
    }

    private Stream<RepositoryPermission> permissionsOfUsers(final Stream<BitbucketRepositoryPermission> listed) {
        return listed.map(entry -> new RepositoryPermission(workspace, entry));
    }

    private BitbucketWorkspacesApi workspacesApi() {
        return workspace.sdk().bitbucket().workspaces();
    }

    private BitbucketRepositoriesApi repositories() {
        return workspace.sdk().bitbucket().repositories();
    }

    private BitbucketPullRequestsApi pullRequestsApi() {
        return workspace.sdk().bitbucket().pullRequests();
    }

    private BitbucketRefsApi refs() {
        return workspace.sdk().bitbucket().refs();
    }

    private BitbucketCommitsApi commitsApi() {
        return workspace.sdk().bitbucket().commits();
    }

    private BitbucketSourceApi source() {
        return workspace.sdk().bitbucket().source();
    }

    private BitbucketDownloadsApi downloads() {
        return workspace.sdk().bitbucket().downloads();
    }

    private BitbucketDeploymentsApi deploymentsApi() {
        return workspace.sdk().bitbucket().deployments();
    }

    private BitbucketPipelinesApi pipelinesApi() {
        return workspace.sdk().bitbucket().pipelines();
    }

    private Variable postVariable(final BitbucketCreateRepositoryPipelineVariablePayload payload) throws IOException {
        return new Variable(this, pipelinesApi().createRepositoryPipelineVariable(workspace.slug(), id, payload));
    }

    private static BitbucketCreateRepositoryPipelineVariablePayloadBuilder variablePayload(
            final String key, final String value) {
        return BitbucketCreateRepositoryPipelineVariablePayloadBuilder.builder()
                .key(requireNotBlank(key, "key"))
                .value(requireNonNull(value, "value"));
    }
}
