package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineScheduleDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineSettings;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CommitDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CommitRange;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Environment;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.ProjectGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members.RepositoryGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.BranchRestrictionDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.BranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhookDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WorkspaceWebhookDraft;
import java.lang.invoke.MethodHandles;
import java.util.Collection;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * Gives the object packages of the SDK access to the wrapped {@link Bitbucket} client, and lets them create handles,
 * without exposing any of it in the public API. This package is not exported by the module, so applications cannot name
 * it. {@link BitbucketSdk} registers its access when its class is initialized, which always happens before an instance
 * exists. {@link Workspace} and {@link User} register how to reach their SDK the same way. {@link User},
 * {@link Commit}, {@link CommitDraft}, {@link ReportDraft}, {@link CommitRange}, {@link PullRequestDraft},
 * {@link PipelineDraft}, {@link PipelineScheduleDraft}, {@link PipelineSettings}, {@link Environment},
 * {@link BranchingModel} and {@link SnippetDraft} register their factories the same way, as do the classes behind each
 * {@link GroupPermissions}, and the method that uses a factory initializes its class first, because no instance exists
 * yet when the factory is needed. Only the first registration of each access or factory counts, so code that registers
 * later cannot redirect the objects. The package is hidden only when the module runs on the module path; on the
 * classpath the accessors are public, so the encapsulation is a convention and not a security boundary, and code in the
 * same JVM is trusted.
 */
public final class Internals {

    /** Creates the group permissions of a repository from the answers to lookups and grants. */
    public static final GroupPermissions<Repository, BitbucketRepositoryGroupPermission, RepositoryGroupPermission>
            REPOSITORY_GROUP_PERMISSIONS = new GroupPermissions<>(RepositoryGroupPermission.class);
    /** Creates the group permissions of a project from the answers to lookups and grants. */
    public static final GroupPermissions<Project, BitbucketProjectGroupPermission, ProjectGroupPermission>
            PROJECT_GROUP_PERMISSIONS = new GroupPermissions<>(ProjectGroupPermission.class);

    private static final AtomicReference<@Nullable BiFunction<Workspace, String, SnippetDraft>> SNIPPET_DRAFTS =
            new AtomicReference<>();

    private static final AtomicReference<@Nullable WebhookDraftFactory<Repository, WebhookDraft>> WEBHOOK_DRAFTS =
            new AtomicReference<>();
    private static final AtomicReference<@Nullable WebhookDraftFactory<Workspace, WorkspaceWebhookDraft>>
            WORKSPACE_WEBHOOK_DRAFTS = new AtomicReference<>();

    private static final AtomicReference<
                    @Nullable BiFunction<Repository, BitbucketEffectiveRepoBranchingModel, BranchingModel>>
            EFFECTIVE_BRANCHING_MODELS = new AtomicReference<>();

    private static final AtomicReference<@Nullable Function<BitbucketSdk, Bitbucket>> SDK_ACCESS =
            new AtomicReference<>();
    private static final AtomicReference<@Nullable Function<Workspace, BitbucketSdk>> WORKSPACE_ACCESS =
            new AtomicReference<>();
    private static final AtomicReference<@Nullable Function<User, BitbucketSdk>> USER_ACCESS = new AtomicReference<>();
    private static final AtomicReference<@Nullable UserFactory> USERS = new AtomicReference<>();

    private static final AtomicReference<@Nullable BiFunction<Repository, String, Commit>> COMMITS =
            new AtomicReference<>();

    private static final AtomicReference<@Nullable BranchRestrictionDraftFactory> BRANCH_RESTRICTION_DRAFTS =
            new AtomicReference<>();

    private static final AtomicReference<@Nullable CommitDraftFactory> COMMIT_DRAFTS = new AtomicReference<>();
    private static final AtomicReference<@Nullable ReportDraftFactory> REPORT_DRAFTS = new AtomicReference<>();
    private static final AtomicReference<@Nullable CommitRangeFactory> COMMIT_RANGES = new AtomicReference<>();

    private static final AtomicReference<@Nullable PullRequestDraftFactory> PULL_REQUEST_DRAFTS =
            new AtomicReference<>();

    private static final AtomicReference<@Nullable BiFunction<Repository, BitbucketPipelineTarget, PipelineDraft>>
            PIPELINE_DRAFTS = new AtomicReference<>();

    private static final AtomicReference<@Nullable PipelineScheduleDraftFactory> PIPELINE_SCHEDULE_DRAFTS =
            new AtomicReference<>();

