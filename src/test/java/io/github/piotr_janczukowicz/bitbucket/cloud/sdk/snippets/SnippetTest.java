package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.SHA;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.account;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.comment;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.failure;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.snippet;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.workspace;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippet;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketCreateSnippetCommentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class SnippetTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = workspace(bitbucket);
    private final Snippet sut = new Snippet(workspace, snippet(ID));

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final Throwable missing = catchThrowable(() -> new Snippet(workspace, snippet(null)));
        final Throwable blank = catchThrowable(() -> new Snippet(workspace, snippet(" ")));

        assertSoftly(softly -> {
            softly.assertThat(missing).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(blank).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2020-01-01T00:00:00Z");
        final Instant updated = Instant.parse("2020-01-02T00:00:00Z");
        final BitbucketSnippetFile file = new BitbucketSnippetFile(null, Map.of());
        final BitbucketSnippet response = BitbucketSnippetBuilder.builder()
                .id(ID)
                .title("Notes")
                .isPrivate(true)
                .creator(account("{u-1}"))
                .createdOn(created)
                .updatedOn(updated)
                .files(Map.of("a.txt", file))
                .build();

        final Snippet loaded = new Snippet(workspace, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.workspace()).isSameAs(workspace);
            softly.assertThat(loaded.id()).isEqualTo(ID);
            softly.assertThat(loaded.title()).contains("Notes");
            softly.assertThat(loaded.isPrivate()).isTrue();
            softly.assertThat(loaded.author().map(User::id)).contains("{u-1}");
            softly.assertThat(loaded.createdAt()).contains(created);
            softly.assertThat(loaded.updatedAt()).contains(updated);
            softly.assertThat(loaded.files()).containsOnly(Map.entry("a.txt", file));
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheId() {
        assertSoftly(softly -> {
            softly.assertThat(sut.title()).isEmpty();
            softly.assertThat(sut.isPrivate()).isFalse();
            softly.assertThat(sut.author()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void files_shouldBeEmpty_whenTheListLeavesThemOut() {
        assertThat(sut.files()).isEmpty();
    }

    @Test
    void downloadFile_shouldReadTheNewestFile_whenNoRevisionIsNamed() throws IOException {
        final OutputStream out = new ByteArrayOutputStream();
        when(bitbucket.snippets().getSnippetRawFileAtHead(WORKSPACE, ID, "a.txt", out))
                .thenReturn(3L);

        final long written = sut.downloadFile("a.txt", out);

        assertThat(written).isEqualTo(3L);
    }

    @Test
    void downloadFile_shouldReadTheNamedRevision_whenOneIsGiven() throws IOException {
        final OutputStream out = new ByteArrayOutputStream();
        when(bitbucket.snippets().getSnippetRawFileAtRevision(WORKSPACE, ID, SHA, "a.txt", out))
                .thenReturn(4L);

        final long written = sut.downloadFile("a.txt", SHA, out);

        assertThat(written).isEqualTo(4L);
    }

    @Test
    void downloadFile_shouldRefuseTheArguments_whenTheyAreMissing() {
        final OutputStream out = new ByteArrayOutputStream();

        final Throwable name = catchThrowable(() -> sut.downloadFile(" ", out));
        final Throwable stream = catchThrowable(() -> sut.downloadFile("a", null));
        final Throwable named = catchThrowable(() -> sut.downloadFile(null, SHA, out));
        final Throwable ref = catchThrowable(() -> sut.downloadFile("a", " ", out));
        final Throwable sink = catchThrowable(() -> sut.downloadFile("a", SHA, null));

        assertSoftly(softly -> {
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(stream).isInstanceOf(NullPointerException.class);
            softly.assertThat(named).isInstanceOf(NullPointerException.class);
            softly.assertThat(ref).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(sink).isInstanceOf(NullPointerException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void commits_shouldLeaveOutAnEntryWithoutAHash_whenListed() throws IOException {
        when(bitbucket.snippets().listSnippetChanges(WORKSPACE, ID).stream())
                .thenReturn(Stream.of(commit(null), commit(SHA)));

        assertThat(sut.commits()).extracting(SnippetCommit::sha).containsExactly(SHA);
    }

    @Test
    void commit_shouldGiveTheCommit_whenItExists() throws IOException {
        when(bitbucket.snippets().getPreviousSnippetChange(WORKSPACE, ID, SHA)).thenReturn(Optional.of(commit(SHA)));

        final Optional<SnippetCommit> found = sut.commit(SHA);

        assertThat(found.map(SnippetCommit::sha)).contains(SHA);
    }

    @Test
    void lookups_shouldBeEmpty_whenBitbucketAnswers410() throws IOException {
        when(bitbucket.snippets().getPreviousSnippetChange(WORKSPACE, ID, SHA)).thenThrow(failure(410));
        when(bitbucket.snippets().getPreviousRevisionOfSnippet(WORKSPACE, ID, SHA))
                .thenThrow(failure(410));
        when(bitbucket.snippets().getSnippetComment(WORKSPACE, ID, 5L)).thenThrow(failure(410));

        final Optional<SnippetCommit> change = sut.commit(SHA);
        final Optional<Snippet> revision = sut.revision(SHA);
        final Optional<SnippetComment> found = sut.comment(5L);

        assertSoftly(softly -> {
            softly.assertThat(change).isEmpty();
            softly.assertThat(revision).isEmpty();
            softly.assertThat(found).isEmpty();
        });
    }

    @Test
    void lookups_shouldBeEmpty_whenNothingIsFound() throws IOException {
        when(bitbucket.snippets().getPreviousSnippetChange(WORKSPACE, ID, SHA)).thenReturn(Optional.empty());
        when(bitbucket.snippets().getPreviousRevisionOfSnippet(WORKSPACE, ID, SHA))
                .thenReturn(Optional.empty());
        when(bitbucket.snippets().getSnippetComment(WORKSPACE, ID, 5L)).thenReturn(Optional.empty());

        final Optional<SnippetCommit> change = sut.commit(SHA);
        final Optional<Snippet> revision = sut.revision(SHA);
        final Optional<SnippetComment> found = sut.comment(5L);

        assertSoftly(softly -> {
            softly.assertThat(change).isEmpty();
            softly.assertThat(revision).isEmpty();
            softly.assertThat(found).isEmpty();
        });
    }

    @Test
    void lookups_shouldRefuseABlankSha_whenAsked() {
        final Throwable change = catchThrowable(() -> sut.commit(" "));
        final Throwable revision = catchThrowable(() -> sut.revision(null));

        assertSoftly(softly -> {
            softly.assertThat(change).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(revision).isInstanceOf(NullPointerException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void revision_shouldGiveTheSnippet_whenItExists() throws IOException {
        when(bitbucket.snippets().getPreviousRevisionOfSnippet(WORKSPACE, ID, SHA))
                .thenReturn(Optional.of(snippet(ID)));

        final Optional<Snippet> found = sut.revision(SHA);

        assertThat(found.map(Snippet::id)).contains(ID);
    }

    @Test
    void downloadFile_shouldReadTheRevision_whenTheSnippetIsOne() throws IOException {
        final OutputStream out = new ByteArrayOutputStream();
        when(bitbucket.snippets().getPreviousRevisionOfSnippet(WORKSPACE, ID, SHA))
                .thenReturn(Optional.of(snippet(ID)));
        final Snippet revision = sut.revision(SHA).orElseThrow();

        revision.downloadFile("a.txt", out);

        verify(bitbucket.snippets()).getSnippetRawFileAtRevision(WORKSPACE, ID, SHA, "a.txt", out);
    }

    @Test
    void delete_shouldDeleteTheWholeSnippet_whenItIsARevision() throws IOException {
        when(bitbucket.snippets().getPreviousRevisionOfSnippet(WORKSPACE, ID, SHA))
                .thenReturn(Optional.of(snippet(ID)));

        sut.revision(SHA).orElseThrow().delete();

        verify(bitbucket.snippets()).deleteSnippet(WORKSPACE, ID);
    }

    @Test
    void refresh_shouldStayOnTheRevision_whenTheSnippetIsOne() throws IOException {
        final OutputStream out = new ByteArrayOutputStream();
        when(bitbucket.snippets().getPreviousRevisionOfSnippet(WORKSPACE, ID, SHA))
                .thenReturn(Optional.of(snippet(ID)));

        sut.revision(SHA).orElseThrow().refresh().downloadFile("a", out);

        verify(bitbucket.snippets()).getSnippetRawFileAtRevision(WORKSPACE, ID, SHA, "a", out);
    }

    @Test
    void refresh_shouldLoadTheSnippet_whenItIsThere() throws IOException {
        final BitbucketSnippet reloaded = snippet(ID);
        when(bitbucket.snippets().getSnippet(WORKSPACE, ID)).thenReturn(Optional.of(reloaded));

        final Snippet refreshed = sut.refresh();

        assertThat(refreshed.response()).isSameAs(reloaded);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheSnippetIsGone() throws IOException {
        when(bitbucket.snippets().getSnippet(WORKSPACE, ID)).thenThrow(failure(410));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Snippet kypj is gone");
    }

    @Test
    void watching_shouldAskAboutTheSnippet_whenCalled() throws IOException {
        when(bitbucket.snippets().isWatchingSnippet(WORKSPACE, ID)).thenReturn(true);

        sut.watch();
        sut.unwatch();
        final boolean isWatched = sut.isWatched();

        assertSoftly(softly -> {
            softly.assertThat(isWatched).isTrue();
            softly.check(() -> verify(bitbucket.snippets()).watchSnippet(WORKSPACE, ID));
            softly.check(() -> verify(bitbucket.snippets()).stopWatchingSnippet(WORKSPACE, ID));
        });
    }

    @Test
    void comments_shouldLeaveOutAnEntryWithoutAnId_whenListed() throws IOException {
        when(bitbucket.snippets().listSnippetComments(WORKSPACE, ID).stream())
                .thenReturn(Stream.of(comment(null), comment(5L)));

        assertThat(sut.comments()).extracting(SnippetComment::id).containsExactly(5L);
    }

    @Test
    void comment_shouldGiveTheComment_whenItExists() throws IOException {
        when(bitbucket.snippets().getSnippetComment(WORKSPACE, ID, 5L)).thenReturn(Optional.of(comment(5L)));

        final Optional<SnippetComment> found = sut.comment(5L);

        assertThat(found.map(SnippetComment::id)).contains(5L);
    }

    @Test
    void comment_shouldPostTheBody_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateSnippetCommentPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateSnippetCommentPayload.class);
        when(bitbucket.snippets().createSnippetComment(eq(WORKSPACE), eq(ID), any()))
                .thenReturn(BitbucketSnippetCommentBuilder.builder().id(7L).build());

        final SnippetComment created = sut.comment("Nice");

        verify(bitbucket.snippets()).createSnippetComment(eq(WORKSPACE), eq(ID), payload.capture());
        assertSoftly(softly -> {
            softly.assertThat(created.id()).isEqualTo(7L);
            softly.assertThat(payload.getValue().content().raw()).isEqualTo("Nice");
            softly.assertThat(payload.getValue().parent()).isNull();
        });
    }

    @Test
    void comment_shouldRefuseABlankBody_whenCalled() {
        final Throwable thrown = catchThrowable(() -> sut.comment(" "));

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void update_shouldGiveAnUpdate_whenCalled() {
        assertThat(sut.update()).isNotNull();
    }
}
