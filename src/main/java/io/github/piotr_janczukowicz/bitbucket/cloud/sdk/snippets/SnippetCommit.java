package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAuthor;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketSnippetsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A commit of a {@link Snippet}, identified by its hash. The object is immutable; a commit never changes, so it has no
 * {@code refresh()}. {@link #response()} gives Bitbucket's complete response for every field the accessors here do not
 * cover.
 */
public final class SnippetCommit {

    private final Snippet snippet;
    private final String hash;
    private final BitbucketSnippetCommit response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param snippet the snippet the commit belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no hash
     */
    public SnippetCommit(final Snippet snippet, final BitbucketSnippetCommit response) {
        this.hash = hashOf(requireNonNull(response, "response"));
        this.snippet = requireNonNull(snippet, "snippet");
        this.response = response;
    }

    /**
     * Returns the snippet the commit belongs to.
     *
     * @return the snippet
     */
    public Snippet snippet() {
        return snippet;
    }

    /**
     * Returns the commit hash, which names the revision that {@link Snippet#revision(String)} loads.
     *
     * @return the hash
     */
    public String sha() {
        return hash;
    }

    /**
     * Returns the commit message.
     *
     * @return the message, or empty when Bitbucket gives none
     */
    public Optional<String> message() {
        return Optional.ofNullable(response.message());
    }

    /**
     * Returns the time of the commit.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> date() {
        return Optional.ofNullable(response.date());
    }

    /**
     * Returns the Bitbucket user who wrote the commit, as a handle.
     *
     * @return the author, or empty when Bitbucket names no account; {@link #authorRaw()} can still name one
     */
    public Optional<User> author() {
        return Optional.ofNullable(response.author())
                .flatMap(author -> Handles.user(Internals.sdk(snippet.workspace()), author.user()));
    }

    /**
     * Returns the author as the commit records it, such as {@code Ada Lovelace <ada@example.com>}.
     *
     * @return the author text, or empty when Bitbucket gives none
     */
    public Optional<String> authorRaw() {
        return Optional.ofNullable(response.author()).map(BitbucketAuthor::raw);
    }

    /**
     * Returns the changes of the commit ({@code GET /snippets/{workspace}/{encoded_id}/{revision}/diff}).
     *
     * @return the diff as text
     * @throws IOException if the transport fails
     */
    public String diff() throws IOException {
        return snippets().getSnippetChangesBetweenVersions(snippet.workspace().slug(), snippet.id(), hash);
    }

    /**
     * Returns the commit as a patch, with the author and the message ({@code GET
     * /snippets/{workspace}/{encoded_id}/{revision}/patch}).
     *
     * @return the patch as text
     * @throws IOException if the transport fails
     */
    public String patch() throws IOException {
        return snippets().getSnippetPatchBetweenVersions(snippet.workspace().slug(), snippet.id(), hash);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketSnippetCommit response() {
        return response;
    }

    private BitbucketSnippetsApi snippets() {
        return Internals.bitbucket(Internals.sdk(snippet.workspace())).snippets();
    }

    private static String hashOf(final BitbucketSnippetCommit response) {
        final String hash = response.hash();
        if (hash == null) {
            throw new IllegalArgumentException("response has no hash");
        }
        return hash;
    }
}
