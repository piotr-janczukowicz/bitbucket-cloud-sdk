package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireAtLeast;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlankElements;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusLinks;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusLinksCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDiffStat;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketFileConflict;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketParticipant;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelinePullRequestTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentInlineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpoint;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestMergeCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestSummary;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestTaskPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketListPullRequestCommentsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestActivity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestMergeabilityCheck;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.Pipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineDraft;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CommitStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A pull request into a {@link Repository}, identified by its id within that repository. The object is immutable: it
 * keeps the data of the moment it was loaded, and {@link #response()} gives Bitbucket's complete response for every
 * field the accessors here do not cover.
 */
public final class PullRequest {

    private final Repository repository;
    private final long id;
    private final BitbucketPullRequest response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the pull request is merged into
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public PullRequest(final Repository repository, final BitbucketPullRequest response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the pull request is merged into.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the id, which is unique only within the repository.
     *
     * @return the id
     */
    public long id() {
        return id;
    }

    /**
     * Returns the title.
     *
     * @return the title, or empty when Bitbucket gives none
     */
    public Optional<String> title() {
        return Optional.ofNullable(response.title());
    }

    /**
     * Returns the description as its author typed it.
     *
     * @return the description, or empty when Bitbucket gives none
     */
    public Optional<String> description() {
        return Optional.ofNullable(response.summary()).map(BitbucketPullRequestSummary::raw);
    }

    /**
     * Returns the state.
     *
     * @return the state, or empty when Bitbucket gives none
     */
    public Optional<BitbucketPullRequestState> state() {
        return Optional.ofNullable(response.state());
    }

    /**
     * Returns the user who opened the pull request, as a handle; call {@link User#find()} to load it.
     *
     * @return the author, or empty when Bitbucket names none, as for a deleted account
     */
    public Optional<User> author() {
        return Handles.user(sdk(), response.author());
    }

    /**
     * Returns whether the pull request is a draft.
     *
     * @return {@code true} only when Bitbucket says it is a draft
     */
    public boolean isDraft() {
        return Boolean.TRUE.equals(response.draft());
    }

    /**
     * Returns whether the pull request waits in a merge queue.
     *
     * @return {@code true} only when Bitbucket says it is queued
     */
    public boolean isQueued() {
        return Boolean.TRUE.equals(response.queued());
    }

    /**
     * Returns the name of the branch to merge.
     *
     * @return the name of the branch, or empty when Bitbucket gives none
     */
    public Optional<String> sourceBranch() {
        return branch(response.source());
    }

    /**
     * Returns the repository the source branch is in, as a handle; call {@link Repository#find()} to load it. It is
     * another repository than {@link #repository()} when the pull request comes from a fork.
     *
     * @return the repository, or empty when Bitbucket names none, as for a deleted fork
     */
    public Optional<Repository> sourceRepository() {
        return Optional.ofNullable(response.source()).flatMap(source -> Handles.repository(sdk(), source.repository()));
    }

    /**
     * Returns the name of the branch to merge into.
     *
     * @return the name of the branch, or empty when Bitbucket gives none
     */
    public Optional<String> destinationBranch() {
        return branch(response.destination());
    }

    /**
     * Returns the commit that merged the pull request, as a handle; call {@link Commit#find()} to load it.
     *
     * @return the commit, or empty when Bitbucket names none, as before the merge
     */
    public Optional<Commit> mergeCommit() {
        return Optional.ofNullable(response.mergeCommit())
                .map(BitbucketPullRequestMergeCommit::hash)
                .map(hash -> Internals.commitHandle(repository, hash));
    }

    /**
     * Returns the user who merged or declined the pull request, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when Bitbucket names none
     */
    public Optional<User> closedBy() {
        return Handles.user(sdk(), response.closedBy());
    }

    /**
     * Returns the reviewers, as handles; call {@link User#find()} to load one. A reviewer without an id is left out.
     *
     * @return an unmodifiable list of the reviewers, empty when Bitbucket gives none
     */
    public List<User> reviewers() {
        return Handles.users(sdk(), response.reviewers());
    }

    /**
     * Returns the reviewers and everyone else who commented on or approved the pull request, each with the role and
     * whether that user approved it or requested changes.
     *
     * @return an unmodifiable list of the participants, empty when Bitbucket gives none
     */
    public List<BitbucketParticipant> participants() {
        final List<BitbucketParticipant> participants = response.participants();
        return participants == null ? List.of() : participants;
    }

    /**
     * Returns whether Bitbucket deletes the source branch when it merges the pull request.
     *
     * @return {@code true} only when Bitbucket says it does
     */
    public boolean removesSourceBranchOnMerge() {
        return Boolean.TRUE.equals(response.closeSourceBranch());
    }

    /**
     * Returns the time the pull request was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the pull request was last updated.
     *
     * @return the time of the last update, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Returns the time the pull request was merged, declined or superseded, or joined a merge queue. Bitbucket sends it
     * in the answer to a merge or a decline, and leaves it out when it is asked for a pull request, so it is empty then
     * even for a closed one; {@link #state()} tells whether the pull request is closed.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> closedAt() {
        return Optional.ofNullable(response.closedOn());
    }

    /**
     * Loads the pull request again ({@code GET /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}}).
     * This object is not changed. Bitbucket refuses an unauthenticated request for a private repository, so the call
     * throws then.
     *
     * @return the pull request as Bitbucket holds it now
     * @throws IllegalStateException if the pull request is gone
     * @throws IOException if the transport fails
     */
    public PullRequest refresh() throws IOException {
        return requirePresent(repository.pullRequest(id), name());
    }

    /**
     * Starts a change of the pull request. Nothing is sent until {@link PullRequestUpdate#send()}.
     *
     * @return the update builder
     */
    public PullRequestUpdate update() {
        return new PullRequestUpdate(this);
    }

    /**
     * Approves the pull request as the authenticated user ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/approve}). This object is not changed.
     *
     * @throws IOException if the transport fails
     */
    public void approve() throws IOException {
        pullRequests().approvePullRequest(workspace(), repository.id(), id);
    }

    /**
     * Withdraws the authenticated user's approval ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/approve}). This object is not changed.
     * Bitbucket refuses the call for a merged pull request, so it throws then.
     *
     * @throws IOException if the transport fails
     */
    public void unapprove() throws IOException {
        pullRequests().unapprovePullRequest(workspace(), repository.id(), id);
    }

    /**
     * Requests changes as the authenticated user ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/request-changes}). This object is not
     * changed. Bitbucket refuses the call for a merged pull request, so it throws then.
     *
     * @throws IOException if the transport fails
     */
    public void requestChanges() throws IOException {
        pullRequests().createPullRequestChangeRequest(workspace(), repository.id(), id);
    }

    /**
     * Withdraws the authenticated user's request for changes ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/request-changes}). This object is not
     * changed. Bitbucket refuses the call for a merged pull request, so it throws then.
     *
     * @throws IOException if the transport fails
     */
    public void withdrawChangeRequest() throws IOException {
        pullRequests().deletePullRequestChangeRequest(workspace(), repository.id(), id);
    }

    /**
     * Declines the pull request ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/decline}). This object is not changed.
     * Bitbucket gives up on a decline that takes too long, so the call throws then and can be repeated later.
     *
     * @return the declined pull request
     * @throws IOException if the transport fails
     */
    public PullRequest decline() throws IOException {
        return new PullRequest(repository, pullRequests().declinePullRequest(workspace(), repository.id(), id));
    }

    /**
     * Merges the pull request with Bitbucket's defaults ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/merge}). The merge is pending when it takes
     * too long, or when the destination branch has a merge queue, which the pull request then joins. This object is not
     * changed.
     *
     * <p>After an {@link IOException} or an HTTP 5xx answer the merge may still have happened, so call
     * {@link #refresh()} before merging again.
     *
     * @return the merge, done or pending
     * @throws IllegalStateException if Bitbucket accepted the merge but its answer names no merge task or cannot be
     *     read; call {@link #refresh()} then instead of merging again
     * @throws BitbucketApiException if Bitbucket refuses the merge, as it does with HTTP 409 when a branch changed
     *     during the merge
     * @throws IOException if the transport fails
     */
    public Merge merge() throws IOException {
        return newMerge().send();
    }

    /**
     * Starts a merge with options, such as the strategy and the commit message. Nothing is sent until
     * {@link MergeDraft#send()}.
     *
     * @return the merge draft
     */
    public MergeDraft newMerge() {
        return new MergeDraft(this);
    }

    /**
     * Starts the pull request pipeline ({@code POST /repositories/{workspace}/{repo_slug}/pipelines}), as
     * {@code newPipeline().send()} does. Bitbucket refuses the call with HTTP 400 when the account or the repository is
     * not enabled for pipelines, or there is no YAML file, so the call throws then.
     *
     * @return the new pipeline, of {@link #repository()}
     * @throws IllegalStateException if the pull request names no branch or commit of a side, as for a deleted fork
     * @throws IOException if the transport fails
     */
    public Pipeline createPipeline() throws IOException {
        return newPipeline().send();
    }

    /**
     * Starts a new pipeline of the pull request, in {@link #repository()} also when the source branch is in a fork. It
     * runs the source and destination commits this object holds; {@link #refresh()} gets newer ones. The draft starts
     * with the pattern {@code **}, which picks the pull request pipeline of the YAML file meant for every branch;
     * {@code selector(PULL_REQUESTS, "feature/*")} picks another one. Nothing is sent until
     * {@link PipelineDraft#send()}.
     *
     * @return the draft
     * @throws IllegalStateException if the pull request names no branch or commit of a side, as for a deleted fork
     */
    public PipelineDraft newPipeline() {
        return Internals.newPipelineDraft(
                repository,
                BitbucketPipelinePullRequestTargetBuilder.builder()
                        .type("pipeline_pullrequest_target")
                        .source(sourceBranch().orElseThrow(() -> unnamed("source branch")))
                        .destination(destinationBranch().orElseThrow(() -> unnamed("destination branch")))
                        .commit(tip(response.source()).orElseThrow(() -> unnamed("source commit")))
                        .destinationCommit(tip(response.destination()).orElseThrow(() -> unnamed("destination commit")))
                        .pullrequest(
                                BitbucketPullRequestBuilder.builder().id(id).build())
                        .selector(BitbucketPipelineSelectorBuilder.builder()
                                .type(BitbucketPipelineSelectorType.PULL_REQUESTS)
                                .pattern("**")
                                .build())
                        .build());
    }

    /**
     * Lists the commits that the merge brings into the destination branch ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/commits}). The list is empty when the source
     * branch no longer exists, and the call throws when the fork it was in no longer exists. Each commit belongs to the
     * repository Bitbucket names for it, which can be a fork, or to {@link #repository()} when it names none. An entry
     * without a hash is left out. The stream is lazy and can be used once.
     *
     * @return the commits, in chronological order
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<Commit> commits() throws IOException {
        return pullRequests().listCommitsOnPullRequest(workspace(), repository.id(), id).stream()
                .filter(listed -> listed.hash() != null)
                .map(listed -> new Commit(Handles.repositoryOr(repository, listed.repository()), listed));
    }

    /**
     * Lists the build statuses of the pull request ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/statuses}). Each belongs to a handle of the
     * commit that its link names, which can be in a fork. The stream throws {@link IllegalStateException} when it
     * reaches an entry whose link is missing or names no commit, so no status goes unnoticed. The stream is lazy and
     * can be used once.
     *
     * @return the statuses
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<CommitStatus> statuses() throws IOException {
        return pullRequests().listCommitStatusesForPullRequest(workspace(), repository.id(), id).stream()
                .map(listed -> new CommitStatus(commitOf(listed), listed));
    }

    /**
     * Lists the comments, updates, approvals and change requests ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/activity}). The stream is lazy and can be
     * used once.
     *
     * @return the entries of the activity log
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketPullRequestActivity> activity() throws IOException {
        return pullRequests().listActivityLogForPullRequest(workspace(), repository.id(), id).stream();
    }

    /**
     * Lists the comments and replies ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments}), oldest first, including those on
     * lines. {@link PullRequestComment#isDeleted()} tells whether Bitbucket marks one as deleted. An entry without an
     * id is left out. The stream is lazy and can be used once.
     *
     * @return the comments
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequestComment> comments() throws IOException {
        return comments(BitbucketListPullRequestCommentsFilter.empty());
    }

    /**
     * Lists the comments and replies that match a filter ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments}). An entry without an id is left
     * out. The stream is lazy and can be used once.
     *
     * @param filter the query and the order
     * @return the comments
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequestComment> comments(final BitbucketListPullRequestCommentsFilter filter) throws IOException {
        requireNonNull(filter, "filter");
        return pullRequests().listPullRequestComments(workspace(), repository.id(), id, filter).stream()
                .filter(listed -> listed.id() != null)
                .map(listed -> new PullRequestComment(this, listed));
    }

    /**
     * Loads one comment ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments/{comment_id}}).
     *
     * @param commentId the comment id
     * @return the comment, or empty when Bitbucket answers HTTP 404, as it also does when the pull request is missing
     * @throws IOException if the transport fails
     */
    public Optional<PullRequestComment> comment(final long commentId) throws IOException {
        return pullRequests()
                .getPullRequestComment(workspace(), repository.id(), id, commentId)
                .map(found -> new PullRequestComment(this, found));
    }

    /**
     * Comments on the pull request as a whole ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments}).
     *
     * @param body the comment, as Markdown
     * @return the new comment
     * @throws NullPointerException if {@code body} is {@code null}
     * @throws IllegalArgumentException if {@code body} is blank
     * @throws IOException if the transport fails
     */
    public PullRequestComment comment(final String body) throws IOException {
        return createComment(PullRequestComment.payload(body).build());
    }

    /**
     * Comments on a line of a file as the pull request leaves it ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/comments}).
     *
     * @param body the comment, as Markdown
     * @param path the path of the file
     * @param line the line in the new version of the file, starting at 1
     * @return the new comment
     * @throws NullPointerException if {@code body} or {@code path} is {@code null}
     * @throws IllegalArgumentException if {@code body} or {@code path} is blank, or {@code line} is less than 1
     * @throws IOException if the transport fails
     */
    public PullRequestComment comment(final String body, final String path, final int line) throws IOException {
        return createComment(PullRequestComment.payload(body)
                .inline(BitbucketPullRequestCommentInlineBuilder.builder()
                        .path(requireNotBlank(path, "path"))
                        .to(requireAtLeast(line, 1, "line"))
                        .build())
                .build());
    }

    /**
     * Lists the tasks ({@code GET /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks}). An
     * entry without an id is left out. The stream is lazy and can be used once.
     *
     * @return the tasks
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PullRequestTask> tasks() throws IOException {
        return pullRequests().listPullRequestTasks(workspace(), repository.id(), id).stream()
                .filter(listed -> listed.id() != null)
                .map(listed -> new PullRequestTask(this, listed));
    }

    /**
     * Loads one task ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks/{task_id}}).
     *
     * @param taskId the task id
     * @return the task, or empty when Bitbucket answers HTTP 404, as it also does when the pull request is missing
     * @throws IOException if the transport fails
     */
    public Optional<PullRequestTask> task(final long taskId) throws IOException {
        return pullRequests()
                .getPullRequestTask(workspace(), repository.id(), id, taskId)
                .map(found -> new PullRequestTask(this, found));
    }

    /**
     * Adds a task to the pull request ({@code POST
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/tasks}).
     *
     * @param text what is to be done, as Markdown
     * @return the new task
     * @throws NullPointerException if {@code text} is {@code null}
     * @throws IllegalArgumentException if {@code text} is blank
     * @throws IOException if the transport fails
     */
    public PullRequestTask addTask(final String text) throws IOException {
        return createTask(PullRequestTask.payload(text).build());
    }

    /**
     * Writes the changes as a diff to a stream ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/diff}), following Bitbucket's redirect to
     * the diff of the repository. The stream is not closed.
     *
     * @param out the stream the diff goes to
     * @return the number of bytes written
     * @throws NullPointerException if {@code out} is {@code null}
     * @throws IOException if the transport fails or {@code out} cannot be written; {@code out} may then hold a part of
     *     the diff
     */
    public long diff(final OutputStream out) throws IOException {
        return pullRequests().getPullRequestDiff(workspace(), repository.id(), id, requireNonNull(out, "out"));
    }

    /**
     * Writes the commits as a series of patches to a stream ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/patch}), following Bitbucket's redirect to
     * the patch of the repository. The stream is not closed.
     *
     * @param out the stream the patches go to
     * @return the number of bytes written
     * @throws NullPointerException if {@code out} is {@code null}
     * @throws IOException if the transport fails or {@code out} cannot be written; {@code out} may then hold a part of
     *     the patches
     */
    public long patch(final OutputStream out) throws IOException {
        return pullRequests().getPatchForPullRequest(workspace(), repository.id(), id, requireNonNull(out, "out"));
    }

    /**
     * Lists the changed files with the number of lines added and removed ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/diffstat}). Bitbucket redirects to a
     * comparison of the repository ({@code GET /repositories/{workspace}/{repo_slug}/diffstat/{spec}}), so the first
     * page takes two requests, both sent by this call. The stream is lazy and can be used once.
     *
     * @return one entry for each changed file
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketDiffStat> diffStat() throws IOException {
        return pullRequests().listDiffStatsForPullRequest(workspace(), repository.id(), id).stream();
    }

    /**
     * Lists the files that conflict with the destination branch ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/conflicts}). Bitbucket redirects to a
     * comparison of the repository ({@code GET /repositories/{workspace}/{repo_slug}/file-conflicts/{spec}}), so the
     * first page takes two requests, both sent by this call. The stream is lazy and can be used once.
     *
     * @return the conflicts
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketFileConflict> conflicts() throws IOException {
        return pullRequests().listFileConflictsForPullRequest(workspace(), repository.id(), id).stream();
    }

    /**
     * Loads the checks that decide whether the authenticated user can merge the pull request, each with whether it
     * blocks the merge now ({@code GET
     * /repositories/{workspace}/{repo_slug}/pullrequests/{pull_request_id}/mergeability/checks}). Checks that the
     * repository does not configure are left out, and Bitbucket may still refuse a merge for a reason that no check
     * covers. The call throws when Bitbucket cannot get the result of a custom check, and when it is made too often.
     *
     * @return an unmodifiable list of the checks
     * @throws IllegalStateException if the pull request is gone
     * @throws IOException if the transport fails
     */
    public List<BitbucketPullRequestMergeabilityCheck> mergeabilityChecks() throws IOException {
        return List.copyOf(requirePresent(
                        pullRequests().listPullRequestMergeabilityChecks(workspace(), repository.id(), id), name())
                .values());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPullRequest response() {
        return response;
    }

    PullRequest apply(final BitbucketUpdatePullRequestPayload payload) throws IOException {
        return new PullRequest(repository, pullRequests().updatePullRequest(workspace(), repository.id(), id, payload));
    }

    PullRequestComment createComment(final BitbucketCreatePullRequestCommentPayload payload) throws IOException {
        return new PullRequestComment(
                this, pullRequests().createPullRequestComment(workspace(), repository.id(), id, payload));
    }

    PullRequestTask createTask(final BitbucketCreatePullRequestTaskPayload payload) throws IOException {
        return new PullRequestTask(
                this, pullRequests().createPullRequestTask(workspace(), repository.id(), id, payload));
    }

    static BitbucketPullRequestEndpoint endpoint(final String branch) {
        return BitbucketPullRequestEndpointBuilder.builder()
                .branch(BitbucketPullRequestEndpointBranchBuilder.builder()
                        .name(requireNotBlank(branch, "branch"))
                        .build())
                .build();
    }

    static List<BitbucketAccount> accounts(final Collection<String> userIds) {
        return requireNotBlankElements(userIds, "userIds").stream()
                .map(PullRequest::account)
                .toList();
    }

    private static BitbucketAccount account(final String userId) {
        final BitbucketAccountBuilder account = BitbucketAccountBuilder.builder();
        return (userId.startsWith("{") ? account.uuid(userId) : account.accountId(userId)).build();
    }

    private static Optional<String> branch(final @Nullable BitbucketPullRequestEndpoint endpoint) {
        return Optional.ofNullable(endpoint)
                .map(BitbucketPullRequestEndpoint::branch)
                .map(BitbucketPullRequestEndpointBranch::name);
    }

    private static Optional<BitbucketCommit> tip(final @Nullable BitbucketPullRequestEndpoint endpoint) {
        return Optional.ofNullable(endpoint)
                .map(BitbucketPullRequestEndpoint::commit)
                .map(BitbucketPullRequestEndpointCommit::hash)
                .map(hash -> BitbucketCommitBuilder.builder()
                        .type("commit")
                        .hash(hash)
                        .build());
    }

    private static long idOf(final BitbucketPullRequest response) {
        final Long id = response.id();
        if (id == null) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }

    private Commit commitOf(final BitbucketCommitStatus status) {
        return Optional.ofNullable(status.links())
                .map(BitbucketCommitStatusLinks::commit)
                .map(BitbucketCommitStatusLinksCommit::href)
                .flatMap(address -> Handles.commitAt(sdk(), address))
                .orElseThrow(() -> new IllegalStateException(
                        "Status " + status.key() + " of pull request " + path() + " names no commit"));
    }

    private IllegalStateException unnamed(final String part) {
        return new IllegalStateException(name() + " names no " + part);
    }

    private String name() {
        return "Pull request " + path();
    }

    private String path() {
        return workspace() + "/" + repository.id() + "/" + id;
    }

    private String workspace() {
        return repository.workspace().slug();
    }

    private BitbucketSdk sdk() {
        return Internals.sdk(repository);
    }

    private BitbucketPullRequestsApi pullRequests() {
        return Internals.bitbucket(repository).pullRequests();
    }
}
