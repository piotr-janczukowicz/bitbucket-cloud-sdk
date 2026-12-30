package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippet;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketSnippetsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketUpdatePreviousRevisionOfSnippetPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketUpdateSnippetPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import java.io.IOException;
import org.jspecify.annotations.Nullable;

/**
 * Changes the title, the visibility and the files of a {@link Snippet} in one request. Only what is set here is sent,
 * and everything else stays as it is. Nothing is sent until {@link #send()}.
 *
 * <p>A file to write has a name without folders: {@code writeFile} refuses a {@code /}, because Bitbucket does not say
 * that it keeps the folders of a file name it receives, and without them two files could end up as one. A file to
 * delete can be in folders, as a file pushed with Git can, and one leading slash is dropped from its path. Each name
 * can be given once, whether the file is written or deleted.
 */
public final class SnippetUpdate {

    private final Snippet snippet;
    private final SnippetFiles files = new SnippetFiles();
    private final UpdateState changes = new UpdateState();
    private @Nullable String title;
    private @Nullable Boolean isPrivate;
    private @Nullable String revision;

    SnippetUpdate(final Snippet snippet) {
        this.snippet = requireNonNull(snippet, "snippet");
    }

    /**
     * Sets the title.
     *
     * @param title the title
     * @return this update
     * @throws NullPointerException if {@code title} is {@code null}
     * @throws IllegalArgumentException if {@code title} is blank
     */
    public SnippetUpdate title(final String title) {
        this.title = requireNotBlank(title, "title");
        return changed();
    }

    /**
     * Sets who can read the snippet. A snippet that is not private can be read by everyone.
     *
     * @param isPrivate whether the snippet is private; {@code false} makes it readable by everyone
     * @return this update
     */
    @SuppressWarnings("PMD.LinguisticNaming")
    public SnippetUpdate isPrivate(final boolean isPrivate) {
        this.isPrivate = isPrivate;
        return changed();
    }

    /**
     * Writes a file, adding it or replacing its content. The content is copied.
     *
     * @param name the name of the file, without folders
     * @param content the content of the file
     * @return this update
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank, {@code .} or {@code ..}, has a control character, a
     *     double quote or a {@code /}, or was given before
     */
    public SnippetUpdate writeFile(final String name, final byte[] content) {
        files.write(name, content);
        return changed();
    }

    /**
     * Writes a text file, encoded as UTF-8, as {@link #writeFile(String, byte[])} does.
     *
     * @param name the name of the file, without folders
     * @param content the content of the file
     * @return this update
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank, {@code .} or {@code ..}, has a control character, a
     *     double quote or a {@code /}, or was given before
     */
    public SnippetUpdate writeFile(final String name, final String content) {
        files.write(name, content);
        return changed();
    }

    /**
     * Deletes a file.
     *
     * @param name the name of the file, with its folders if it is in any
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank, has a control character, has a {@code .}, {@code ..}
     *     or empty segment, or was given before
     */
    public SnippetUpdate deleteFile(final String name) {
        files.delete(name);
        return changed();
    }

    /**
     * Makes the change only when the snippet still is at a revision. Bitbucket answers HTTP 405 when the snippet has a
     * newer one, so {@link #send()} throws then. This alone changes nothing.
     *
     * @param sha the hash of the revision the snippet is expected to be at
     * @return this update
     * @throws NullPointerException if {@code sha} is {@code null}
     * @throws IllegalArgumentException if {@code sha} is blank
     */
    public SnippetUpdate expectedRevision(final String sha) {
        revision = requireNotBlank(sha, "sha");
        return this;
    }

    /**
     * Makes the change ({@code PUT /snippets/{workspace}/{encoded_id}}, or {@code PUT
     * /snippets/{workspace}/{encoded_id}/{node_id}} with an expected revision). The snippet this update started from is
     * not changed.
     *
     * @return the snippet as Bitbucket returned it, in its newest revision
     * @throws IllegalStateException if nothing to change was set
     * @throws IOException if the transport fails
     */
    public Snippet send() throws IOException {
        changes.requireChange();
        final Workspace workspace = snippet.workspace();
        final BitbucketSnippetsApi api =
                Internals.bitbucket(Internals.sdk(workspace)).snippets();
        final BitbucketSnippet updated =
                files.isEmpty() ? sendFields(api, workspace.slug()) : sendForm(api, workspace.slug());
        return new Snippet(workspace, updated);
    }

    private BitbucketSnippet sendFields(final BitbucketSnippetsApi api, final String workspace) throws IOException {
        if (revision == null) {
            return api.updateSnippet(
                    workspace,
                    snippet.id(),
                    BitbucketUpdateSnippetPayloadBuilder.builder()
                            .title(title)
                            .isPrivate(isPrivate)
                            .build());
        }
        return api.updatePreviousRevisionOfSnippet(
                workspace,
                snippet.id(),
                revision,
                BitbucketUpdatePreviousRevisionOfSnippetPayloadBuilder.builder()
                        .title(title)
                        .isPrivate(isPrivate)
                        .build());
    }

    private BitbucketSnippet sendForm(final BitbucketSnippetsApi api, final String workspace) throws IOException {
        final MultipartFormData.Builder form = MultipartFormData.builder();
        if (title != null) {
            form.text("title", title);
        }
        if (isPrivate != null) {
            form.text("is_private", isPrivate.toString());
        }
        files.addTo(form);
        return revision == null
                ? api.updateSnippet(workspace, snippet.id(), form.build())
                : api.updatePreviousRevisionOfSnippet(workspace, snippet.id(), revision, form.build());
    }

    private SnippetUpdate changed() {
        changes.mark();
        return this;
    }
}
