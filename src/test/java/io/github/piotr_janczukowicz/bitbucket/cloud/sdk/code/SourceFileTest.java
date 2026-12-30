package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.treeEntry;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitFileBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.source.BitbucketTreeEntry;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class SourceFileTest {

    private static final String FILE = "commit_file";
    private static final String DIRECTORY = "commit_directory";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final OutputStream out = new ByteArrayOutputStream();

    @Test
    void accessors_shouldReadTheEntry_whenItHasEveryField() {
        final BitbucketTreeEntry entry = treeEntry(FILE, "docs/a.md", commit(HASH));

        final SourceFile sut = new SourceFile(repository, "main", entry);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.path()).isEqualTo("docs/a.md");
            softly.assertThat(sut.isDirectory()).isFalse();
            softly.assertThat(sut.commit().map(Commit::sha)).contains(HASH);
            softly.assertThat(sut.response()).isSameAs(entry);
        });
    }

    @Test
    void accessors_shouldTellADirectory_whenTheEntryIsOne() {
        final SourceFile sut = new SourceFile(repository, null, treeEntry(DIRECTORY, "docs", null));

        assertSoftly(softly -> {
            softly.assertThat(sut.isDirectory()).isTrue();
            softly.assertThat(sut.commit()).isEmpty();
        });
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenThePathOrTheRefIsBlank() {
        final Throwable pathless =
                catchThrowable(() -> new SourceFile(repository, "main", treeEntry(FILE, null, null)));
        final Throwable blankPath =
                catchThrowable(() -> new SourceFile(repository, "main", treeEntry(FILE, " ", null)));
        final Throwable blankRef = catchThrowable(() -> new SourceFile(repository, " ", treeEntry(FILE, "a", null)));

        assertSoftly(softly -> {
            softly.assertThat(pathless).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(blankPath).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(blankRef).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void download_shouldThrowIllegalStateException_whenTheEntryIsADirectory() {
        final SourceFile sut = new SourceFile(repository, "main", treeEntry(DIRECTORY, "docs", null));

        final Throwable thrown = catchThrowable(() -> sut.download(out));

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("docs");
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void download_shouldUseTheCommitOfTheEntry_whenTheEntryNamesOne() throws IOException {
        when(bitbucket.source().getRawContent(WORKSPACE, SLUG, HASH, "a", out)).thenReturn(3L);
        final SourceFile sut = new SourceFile(repository, "main", treeEntry(FILE, "a", commit(HASH)));

        final long result = sut.download(out);

        assertThat(result).isEqualTo(3L);
    }

    @Test
    void download_shouldUseTheRefOfTheListing_whenTheEntryNamesNoCommit() throws IOException {
        when(bitbucket.source().getRawContent(WORKSPACE, SLUG, "main", "a", out))
                .thenReturn(4L);
        final SourceFile sut = new SourceFile(repository, "main", treeEntry(FILE, "a", commit(null)));

        final long result = sut.download(out);

        assertThat(result).isEqualTo(4L);
    }

    @Test
    void reads_shouldThrowIllegalStateException_whenThereIsNeitherACommitNorARef() {
        final SourceFile sut = new SourceFile(repository, null, treeEntry(FILE, "a", null));

        final Throwable download = catchThrowable(() -> sut.download(out));
        final Throwable history = catchThrowable(sut::history);

        assertSoftly(softly -> {
            softly.assertThat(download).isInstanceOf(IllegalStateException.class);
            softly.assertThat(history).isInstanceOf(IllegalStateException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void history_shouldReturnTheFileAsEachCommitNamesIt_whenItWasRenamed() throws IOException {
        final BitbucketCommitFile renamed = BitbucketCommitFileBuilder.builder()
                .path("old.md")
                .type("commit_directory")
                .commit(commit("1234567890abc"))
                .build();
        final BitbucketCommitFile pathless =
                BitbucketCommitFileBuilder.builder().build();
        final BitbucketCommitFile blank =
                BitbucketCommitFileBuilder.builder().path(" ").build();
        final BitbucketCommitFile untyped =
                BitbucketCommitFileBuilder.builder().path("older.md").build();
        when(bitbucket.source().listFileHistory(WORKSPACE, SLUG, HASH, "new.md").stream())
                .thenReturn(Stream.of(renamed, pathless, blank, untyped));
        final SourceFile sut = new SourceFile(repository, null, treeEntry(FILE, "new.md", commit(HASH)));

        final List<SourceFile> result = sut.history().toList();

        assertSoftly(softly -> {
            softly.assertThat(result).extracting(SourceFile::path).containsExactly("old.md", "older.md");
            softly.assertThat(result.getFirst().response().type()).isEqualTo(DIRECTORY);
            softly.assertThat(result.getLast().response().type()).isEqualTo(FILE);
            softly.assertThat(result.getFirst().commit().map(Commit::sha)).contains("1234567890abc");
        });
    }

    @Test
    void history_shouldReturnUnreadableEntries_whenTheyNameNoCommitHash() throws IOException {
        final BitbucketCommitFile commitless =
                BitbucketCommitFileBuilder.builder().path("a").build();
        final BitbucketCommitFile hashless = BitbucketCommitFileBuilder.builder()
                .path("a")
                .commit(commit(null))
                .build();
        when(bitbucket.source().listFileHistory(WORKSPACE, SLUG, "main", "a").stream())
                .thenReturn(Stream.of(commitless, hashless));
        final SourceFile sut = new SourceFile(repository, "main", treeEntry(FILE, "a", null));

        final List<SourceFile> result = sut.history().toList();

        assertThat(result).hasSize(2).allSatisfy(entry -> {
            assertThat(catchThrowable(() -> entry.download(out))).isInstanceOf(IllegalStateException.class);
            assertThat(catchThrowable(entry::history)).isInstanceOf(IllegalStateException.class);
        });
    }

    @Test
    void history_shouldThrowIllegalStateException_whenTheEntryIsADirectory() {
        final SourceFile sut = new SourceFile(repository, "main", treeEntry(DIRECTORY, "docs", null));

        final Throwable thrown = catchThrowable(sut::history);

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("docs");
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }

    @Test
    void files_shouldLeaveOutEntriesWithoutAPath_whenListed() throws IOException {
        when(bitbucket.source().listRootDirectoryOfMainBranch(any(), any()).stream())
                .thenReturn(
                        Stream.of(treeEntry(FILE, null, null), treeEntry(FILE, " ", null), treeEntry(FILE, "a", null)));

        final List<SourceFile> result = repository.files().toList();

        assertThat(result).extracting(SourceFile::path).containsExactly("a");
    }

    @Test
    void files_shouldReadAtTheCommitOfTheRef_whenItsNameHasASlash() throws IOException {
        when(bitbucket.commits().listCommitsForRevision(WORKSPACE, SLUG, "feature/x").stream())
                .thenAnswer(call -> Stream.of(commit(HASH), commit("1234567890abc")));
        when(bitbucket.source().listDirectoryContents(WORKSPACE, SLUG, HASH).stream())
                .thenReturn(Stream.of(treeEntry(FILE, "a", null)));
        when(bitbucket.source().listDirectoryContents(WORKSPACE, SLUG, HASH, "docs").stream())
                .thenReturn(Stream.of(treeEntry(FILE, "docs/b", null)));
        when(bitbucket.source().getRawContent(WORKSPACE, SLUG, HASH, "a", out)).thenReturn(1L);

        final List<SourceFile> root = repository.files("feature/x").toList();
        final List<SourceFile> nested = repository.files("docs", "feature/x").toList();
        final long read = repository.downloadFile("a", "feature/x", out);

        assertSoftly(softly -> {
            softly.assertThat(root).extracting(SourceFile::path).containsExactly("a");
            softly.assertThat(nested).extracting(SourceFile::path).containsExactly("docs/b");
            softly.assertThat(read).isEqualTo(1L);
        });
    }

    @Test
    void downloadFile_shouldSendTheRefItself_whenBitbucketListsNoCommitForIt() throws IOException {
        when(bitbucket.commits().listCommitsForRevision(WORKSPACE, SLUG, "feature/x").stream())
                .thenReturn(Stream.empty());
        when(bitbucket.source().getRawContent(WORKSPACE, SLUG, "feature/x", "a", out))
                .thenReturn(1L);

        final long read = repository.downloadFile("a", "feature/x", out);

        assertThat(read).isEqualTo(1L);
    }

    @Test
    void files_shouldReadTheEntriesAtTheListedRef_whenTheyNameNoCommit() throws IOException {
        when(bitbucket.source().listDirectoryContents(WORKSPACE, SLUG, "v1").stream())
                .thenReturn(Stream.of(treeEntry(FILE, "a", null)));
        when(bitbucket.source().listDirectoryContents(WORKSPACE, SLUG, "v2", "docs").stream())
                .thenReturn(Stream.of(treeEntry(FILE, "docs/b", null)));
        when(bitbucket.source().getRawContent(WORKSPACE, SLUG, "v1", "a", out)).thenReturn(1L);
        when(bitbucket.source().getRawContent(WORKSPACE, SLUG, "v2", "docs/b", out))
                .thenReturn(2L);

        final long root = repository.files("v1").toList().getFirst().download(out);
        final long nested = repository.files("docs", "v2").toList().getFirst().download(out);

        assertSoftly(softly -> {
            softly.assertThat(root).isEqualTo(1L);
            softly.assertThat(nested).isEqualTo(2L);
        });
    }

    @Test
    void repositoryReads_shouldThrow_whenAnArgumentIsBlankOrNull() {
        final Throwable ref = catchThrowable(() -> repository.files(" "));
        final Throwable directoryRef = catchThrowable(() -> repository.files("docs", " "));
        final Throwable directory = catchThrowable(() -> repository.files(" ", "main"));
        final Throwable fileRef = catchThrowable(() -> repository.downloadFile("a", " ", out));
        final Throwable path = catchThrowable(() -> repository.downloadFile(" ", "main", out));
        final Throwable stream = catchThrowable(() -> repository.downloadFile("a", "main", null));

        assertSoftly(softly -> {
            softly.assertThat(ref).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(directoryRef)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ref");
            softly.assertThat(directory)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("directory");
            softly.assertThat(fileRef)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("ref");
            softly.assertThat(path).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("path");
            softly.assertThat(stream).isInstanceOf(NullPointerException.class);
            softly.check(() -> verifyNoInteractions(bitbucket));
        });
    }
}
