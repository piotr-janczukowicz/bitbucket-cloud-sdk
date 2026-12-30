package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketGetMergeTaskStatusForPullRequestResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpResponse;
import io.github.piotr_janczukowicz.http.client.HttpResult;
import io.github.piotr_janczukowicz.json.JsonDecodeException;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.stubbing.OngoingStubbing;

@UnitTest
class MergeTest {

    private static final String TASKS =
            "https://api.bitbucket.org/2.0/repositories/my-workspace/my-repo/pullrequests/7/merge/task-status/";
    private static final String TASK = "t-1";
    private static final String UNREADABLE = "Bitbucket accepted the merge of pull request 7 but its answer cannot be"
            + " read; read the pull request to see its state";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PullRequest pullRequest = new PullRequest(repository, response());

    @Test
    void merge_shouldHoldTheMergedPullRequest_whenTheAnswerHasIt() throws IOException {
        answers(200, HttpHeaders.empty(), PullRequestsFixtures.response());

        final Merge result = pullRequest.merge();

        assertThat(result.pullRequest()).map(PullRequest::id).contains(ID);
    }

    @Test
    void merge_shouldSayThatItWasAccepted_whenTheAnswerHasNoBody() throws IOException {
        answers(200, HttpHeaders.empty(), null);

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage(UNREADABLE);
    }

    @Test
    void merge_shouldSayThatItWasAccepted_whenTheAnswerCannotBeDecoded() throws IOException {
        final JsonDecodeException failure = new JsonDecodeException("broken", null);
        merging().thenThrow(failure);

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(UNREADABLE)
                .hasCause(failure);
    }

    @Test
    void merge_shouldPassTheFailureOn_whenTheClientRefusesToSend() throws IOException {
        final IllegalStateException failure = new IllegalStateException("no credential");
        merging().thenThrow(failure);

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown).isSameAs(failure);
    }

    @ParameterizedTest
    @CsvSource({
        "https://api.bitbucket.org/2.0/repositories/{w}/{r}/pullrequests/7/merge/task-status/t-1, t-1",
        "/2.0/repositories/w/r/pullrequests/7/merge/task-status/t-1?a=b/c, t-1",
        "/2.0/repositories/w/r/pullrequests/7/merge/task-status/t-1#a/b, t-1",
        "/2.0/repositories/w/r/pullrequests/7/merge/task-status/t-1/, t-1",
        "/2.0/repositories/w/r/pullrequests/7/merge/task-status/t-1/?a=b/, t-1",
        "/2.0/repositories/w/r/pullrequests/7/merge/task-status/t-1/#a/, t-1",
        "/2.0/repositories/w/r/pullrequests/7/merge/task-status/a%2Fb%20c, a/b c"
    })
    void refresh_shouldAskForTheTaskOfTheLocation_whenTheAddressIsUnusual(final String location, final String task)
            throws IOException {
        answers(202, HttpHeaders.of("Location", location), null);
        status(task, Optional.of(status(BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus.SUCCESS)));
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, ID)).thenReturn(Optional.of(response()));

        final Merge result = pullRequest.merge().refresh();

        assertThat(result.isPending()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                " ",
                "t-1",
                "https://api.bitbucket.org/2.0/repositories/w/r/pullrequests/7",
                "https://api.bitbucket.org/2.0/repositories/",
                "https://api.bitbucket.org/2.0/repositories/task-status",
                "https://api.bitbucket.org/2.0/repositories/w/r/pullrequests/7/merge/task-status",
                "https://api.bitbucket.org/2.0/repositories/w/r/pullrequests/7/merge/task-status/",
                "https://api.bitbucket.org/2.0/repositories/w/r/pullrequests/7/merge/task-status/?a=b",
                "https://api.bitbucket.org/2.0/repositories/w/r/pullrequests/7/merge/task-status//",
                "https://api.bitbucket.org/2.0/repositories/w/r/pullrequests/7/merge/task-status/t-1//",
                "https://api.bitbucket.org/2.0/repositories/w/r/pullrequests/7/merge/task-status/%zz"
            })
    void merge_shouldSayThatItWasAccepted_whenTheLocationNamesNoTask(final String location) throws IOException {
        answers(202, HttpHeaders.of("Location", location), null);

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bitbucket accepted the merge of pull request 7 but named no task; read the pull request to"
                        + " see its state");
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(
            value = BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus.class,
            mode = EnumSource.Mode.EXCLUDE,
            names = "SUCCESS")
    void refresh_shouldStayPending_whenTheStatusIsNotSuccess(
            final BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus taskStatus) throws IOException {
        final Merge pending = pending();
        status(TASK, Optional.of(status(taskStatus)));

        final Merge result = pending.refresh();

        assertSoftly(softly -> {
            softly.assertThat(result.isPending()).isTrue();
            softly.assertThat(result.pullRequest()).isEmpty();
        });
    }

    @Test
    void refresh_shouldHoldThePullRequestOfTheResult_whenTheTaskSucceeded() throws IOException {
        final Merge pending = pending();
        final BitbucketPullRequest merged = PullRequestsFixtures.response();
        status(
                TASK,
                Optional.of(new BitbucketGetMergeTaskStatusForPullRequestResponse(
                        BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus.SUCCESS, null, merged, null)));

        final Merge result = pending.refresh();

        final PullRequest held = result.pullRequest().orElseThrow();
        assertSoftly(softly -> {
            softly.assertThat(result.isPending()).isFalse();
            softly.assertThat(held.response()).isSameAs(merged);
            softly.assertThat(held.id()).isEqualTo(ID);
            softly.assertThat(held.repository()).isSameAs(repository);
            softly.assertThat(pending.isPending()).isTrue();
        });
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheTaskIsMissing() throws IOException {
        final Merge pending = pending();
        status(TASK, Optional.empty());

        final Throwable thrown = catchThrowable(pending::refresh);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Merge task t-1 of pull request 7 is gone; read the pull request to see its state");
    }

    private Merge pending() throws IOException {
        answers(202, HttpHeaders.of("Location", TASKS + TASK), null);
        return pullRequest.merge();
    }

    private void answers(final int status, final HttpHeaders headers, final BitbucketPullRequest value)
            throws IOException {
        merging().thenReturn(new HttpResult<>(new HttpResponse(status, headers, null), value));
    }

    private OngoingStubbing<HttpResult<BitbucketPullRequest>> merging() throws IOException {
        return when(bitbucket
                .pullRequests()
                .mergePullRequest(
                        eq(WORKSPACE),
                        eq(SLUG),
                        eq(ID),
                        any(BitbucketMergePullRequestPayload.class),
                        any(BitbucketMergePullRequestFilter.class)));
    }

    private void status(final String task, final Optional<BitbucketGetMergeTaskStatusForPullRequestResponse> answer)
            throws IOException {
        when(bitbucket.pullRequests().getMergeTaskStatusForPullRequest(WORKSPACE, SLUG, ID, task))
                .thenReturn(answer);
    }

    private static BitbucketGetMergeTaskStatusForPullRequestResponse status(
            final BitbucketGetMergeTaskStatusForPullRequestResponseTaskStatus taskStatus) {
        return new BitbucketGetMergeTaskStatusForPullRequestResponse(taskStatus, null, null, null);
    }
}
