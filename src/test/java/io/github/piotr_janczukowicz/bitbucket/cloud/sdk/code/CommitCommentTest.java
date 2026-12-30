package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.account;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.comment;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCreateCommitCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketUpdateCommitCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentInlineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class CommitCommentTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final Commit commit = new Commit(repository, commit(HASH));
    private final CommitComment sut = new CommitComment(commit, comment(5L));

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final BitbucketCommitComment idless = comment((Long) null);

        final Throwable thrown = catchThrowable(() -> new CommitComment(commit, idless));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void isDeleted_shouldFollowTheResponse_whenBitbucketMarksTheComment() {
        final CommitComment deleted = new CommitComment(
                commit,
                BitbucketCommitCommentBuilder.builder().id(5L).deleted(true).build());

        assertSoftly(softly -> {
            softly.assertThat(deleted.isDeleted()).isTrue();
            softly.assertThat(sut.isDeleted()).isFalse();
        });
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2020-01-01T00:00:00Z");
        final Instant updated = Instant.parse("2020-01-02T00:00:00Z");
        final BitbucketCommitComment response = BitbucketCommitCommentBuilder.builder()
                .id(5L)
                .content(BitbucketCommitCommentContentBuilder.builder()
                        .raw("Nice")
                        .build())
                .user(account("{u-1}"))
                .inline(BitbucketCommitCommentInlineBuilder.builder()
                        .path("src/A.java")
                        .to(3)
                        .build())
                .createdOn(created)
                .updatedOn(updated)
                .build();

        final CommitComment loaded = new CommitComment(commit, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.commit()).isSameAs(commit);
            softly.assertThat(loaded.id()).isEqualTo(5L);
            softly.assertThat(loaded.body()).contains("Nice");
            softly.assertThat(loaded.author().map(User::id)).contains("{u-1}");
            softly.assertThat(loaded.path()).contains("src/A.java");
            softly.assertThat(loaded.line()).hasValue(3);
            softly.assertThat(loaded.createdAt()).contains(created);
            softly.assertThat(loaded.updatedAt()).contains(updated);
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheId() {
        assertSoftly(softly -> {
            softly.assertThat(sut.body()).isEmpty();
            softly.assertThat(sut.author()).isEmpty();
            softly.assertThat(sut.path()).isEmpty();
            softly.assertThat(sut.line()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void line_shouldBeEmpty_whenTheCommentIsOnARemovedLine() {
        final CommitComment loaded = new CommitComment(
                commit,
                BitbucketCommitCommentBuilder.builder()
                        .id(5L)
                        .inline(BitbucketCommitCommentInlineBuilder.builder()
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
        final CommitComment loaded = new CommitComment(
                commit,
                BitbucketCommitCommentBuilder.builder()
                        .id(5L)
                        .content(BitbucketCommitCommentContentBuilder.builder().build())
                        .build());

        final Optional<String> body = loaded.body();

        assertThat(body).isEmpty();
    }

    @Test
    void update_shouldSendOnlyTheBody_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdateCommitCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateCommitCommentPayload.class);
        when(bitbucket.commits().updateCommitComment(eq(WORKSPACE), eq(SLUG), eq(HASH), eq(5L), payload.capture()))
                .thenReturn(comment(5L));

        final CommitComment result = sut.update("Better");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(5L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Better");
            softly.assertThat(payload.getValue().id()).isNull();
        });
    }

    @Test
    void reply_shouldSendTheParentsId_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateCommitCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateCommitCommentPayload.class);
        when(bitbucket.commits().createCommitComment(any(), any(), any(), payload.capture()))
                .thenReturn(comment(6L));

        final CommitComment reply = sut.reply("Thanks");

        assertSoftly(softly -> {
            softly.assertThat(reply.id()).isEqualTo(6L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Thanks");
            softly.assertThat(payload.getValue().parent()).isEqualTo(comment(5L));
        });
    }

    @Test
    void update_shouldThrowIllegalArgumentException_whenTheBodyIsBlank() {
        final Throwable update = catchThrowable(() -> sut.update(" "));
        final Throwable reply = catchThrowable(() -> sut.reply(" "));

        assertSoftly(softly -> {
            softly.assertThat(update).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(reply).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void delete_shouldDeleteTheComment_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.commits()).deleteCommitComment(WORKSPACE, SLUG, HASH, 5L);
    }

    @Test
    void refresh_shouldLoadTheCommentAgain_whenCalled() throws IOException {
        final BitbucketCommitComment fresh = comment(5L);
        when(bitbucket.commits().getCommitComment(WORKSPACE, SLUG, HASH, 5L)).thenReturn(Optional.of(fresh));

        final CommitComment result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheCommentIsGone() throws IOException {
        when(bitbucket.commits().getCommitComment(WORKSPACE, SLUG, HASH, 5L)).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Commit comment 5 is gone");
    }
}
