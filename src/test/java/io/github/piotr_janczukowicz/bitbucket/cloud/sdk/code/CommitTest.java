package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.account;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.author;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.comment;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCreateCommitCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketListCommitsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketListCommitsFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBaseCommitUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentInline;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.Report;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class CommitTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final Commit sut = new Commit(repository, commit(HASH));

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoHash() {
        final BitbucketCommit hashless = commit(null);

        final Throwable thrown = catchThrowable(() -> new Commit(repository, hashless));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant date = Instant.parse("2016-05-01T18:52:25Z");
        final BitbucketCommit response = BitbucketCommitBuilder.builder()
                .hash(HASH)
                .message("Fix")
                .date(date)
                .author(author("Ada <ada@example.com>", account("{u-1}")))
                .build();

        final Commit loaded = new Commit(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.repository()).isSameAs(repository);
            softly.assertThat(loaded.sha()).isEqualTo(HASH);
            softly.assertThat(loaded.message()).contains("Fix");
            softly.assertThat(loaded.date()).contains(date);
            softly.assertThat(loaded.author().map(User::id)).contains("{u-1}");
            softly.assertThat(loaded.authorRaw()).contains("Ada <ada@example.com>");
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheHash() {
        assertSoftly(softly -> {
            softly.assertThat(sut.message()).isEmpty();
            softly.assertThat(sut.date()).isEmpty();
            softly.assertThat(sut.author()).isEmpty();
            softly.assertThat(sut.authorRaw()).isEmpty();
            softly.assertThat(sut.parents()).isEmpty();
        });
    }

    @Test
    void author_shouldBeEmpty_whenBitbucketMatchedNoAccount() {
        final Commit loaded = new Commit(
                repository,
                BitbucketCommitBuilder.builder()
                        .hash(HASH)
                        .author(author("Ada <ada@example.com>", null))
                        .build());

        final Optional<User> author = loaded.author();

        assertSoftly(softly -> {
            softly.assertThat(author).isEmpty();
            softly.assertThat(loaded.authorRaw()).contains("Ada <ada@example.com>");
        });
    }

    @Test
    void authorRaw_shouldBeEmpty_whenTheAuthorHasNoText() {
        final Commit loaded = new Commit(
                repository,
                BitbucketCommitBuilder.builder()
                        .hash(HASH)
                        .author(author(null, account("{u-1}")))
                        .build());

        final Optional<String> raw = loaded.authorRaw();

        assertThat(raw).isEmpty();
    }

    @Test
    void parents_shouldBeHandlesWithTheirHashes_whenTheCommitIsLoaded() {
        final Commit loaded = new Commit(
                repository,
                BitbucketCommitBuilder.builder()
                        .hash(HASH)
                        .parents(List.of(
                                commit("1111111"),
                                commit(null),
                                mock(BitbucketSnippetCommit.class),
                                mock(BitbucketBaseCommitUnknown.class),
                                commit("2222222")))
                        .build());

        final List<Commit> parents = loaded.parents();

        assertSoftly(softly -> {
            softly.assertThat(parents).extracting(Commit::sha).containsExactly("1111111", "2222222");
            softly.assertThat(catchThrowable(parents.getFirst()::response)).isInstanceOf(IllegalStateException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void message_shouldThrowIllegalStateException_whenTheCommitIsAHandle() {
        final Commit handle = Internals.commitHandle(repository, HASH);

        final Throwable thrown = catchThrowable(handle::message);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Commit " + HASH + " is not loaded; call find()");
    }

    @Test
    void find_shouldLoadTheCommit_whenCalledOnAHandle() throws IOException {
        final BitbucketCommit response = commit(HASH);
        when(bitbucket.commits().getCommit(WORKSPACE, SLUG, HASH)).thenReturn(Optional.of(response));

        final Commit handle = Internals.commitHandle(repository, HASH);

        final Commit result = handle.find().orElseThrow();

        assertThat(result.response()).isSameAs(response);
    }

    @Test
    void commit_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.commits().getCommit(WORKSPACE, SLUG, HASH)).thenReturn(Optional.empty());

        final Optional<Commit> result = repository.commit(HASH);

        assertThat(result).isEmpty();
    }

    @Test
    void commits_shouldLeaveOutAnEntryWithoutAHash_whenListed() throws IOException {
        when(bitbucket.commits().listCommits(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(commit(null), commit(HASH)));

        final List<String> hashes = repository.commits().map(Commit::sha).toList();

        assertThat(hashes).containsExactly(HASH);
    }

    @Test
    void commits_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListCommitsFilter filter =
                BitbucketListCommitsFilterBuilder.builder().build();
        when(bitbucket.commits().listCommits(WORKSPACE, SLUG, filter).stream()).thenReturn(Stream.of(commit(HASH)));

        final List<String> hashes = repository.commits(filter).map(Commit::sha).toList();

        assertThat(hashes).containsExactly(HASH);
    }

    @Test
    void commitsOf_shouldListTheCommitsOfTheRevision_whenCalled() throws IOException {
        when(bitbucket.commits().listCommitsForRevision(WORKSPACE, SLUG, "main").stream())
                .thenReturn(Stream.of(commit(HASH), commit(null)));

        final List<String> hashes =
                repository.commitsOf("main").map(Commit::sha).toList();

        assertThat(hashes).containsExactly(HASH);
    }

    @Test
    void commit_shouldThrowIllegalArgumentException_whenTheArgumentIsBlank() {
        final Throwable hash = catchThrowable(() -> repository.commit(" "));
        final Throwable revision = catchThrowable(() -> repository.commitsOf(" "));

        assertSoftly(softly -> {
            softly.assertThat(hash).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(revision).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket.commits());
    }

    @Test
    void approve_shouldApproveTheCommit_whenCalled() throws IOException {
        sut.approve();

        verify(bitbucket.commits()).approveCommit(WORKSPACE, SLUG, HASH);
    }

    @Test
    void unapprove_shouldWithdrawTheApproval_whenCalled() throws IOException {
        sut.unapprove();

        verify(bitbucket.commits()).unapproveCommit(WORKSPACE, SLUG, HASH);
    }

    @Test
    void comments_shouldLeaveOutAnEntryWithoutAnId_whenListed() throws IOException {
        when(bitbucket.commits().listCommitComments(WORKSPACE, SLUG, HASH).stream())
                .thenReturn(Stream.of(comment((Long) null), comment(5L)));

        final List<Long> ids = sut.comments().map(CommitComment::id).toList();

        assertThat(ids).containsExactly(5L);
    }

    @Test
    void comment_shouldReturnTheComment_whenBitbucketHasIt() throws IOException {
        when(bitbucket.commits().getCommitComment(WORKSPACE, SLUG, HASH, 5L)).thenReturn(Optional.of(comment(5L)));

        final CommitComment result = sut.comment(5L).orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(5L);
            softly.assertThat(result.commit()).isSameAs(sut);
        });
    }

    @Test
    void comment_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.commits().getCommitComment(WORKSPACE, SLUG, HASH, 5L)).thenReturn(Optional.empty());

        final Optional<CommitComment> result = sut.comment(5L);

        assertThat(result).isEmpty();
    }

    @Test
    void comment_shouldSendOnlyTheBody_whenNoPathIsGiven() throws IOException {
        final ArgumentCaptor<BitbucketCreateCommitCommentPayload> payload = createdComment(comment(5L));

        final CommitComment result = sut.comment("Nice");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(5L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Nice");
            softly.assertThat(payload.getValue().inline()).isNull();
            softly.assertThat(payload.getValue().parent()).isNull();
        });
    }

    @Test
    void comment_shouldPointAtTheNewLine_whenAPathIsGiven() throws IOException {
        final ArgumentCaptor<BitbucketCreateCommitCommentPayload> payload = createdComment(comment(5L));

        sut.comment("Nice", "src/A.java", 3);

        final BitbucketCommitCommentInline inline = payload.getValue().inline();
        assertSoftly(softly -> {
            softly.assertThat(inline.path()).isEqualTo("src/A.java");
            softly.assertThat(inline.to()).isEqualTo(3);
            softly.assertThat(inline.from()).isNull();
        });
    }

    @Test
    void comment_shouldThrowIllegalArgumentException_whenTheLineIsBelowOne() {
        final Throwable thrown = catchThrowable(() -> sut.comment("Nice", "src/A.java", 0));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("line");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void comment_shouldThrowBeforeAnyRequest_whenAnArgumentIsBlank() {
        final Throwable body = catchThrowable(() -> sut.comment(" "));
        final Throwable inlineBody = catchThrowable(() -> sut.comment(" ", "a", 1));
        final Throwable path = catchThrowable(() -> sut.comment("Nice", " ", 1));

        assertSoftly(softly -> {
            softly.assertThat(body).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("body");
            softly.assertThat(inlineBody).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(path).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void statuses_shouldListTheStatusesOfTheCommit_whenCalled() throws IOException {
        when(bitbucket.commitStatuses().listCommitStatusesForCommit(WORKSPACE, SLUG, HASH).stream())
                .thenReturn(Stream.of(status("build")));

        final List<CommitStatus> statuses = sut.statuses().toList();

        assertSoftly(softly -> {
            softly.assertThat(statuses).extracting(CommitStatus::key).containsExactly("build");
            softly.assertThat(statuses.getFirst().commit()).isSameAs(sut);
        });
    }

    @Test
    void status_shouldReturnTheStatus_whenBitbucketHasIt() throws IOException {
        when(bitbucket.commitStatuses().getBuildStatusForCommit(WORKSPACE, SLUG, HASH, "build"))
                .thenReturn(Optional.of(status("build")));

        final Optional<CommitStatus> result = sut.status("build");

        assertThat(result.map(CommitStatus::key)).contains("build");
    }

    @Test
    void status_shouldThrowIllegalArgumentException_whenTheKeyIsBlank() {
        final Throwable thrown = catchThrowable(() -> sut.status(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bitbucket.commitStatuses());
    }

    @Test
    void reports_shouldLeaveOutEntriesWithoutAnId_whenListed() throws IOException {
        when(bitbucket.reports().listReportsForCommit(WORKSPACE, SLUG, HASH).stream())
                .thenReturn(Stream.of(
                        BitbucketReportBuilder.builder()
                                .externalId("a")
                                .uuid("{r-1}")
                                .build(),
                        BitbucketReportBuilder.builder().build(),
                        BitbucketReportBuilder.builder().uuid("{r-2}").build()));

        final List<Report> result = sut.reports().toList();

        assertThat(result).extracting(Report::id).containsExactly("a", "{r-2}");
    }

    @Test
    void report_shouldLoadItByTheId_whenItExists() throws IOException {
        when(bitbucket.reports().getReport(WORKSPACE, SLUG, HASH, "scan"))
                .thenReturn(Optional.of(
                        BitbucketReportBuilder.builder().externalId("scan").build()));

        final Optional<Report> result = sut.report("scan");

        assertThat(result).map(Report::id).contains("scan");
    }

    @Test
    void report_shouldBeEmpty_whenItDoesNotExist() throws IOException {
        when(bitbucket.reports().getReport(WORKSPACE, SLUG, HASH, "scan")).thenReturn(Optional.empty());

        final Optional<Report> result = sut.report("scan");

        assertThat(result).isEmpty();
    }

    @Test
    void report_shouldThrowIllegalArgumentException_whenTheIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> sut.report(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void newReport_shouldSendNothing_whenNotSent() {
        sut.newReport("scan", "Scan", "Details", BitbucketReportType.TEST);

        verifyNoInteractions(bitbucket);
    }

    @Test
    void newStatus_shouldSendNothing_whenNotSent() {
        final CommitStatusDraft draft =
                sut.newStatus("build", BitbucketCommitStatusState.SUCCESSFUL, "https://ci.example.com/1");

        assertThat(draft).isNotNull();
        verifyNoInteractions(bitbucket);
    }

    @Test
    void diff_shouldAskForTheSingleCommitSpec_whenCalled() throws IOException {
        when(bitbucket.commits().getDiffBetweenCommits(WORKSPACE, SLUG, HASH)).thenReturn("diff");

        final String diff = sut.diff();

        assertThat(diff).isEqualTo("diff");
    }

    @Test
    void patch_shouldAskForTheSingleCommitSpec_whenCalled() throws IOException {
        when(bitbucket.commits().getPatchBetweenCommits(WORKSPACE, SLUG, HASH)).thenReturn("patch");

        final String patch = sut.patch();

        assertThat(patch).isEqualTo("patch");
    }

    @Test
    void pullRequests_shouldLoadEachOne_whenStreamed() throws IOException {
        when(bitbucket.pullRequests().listPullRequestsForCommit(WORKSPACE, SLUG, HASH).stream())
                .thenReturn(Stream.of(
                        BitbucketPullRequestBuilder.builder().build(),
                        BitbucketPullRequestBuilder.builder().id(6L).build(),
                        BitbucketPullRequestBuilder.builder().id(7L).build()));
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 6L)).thenReturn(Optional.empty());
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 7L))
                .thenReturn(Optional.of(BitbucketPullRequestBuilder.builder()
                        .id(7L)
                        .title("Loaded")
                        .build()));

        final List<PullRequest> result = sut.pullRequests().toList();

        assertSoftly(softly -> {
            softly.assertThat(result)
                    .extracting(pullRequest -> pullRequest.title().orElseThrow())
                    .containsExactly("Loaded");
            softly.assertThat(result).extracting(PullRequest::repository).containsExactly(sut.repository());
        });
    }

    @Test
    void pullRequests_shouldLoadFromTheDestinationRepository_whenItIsAnotherOne() throws IOException {
        when(bitbucket.pullRequests().listPullRequestsForCommit(WORKSPACE, SLUG, HASH).stream())
                .thenReturn(Stream.of(
                        pullRequestInto(6L, "upstream/repo", "{r-0}"), pullRequestInto(7L, "upstream/repo", null)));
        when(bitbucket.pullRequests().getPullRequest("upstream", "{r-0}", 6L))
                .thenReturn(
                        Optional.of(BitbucketPullRequestBuilder.builder().id(6L).build()));
        when(bitbucket.pullRequests().getPullRequest("upstream", "repo", 7L))
                .thenReturn(
                        Optional.of(BitbucketPullRequestBuilder.builder().id(7L).build()));

        final List<PullRequest> result = sut.pullRequests().toList();

        assertSoftly(softly -> {
            softly.assertThat(result).extracting(PullRequest::id).containsExactly(6L, 7L);
            softly.assertThat(result)
                    .extracting(pullRequest -> pullRequest.repository().id())
                    .containsExactly("{r-0}", "repo");
        });
        verify(bitbucket.pullRequests(), never()).getPullRequest(eq(WORKSPACE), any(), anyLong());
    }

    @Test
    void commitHandle_shouldThrowIllegalArgumentException_whenTheHashIsBlank() {
        final Throwable thrown = catchThrowable(() -> Internals.commitHandle(repository, " "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("hash");
    }

    private static BitbucketPullRequest pullRequestInto(final long id, final String fullName, final String uuid) {
        return BitbucketPullRequestBuilder.builder()
                .id(id)
                .destination(BitbucketPullRequestEndpointBuilder.builder()
                        .repository(BitbucketRepositoryBuilder.builder()
                                .fullName(fullName)
                                .uuid(uuid)
                                .build())
                        .build())
                .build();
    }

    private ArgumentCaptor<BitbucketCreateCommitCommentPayload> createdComment(final BitbucketCommitComment answer)
            throws IOException {
        final ArgumentCaptor<BitbucketCreateCommitCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateCommitCommentPayload.class);
        when(bitbucket.commits().createCommitComment(any(), any(), any(), payload.capture()))
                .thenReturn(answer);
        return payload;
    }
}
