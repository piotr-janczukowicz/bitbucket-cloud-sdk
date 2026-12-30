package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class CommitDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final CommitDraft sut = repository.newCommit("main", "Change files");

    @ParameterizedTest
    @ValueSource(strings = {"message", "author", "branch", "parents", "files"})
    void send_shouldNameTheFieldWithALeadingSlash_whenAFileIsWritten(final String path) throws IOException {
        sut.writeFile(path, "x").send();

        assertThat(sentBody())
                .contains("name=\"/" + path + "\"; filename=\"" + path + "\"")
                .contains("name=\"message\"\r\n\r\nChange files\r\n")
                .doesNotContain("name=\"" + path + "\"; filename");
    }

    @Test
    void send_shouldNotDoubleTheSlash_whenThePathStartsWithOne() throws IOException {
        sut.writeFile("/docs/a.md", "x").send();

        assertThat(sentBody())
                .contains("name=\"/docs/a.md\"; filename=\"a.md\"")
                .doesNotContain("//docs");
    }

    @Test
    void send_shouldSendTheContentOfTheFile_whenBytesAreWritten() throws IOException {
        final byte[] content = "before".getBytes(UTF_8);
        sut.writeFile("a.bin", content);
        content[0] = 'X';

        sut.send();

        assertThat(sentBody()).contains("Content-Type: application/octet-stream\r\n\r\nbefore\r\n");
    }

    @Test
    void send_shouldEncodeTheTextAsUtf8_whenTextIsWritten() throws IOException {
        sut.writeFile("a.txt", "za\u017c\u00f3\u0142\u0107").send();

        assertThat(sentBody()).contains("\r\n\r\nza\u017c\u00f3\u0142\u0107\r\n");
    }

    @Test
    void send_shouldSendAnEmptyFile_whenTheContentIsEmpty() throws IOException {
        sut.writeFile("empty", "").send();

        assertThat(sentBody()).contains("name=\"/empty\"; filename=\"empty\"");
    }

    @Test
    void send_shouldSendOneFilesFieldPerPath_whenFilesAreDeleted() throws IOException {
        sut.deleteFile("a").deleteFile("/b").send();

        assertThat(sentBody())
                .contains("name=\"files\"\r\n\r\n/a\r\n")
                .contains("name=\"files\"\r\n\r\n/b\r\n")
                .doesNotContain("filename");
    }

    @Test
    void send_shouldOnlyDelete_whenAWrittenPathIsDeletedLater() throws IOException {
        sut.writeFile("a", "x").deleteFile("/a").send();

        assertThat(sentBody()).contains("name=\"files\"\r\n\r\n/a\r\n").doesNotContain("filename");
    }

    @Test
    void send_shouldOnlyWrite_whenADeletedPathIsWrittenLater() throws IOException {
        sut.deleteFile("a").writeFile("/a", "new").send();

        assertThat(sentBody()).contains("name=\"/a\"; filename=\"a\"").doesNotContain("name=\"files\"");
    }

    @Test
    void send_shouldSendBranchAndMessage_whenAFileIsWritten() throws IOException {
        sut.writeFile("a", "x").send();

        assertThat(sentBody())
                .contains("name=\"branch\"\r\n\r\nmain\r\n")
                .contains("name=\"message\"\r\n\r\nChange files\r\n")
                .doesNotContain("name=\"author\"")
                .doesNotContain("name=\"parents\"");
    }

    @Test
    void send_shouldSendAuthorAndParent_whenTheyAreSet() throws IOException {
        sut.author("Ada <ada@example.com>").parent(HASH).writeFile("a", "x").send();

        assertThat(sentBody())
                .contains("name=\"author\"\r\n\r\nAda <ada@example.com>\r\n")
                .contains("name=\"parents\"\r\n\r\n" + HASH + "\r\n");
    }

    @Test
    void methods_shouldCollectIntoTheSameDraft_whenTheResultIsIgnored() throws IOException {
        sut.writeFile("a", "1");
        sut.writeFile("b", "2");
        sut.deleteFile("c");

        sut.send();

        assertThat(sentBody()).contains("filename=\"a\"", "filename=\"b\"", "\r\n\r\n/c\r\n");
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNoFileWasWrittenOrDeleted() {
        final CommitDraft empty = sut.author("Ada <ada@example.com>").parent(HASH);

        final Throwable thrown = catchThrowable(empty::send);

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                " ",
                "/",
                "//docs/a.md",
                "docs/",
                "docs//a.md",
                "../a",
                "./a",
                "docs/..",
                "docs/./a",
                "a\nb",
                "a\u0000b"
            })
    void methods_shouldThrowIllegalArgumentException_whenThePathIsNotAFilePath(final String path) {
        final Throwable written = catchThrowable(() -> sut.writeFile(path, "x"));
        final Throwable deleted = catchThrowable(() -> sut.deleteFile(path));
        final Throwable sent = catchThrowable(sut::send);

        assertSoftly(softly -> {
            softly.assertThat(written).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(deleted).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(sent).isInstanceOf(IllegalStateException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void writeFile_shouldThrowIllegalArgumentException_whenTheFileNameIsBlank() {
        final Throwable thrown = catchThrowable(() -> sut.writeFile("docs/ ", "x"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void writeFile_shouldThrowIllegalArgumentException_whenThePathHasADoubleQuote() {
        final Throwable bytes = catchThrowable(() -> sut.writeFile("a\"b", new byte[0]));
        final Throwable text = catchThrowable(() -> sut.writeFile("a\"b/c", "x"));

        assertSoftly(softly -> {
            softly.assertThat(bytes).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(text).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void deleteFile_shouldSendThePathAsItIs_whenItHasADoubleQuote() throws IOException {
        sut.deleteFile("a\"b").send();

        assertThat(sentBody()).contains("name=\"files\"\r\n\r\n/a\"b\r\n");
    }

    @Test
    void send_shouldSendThePathAsUtf8_whenItIsNotAscii() throws IOException {
        sut.writeFile("za\u017c\u00f3\u0142\u0107.txt", "x").send();

        assertThat(sentBody())
                .contains("name=\"/za\u017c\u00f3\u0142\u0107.txt\"; filename=\"za\u017c\u00f3\u0142\u0107.txt\"");
    }

    @Test
    void setters_shouldThrowIllegalArgumentException_whenTheValueIsBlank() {
        final Throwable author = catchThrowable(() -> sut.author(" "));
        final Throwable parent = catchThrowable(() -> sut.parent(" "));
        final Throwable branch = catchThrowable(() -> repository.newCommit(" ", "m"));
        final Throwable message = catchThrowable(() -> repository.newCommit("main", " "));

        assertSoftly(softly -> {
            softly.assertThat(author).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(parent).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(branch).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(message).isInstanceOf(IllegalArgumentException.class);
        });
    }

    private String sentBody() throws IOException {
        final ArgumentCaptor<MultipartFormData> form = ArgumentCaptor.forClass(MultipartFormData.class);
        verify(bitbucket.source()).createCommitByUploadingFile(eq(WORKSPACE), eq(SLUG), form.capture());
        try (InputStream body = form.getValue().body().openStream()) {
            return new String(body.readAllBytes(), UTF_8);
        }
    }
}