    private static final AtomicReference<@Nullable Function<Repository, PipelineSettings>> PIPELINE_SETTINGS =
            new AtomicReference<>();

    private static final AtomicReference<@Nullable BiFunction<Repository, String, Environment>> ENVIRONMENTS =
            new AtomicReference<>();

    private Internals() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Registers how to reach the client of an SDK. Called by {@link BitbucketSdk} when it is initialized. Only the
     * first registration counts, so code that calls this later cannot redirect the objects to another client.
     *
     * @param access the function that returns the client of an SDK
     */
    public static void registerSdkAccess(final Function<BitbucketSdk, Bitbucket> access) {
        SDK_ACCESS.compareAndSet(null, access);
    }

    /**
     * Returns the client behind an SDK.
     *
     * @param sdk the SDK
     * @return the wrapped client
     * @throws NullPointerException if the SDK access was never registered
     */
    public static Bitbucket bitbucket(final BitbucketSdk sdk) {
        return requireNonNull(SDK_ACCESS.get(), "sdkAccess").apply(sdk);
    }

    /**
     * Returns the client behind the SDK of a repository. No request is made.
     *
     * @param repository the repository
     * @return the wrapped client
     * @throws NullPointerException if {@code repository} is {@code null}
     */
    public static Bitbucket bitbucket(final Repository repository) {
        return bitbucket(sdk(repository));
    }

    /**
     * Returns the client behind the SDK of a user. No request is made.
     *
     * @param user the user
     * @return the wrapped client
     * @throws NullPointerException if the user access was never registered
     */
    public static Bitbucket bitbucket(final User user) {
        return bitbucket(requireNonNull(USER_ACCESS.get(), "userAccess").apply(user));
    }

    /**
     * Registers how to reach the SDK of a workspace. Called by {@link Workspace} when it is initialized. Only the first
     * registration counts, so code that calls this later cannot redirect the objects to another SDK.
     *
     * @param access the function that returns the SDK of a workspace
     */
    public static void registerWorkspaceAccess(final Function<Workspace, BitbucketSdk> access) {
        WORKSPACE_ACCESS.compareAndSet(null, access);
    }

    /**
     * Returns the SDK a workspace was made by. No request is made.
     *
     * @param workspace the workspace
     * @return the SDK
     * @throws NullPointerException if the workspace access was never registered
     */
    public static BitbucketSdk sdk(final Workspace workspace) {
        return requireNonNull(WORKSPACE_ACCESS.get(), "workspaceAccess").apply(workspace);
    }

    /**
     * Returns the SDK a repository was made by. No request is made.
     *
     * @param repository the repository
     * @return the SDK
     * @throws NullPointerException if {@code repository} is {@code null}
     */
    public static BitbucketSdk sdk(final Repository repository) {
        return sdk(requireNonNull(repository, "repository").workspace());
    }

    /**
     * Registers how to reach the SDK of a user. Called by {@link User} when it is initialized. Only the first
     * registration counts, so code that calls this later cannot redirect the objects to another SDK.
     *
     * @param access the function that returns the SDK of a user
     */
    public static void registerUserAccess(final Function<User, BitbucketSdk> access) {
        USER_ACCESS.compareAndSet(null, access);
    }

    /**
     * Registers how to create a user handle. Called by {@link User} when it is initialized. Only the first registration
     * counts.
     *
     * @param factory the factory of user handles
     */
    public static void registerUserFactory(final UserFactory factory) {
        USERS.compareAndSet(null, factory);
    }

    /**
     * Creates a handle of a user: it holds the id and the names it is given, and loads nothing until one of its methods
     * asks Bitbucket. No request is made.
     *
     * @param sdk the SDK that makes the calls
     * @param id the UUID of the user, or its account id
     * @param displayName the display name, or {@code null} when it is not known
     * @param nickname the nickname, or {@code null} when it is not known
     * @return the handle
     * @throws NullPointerException if {@code sdk} or {@code id} is {@code null}
     * @throws IllegalArgumentException if {@code id} is blank
     */
    public static User userHandle(
            final BitbucketSdk sdk,
            final String id,
            final @Nullable String displayName,
            final @Nullable String nickname) {
        initialize(User.class);
        return requireNonNull(USERS.get(), "userFactory").create(sdk, id, displayName, nickname);
    }

    /**
     * Registers how to create a commit handle. Called by {@link Commit} when it is initialized. Only the first
     * registration counts.
     *
     * @param factory the function that returns a handle of the commit with a hash in a repository
     */
    public static void registerCommitFactory(final BiFunction<Repository, String, Commit> factory) {
        COMMITS.compareAndSet(null, factory);
    }

