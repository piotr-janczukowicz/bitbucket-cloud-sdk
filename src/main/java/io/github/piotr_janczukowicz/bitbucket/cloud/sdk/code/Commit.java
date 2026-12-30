package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireAtLeast;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCommitsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCreateCommitCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCreateCommitCommentPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commitstatuses.BitbucketCommitStatusesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAuthor;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentInlineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineCommitTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ListedPullRequests;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.Report;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportDraft;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A commit of a {@link Repository}, identified by its hash. The object is immutable and is either loaded or a handle; a
 * commit never changes, so it has no {@code refresh()}. A loaded commit holds Bitbucket's response, and
 * {@link #response()} gives it complete for every field the accessors here do not cover. A handle holds only the
 * repository and the hash: {@link #repository()}, {@link #sha()}, {@link #find()}, the approval, the comments, the
 * build statuses, the reports, {@link #pullRequests()}, {@link #newCustomPipeline}, {@link #diff()} and
 * {@link #patch()} work on it, and {@link #message()}, {@link #date()}, {@link #author()}, {@link #authorRaw()},
 * {@link #parents()} and {@link #response()} throw {@link IllegalStateException} until {@link #find()} loads the
 * commit.
 */
public final class Commit {

    static {
        Internals.registerCommitFactory(
                (repository, hash) -> new Commit(repository, requireNotBlank(hash, "hash"), null));
    }

    private final Repository repository;
    private final String hash;
    private final @Nullable BitbucketCommit response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the commit belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no hash
     */
    public Commit(final Repository repository, final BitbucketCommit response) {
        this(repository, hashOf(requireNonNull(response, "response")), response);
    }

    private Commit(final Repository repository, final String hash, final @Nullable BitbucketCommit response) {
        this.repository = requireNonNull(repository, "repository");
        this.hash = hash;
        this.response = response;
    }

    /**
     * Returns the repository the commit belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the commit hash.
     *
     * @return the hash
     */
    public String sha() {
        return hash;
    }

    /**
     * Loads the commit ({@code GET /repositories/{workspace}/{repo_slug}/commit/{commit}}). This object is not changed.
     *
     * @return the loaded commit, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<Commit> find() throws IOException {
        return repository.commit(hash);
    }

    /**
     * Returns the commit message.
     *
     * @return the message, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> message() {
        return Optional.ofNullable(response().message());
    }

    /**
     * Returns the time of the commit.
     *
     * @return the time, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<Instant> date() {
        return Optional.ofNullable(response().date());
    }

    /**
     * Returns the Bitbucket user who wrote the commit, as a handle.
     *
     * @return the author, or empty when Bitbucket matched the author to no account; {@link #authorRaw()} still names it
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<User> author() {
        return Optional.ofNullable(response().author())
                .flatMap(author -> Handles.user(Internals.sdk(repository), author.user()));
    }

    /**
     * Returns the author as the commit records it, such as {@code Ada Lovelace <ada@example.com>}.
     *
     * @return the author text, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> authorRaw() {
        return Optional.ofNullable(response().author()).map(BitbucketAuthor::raw);
    }

    /**
     * Returns the parents of the commit, as handles; call {@link #find()} on one to load it. A parent without a hash is
     * left out.
     *
     * @return an unmodifiable list of the parents, in Bitbucket's order
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public List<Commit> parents() {
        return Optional.ofNullable(response().parents()).orElseGet(List::of).stream()
                .filter(BitbucketCommit.class::isInstance)
                .map(BitbucketCommit.class::cast)
                .flatMap(parent -> Handles.commit(repository, parent).stream())
                .toList();
    }

    /**
     * Approves the commit as the authenticated user ({@code POST
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/approve}). Bitbucket refuses a user without explicit access
     * to the repository, even when the repository is public, so the call throws then.
     *
     * @throws IOException if the transport fails
     */
    public void approve() throws IOException {
        commits().approveCommit(workspace(), repository.id(), hash);
    }

    /**
     * Withdraws the authenticated user's approval ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/approve}). Bitbucket refuses a user without explicit access
     * to the repository, so the call throws then.
     *
     * @throws IOException if the transport fails
     */
    public void unapprove() throws IOException {
        commits().unapproveCommit(workspace(), repository.id(), hash);
    }

    /**
     * Lists the comments on the commit and on its lines ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/comments}). An entry without an id is left out. The stream
     * is lazy and can be used once.
     *
     * @return the comments, oldest first
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<CommitComment> comments() throws IOException {
        return commits().listCommitComments(workspace(), repository.id(), hash).stream()
                .filter(listed -> listed.id() != null)
                .map(listed -> new CommitComment(this, listed));
    }

    /**
     * Loads one comment ({@code GET /repositories/{workspace}/{repo_slug}/commit/{commit}/comments/{comment_id}}).
     *
     * @param id the comment id
     * @return the comment, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<CommitComment> comment(final long id) throws IOException {
        return commits()
                .getCommitComment(workspace(), repository.id(), hash, id)
                .map(found -> new CommitComment(this, found));
    }

    /**
     * Comments on the commit as a whole ({@code POST /repositories/{workspace}/{repo_slug}/commit/{commit}/comments}).
     *
     * @param body the comment, as Markdown
     * @return the new comment
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public CommitComment comment(final String body) throws IOException {
        return createComment(payload(body).build());
    }

    /**
     * Comments on a line of a file as the commit leaves it ({@code POST
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/comments}).
     *
     * @param body the comment, as Markdown
     * @param path the path of the file
     * @param line the line in the new version of the file, starting at 1
     * @return the new comment
     * @throws NullPointerException if {@code body} or {@code path} is {@code null}
     * @throws IllegalArgumentException if {@code body} or {@code path} is blank, or {@code line} is less than 1
     * @throws IOException if the transport fails
     */
    public CommitComment comment(final String body, final String path, final int line) throws IOException {
        return createComment(payload(body)
                .inline(BitbucketCommitCommentInlineBuilder.builder()
                        .path(requireNotBlank(path, "path"))
                        .to(requireAtLeast(line, 1, "line"))
                        .build())
                .build());
    }

    /**
     * Lists the build statuses of the commit ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/statuses}). The stream is lazy and can be used once.
     *
     * @return the statuses
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<CommitStatus> statuses() throws IOException {
        return statusesApi().listCommitStatusesForCommit(workspace(), repository.id(), hash).stream()
                .map(listed -> new CommitStatus(this, listed));
    }

    /**
     * Loads the build status with a key ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/statuses/build/{key}}). Bitbucket refuses an
     * unauthenticated request for a private repository, so the call throws then.
     *
     * @param key the key of the status
     * @return the status, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public Optional<CommitStatus> status(final String key) throws IOException {
        return statusesApi()
                .getBuildStatusForCommit(workspace(), repository.id(), hash, requireNotBlank(key, "key"))
                .map(found -> new CommitStatus(this, found));
    }

    /**
     * Starts a new build status of the commit. Nothing is sent until {@link CommitStatusDraft#send()}, which replaces a
     * status the commit already has under the same key.
     *
     * @param key the name the reporting service gives the build, unique among the statuses of the commit
     * @param state the state of the build
     * @param targetUrl the address of the build's page
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code key} or {@code targetUrl} is blank
     */
    public CommitStatusDraft newStatus(
            final String key, final BitbucketCommitStatusState state, final String targetUrl) {
        return new CommitStatusDraft(this, key, state, targetUrl);
    }

    /**
     * Lists the reports on the commit ({@code GET /repositories/{workspace}/{repo_slug}/commit/{commit}/reports}). An
     * entry without an external id and a UUID is left out. A report saved just before can be missing for a few seconds;
     * {@link #report} finds it. The stream is lazy and can be used once.
     *
     * @return the reports
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Report> reports() throws IOException {
        return reportsApi().listReportsForCommit(workspace(), repository.id(), hash).stream()
                .filter(listed -> Handles.externalIdOrUuid(listed.externalId(), listed.uuid())
                        .isPresent())
                .map(listed -> new Report(this, listed));
    }

    /**
     * Loads one report ({@code GET /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}}).
     *
     * @param reportId the id its creator chose, or its UUID
     * @return the report, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code reportId} is {@code null}
     * @throws IllegalArgumentException if {@code reportId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<Report> report(final String reportId) throws IOException {
        return reportsApi()
                .getReport(workspace(), repository.id(), hash, requireNotBlank(reportId, "reportId"))
                .map(found -> new Report(this, found));
    }

    /**
     * Starts a report on the commit. Nothing is sent until {@link ReportDraft#send()}. A report the commit already has
     * under the id is updated: it is replaced as a whole, so an optional field that is not set is gone afterwards. An
     * id that starts with the name of your system avoids collisions with the reports of others.
     *
     * @param reportId the id of the report, unique among the reports of the commit, without {@code /}, {@code %} and
     *     {@code \}
     * @param title the title
     * @param details the description of what the report found
     * @param type what the report is about
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code reportId}, {@code title} or {@code details} is blank, or
     *     {@code reportId} holds {@code /}, {@code %} or {@code \}, because Bitbucket could not find the report
     */
    public ReportDraft newReport(
            final String reportId, final String title, final String details, final BitbucketReportType type) {
        return Internals.newReportDraft(this, reportId, title, details, type);
    }

    /**
     * Starts a new custom pipeline of the commit, in {@link #repository()}. Nothing is sent until
     * {@link PipelineDraft#send()}. Bitbucket refuses the pipeline when the account or the repository is not enabled
     * for pipelines, or the commit has no YAML file.
     *
     * @param name the name of the custom pipeline of the YAML file
     * @return the draft
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public PipelineDraft newCustomPipeline(final String name) {
        return Internals.newPipelineDraft(
                repository,
                BitbucketPipelineCommitTargetBuilder.builder()
                        .type("pipeline_commit_target")
                        .commit(BitbucketCommitBuilder.builder()
                                .type("commit")
                                .hash(hash)
                                .build())
                        .selector(BitbucketPipelineSelectorBuilder.builder()
                                .type(BitbucketPipelineSelectorType.CUSTOM)
                                .pattern(requireNotBlank(name, "name"))
                                .build())
                        .build());
    }

    /**
     * Lists the pull requests the commit was reviewed in ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/pullrequests}). Bitbucket's list leaves out the reviewers
     * and the participants, so every listed pull request is loaded with one more request ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}) as the stream reaches it; a {@code limit}
     * on the stream bounds the cost. Each is loaded from the repository it is merged into, and belongs to it; that is
     * another repository than {@link #repository()} when the commit is in a fork and Bitbucket names the repository the
     * pull request goes to. A transport failure during iteration is an {@link java.io.UncheckedIOException}, and a
     * listed pull request that is gone before it is loaded, or has no id, is left out. The stream is lazy and can be
     * used once.
     *
     * <p>Bitbucket needs its Pull Request Commit Links app for this, which it installs when someone follows "Go to pull
     * request" on the page of a commit. The call throws when the pull requests of the repository were never indexed,
     * and the list is not complete while Bitbucket still indexes them.
     *
     * @return the pull requests
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequest> pullRequests() throws IOException {
        return ListedPullRequests.load(
                Internals.bitbucket(repository)
                        .pullRequests()
                        .listPullRequestsForCommit(workspace(), repository.id(), hash)
                        .stream(),
                summary -> Optional.of(Handles.repositoryOr(repository, summary)));
    }

    /**
     * Returns the changes of the commit against its first parent ({@code GET
     * /repositories/{workspace}/{repo_slug}/diff/{spec}}). Bitbucket gives up on a diff that takes too long to make, so
     * the call throws then.
     *
     * @return the diff as text
     * @throws IOException if the transport fails
     */
    public String diff() throws IOException {
        return commits().getDiffBetweenCommits(workspace(), repository.id(), hash);
    }

    /**
     * Returns the commit as a patch against its first parent, with the author and the message ({@code GET
     * /repositories/{workspace}/{repo_slug}/patch/{spec}}). Bitbucket gives up on a patch that takes too long to make,
     * so the call throws then.
     *
     * @return the patch as text
     * @throws IOException if the transport fails
     */
    public String patch() throws IOException {
        return commits().getPatchBetweenCommits(workspace(), repository.id(), hash);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public BitbucketCommit response() {
        if (response == null) {
            throw new IllegalStateException("Commit " + hash + " is not loaded; call find()");
        }
        return response;
    }

    CommitComment createComment(final BitbucketCreateCommitCommentPayload payload) throws IOException {
        return new CommitComment(this, commits().createCommitComment(workspace(), repository.id(), hash, payload));
    }

    static BitbucketCreateCommitCommentPayloadBuilder payload(final String body) {
        return BitbucketCreateCommitCommentPayloadBuilder.builder()
                .content(BitbucketCommitCommentContentBuilder.builder()
                        .raw(requireNotBlank(body, "body"))
                        .build());
    }

    private String workspace() {
        return repository.workspace().slug();
    }

    private BitbucketCommitsApi commits() {
        return Internals.bitbucket(repository).commits();
    }

    private BitbucketCommitStatusesApi statusesApi() {
        return Internals.bitbucket(repository).commitStatuses();
    }

    private BitbucketReportsApi reportsApi() {
        return Internals.bitbucket(repository).reports();
    }

    private static String hashOf(final BitbucketCommit response) {
        final String hash = response.hash();
        if (hash == null) {
            throw new IllegalArgumentException("response has no hash");
        }
        return hash;
    }
}
