package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.CREATED;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.UPDATED;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.task;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.taskBuilder;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestTaskPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTask;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTaskContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTaskState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestTaskPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestTaskState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class PullRequestTaskTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final PullRequest pullRequest = new PullRequest(repository(bitbucket), response());
    private final PullRequestTask sut = new PullRequestTask(pullRequest, task(9L));

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final Throwable thrown = catchThrowable(() -> new PullRequestTask(pullRequest, task(null)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no id");
    }

    @Test
    void constructor_shouldThrowNullPointerException_whenAnArgumentIsNull() {
        final Throwable owner = catchThrowable(() -> new PullRequestTask(null, task(9L)));
        final Throwable answer = catchThrowable(() -> new PullRequestTask(pullRequest, null));

        assertSoftly(softly -> {
            softly.assertThat(owner).isInstanceOf(NullPointerException.class).hasMessageContaining("pullRequest");
            softly.assertThat(answer).isInstanceOf(NullPointerException.class).hasMessageContaining("response");
        });
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketPullRequestCommentTask full = taskBuilder(9L)
                .content(BitbucketPullRequestCommentTaskContentBuilder.builder()
                        .raw("Fix")
                        .build())
                .state(BitbucketPullRequestCommentTaskState.RESOLVED)
                .creator(BitbucketAccountBuilder.builder().uuid("{u-1}").build())
                .resolvedBy(BitbucketAccountBuilder.builder().uuid("{u-2}").build())
                .resolvedOn(UPDATED)
                .build();

        final PullRequestTask loaded = new PullRequestTask(pullRequest, full);

        assertSoftly(softly -> {
            softly.assertThat(loaded.pullRequest()).isSameAs(pullRequest);
            softly.assertThat(loaded.id()).isEqualTo(9L);
            softly.assertThat(loaded.text()).contains("Fix");
            softly.assertThat(loaded.isResolved()).isTrue();
            softly.assertThat(loaded.creator().map(User::id)).contains("{u-1}");
            softly.assertThat(loaded.resolvedBy().map(User::id)).contains("{u-2}");
            softly.assertThat(loaded.resolvedAt()).contains(UPDATED);
            softly.assertThat(loaded.createdAt()).isEqualTo(CREATED);
            softly.assertThat(loaded.updatedAt()).isEqualTo(UPDATED);
            softly.assertThat(loaded.response()).isSameAs(full);
        });
    }

    @Test
    void creator_shouldBeEmpty_whenBitbucketSendsNull() {
        assertSoftly(softly -> {
            softly.assertThat(sut.creator()).isEmpty();
            softly.assertThat(sut.text()).isEmpty();
            softly.assertThat(sut.resolvedBy()).isEmpty();
            softly.assertThat(sut.resolvedAt()).isEmpty();
            softly.assertThat(sut.isResolved()).isFalse();
        });
    }

    @Test
    void isResolved_shouldBeFalse_whenTheStateIsUnrecognized() {
        final PullRequestTask loaded = new PullRequestTask(
                pullRequest,
                taskBuilder(9L)
                        .state(BitbucketPullRequestCommentTaskState.UNRECOGNIZED)
                        .build());

        final boolean resolved = loaded.isResolved();

        assertThat(resolved).isFalse();
    }

    @Test
    void tasks_shouldLeaveOutEntriesWithoutId_whenListed() throws IOException {
        when(bitbucket.pullRequests().listPullRequestTasks(WORKSPACE, SLUG, ID).stream())
                .thenReturn(Stream.of(task(null), task(9L)));

        final Stream<PullRequestTask> tasks = pullRequest.tasks();

        assertThat(tasks).extracting(PullRequestTask::id).containsExactly(9L);
    }

    @Test
    void task_shouldReturnTheTask_whenBitbucketHasIt() throws IOException {
        when(bitbucket.pullRequests().getPullRequestTask(WORKSPACE, SLUG, ID, 9L))
                .thenReturn(Optional.of(task(9L)));

        final Optional<PullRequestTask> found = pullRequest.task(9L);

        assertThat(found).map(PullRequestTask::id).contains(9L);
    }

    @Test
    void task_shouldBeEmpty_whenThereIsNone() throws IOException {
        when(bitbucket.pullRequests().getPullRequestTask(WORKSPACE, SLUG, ID, 9L))
                .thenReturn(Optional.empty());

        final Optional<PullRequestTask> found = pullRequest.task(9L);

        assertThat(found).isEmpty();
    }

    @Test
    void addTask_shouldNameNoComment_whenAddedToThePullRequest() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestTaskPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreatePullRequestTaskPayload.class);
        when(bitbucket.pullRequests().createPullRequestTask(eq(WORKSPACE), eq(SLUG), eq(ID), payload.capture()))
                .thenReturn(task(9L));

        final PullRequestTask created = pullRequest.addTask("Fix");

        assertSoftly(softly -> {
            softly.assertThat(created.id()).isEqualTo(9L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Fix");
            softly.assertThat(payload.getValue().comment()).isNull();
        });
    }

    @Test
    void update_shouldSendOnlyTheText_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestTaskPayload> payload = change();

        final PullRequestTask updated = sut.update("Better");

        assertSoftly(softly -> {
            softly.assertThat(updated.id()).isEqualTo(9L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Better");
            softly.assertThat(payload.getValue().state()).isNull();
        });
    }

    @Test
    void resolve_shouldSendResolved_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestTaskPayload> payload = change();

        final PullRequestTask resolved = sut.resolve();

        assertSoftly(softly -> {
            softly.assertThat(resolved.id()).isEqualTo(9L);
            softly.assertThat(payload.getValue().state()).isEqualTo(BitbucketUpdatePullRequestTaskState.RESOLVED);
            softly.assertThat(payload.getValue().content()).isNull();
        });
    }

    @Test
    void reopen_shouldSendUnresolved_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestTaskPayload> payload = change();

        final PullRequestTask reopened = sut.reopen();

        assertSoftly(softly -> {
            softly.assertThat(reopened.id()).isEqualTo(9L);
            softly.assertThat(payload.getValue().state()).isEqualTo(BitbucketUpdatePullRequestTaskState.UNRESOLVED);
            softly.assertThat(payload.getValue().content()).isNull();
        });
    }

    @Test
    void update_shouldThrowIllegalArgumentException_whenTheTextIsBlank() {
        final Throwable update = catchThrowable(() -> sut.update(" "));
        final Throwable add = catchThrowable(() -> pullRequest.addTask(" "));

        assertSoftly(softly -> {
            softly.assertThat(update).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(add).isInstanceOf(IllegalArgumentException.class);
            verifyNoInteractions(bitbucket.pullRequests());
        });
    }

    @Test
    void delete_shouldDeleteTheTask_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pullRequests()).deletePullRequestTask(WORKSPACE, SLUG, ID, 9L);
    }

    @Test
    void refresh_shouldLoadTheTaskAgain_whenCalled() throws IOException {
        final BitbucketPullRequestCommentTask fresh = task(9L);
        when(bitbucket.pullRequests().getPullRequestTask(WORKSPACE, SLUG, ID, 9L))
                .thenReturn(Optional.of(fresh));

        final PullRequestTask result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheTaskIsGone() throws IOException {
        when(bitbucket.pullRequests().getPullRequestTask(WORKSPACE, SLUG, ID, 9L))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Pull request task 9 is gone");
    }

    private ArgumentCaptor<BitbucketUpdatePullRequestTaskPayload> change() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestTaskPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdatePullRequestTaskPayload.class);
        when(bitbucket.pullRequests().updatePullRequestTask(eq(WORKSPACE), eq(SLUG), eq(ID), eq(9L), payload.capture()))
                .thenReturn(task(9L));
        return payload;
    }
}