    /**
     * Creates a handle of a commit: it holds the repository and the hash only, and loads nothing until one of its
     * methods asks Bitbucket. No request is made.
     *
     * @param repository the repository the commit belongs to
     * @param hash the commit hash
     * @return the handle
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code hash} is blank
     */
    public static Commit commitHandle(final Repository repository, final String hash) {
        initialize(Commit.class);
        return requireNonNull(COMMITS.get(), "commitFactory").apply(repository, hash);
    }

    /**
     * Registers how to create a commit draft. Called by {@link CommitDraft} when it is initialized. Only the first
     * registration counts.
     *
     * @param factory the factory of commit drafts
     */
    public static void registerCommitDraftFactory(final CommitDraftFactory factory) {
        COMMIT_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Creates a draft of a commit on a branch. No request is made.
     *
     * @param repository the repository to commit to
     * @param branch the branch of the new commit
     * @param message the commit message
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code branch} or {@code message} is blank
     */
    public static CommitDraft newCommitDraft(final Repository repository, final String branch, final String message) {
        initialize(CommitDraft.class);
        return requireNonNull(COMMIT_DRAFTS.get(), "commitDraftFactory").create(repository, branch, message);
    }

    /**
     * Registers how to create a report draft. Called by {@link ReportDraft} when it is initialized. Only the first
     * registration counts.
     *
     * @param factory the factory of report drafts
     */
    public static void registerReportDraftFactory(final ReportDraftFactory factory) {
        REPORT_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Creates a draft of a report on a commit. No request is made.
     *
     * @param commit the commit the report is on
     * @param reportId the id of the report
     * @param title the title
     * @param details the description of what the report found
     * @param type what the report is about
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code reportId}, {@code title} or {@code details} is blank, or
     *     {@code reportId} holds {@code /}, {@code %} or {@code \}
     */
    public static ReportDraft newReportDraft(
            final Commit commit,
            final String reportId,
            final String title,
            final String details,
            final BitbucketReportType type) {
        initialize(ReportDraft.class);
        return requireNonNull(REPORT_DRAFTS.get(), "reportDraftFactory").create(commit, reportId, title, details, type);
    }

    /**
     * Registers how to create a commit range. Called by {@link CommitRange} when it is initialized. Only the first
     * registration counts.
     *
     * @param factory the factory of commit ranges
     */
    public static void registerCommitRangeFactory(final CommitRangeFactory factory) {
        COMMIT_RANGES.compareAndSet(null, factory);
    }

    /**
     * Creates a comparison of two refs of a repository. No request is made.
     *
     * @param repository the repository of the refs
     * @param source the ref whose changes are shown
     * @param destination the ref the source is compared with
     * @return the range
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code source} or {@code destination} is blank
     */
    public static CommitRange commitRange(final Repository repository, final String source, final String destination) {
        initialize(CommitRange.class);
        return requireNonNull(COMMIT_RANGES.get(), "commitRangeFactory").create(repository, source, destination);
    }

    /**
     * Registers how to create a pull request draft. Called by {@link PullRequestDraft} when it is initialized. Only the
     * first registration counts.
     *
     * @param factory the factory of pull request drafts
     */
    public static void registerPullRequestDraftFactory(final PullRequestDraftFactory factory) {
        PULL_REQUEST_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Creates a draft of a pull request into a repository. No request is made.
     *
     * @param repository the repository to merge into
     * @param title the title
     * @param sourceBranch the branch to merge
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code title} or {@code sourceBranch} is blank
     */
    public static PullRequestDraft newPullRequestDraft(
            final Repository repository, final String title, final String sourceBranch) {
        initialize(PullRequestDraft.class);
        return requireNonNull(PULL_REQUEST_DRAFTS.get(), "pullRequestDraftFactory")
                .create(repository, title, sourceBranch);
    }

