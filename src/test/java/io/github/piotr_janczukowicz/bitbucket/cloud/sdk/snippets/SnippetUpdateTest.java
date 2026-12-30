package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.SHA;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.sdkSnippet;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.snippet;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.text;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketUpdatePreviousRevisionOfSnippetPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketUpdateSnippetPayload;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.io.OutputStream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class SnippetUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final SnippetUpdate sut = sdkSnippet(bitbucket).update();

    @Test
    void send_shouldSendJson_whenOnlyTheTitleChanged() throws IOException {
        final ArgumentCaptor<BitbucketUpdateSnippetPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateSnippetPayload.class);
        when(bitbucket.snippets().updateSnippet(eq(WORKSPACE), eq(ID), any(BitbucketUpdateSnippetPayload.class)))
                .thenReturn(snippet(ID));

        final Snippet updated = sut.title("New").send();

        verify(bitbucket.snippets()).updateSnippet(eq(WORKSPACE), eq(ID), payload.capture());
        assertSoftly(softly -> {
            softly.assertThat(updated.id()).isEqualTo(ID);
            softly.assertThat(payload.getValue().title()).isEqualTo("New");
            softly.assertThat(payload.getValue().isPrivate()).isNull();
            softly.assertThat(payload.getValue().files()).isNull();
        });
    }

    @Test
    void send_shouldUpdateTheRevision_whenOneIsExpected() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePreviousRevisionOfSnippetPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdatePreviousRevisionOfSnippetPayload.class);
        when(bitbucket
                        .snippets()
                        .updatePreviousRevisionOfSnippet(
                                eq(WORKSPACE),
                                eq(ID),
                                eq(SHA),
                                any(BitbucketUpdatePreviousRevisionOfSnippetPayload.class)))
                .thenReturn(snippet(ID));

        final Snippet updated = sut.isPrivate(false).expectedRevision(SHA).send();

        verify(bitbucket.snippets()).updatePreviousRevisionOfSnippet(eq(WORKSPACE), eq(ID), eq(SHA), payload.capture());
        final OutputStream out = OutputStream.nullOutputStream();
        updated.downloadFile("a", out);
        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().isPrivate()).isFalse();
            softly.assertThat(payload.getValue().title()).isNull();
            softly.check(() -> verify(bitbucket.snippets()).getSnippetRawFileAtHead(WORKSPACE, ID, "a", out));
        });
    }

    @Test
    void send_shouldSendAForm_whenAFileIsWritten() throws IOException {
        final ArgumentCaptor<MultipartFormData> form = ArgumentCaptor.forClass(MultipartFormData.class);
        when(bitbucket.snippets().updateSnippet(eq(WORKSPACE), eq(ID), any(MultipartFormData.class)))
                .thenReturn(snippet(ID));

        sut.title("New").isPrivate(true).writeFile("a b.txt", "x").send();

        verify(bitbucket.snippets()).updateSnippet(eq(WORKSPACE), eq(ID), form.capture());
        assertThat(text(form.getValue()))
                .contains("name=\"title\"\r\n\r\nNew\r\n")
                .contains("name=\"is_private\"\r\n\r\ntrue\r\n")
                .contains("name=\"file\"; filename=\"a b.txt\"")
                .doesNotContain("name=\"files\"");
    }

    @Test
    void send_shouldNameTheDeletedFile_whenOneIsDeleted() throws IOException {
        final ArgumentCaptor<MultipartFormData> form = ArgumentCaptor.forClass(MultipartFormData.class);
        when(bitbucket.snippets().updateSnippet(eq(WORKSPACE), eq(ID), any(MultipartFormData.class)))
                .thenReturn(snippet(ID));

        sut.deleteFile("/old.txt").deleteFile("a\"b").send();

        verify(bitbucket.snippets()).updateSnippet(eq(WORKSPACE), eq(ID), form.capture());
        assertThat(text(form.getValue()))
                .contains("name=\"files\"\r\n\r\nold.txt\r\n")
                .contains("name=\"files\"\r\n\r\na\"b\r\n")
                .doesNotContain("name=\"title\"")
                .doesNotContain("is_private")
                .doesNotContain("filename");
    }

    @Test
    void send_shouldNameTheFolders_whenADeletedFileIsInOne() throws IOException {
        final ArgumentCaptor<MultipartFormData> form = ArgumentCaptor.forClass(MultipartFormData.class);
        when(bitbucket.snippets().updateSnippet(eq(WORKSPACE), eq(ID), any(MultipartFormData.class)))
                .thenReturn(snippet(ID));

        sut.deleteFile("docs/old.txt").send();

        verify(bitbucket.snippets()).updateSnippet(eq(WORKSPACE), eq(ID), form.capture());
        assertThat(text(form.getValue())).contains("name=\"files\"\r\n\r\ndocs/old.txt\r\n");
    }

    @Test
    void writeFile_shouldThrowIllegalArgumentException_whenTheNameHasASlash() {
        final Throwable bytes = catchThrowable(() -> sut.writeFile("docs/a.txt", new byte[0]));
        final Throwable text = catchThrowable(() -> sut.writeFile("/a.txt", "x"));
        final Throwable sent = catchThrowable(sut::send);

        assertSoftly(softly -> {
            softly.assertThat(bytes).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(text).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(sent).isInstanceOf(IllegalStateException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void send_shouldSendTheFormToTheRevision_whenOneIsExpected() throws IOException {
        when(bitbucket
                        .snippets()
                        .updatePreviousRevisionOfSnippet(eq(WORKSPACE), eq(ID), eq(SHA), any(MultipartFormData.class)))
                .thenReturn(snippet(ID));

        sut.writeFile("a", new byte[0]).expectedRevision(SHA).send();

        verify(bitbucket.snippets())
                .updatePreviousRevisionOfSnippet(eq(WORKSPACE), eq(ID), eq(SHA), any(MultipartFormData.class));
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingIsSet() {
        final Throwable thrown = catchThrowable(sut::send);

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void send_shouldThrowIllegalStateException_whenOnlyTheRevisionIsExpected() {
        final Throwable thrown = catchThrowable(sut.expectedRevision(SHA)::send);

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void files_shouldThrowIllegalArgumentException_whenTheNameIsWrittenOrDeletedTwice() {
        sut.writeFile("written", "x").deleteFile("deleted");

        final Throwable written = catchThrowable(() -> sut.writeFile("written", "y"));
        final Throwable thenDeleted = catchThrowable(() -> sut.deleteFile("/written"));
        final Throwable deleted = catchThrowable(() -> sut.deleteFile("deleted"));
        final Throwable thenWritten = catchThrowable(() -> sut.writeFile("deleted", new byte[0]));

        assertSoftly(softly -> {
            softly.assertThat(written).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(thenDeleted).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(deleted).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(thenWritten).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void setters_shouldRefuseTheValue_whenItIsMissing() {
        final Throwable title = catchThrowable(() -> sut.title(" "));
        final Throwable revision = catchThrowable(() -> sut.expectedRevision(null));
        final Throwable deleted = catchThrowable(() -> sut.deleteFile("docs/"));
        final Throwable bytes = catchThrowable(() -> sut.writeFile("a", (byte[]) null));
        final Throwable text = catchThrowable(() -> sut.writeFile("a", (String) null));
        final Throwable quoted = catchThrowable(() -> sut.writeFile("a\"b", "x"));

        assertSoftly(softly -> {
            softly.assertThat(title).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(revision).isInstanceOf(NullPointerException.class);
            softly.assertThat(deleted).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(bytes).isInstanceOf(NullPointerException.class);
            softly.assertThat(text).isInstanceOf(NullPointerException.class);
            softly.assertThat(quoted).isInstanceOf(IllegalArgumentException.class);
        });
    }
}
