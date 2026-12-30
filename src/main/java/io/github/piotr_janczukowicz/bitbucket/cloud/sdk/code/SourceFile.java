package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.source.BitbucketTreeEntry;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.source.BitbucketTreeEntryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A file or a directory of a {@link Repository} as a listing or a file history names it. The object is immutable. Its
 * content and its history are read at the commit the entry names, or, when it names none, at the ref it was listed at.
 * An entry of a {@link #history()} has no such ref, so it can be read only when it names its commit.
 */
public final class SourceFile {

    private static final String FILE = "commit_file";
    private static final String DIRECTORY = "commit_directory";

    private final Repository repository;
    private final @Nullable String ref;
    private final String path;
    private final BitbucketTreeEntry response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository of the entry
     * @param ref the branch, tag or commit the entry was listed at, or {@code null} when it is not known
     * @param response the response record the object is built from
     * @throws NullPointerException if {@code repository} or {@code response} is {@code null}
     * @throws IllegalArgumentException if {@code ref} is blank, or the response has no path
     */
    public SourceFile(final Repository repository, final @Nullable String ref, final BitbucketTreeEntry response) {
        this.repository = requireNonNull(repository, "repository");
        if (ref != null) {
            requireNotBlank(ref, "ref");
        }
        this.ref = ref;
        this.response = requireNonNull(response, "response");
        this.path = pathOf(response);
    }

    /**
     * Returns the repository of the entry.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the path of the entry from the root of the repository.
     *
     * @return the path
     */
    public String path() {
        return path;
    }

    /**
     * Tells whether the entry is a directory.
     *
     * @return {@code true} for a directory, {@code false} for a file
     */
    public boolean isDirectory() {
        return DIRECTORY.equals(response.type());
    }

    /**
     * Returns the commit the entry names, as a handle. In a directory listing this is the commit that was listed, not
     * the one that last changed the file; in a {@link #history()} it is the commit that changed the file.
     *
     * @return the commit, or empty when Bitbucket gives none
     */
    public Optional<Commit> commit() {
        return Handles.commit(repository, response.commit());
    }

    /**
     * Writes the content of the file to a stream ({@code GET
     * /repositories/{workspace}/{repo_slug}/src/{commit}/{path}}). The stream is not closed.
     *
     * @param out the stream to write the content to
     * @return the number of bytes written
     * @throws NullPointerException if {@code out} is {@code null}
     * @throws IllegalStateException if the entry is a directory, or names no commit and was listed without a ref
     * @throws IOException if the transport fails
     */
    public long download(final OutputStream out) throws IOException {
        requireFile();
        return repository.downloadFile(path, revision(), out);
    }

    /**
     * Lists the commits that changed the file, up to the commit of the entry ({@code GET
     * /repositories/{workspace}/{repo_slug}/filehistory/{commit}/{path}}). Bitbucket follows renames, so each returned
     * object has the path the file had in its commit. An entry without a path is left out. The stream is lazy and can
     * be used once. An entry without a commit hash has no content or history to read.
     *
     * @return the file as each of those commits names it, newest first
     * @throws IllegalStateException if the entry is a directory, or names no commit and was listed without a ref
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<SourceFile> history() throws IOException {
        requireFile();
        final String revision = revision();
        return Internals.bitbucket(repository)
                .source()
                .listFileHistory(repository.workspace().slug(), repository.id(), revision, path)
                .stream()
                .filter(file -> hasPath(file.path()))
                .map(file -> new SourceFile(repository, null, entry(file)));
    }

    /**
     * Returns the response of the entry. For an entry of a {@link #history()} it holds the type, the path and the
     * commit only.
     *
     * @return the response record
     */
    public BitbucketTreeEntry response() {
        return response;
    }

    private void requireFile() {
        if (isDirectory()) {
            throw new IllegalStateException("SourceFile " + path + " is a directory");
        }
    }

    private String revision() {
        final String revision = Optional.ofNullable(response.commit())
                .map(BitbucketCommit::hash)
                .orElse(ref);
        if (revision == null) {
            throw new IllegalStateException("SourceFile " + path + " names no commit and was listed without a ref");
        }
        return revision;
    }

    private static BitbucketTreeEntry entry(final BitbucketCommitFile file) {
        return BitbucketTreeEntryBuilder.builder()
                .type(Optional.ofNullable(file.type()).orElse(FILE))
                .path(file.path())
                .commit(file.commit())
                .build();
    }

    private static boolean hasPath(final @Nullable String path) {
        return path != null && !path.isBlank();
    }

    private static String pathOf(final BitbucketTreeEntry response) {
        final String path = response.path();
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("response has no path");
        }
        return path;
    }
}