    /**
     * Registers how to create a pipeline draft. Called by {@link PipelineDraft} when it is initialized. Only the first
     * registration counts.
     *
     * @param factory the function that returns a draft of a pipeline of a repository that runs a target
     */
    public static void registerPipelineDraftFactory(
            final BiFunction<Repository, BitbucketPipelineTarget, PipelineDraft> factory) {
        PIPELINE_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Creates a draft of a pipeline of a repository. No request is made.
     *
     * @param repository the repository the pipeline belongs to
     * @param target what the pipeline runs, as far as the draft is started with it
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     */
    public static PipelineDraft newPipelineDraft(final Repository repository, final BitbucketPipelineTarget target) {
        initialize(PipelineDraft.class);
        return requireNonNull(PIPELINE_DRAFTS.get(), "pipelineDraftFactory").apply(repository, target);
    }

    /**
     * Registers how to create a branch restriction draft. Called by {@link BranchRestrictionDraft} when it is
     * initialized. Only the first registration counts.
     *
     * @param factory the factory of branch restriction drafts
     */
    public static void registerBranchRestrictionDraftFactory(final BranchRestrictionDraftFactory factory) {
        BRANCH_RESTRICTION_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Creates a draft of a branch restriction of a repository. No request is made.
     *
     * @param repository the repository the restriction belongs to
     * @param kind what is restricted or required
     * @param pattern the pattern the branches are matched by, or {@code null} to match by {@code branchType}
     * @param branchType the branch type, or {@code null} to match by {@code pattern}
     * @return the draft
     * @throws NullPointerException if {@code repository} or {@code kind} is {@code null}, or if both {@code pattern}
     *     and {@code branchType} are
     * @throws IllegalArgumentException if an argument is not valid
     */
    public static BranchRestrictionDraft newBranchRestrictionDraft(
            final Repository repository,
            final BitbucketBranchRestrictionKind kind,
            final @Nullable String pattern,
            final @Nullable BitbucketBranchRestrictionBranchType branchType) {
        initialize(BranchRestrictionDraft.class);
        return requireNonNull(BRANCH_RESTRICTION_DRAFTS.get(), "branchRestrictionDraftFactory")
                .create(repository, kind, pattern, branchType);
    }

    /**
     * Registers how to create a pipeline schedule draft. Called by {@link PipelineScheduleDraft} when it is
     * initialized. Only the first registration counts.
     *
     * @param factory the factory of pipeline schedule drafts
     */
    public static void registerPipelineScheduleDraftFactory(final PipelineScheduleDraftFactory factory) {
        PIPELINE_SCHEDULE_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Creates a draft of a pipeline schedule of a repository. No request is made.
     *
     * @param repository the repository the schedule belongs to
     * @param ref the branch the pipeline runs for
     * @param cron the cron expression of the times it runs at
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code ref} or {@code cron} is blank
     */
    public static PipelineScheduleDraft newPipelineScheduleDraft(
            final Repository repository, final String ref, final String cron) {
        initialize(PipelineScheduleDraft.class);
        return requireNonNull(PIPELINE_SCHEDULE_DRAFTS.get(), "pipelineScheduleDraftFactory")
                .create(repository, ref, cron);
    }

    /**
     * Registers how to create the Pipelines settings of a repository. Called by {@link PipelineSettings} when it is
     * initialized. Only the first registration counts.
     *
     * @param factory the function that returns the settings of a repository
     */
    public static void registerPipelineSettingsFactory(final Function<Repository, PipelineSettings> factory) {
        PIPELINE_SETTINGS.compareAndSet(null, factory);
    }

    /**
     * Creates the Pipelines settings of a repository. No request is made.
     *
     * @param repository the repository the settings belong to
     * @return the settings
     * @throws NullPointerException if {@code repository} is {@code null}
     */
    public static PipelineSettings pipelineSettings(final Repository repository) {
        initialize(PipelineSettings.class);
        return requireNonNull(PIPELINE_SETTINGS.get(), "pipelineSettingsFactory")
                .apply(repository);
    }

    /**
     * Registers how to create an environment handle. Called by {@link Environment} when it is initialized. Only the
     * first registration counts.
     *
     * @param factory the function that returns a handle of the environment with a UUID in a repository
     */
    public static void registerEnvironmentFactory(final BiFunction<Repository, String, Environment> factory) {
        ENVIRONMENTS.compareAndSet(null, factory);
    }

    /**
     * Creates a handle of an environment: it holds the repository and the UUID only, and loads nothing until one of its
     * methods asks Bitbucket. No request is made.
     *
     * @param repository the repository the environment belongs to
     * @param id the UUID of the environment
     * @return the handle
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code id} is blank
     */
    public static Environment environmentHandle(final Repository repository, final String id) {
        initialize(Environment.class);
        return requireNonNull(ENVIRONMENTS.get(), "environmentFactory").apply(repository, id);
    }

    /**
     * Registers how to create the branching model in use.
     *
     * @param factory the function that creates the model of a repository from the effective model Bitbucket returned
     */
    public static void registerEffectiveBranchingModelFactory(
            final BiFunction<Repository, BitbucketEffectiveRepoBranchingModel, BranchingModel> factory) {
        EFFECTIVE_BRANCHING_MODELS.compareAndSet(null, factory);
    }

    /**
     * Creates the branching model in use.
     *
     * @param repository the repository the model is in use for
     * @param response the effective model Bitbucket returned
     * @return the model
     */
    public static BranchingModel effectiveBranchingModel(
            final Repository repository, final BitbucketEffectiveRepoBranchingModel response) {
        initialize(BranchingModel.class);
        return requireNonNull(EFFECTIVE_BRANCHING_MODELS.get(), "effectiveBranchingModelFactory")
                .apply(repository, response);
    }

    /**
     * Registers how the drafts of the webhooks of a repository are created; the first registration stays.
     *
     * @param factory the factory
     */
    public static void registerWebhookDraftFactory(final WebhookDraftFactory<Repository, WebhookDraft> factory) {
        WEBHOOK_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Starts a draft of a webhook of a repository.
     *
     * @param repository the repository
     * @param url the address the events are sent to
     * @param events the events to subscribe to
     * @return the draft
     * @throws NullPointerException if an argument or an event is {@code null}
     * @throws IllegalArgumentException if {@code url} is blank, or {@code events} is empty or holds an unknown event
     */
    public static WebhookDraft newWebhookDraft(
            final Repository repository, final String url, final Collection<BitbucketWebhookSubscriptionEvent> events) {
        initialize(WebhookDraft.class);
        return requireNonNull(WEBHOOK_DRAFTS.get(), "webhookDraftFactory").create(repository, url, events);
    }

    /**
     * Registers how the drafts of the webhooks of a workspace are created; the first registration stays.
     *
     * @param factory the factory
     */
    public static void registerWorkspaceWebhookDraftFactory(
            final WebhookDraftFactory<Workspace, WorkspaceWebhookDraft> factory) {
        WORKSPACE_WEBHOOK_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Starts a draft of a webhook of a workspace.
     *
     * @param workspace the workspace
     * @param url the address the events are sent to
     * @param events the events to subscribe to
     * @return the draft
     * @throws NullPointerException if an argument or an event is {@code null}
     * @throws IllegalArgumentException if {@code url} is blank, or {@code events} is empty or holds an unknown event
     */
    public static WorkspaceWebhookDraft newWorkspaceWebhookDraft(
            final Workspace workspace, final String url, final Collection<BitbucketWebhookSubscriptionEvent> events) {
        initialize(WorkspaceWebhookDraft.class);
        return requireNonNull(WORKSPACE_WEBHOOK_DRAFTS.get(), "workspaceWebhookDraftFactory")
                .create(workspace, url, events);
    }

    /**
     * Registers how to create a snippet draft. Called by {@link SnippetDraft} when it is initialized. Only the first
     * registration counts.
     *
     * @param factory the factory of snippet drafts
     */
    public static void registerSnippetDraftFactory(final BiFunction<Workspace, String, SnippetDraft> factory) {
        SNIPPET_DRAFTS.compareAndSet(null, factory);
    }

    /**
     * Starts a draft of a snippet of a workspace. No request is made.
     *
     * @param workspace the workspace
     * @param title the title
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code title} is blank
     */
    public static SnippetDraft newSnippetDraft(final Workspace workspace, final String title) {
        initialize(SnippetDraft.class);
        return requireNonNull(SNIPPET_DRAFTS.get(), "snippetDraftFactory").apply(workspace, title);
    }

    static void initialize(final Class<?> type) {
        try {
            MethodHandles.lookup().ensureInitialized(type);
        } catch (final IllegalAccessException e) {
            throw new IllegalStateException("Cannot initialize " + type.getName(), e);
        }
    }

    /**
     * Creates the group permissions of one type, each under the identifier it was asked for by. The class of the
     * permissions registers its factory when it is initialized.
     *
     * @param <O> the type of the owner of the permissions
     * @param <R> the type of the response record
     * @param <T> the type of the permissions
     */
    public static final class GroupPermissions<O, R, T> {

        private final Class<T> type;
        private final AtomicReference<@Nullable GroupPermissionFactory<O, R, T>> factory = new AtomicReference<>();

        private GroupPermissions(final Class<T> type) {
            this.type = type;
        }

        /**
         * Registers how to create a permission. Only the first registration counts.
         *
         * @param factory the factory of the permissions
         */
        public void register(final GroupPermissionFactory<O, R, T> factory) {
            this.factory.compareAndSet(null, factory);
        }

        /**
         * Creates a permission from a response. No request is made.
         *
         * @param owner the repository or the project of the permission
         * @param response the response
         * @param identifier the slug or UUID of the group the permission was asked for by
         * @return the permission
         */
        public T create(final O owner, final R response, final String identifier) {
            initialize(type);
            return requireNonNull(factory.get(), "factory").create(owner, response, identifier);
        }
    }

    /**
     * Creates a group permission.
     *
     * @param <O> the type of the owner of the permission
     * @param <R> the type of the response record
     * @param <T> the type of the permission
     */
    @FunctionalInterface
    public interface GroupPermissionFactory<O, R, T> {

        /**
         * Creates the permission.
         *
         * @param owner the repository or the project of the permission
         * @param response the response
         * @param identifier the slug or UUID of the group the permission was asked for by
         * @return the permission
         */
        T create(O owner, R response, String identifier);
    }

    /** Starts a draft of a new webhook. */
    @FunctionalInterface
    public interface WebhookDraftFactory<O, T> {

        /**
         * Creates a draft.
         *
         * @param owner the repository or the workspace of the webhook
         * @param url the address the events are sent to
         * @param events the events to subscribe to
         * @return the draft
         */
        T create(O owner, String url, Collection<BitbucketWebhookSubscriptionEvent> events);
    }

    /** Creates a handle of a {@link User}. */
    @FunctionalInterface
    public interface UserFactory {

        /**
         * Creates a user handle.
         *
         * @param sdk the SDK that makes the calls
         * @param id the UUID of the user, or its account id
         * @param displayName the display name, or {@code null} when it is not known
         * @param nickname the nickname, or {@code null} when it is not known
         * @return the handle
         */
        User create(BitbucketSdk sdk, String id, @Nullable String displayName, @Nullable String nickname);
    }

    /** Creates a {@link CommitDraft}. */
    @FunctionalInterface
    public interface CommitDraftFactory {

        /**
         * Creates a commit draft.
         *
         * @param repository the repository to commit to
         * @param branch the branch of the new commit
         * @param message the commit message
         * @return the draft
         */
        CommitDraft create(Repository repository, String branch, String message);
    }

    /** Creates a {@link ReportDraft}. */
    @FunctionalInterface
    public interface ReportDraftFactory {

        /**
         * Creates a report draft.
         *
         * @param commit the commit the report is on
         * @param reportId the id of the report
         * @param title the title
         * @param details the description of what the report found
         * @param type what the report is about
         * @return the draft
         */
        ReportDraft create(Commit commit, String reportId, String title, String details, BitbucketReportType type);
    }

    /** Creates a {@link CommitRange}. */
    @FunctionalInterface
    public interface CommitRangeFactory {

        /**
         * Creates a commit range.
         *
         * @param repository the repository of the refs
         * @param source the ref whose changes are shown
         * @param destination the ref the source is compared with
         * @return the range
         */
        CommitRange create(Repository repository, String source, String destination);
    }

    /** Creates a {@link PullRequestDraft}. */
    @FunctionalInterface
    public interface PullRequestDraftFactory {

        /**
         * Creates a pull request draft.
         *
         * @param repository the repository to merge into
         * @param title the title
         * @param sourceBranch the branch to merge
         * @return the draft
         */
        PullRequestDraft create(Repository repository, String title, String sourceBranch);
    }

    /** Creates a branch restriction draft. */
    @FunctionalInterface
    public interface BranchRestrictionDraftFactory {

        /**
         * Creates a branch restriction draft.
         *
         * @param repository the repository the restriction belongs to
         * @param kind what is restricted or required
         * @param pattern the pattern, or {@code null} to match by {@code branchType}
         * @param branchType the branch type, or {@code null} to match by {@code pattern}
         * @return the draft
         */
        BranchRestrictionDraft create(
                Repository repository,
                BitbucketBranchRestrictionKind kind,
                @Nullable String pattern,
                @Nullable BitbucketBranchRestrictionBranchType branchType);
    }

    /** Creates a {@link PipelineScheduleDraft}. */
    @FunctionalInterface
    public interface PipelineScheduleDraftFactory {

        /**
         * Creates a pipeline schedule draft.
         *
         * @param repository the repository the schedule belongs to
         * @param ref the branch the pipeline runs for
         * @param cron the cron expression of the times it runs at
         * @return the draft
         */
        PipelineScheduleDraft create(Repository repository, String ref, String cron);
    }
}
