package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import java.io.IOException;
import org.jspecify.annotations.Nullable;

/**
 * Collects the title, the visibility and the files of a new snippet, and creates it in one request. Nothing is sent
 * until {@link #send()}.
 *
 * <p>A file name has no folders: {@code writeFile} refuses a {@code /}, because Bitbucket does not say that it keeps
 * the folders of a file name it receives, and without them two files could end up as one. Each name can be given once.
 */
public final class SnippetDraft {

    static {
        Internals.registerSnippetDraftFactory(SnippetDraft::new);
    }

    private final Workspace workspace;
    private final String title;
    private final SnippetFiles files = new SnippetFiles();
    private @Nullable Boolean isPrivate;

    SnippetDraft(final Workspace workspace, final String title) {
        this.workspace = requireNonNull(workspace, "workspace");
        this.title = requireNotBlank(title, "title");
    }

    /**
     * Adds a file. The content is copied.
     *
     * @param name the name of the file, without folders
     * @param content the content of the file
     * @return this draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank, {@code .} or {@code ..}, has a control character, a
     *     double quote or a {@code /}, or was given before
     */
    public SnippetDraft writeFile(final String name, final byte[] content) {
        files.write(name, content);
        return this;
    }

    /**
     * Adds a text file, encoded as UTF-8, as {@link #writeFile(String, byte[])} does.
     *
     * @param name the name of the file, without folders
     * @param content the content of the file
     * @return this draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank, {@code .} or {@code ..}, has a control character, a
     *     double quote or a {@code /}, or was given before
     */
    public SnippetDraft writeFile(final String name, final String content) {
        files.write(name, content);
        return this;
    }

    /**
     * Sets who can read the snippet. A snippet that is not private can be read by everyone. Without this call Bitbucket
     * decides.
     *
     * @param isPrivate whether the snippet is private; {@code false} makes it readable by everyone
     * @return this draft
     */
    @SuppressWarnings("PMD.LinguisticNaming")
    public SnippetDraft isPrivate(final boolean isPrivate) {
        this.isPrivate = isPrivate;
        return this;
    }

    /**
     * Creates the snippet ({@code POST /snippets/{workspace}}).
     *
     * @return the new snippet
     * @throws IllegalStateException if no file was added
     * @throws IOException if the transport fails
     */
    public Snippet send() throws IOException {
        if (files.isEmpty()) {
            throw new IllegalStateException("A snippet needs at least one file");
        }
        final MultipartFormData.Builder form = MultipartFormData.builder().text("title", title);
        if (isPrivate != null) {
            form.text("is_private", isPrivate.toString());
        }
        files.addTo(form);
        return new Snippet(
                workspace,
                Internals.bitbucket(Internals.sdk(workspace))
                        .snippets()
                        .createSnippetForWorkspace(workspace.slug(), form.build()));
    }
}
