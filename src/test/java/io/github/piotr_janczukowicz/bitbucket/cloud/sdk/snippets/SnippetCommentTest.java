package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.account;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.comment;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.sdkSnippet;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketCreateSnippetCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketUpdateSnippetCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class SnippetCommentTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Snippet snippet = sdkSnippet(bitbucket);
    private final SnippetComment sut = new SnippetComment(snippet, comment(5L));

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final Throwable thrown = catchThrowable(() -> new SnippetComment(snippet, comment(null)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2020-01-01T00:00:00Z");
        final Instant updated = Instant.parse("2020-01-02T00:00:00Z");
        final BitbucketSnippetComment response = BitbucketSnippetCommentBuilder.builder()
                .id(5L)
                .content(BitbucketSnippetCommentContentBuilder.builder()
                        .raw("Nice")
                        .build())
                .user(account("{u-1}"))
                .deleted(true)
                .createdOn(created)
                .updatedOn(updated)
                .build();

        final SnippetComment loaded = new SnippetComment(snippet, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.snippet()).isSameAs(snippet);
            softly.assertThat(loaded.id()).isEqualTo(5L);
            softly.assertThat(loaded.body()).contains("Nice");
            softly.assertThat(loaded.author().map(User::id)).contains("{u-1}");
            softly.assertThat(loaded.isDeleted()).isTrue();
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
            softly.assertThat(sut.isDeleted()).isFalse();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void update_shouldPutTheBody_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketUpdateSnippetCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateSnippetCommentPayload.class);
        when(bitbucket.snippets().updateSnippetComment(eq(WORKSPACE), eq(ID), eq(5L), any()))
                .thenReturn(comment(5L));

        final SnippetComment updated = sut.update("Better");

        verify(bitbucket.snippets()).updateSnippetComment(eq(WORKSPACE), eq(ID), eq(5L), payload.capture());
        assertSoftly(softly -> {
            softly.assertThat(updated.id()).isEqualTo(5L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Better");
        });
    }

    @Test
    void reply_shouldNameTheParent_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateSnippetCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateSnippetCommentPayload.class);
        when(bitbucket.snippets().createSnippetComment(eq(WORKSPACE), eq(ID), any()))
                .thenReturn(comment(6L));

        final SnippetComment reply = sut.reply("ok");

        verify(bitbucket.snippets()).createSnippetComment(eq(WORKSPACE), eq(ID), payload.capture());
        assertSoftly(softly -> {
            softly.assertThat(reply.id()).isEqualTo(6L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("ok");
            softly.assertThat(payload.getValue().parent())
                    .isEqualTo(BitbucketSnippetCommentBuilder.builder().id(5L).build());
        });
    }

    @Test
    void methods_shouldRefuseABlankBody_whenCalled() {
        final Throwable updated = catchThrowable(() -> sut.update(" "));
        final Throwable replied = catchThrowable(() -> sut.reply(null));

        assertSoftly(softly -> {
            softly.assertThat(updated).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(replied).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void delete_shouldDeleteTheComment_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.snippets()).deleteSnippetComment(WORKSPACE, ID, 5L);
    }

    @Test
    void refresh_shouldLoadTheComment_whenItIsThere() throws IOException {
        final BitbucketSnippetComment reloaded = comment(5L);
        when(bitbucket.snippets().getSnippetComment(WORKSPACE, ID, 5L)).thenReturn(Optional.of(reloaded));

        assertThat(sut.refresh().response()).isSameAs(reloaded);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheCommentIsGone() throws IOException {
        when(bitbucket.snippets().getSnippetComment(WORKSPACE, ID, 5L)).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Snippet comment 5 is gone");
    }
}
