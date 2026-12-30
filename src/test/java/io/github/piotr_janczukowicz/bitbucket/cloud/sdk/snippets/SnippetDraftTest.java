package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.snippet;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.text;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.workspace;
import static java.nio.charset.StandardCharsets.UTF_8;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class SnippetDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = workspace(bitbucket);
    private final SnippetDraft sut = workspace.newSnippet("Notes");

    @Test
    void send_shouldSendTitleVisibilityAndFiles_whenTheyAreSet() throws IOException {
        final byte[] content = "before".getBytes(UTF_8);
        sut.isPrivate(true).writeFile("a b.txt", content).writeFile("c.txt", "za\u017c");
        content[0] = 'X';
        when(bitbucket.snippets().createSnippetForWorkspace(eq(WORKSPACE), any(MultipartFormData.class)))
                .thenReturn(snippet(ID));

        final Snippet created = sut.send();

        final String body = sentBody();
        assertSoftly(softly -> {
            softly.assertThat(created.id()).isEqualTo(ID);
            softly.assertThat(body)
                    .contains("name=\"title\"\r\n\r\nNotes\r\n")
                    .contains("name=\"is_private\"\r\n\r\ntrue\r\n")
                    .contains("name=\"file\"; filename=\"a b.txt\"")
                    .contains("\r\n\r\nbefore\r\n")
                    .contains("name=\"file\"; filename=\"c.txt\"")
                    .contains("\r\n\r\nza\u017c\r\n");
        });
    }

    @Test
    void send_shouldLeaveTheVisibilityToBitbucket_whenItIsNotSet() throws IOException {
        when(bitbucket.snippets().createSnippetForWorkspace(eq(WORKSPACE), any(MultipartFormData.class)))
                .thenReturn(snippet(ID));

        sut.writeFile("a", "x").send();

        assertThat(sentBody()).doesNotContain("is_private");
    }

    @Test
    void send_shouldSendFalse_whenTheSnippetIsNotPrivate() throws IOException {
        when(bitbucket.snippets().createSnippetForWorkspace(eq(WORKSPACE), any(MultipartFormData.class)))
                .thenReturn(snippet(ID));

        sut.isPrivate(false).writeFile("a", "x").send();

        assertThat(sentBody()).contains("name=\"is_private\"\r\n\r\nfalse\r\n");
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNoFileIsWritten() {
        final Throwable thrown = catchThrowable(sut.isPrivate(true)::send);

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void writeFile_shouldThrowIllegalArgumentException_whenTheNameIsGivenTwice() {
        sut.writeFile("a.txt", "x");

        final Throwable thrown = catchThrowable(() -> sut.writeFile("a.txt", "y"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void writeFile_shouldThrowIllegalArgumentException_whenTheNameHasAQuote() {
        final Throwable bytes = catchThrowable(() -> sut.writeFile("a\"b", new byte[0]));
        final Throwable text = catchThrowable(() -> sut.writeFile("a\"b", "x"));

        assertSoftly(softly -> {
            softly.assertThat(bytes).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(text).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "/", "docs/", "a//b", "../a", "a\nb", "docs/ "})
    void writeFile_shouldThrowIllegalArgumentException_whenTheNameIsNoFileName(final String name) {
        final Throwable thrown = catchThrowable(() -> sut.writeFile(name, "x"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"docs/a.txt", "/a.txt"})
    void writeFile_shouldThrowIllegalArgumentException_whenTheNameHasASlash(final String name) {
        final Throwable bytes = catchThrowable(() -> sut.writeFile(name, new byte[0]));
        final Throwable text = catchThrowable(() -> sut.writeFile(name, "x"));

        assertSoftly(softly -> {
            softly.assertThat(bytes).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(text).isInstanceOf(IllegalArgumentException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void writeFile_shouldThrowNullPointerException_whenAnArgumentIsNull() {
        final Throwable name = catchThrowable(() -> sut.writeFile(null, "x"));
        final Throwable text = catchThrowable(() -> sut.writeFile("a", (String) null));
        final Throwable bytes = catchThrowable(() -> sut.writeFile("a", (byte[]) null));

        assertSoftly(softly -> {
            softly.assertThat(name).isInstanceOf(NullPointerException.class);
            softly.assertThat(text).isInstanceOf(NullPointerException.class);
            softly.assertThat(bytes).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void newSnippet_shouldRefuseABlankTitle_whenCalled() {
        final Throwable thrown = catchThrowable(() -> workspace.newSnippet(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    private String sentBody() throws IOException {
        final ArgumentCaptor<MultipartFormData> form = ArgumentCaptor.forClass(MultipartFormData.class);
        verify(bitbucket.snippets()).createSnippetForWorkspace(eq(WORKSPACE), form.capture());
        return text(form.getValue());
    }
}
