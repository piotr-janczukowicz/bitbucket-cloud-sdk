package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.queue;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.queued;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequestStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.Pipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class MergeQueueEntryTest {

    private static final Instant QUEUED = Instant.parse("2026-01-02T03:04:05Z");
    private static final Instant ACTIVE = Instant.parse("2026-01-02T03:05:05Z");

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final MergeQueue queue = new MergeQueue(repository, queue("{q-1}").build());

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketMergeQueuePullRequest response = queued(7L)
                .status(BitbucketMergeQueuePullRequestStatus.QUEUED)
                .rank(2)
                .queuedOn(QUEUED)
                .lastActivityOn(ACTIVE)
                .pipeline(BitbucketPipelineBuilder.builder().uuid("{p-1}").build())
                .build();

        final MergeQueueEntry sut = new MergeQueueEntry(queue, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.mergeQueue()).isSameAs(queue);
            softly.assertThat(sut.pullRequestId()).isEqualTo(7L);
            softly.assertThat(sut.status()).contains(BitbucketMergeQueuePullRequestStatus.QUEUED);
            softly.assertThat(sut.position()).hasValue(2);
            softly.assertThat(sut.queuedAt()).contains(QUEUED);
            softly.assertThat(sut.lastActivityAt()).contains(ACTIVE);
            softly.assertThat(sut.pipeline()).map(Pipeline::id).contains("{p-1}");
            softly.assertThat(sut.pipeline()).map(Pipeline::repository).containsSame(repository);
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasNoOptionalField() {
        final MergeQueueEntry sut = new MergeQueueEntry(queue, queued(7L).build());

        assertSoftly(softly -> {
            softly.assertThat(sut.status()).isEmpty();
            softly.assertThat(sut.position()).isEmpty();
            softly.assertThat(sut.queuedAt()).isEmpty();
            softly.assertThat(sut.lastActivityAt()).isEmpty();
            softly.assertThat(sut.pipeline()).isEmpty();
        });
    }

    @Test
    void pipeline_shouldBeEmpty_whenItHasNoUuid() {
        final MergeQueueEntry missing = new MergeQueueEntry(
                queue,
                queued(7L).pipeline(BitbucketPipelineBuilder.builder().build()).build());
        final MergeQueueEntry blank = new MergeQueueEntry(
                queue,
                queued(7L)
                        .pipeline(BitbucketPipelineBuilder.builder().uuid(" ").build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(missing.pipeline()).isEmpty();
            softly.assertThat(blank.pipeline()).isEmpty();
        });
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseNamesNoPullRequest() {
        final BitbucketMergeQueuePullRequest response =
                BitbucketMergeQueuePullRequestBuilder.builder().build();

        final Throwable thrown = catchThrowable(() -> new MergeQueueEntry(queue, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no pull request id");
    }

    @Test
    void requestPullRequest_shouldLoadThePullRequest_whenItExists() throws IOException {
        when(bitbucket.pullRequests().getPullRequest("my-workspace", "my-repo", 7L))
                .thenReturn(Optional.of(
                        BitbucketPullRequestBuilder.builder().id(7L).title("t").build()));

        final PullRequest result = new MergeQueueEntry(queue, queued(7L).build()).requestPullRequest();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(7L);
            softly.assertThat(result.title()).contains("t");
        });
    }

    @Test
    void requestPullRequest_shouldThrowIllegalStateException_whenThePullRequestIsGone() throws IOException {
        when(bitbucket.pullRequests().getPullRequest("my-workspace", "my-repo", 7L))
                .thenReturn(Optional.empty());
        final MergeQueueEntry sut = new MergeQueueEntry(queue, queued(7L).build());

        final Throwable thrown = catchThrowable(sut::requestPullRequest);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void remove_shouldRemoveByTheIds_whenCalled() throws IOException {
        new MergeQueueEntry(queue, queued(7L).build()).remove();

        verify(bitbucket.mergeQueues()).removePullRequestFromMergeQueue("my-workspace", "my-repo", "{q-1}", 7L);
    }

    @Test
    void refresh_shouldReturnTheReloadedEntry_whenItExists() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueuePullRequest("my-workspace", "my-repo", "{q-1}", 7L))
                .thenReturn(Optional.of(queued(7L).rank(1).build()));

        final MergeQueueEntry result = new MergeQueueEntry(queue, queued(7L).build()).refresh();

        assertThat(result.position()).hasValue(1);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheEntryIsGone() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueuePullRequest("my-workspace", "my-repo", "{q-1}", 7L))
                .thenReturn(Optional.empty());
        final MergeQueueEntry sut = new MergeQueueEntry(queue, queued(7L).build());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }
}
