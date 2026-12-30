package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.responseWithoutId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusLinks;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusLinksCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketParticipant;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketParticipantBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpoint;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestMergeCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestSummaryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestActivity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestMergeabilityCheck;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestMergeabilityCheckUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestMergeabilityChecks;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CommitStatus;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@UnitTest
class PullRequestTest {

    private static final String HASH = "abcdef1234567";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PullRequest sut = new PullRequest(repository, response());

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final Throwable thrown = catchThrowable(() -> new PullRequest(repository, responseWithoutId()));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no id");
    }

    @Test
    void constructor_shouldThrowNullPointerException_whenAnArgumentIsNull() {
        final Throwable owner = catchThrowable(() -> new PullRequest(null, response()));
        final Throwable response = catchThrowable(() -> new PullRequest(repository, null));

        assertSoftly(softly -> {
            softly.assertThat(owner).isInstanceOf(NullPointerException.class).hasMessageContaining("repository");
            softly.assertThat(response).isInstanceOf(NullPointerException.class).hasMessageContaining("response");
        });
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryValue() {
        final BitbucketPullRequest response = BitbucketPullRequestBuilder.builder()
                .id(ID)
                .title("Add login")
                .state(BitbucketPullRequestState.MERGED)
                .author(account("{u-1}"))
                .closedBy(account("{u-2}"))
                .reviewers(List.of(account("{u-3}"), account(null)))
                .draft(true)
                .queued(true)
                .closeSourceBranch(true)
                .source(BitbucketPullRequestEndpointBuilder.builder()
                        .branch(BitbucketPullRequestEndpointBranchBuilder.builder()
                                .name("feature/login")
                                .build())
                        .repository(BitbucketRepositoryBuilder.builder()
                                .fullName("other/fork")
                                .uuid("{r-2}")
                                .build())
                        .build())
                .destination(BitbucketPullRequestEndpointBuilder.builder()
                        .branch(BitbucketPullRequestEndpointBranchBuilder.builder()
                                .name("main")
                                .build())
                        .build())
                .mergeCommit(new BitbucketPullRequestMergeCommit(HASH))
                .createdOn(Instant.parse("2020-01-02T03:04:05Z"))
                .updatedOn(Instant.parse("2021-01-02T03:04:05Z"))
                .closedOn(Instant.parse("2022-01-02T03:04:05Z"))
                .build();

        final PullRequest result = new PullRequest(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(result.id()).isEqualTo(ID);
            softly.assertThat(result.title()).contains("Add login");
            softly.assertThat(result.state()).contains(BitbucketPullRequestState.MERGED);
            softly.assertThat(result.author().map(User::id)).contains("{u-1}");
            softly.assertThat(result.closedBy().map(User::id)).contains("{u-2}");
            softly.assertThat(result.reviewers()).extracting(User::id).containsExactly("{u-3}");
            softly.assertThat(result.isDraft()).isTrue();
            softly.assertThat(result.isQueued()).isTrue();
            softly.assertThat(result.removesSourceBranchOnMerge()).isTrue();
            softly.assertThat(result.sourceBranch()).contains("feature/login");
            softly.assertThat(result.sourceRepository().map(Repository::id)).contains("{r-2}");
            softly.assertThat(result.sourceRepository()
                            .map(source -> source.workspace().slug()))
                    .contains("other");
            softly.assertThat(result.destinationBranch()).contains("main");
            softly.assertThat(result.mergeCommit().map(Commit::sha)).contains(HASH);
            softly.assertThat(result.mergeCommit().map(Commit::repository)).containsSame(repository);
            softly.assertThat(result.createdAt()).contains(Instant.parse("2020-01-02T03:04:05Z"));
            softly.assertThat(result.updatedAt()).contains(Instant.parse("2021-01-02T03:04:05Z"));
            softly.assertThat(result.closedAt()).contains(Instant.parse("2022-01-02T03:04:05Z"));
            softly.assertThat(result.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyAnId() {
        assertSoftly(softly -> {
            softly.assertThat(sut.title()).isEmpty();
            softly.assertThat(sut.description()).isEmpty();
            softly.assertThat(sut.state()).isEmpty();
            softly.assertThat(sut.closedBy()).isEmpty();
            softly.assertThat(sut.reviewers()).isEmpty();
            softly.assertThat(sut.isDraft()).isFalse();
            softly.assertThat(sut.isQueued()).isFalse();
            softly.assertThat(sut.removesSourceBranchOnMerge()).isFalse();
            softly.assertThat(sut.sourceBranch()).isEmpty();
            softly.assertThat(sut.sourceRepository()).isEmpty();
            softly.assertThat(sut.destinationBranch()).isEmpty();
            softly.assertThat(sut.mergeCommit()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
            softly.assertThat(sut.closedAt()).isEmpty();
        });
    }

    @Test
    void sourceRepository_shouldBeEmpty_whenTheForkWasDeleted() {
        final PullRequest result = new PullRequest(
                repository,
                BitbucketPullRequestBuilder.builder()
                        .id(ID)
                        .source(BitbucketPullRequestEndpointBuilder.builder()
                                .branch(BitbucketPullRequestEndpointBranchBuilder.builder()
                                        .name("feature")
                                        .build())
                                .build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(result.sourceRepository()).isEmpty();
            softly.assertThat(result.sourceBranch()).contains("feature");
        });
    }

    @Test
    void author_shouldBeEmpty_whenTheAccountIsGone() {
        final Optional<User> author = sut.author();

        assertThat(author).isEmpty();
    }

    @Test
    void description_shouldComeFromTheSummary_whenThePullRequestIsLoaded() {
        final PullRequest result = new PullRequest(
                repository,
                BitbucketPullRequestBuilder.builder()
                        .id(ID)
                        .summary(BitbucketPullRequestSummaryBuilder.builder()
                                .raw("*About*")
                                .html("<p><em>About</em></p>")
                                .build())
                        .build());

        final Optional<String> description = result.description();

        assertThat(description).contains("*About*");
    }

    @Test
    void participants_shouldBeEmpty_whenTheResponseHasNone() {
        final List<BitbucketParticipant> participants = sut.participants();

        assertThat(participants).isEmpty();
    }

    @Test
    void participants_shouldReturnThem_whenTheResponseHasSome() {
        final BitbucketParticipant participant =
                BitbucketParticipantBuilder.builder().approved(true).build();
        final PullRequest result = new PullRequest(
                repository,
                BitbucketPullRequestBuilder.builder()
                        .id(ID)
                        .participants(List.of(participant))
                        .build());

        final List<BitbucketParticipant> participants = result.participants();

        assertThat(participants).containsExactly(participant);
    }

    @Test
    void refresh_shouldReturnTheLoadedPullRequest_whenBitbucketHasIt() throws IOException {
        final BitbucketPullRequest loaded = response();
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, ID)).thenReturn(Optional.of(loaded));

        final PullRequest result = sut.refresh();

        assertThat(result.response()).isSameAs(loaded);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenThePullRequestIsGone() throws IOException {
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, ID)).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Pull request my-workspace/my-repo/7 is gone");
    }

    @Test
    void decline_shouldReturnTheDeclinedPullRequest_whenCalled() throws IOException {
        final BitbucketPullRequest declined = BitbucketPullRequestBuilder.builder()
                .id(ID)
                .state(BitbucketPullRequestState.DECLINED)
                .build();
        when(bitbucket.pullRequests().declinePullRequest(WORKSPACE, SLUG, ID)).thenReturn(declined);

        final PullRequest result = sut.decline();

        assertSoftly(softly -> {
            softly.assertThat(result.state()).contains(BitbucketPullRequestState.DECLINED);
            softly.assertThat(result.id()).isEqualTo(ID);
            softly.assertThat(result.repository()).isSameAs(repository);
        });
    }

    @Test
    void commits_shouldLeaveOutAnEntry_whenItHasNoHash() throws IOException {
        when(bitbucket.pullRequests().listCommitsOnPullRequest(WORKSPACE, SLUG, ID).stream())
                .thenReturn(Stream.of(
                        BitbucketCommitBuilder.builder().build(),
                        BitbucketCommitBuilder.builder().hash(HASH).build()));

        final List<Commit> commits = sut.commits().toList();

        assertSoftly(softly -> {
            softly.assertThat(commits).extracting(Commit::sha).containsExactly(HASH);
            softly.assertThat(commits).extracting(Commit::repository).containsExactly(repository);
        });
    }

    @Test
    void commits_shouldBelongToTheRepositoryTheyName_whenItIsAFork() throws IOException {
        when(bitbucket.pullRequests().listCommitsOnPullRequest(WORKSPACE, SLUG, ID).stream())
                .thenReturn(Stream.of(
                        BitbucketCommitBuilder.builder()
                                .hash(HASH)
                                .repository(BitbucketRepositoryBuilder.builder()
                                        .fullName("other/fork")
                                        .uuid("{r-2}")
                                        .build())
                                .build(),
                        BitbucketCommitBuilder.builder()
                                .hash(HASH)
                                .repository(BitbucketRepositoryBuilder.builder()
                                        .fullName("other/fork")
                                        .build())
                                .build()));

        final List<Commit> commits = sut.commits().toList();

        assertSoftly(softly -> {
            softly.assertThat(commits)
                    .extracting(commit -> commit.repository().workspace().slug())
                    .containsExactly("other", "other");
            softly.assertThat(commits)
                    .extracting(commit -> commit.repository().id())
                    .containsExactly("{r-2}", "fork");
        });
    }

    @Test
    void statuses_shouldBelongToTheCommitTheirLinkNames_whenItHasOne() throws IOException {
        final BitbucketCommitStatus linked = status(new BitbucketCommitStatusLinks(
                null,
                new BitbucketCommitStatusLinksCommit(
                        "https://api.bitbucket.org/2.0/repositories/other/fork/commit/" + HASH, null)));
        when(bitbucket.pullRequests().listCommitStatusesForPullRequest(WORKSPACE, SLUG, ID).stream())
                .thenReturn(Stream.of(linked));

        final List<CommitStatus> statuses = sut.statuses().toList();

        assertSoftly(softly -> {
            softly.assertThat(statuses).extracting(CommitStatus::response).containsExactly(linked);
            softly.assertThat(statuses)
                    .extracting(status -> status.commit().sha())
                    .containsExactly(HASH);
            softly.assertThat(statuses)
                    .extracting(status -> status.commit().repository().id())
                    .containsExactly("fork");
        });
    }

    @ParameterizedTest
    @MethodSource("linksWithoutACommit")
    void statuses_shouldThrowIllegalStateException_whenAnEntryNamesNoCommit(final BitbucketCommitStatusLinks links)
            throws IOException {
        when(bitbucket.pullRequests().listCommitStatusesForPullRequest(WORKSPACE, SLUG, ID).stream())
                .thenReturn(Stream.of(status(links)));
        final Stream<CommitStatus> statuses = sut.statuses();

        final Throwable thrown = catchThrowable(statuses::toList);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Status build of pull request my-workspace/my-repo/7 names no commit");
    }

    static Stream<BitbucketCommitStatusLinks> linksWithoutACommit() {
        return Stream.of(
                null,
                new BitbucketCommitStatusLinks(null, null),
                new BitbucketCommitStatusLinks(null, new BitbucketCommitStatusLinksCommit(null, null)),
                new BitbucketCommitStatusLinks(
                        null, new BitbucketCommitStatusLinksCommit("https://bitbucket.org/other/fork", null)),
                new BitbucketCommitStatusLinks(
                        null,
                        new BitbucketCommitStatusLinksCommit(
                                "https://api.bitbucket.org/2.0/repositories/other/fork/commit/%zz", null)));
    }

    @ParameterizedTest
    @MethodSource("endpointsThatCannotRun")
    void newPipeline_shouldThrowIllegalStateException_whenThePullRequestNamesNoBranchOrCommit(
            final BitbucketPullRequestEndpoint source,
            final BitbucketPullRequestEndpoint destination,
            final String missing) {
        final PullRequest incomplete = new PullRequest(
                repository,
                BitbucketPullRequestBuilder.builder()
                        .id(ID)
                        .source(source)
                        .destination(destination)
                        .build());

        final Throwable thrown = catchThrowable(incomplete::newPipeline);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Pull request my-workspace/my-repo/7 names no " + missing);
        verifyNoInteractions(bitbucket);
    }

    static Stream<Arguments> endpointsThatCannotRun() {
        final BitbucketPullRequestEndpoint complete = endpointOf("main", new BitbucketPullRequestEndpointCommit(HASH));
        return Stream.of(
                Arguments.of(null, complete, "source branch"),
                Arguments.of(endpointOf(null, null), complete, "source branch"),
                Arguments.of(complete, null, "destination branch"),
                Arguments.of(endpointOf("feature", null), complete, "source commit"),
                Arguments.of(
                        endpointOf("feature", new BitbucketPullRequestEndpointCommit(null)), complete, "source commit"),
                Arguments.of(complete, endpointOf("main", null), "destination commit"));
    }

    private static BitbucketPullRequestEndpoint endpointOf(
            final String branch, final BitbucketPullRequestEndpointCommit commit) {
        return BitbucketPullRequestEndpointBuilder.builder()
                .branch(new BitbucketPullRequestEndpointBranch(branch, null, null))
                .commit(commit)
                .build();
    }

    @Test
    void approve_shouldSendOneRequest_whenCalled() throws IOException {
        sut.approve();

        verify(bitbucket.pullRequests()).approvePullRequest(WORKSPACE, SLUG, ID);
    }

    @Test
    void unapprove_shouldSendOneRequest_whenCalled() throws IOException {
        sut.unapprove();

        verify(bitbucket.pullRequests()).unapprovePullRequest(WORKSPACE, SLUG, ID);
    }

    @Test
    void requestChanges_shouldSendOneRequest_whenCalled() throws IOException {
        sut.requestChanges();

        verify(bitbucket.pullRequests()).createPullRequestChangeRequest(WORKSPACE, SLUG, ID);
    }

    @Test
    void withdrawChangeRequest_shouldSendOneRequest_whenCalled() throws IOException {
        sut.withdrawChangeRequest();

        verify(bitbucket.pullRequests()).deletePullRequestChangeRequest(WORKSPACE, SLUG, ID);
    }

    @Test
    void activity_shouldReturnTheEntries_whenBitbucketListsThem() throws IOException {
        final BitbucketPullRequestActivity entry = new BitbucketPullRequestActivity(null, null, null, null);
        when(bitbucket.pullRequests().listActivityLogForPullRequest(WORKSPACE, SLUG, ID).stream())
                .thenReturn(Stream.of(entry));

        final Stream<BitbucketPullRequestActivity> activity = sut.activity();

        assertThat(activity).containsExactly(entry);
    }

    @Test
    void diffAndPatch_shouldReturnTheNumberOfBytes_whenCalled() throws IOException {
        final OutputStream out = new ByteArrayOutputStream();
        when(bitbucket.pullRequests().getPullRequestDiff(WORKSPACE, SLUG, ID, out))
                .thenReturn(3L);
        when(bitbucket.pullRequests().getPatchForPullRequest(WORKSPACE, SLUG, ID, out))
                .thenReturn(4L);

        final long diff = sut.diff(out);
        final long patch = sut.patch(out);

        assertSoftly(softly -> {
            softly.assertThat(diff).isEqualTo(3L);
            softly.assertThat(patch).isEqualTo(4L);
        });
    }

    @Test
    void diffAndPatch_shouldThrowNullPointerException_whenTheStreamIsNull() {
        final Throwable diff = catchThrowable(() -> sut.diff(null));
        final Throwable patch = catchThrowable(() -> sut.patch(null));

        assertSoftly(softly -> {
            softly.assertThat(diff).isInstanceOf(NullPointerException.class).hasMessageContaining("out");
            softly.assertThat(patch).isInstanceOf(NullPointerException.class).hasMessageContaining("out");
        });
    }

    @Test
    void mergeabilityChecks_shouldReturnTheChecks_whenBitbucketHasThem() throws IOException {
        final BitbucketPullRequestMergeabilityCheck check = mock(BitbucketPullRequestMergeabilityCheckUnknown.class);
        when(bitbucket.pullRequests().listPullRequestMergeabilityChecks(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.of(new BitbucketPullRequestMergeabilityChecks(1L, List.of(check))));

        final List<BitbucketPullRequestMergeabilityCheck> checks = sut.mergeabilityChecks();

        assertThat(checks).containsExactly(check);
    }

    @Test
    void mergeabilityChecks_shouldThrowIllegalStateException_whenThePullRequestIsGone() throws IOException {
        when(bitbucket.pullRequests().listPullRequestMergeabilityChecks(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::mergeabilityChecks);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageEndingWith("is gone");
    }

    private static BitbucketAccount account(final String uuid) {
        return BitbucketAccountBuilder.builder().uuid(uuid).build();
    }

    private static BitbucketCommitStatus status(final BitbucketCommitStatusLinks links) {
        return BitbucketCommitStatusBuilder.builder()
                .key("build")
                .state(BitbucketCommitStatusState.SUCCESSFUL)
                .links(links)
                .build();
    }
}
