package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.queue;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.queued;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueue;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.mergequeues.BitbucketListMergeQueuesFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.mergequeues.BitbucketListMergeQueuesFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class MergeQueueTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketMergeQueue response = queue("{q-1}").build();

        final MergeQueue sut = new MergeQueue(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.id()).isEqualTo("{q-1}");
            softly.assertThat(sut.name()).contains("main");
            softly.assertThat(sut.status()).contains("ACTIVE");
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheTextIsBlank() {
        final MergeQueue sut =
                new MergeQueue(repository, queue("{q-1}").name("").state(" ").build());

        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEmpty();
            softly.assertThat(sut.status()).isEmpty();
        });
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasABlankUuid() {
        final BitbucketMergeQueue response = queue(" ").build();

        final Throwable thrown = catchThrowable(() -> new MergeQueue(repository, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no UUID");
    }

    @Test
    void mergeQueues_shouldLeaveOutEntries_whenTheyHaveNoUuid() throws IOException {
        when(bitbucket.mergeQueues().listMergeQueues("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(queue("").build(), queue("{q-1}").build()));

        final Stream<MergeQueue> result = repository.mergeQueues();

        assertThat(result).extracting(MergeQueue::id).containsExactly("{q-1}");
    }

    @Test
    void mergeQueues_shouldPassTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListMergeQueuesFilter filter = BitbucketListMergeQueuesFilterBuilder.builder()
                .targetBranch("main")
                .build();
        when(bitbucket.mergeQueues().listMergeQueues("my-workspace", "my-repo", filter).stream())
                .thenReturn(Stream.of(queue("{q-1}").build(), queue(" ").build()));

        final Stream<MergeQueue> result = repository.mergeQueues(filter);

        assertThat(result).extracting(MergeQueue::id).containsExactly("{q-1}");
    }

    @Test
    void mergeQueue_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueue("my-workspace", "my-repo", "{q-1}"))
                .thenReturn(Optional.empty());

        final Optional<MergeQueue> result = repository.mergeQueue("{q-1}");

        assertThat(result).isEmpty();
    }

    @Test
    void mergeQueue_shouldReturnTheQueue_whenBitbucketHasIt() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueue("my-workspace", "my-repo", "{q-1}"))
                .thenReturn(Optional.of(queue("{q-1}").build()));

        final Optional<MergeQueue> result = repository.mergeQueue("{q-1}");

        assertThat(result).map(MergeQueue::id).contains("{q-1}");
    }

    @Test
    void mergeQueue_shouldThrowIllegalArgumentException_whenTheIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> repository.mergeQueue(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void entry_shouldLeaveOutThePullRequest_whenItHasNoId() throws IOException {
        when(bitbucket.mergeQueues().listMergeQueuePullRequests("my-workspace", "my-repo", "{q-1}").stream())
                .thenReturn(Stream.of(
                        BitbucketMergeQueuePullRequestBuilder.builder().build(),
                        queued(null).build(),
                        queued(7L).build()));

        final Stream<MergeQueueEntry> result =
                new MergeQueue(repository, queue("{q-1}").build()).entries();

        assertThat(result).extracting(MergeQueueEntry::pullRequestId).containsExactly(7L);
    }

    @Test
    void entry_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueuePullRequest("my-workspace", "my-repo", "{q-1}", 7L))
                .thenReturn(Optional.empty());

        final Optional<MergeQueueEntry> result =
                new MergeQueue(repository, queue("{q-1}").build()).entry(7L);

        assertThat(result).isEmpty();
    }

    @Test
    void entry_shouldReturnTheEntry_whenBitbucketHasIt() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueuePullRequest("my-workspace", "my-repo", "{q-1}", 7L))
                .thenReturn(Optional.of(queued(7L).build()));
        final MergeQueue sut = new MergeQueue(repository, queue("{q-1}").build());

        final Optional<MergeQueueEntry> result = sut.entry(7L);

        assertThat(result).map(MergeQueueEntry::pullRequestId).contains(7L);
    }

    @Test
    void refresh_shouldReturnTheReloadedQueue_whenItExists() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueue("my-workspace", "my-repo", "{q-1}"))
                .thenReturn(Optional.of(queue("{q-1}").name("dev").build()));

        final MergeQueue result = new MergeQueue(repository, queue("{q-1}").build()).refresh();

        assertThat(result.name()).contains("dev");
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheQueueIsGone() throws IOException {
        when(bitbucket.mergeQueues().getMergeQueue("my-workspace", "my-repo", "{q-1}"))
                .thenReturn(Optional.empty());
        final MergeQueue sut = new MergeQueue(repository, queue("{q-1}").build());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }
}
