package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.CREATED;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.UPDATED;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.comment;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.task;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommentResolutionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentInlineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestTaskPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketListPullRequestCommentsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketListPullRequestCommentsFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

@UnitTest
class PullRequestCommentTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final PullRequest pullRequest = new PullRequest(repository(bitbucket), response());
    private final PullRequestComment sut = new PullRequestComment(pullRequest, comment(5L));

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final Throwable thrown = catchThrowable(() -> new PullRequestComment(pullRequest, comment(null)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no id");
    }

    @Test
    void constructor_shouldThrowNullPointerException_whenAnArgumentIsNull() {
        final Throwable owner = catchThrowable(() -> new PullRequestComment(null, comment(5L)));
        final Throwable answer = catchThrowable(() -> new PullRequestComment(pullRequest, null));

        assertSoftly(softly -> {
            softly.assertThat(owner).isInstanceOf(NullPointerException.class).hasMessageContaining("pullRequest");
            softly.assertThat(answer).isInstanceOf(NullPointerException.class).hasMessageContaining("response");
        });
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketPullRequestComment full = BitbucketPullRequestCommentBuilder.builder()
                .id(5L)
                .content(BitbucketPullRequestCommentContentBuilder.builder()
                        .raw("Nice")
                        .build())
                .user(BitbucketAccountBuilder.builder().uuid("{u-1}").build())
                .inline(BitbucketPullRequestCommentInlineBuilder.builder()
                        .path("src/A.java")
                        .to(3)
                        .build())
                .deleted(true)
                .resolution(BitbucketCommentResolutionBuilder.builder()
                        .type("comment_resolution")
                        .user(BitbucketAccountBuilder.builder().uuid("{u-2}").build())
                        .build())
                .createdOn(CREATED)
                .updatedOn(UPDATED)
                .build();

        final PullRequestComment loaded = new PullRequestComment(pullRequest, full);

        assertSoftly(softly -> {
            softly.assertThat(loaded.pullRequest()).isSameAs(pullRequest);
            softly.assertThat(loaded.id()).isEqualTo(5L);
            softly.assertThat(loaded.body()).contains("Nice");
            softly.assertThat(loaded.author().map(User::id)).contains("{u-1}");
            softly.assertThat(loaded.path()).contains("src/A.java");
            softly.assertThat(loaded.line()).hasValue(3);
            softly.assertThat(loaded.isDeleted()).isTrue();
            softly.assertThat(loaded.isResolved()).isTrue();
            softly.assertThat(loaded.resolvedBy().map(User::id)).contains("{u-2}");
            softly.assertThat(loaded.createdAt()).contains(CREATED);
            softly.assertThat(loaded.updatedAt()).contains(UPDATED);
            softly.assertThat(loaded.response()).isSameAs(full);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheId() {
        assertSoftly(softly -> {
            softly.assertThat(sut.body()).isEmpty();
            softly.assertThat(sut.author()).isEmpty();
            softly.assertThat(sut.path()).isEmpty();
            softly.assertThat(sut.line()).isEmpty();
            softly.assertThat(sut.isDeleted()).isFalse();
            softly.assertThat(sut.resolvedBy()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void isResolved_shouldBeFalse_whenTheCommentHasNoResolution() {
        final boolean resolved = sut.isResolved();

        assertThat(resolved).isFalse();
    }

    @Test
    void resolvedBy_shouldBeEmpty_whenTheResolutionNamesNoUser() {
        final PullRequestComment loaded = new PullRequestComment(
                pullRequest,
                BitbucketPullRequestCommentBuilder.builder()
                        .id(5L)
                        .resolution(BitbucketCommentResolutionBuilder.builder()
                                .type("comment_resolution")
                                .build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(loaded.isResolved()).isTrue();
            softly.assertThat(loaded.resolvedBy()).isEmpty();
        });
    }

    @Test
    void line_shouldBeEmpty_whenTheCommentIsOnARemovedLine() {
        final PullRequestComment loaded = new PullRequestComment(
                pullRequest,
                BitbucketPullRequestCommentBuilder.builder()
                        .id(5L)
                        .inline(BitbucketPullRequestCommentInlineBuilder.builder()
                                .path("a")
                                .from(3)
                                .build())
                        .build());

        assertSoftly(softly -> {
            softly.assertThat(loaded.line()).isEmpty();
            softly.assertThat(loaded.path()).contains("a");
        });
    }

    @Test
    void body_shouldBeEmpty_whenTheContentHasNoRawText() {
        final PullRequestComment loaded = new PullRequestComment(
                pullRequest,
                BitbucketPullRequestCommentBuilder.builder()
                        .id(5L)
                        .content(BitbucketPullRequestCommentContentBuilder.builder()
                                .build())
                        .build());

        final Optional<String> body = loaded.body();

        assertThat(body).isEmpty();
    }

    @Test
    void comments_shouldLeaveOutEntriesWithoutId_whenListed() throws IOException {
        when(bitbucket
                        .pullRequests()
                        .listPullRequestComments(WORKSPACE, SLUG, ID, BitbucketListPullRequestCommentsFilter.empty())
                        .stream())
                .thenReturn(Stream.of(comment(null), comment(5L)));

        final Stream<PullRequestComment> comments = pullRequest.comments();

        assertThat(comments).extracting(PullRequestComment::id).containsExactly(5L);
    }

    @Test
    void comments_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListPullRequestCommentsFilter filter = BitbucketListPullRequestCommentsFilterBuilder.builder()
                .q("deleted = false")
                .build();
        when(bitbucket.pullRequests().listPullRequestComments(WORKSPACE, SLUG, ID, filter).stream())
                .thenReturn(Stream.of(comment(5L)));

        final Stream<PullRequestComment> comments = pullRequest.comments(filter);

        assertThat(comments).extracting(PullRequestComment::pullRequest).containsExactly(pullRequest);
    }

    @Test
    void comments_shouldThrowNullPointerException_whenTheFilterIsNull() {
        final Throwable thrown = catchThrowable(() -> pullRequest.comments(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("filter");
    }

    @Test
    void comment_shouldReturnTheComment_whenBitbucketHasIt() throws IOException {
        when(bitbucket.pullRequests().getPullRequestComment(WORKSPACE, SLUG, ID, 5L))
                .thenReturn(Optional.of(comment(5L)));

        final Optional<PullRequestComment> found = pullRequest.comment(5L);

        assertThat(found).map(PullRequestComment::id).contains(5L);
    }

    @Test
    void comment_shouldBeEmpty_whenThereIsNone() throws IOException {
        when(bitbucket.pullRequests().getPullRequestComment(WORKSPACE, SLUG, ID, 5L))
                .thenReturn(Optional.empty());

        final Optional<PullRequestComment> found = pullRequest.comment(5L);

        assertThat(found).isEmpty();
    }

    @Test
    void comment_shouldSendOnlyTheBody_whenNoPathIsGiven() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestCommentPayload> payload = creation(6L);

        final PullRequestComment created = pullRequest.comment("Hello");

        assertSoftly(softly -> {
            softly.assertThat(created.id()).isEqualTo(6L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Hello");
            softly.assertThat(payload.getValue().inline()).isNull();
            softly.assertThat(payload.getValue().parent()).isNull();
        });
    }

    @Test
    void comment_shouldPointAtTheNewLine_whenAPathIsGiven() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestCommentPayload> payload = creation(6L);

        pullRequest.comment("Hello", "src/A.java", 3);

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().inline().path()).isEqualTo("src/A.java");
            softly.assertThat(payload.getValue().inline().to()).isEqualTo(3);
            softly.assertThat(payload.getValue().inline().from()).isNull();
        });
    }

    @Test
    void comment_shouldThrowIllegalArgumentException_whenAnArgumentIsInvalid() {
        final Throwable body = catchThrowable(() -> pullRequest.comment(" "));
        final Throwable path = catchThrowable(() -> pullRequest.comment("a", " ", 1));
        final Throwable line = catchThrowable(() -> pullRequest.comment("a", "b", 0));

        assertSoftly(softly -> {
            softly.assertThat(body).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("body");
            softly.assertThat(path).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(line).isInstanceOf(IllegalArgumentException.class);
            verifyNoInteractions(bitbucket.pullRequests());
        });
    }

    @Test
    void reply_shouldSendTheParentsId_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestCommentPayload> payload = creation(6L);

        final PullRequestComment reply = sut.reply("Thanks");

        assertSoftly(softly -> {
            softly.assertThat(reply.id()).isEqualTo(6L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Thanks");
            softly.assertThat(payload.getValue().parent()).isEqualTo(comment(5L));
        });
    }

    @Test
    void addTask_shouldNameTheComment_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestTaskPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreatePullRequestTaskPayload.class);
        when(bitbucket.pullRequests().createPullRequestTask(eq(WORKSPACE), eq(SLUG), eq(ID), payload.capture()))
                .thenReturn(task(9L));

        final PullRequestTask created = sut.addTask("Fix");

        assertSoftly(softly -> {
            softly.assertThat(created.id()).isEqualTo(9L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Fix");
            softly.assertThat(payload.getValue().comment()).isEqualTo(comment(5L));
        });
    }

    @Test
    void update_shouldSendOnlyTheBody_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdatePullRequestCommentPayload.class);
        when(bitbucket
                        .pullRequests()
                        .updatePullRequestComment(eq(WORKSPACE), eq(SLUG), eq(ID), eq(5L), payload.capture()))
                .thenReturn(comment(5L));

        final PullRequestComment updated = sut.update("Better");

        assertSoftly(softly -> {
            softly.assertThat(updated.id()).isEqualTo(5L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Better");
            softly.assertThat(payload.getValue().id()).isNull();
        });
    }

    @Test
    void update_shouldThrowIllegalArgumentException_whenTheBodyIsBlank() {
        final Throwable update = catchThrowable(() -> sut.update(" "));
        final Throwable reply = catchThrowable(() -> sut.reply(" "));
        final Throwable task = catchThrowable(() -> sut.addTask(" "));

        assertSoftly(softly -> {
            softly.assertThat(update).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(reply).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(task).isInstanceOf(IllegalArgumentException.class);
            verifyNoInteractions(bitbucket.pullRequests());
        });
    }

    @Test
    void resolve_shouldLoadTheCommentAgain_whenBitbucketResolvedIt() throws IOException {
        final BitbucketPullRequestComment fresh = comment(5L);
        final BitbucketPullRequestsApi pullRequests = bitbucket.pullRequests();
        when(pullRequests.getPullRequestComment(WORKSPACE, SLUG, ID, 5L)).thenReturn(Optional.of(fresh));
        final InOrder order = inOrder(pullRequests);

        final PullRequestComment result = sut.resolve();

        assertThat(result.response()).isSameAs(fresh);
        order.verify(pullRequests).resolveCommentThread(WORKSPACE, SLUG, ID, 5L);
        order.verify(pullRequests).getPullRequestComment(WORKSPACE, SLUG, ID, 5L);
    }

    @Test
    void reopen_shouldLoadTheCommentAgain_whenBitbucketReopenedIt() throws IOException {
        final BitbucketPullRequestComment fresh = comment(5L);
        final BitbucketPullRequestsApi pullRequests = bitbucket.pullRequests();
        when(pullRequests.getPullRequestComment(WORKSPACE, SLUG, ID, 5L)).thenReturn(Optional.of(fresh));
        final InOrder order = inOrder(pullRequests);

        final PullRequestComment result = sut.reopen();

        assertThat(result.response()).isSameAs(fresh);
        order.verify(pullRequests).reopenCommentThread(WORKSPACE, SLUG, ID, 5L);
        order.verify(pullRequests).getPullRequestComment(WORKSPACE, SLUG, ID, 5L);
    }

    @Test
    void delete_shouldDeleteTheComment_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pullRequests()).deletePullRequestComment(WORKSPACE, SLUG, ID, 5L);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheCommentIsGone() throws IOException {
        when(bitbucket.pullRequests().getPullRequestComment(WORKSPACE, SLUG, ID, 5L))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Pull request comment 5 is gone");
    }

    private ArgumentCaptor<BitbucketCreatePullRequestCommentPayload> creation(final Long id) throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreatePullRequestCommentPayload.class);
        when(bitbucket.pullRequests().createPullRequestComment(eq(WORKSPACE), eq(SLUG), eq(ID), payload.capture()))
                .thenReturn(comment(id));
        return payload;
    }
}
