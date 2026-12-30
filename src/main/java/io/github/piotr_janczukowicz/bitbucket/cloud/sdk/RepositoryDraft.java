package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProjectBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryForkPolicy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryPayloadBuilder;
import java.io.IOException;

/**
 * Collects the fields of a new repository and creates it in one request. Only the slug is required, and Bitbucket's
 * defaults apply to what is not set. Nothing is sent until {@link #send()}.
 */
public final class RepositoryDraft {

    private final Workspace workspace;
    private final String slug;
    private final BitbucketCreateRepositoryPayloadBuilder payload = BitbucketCreateRepositoryPayloadBuilder.builder();

    RepositoryDraft(final Workspace workspace, final String slug) {
        this.workspace = requireNonNull(workspace, "workspace");
        this.slug = requireNotBlank(slug, "slug");
    }

    /**
     * Sets the name.
     *
     * @param name the name
     * @return this draft
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public RepositoryDraft name(final String name) {
        payload.name(requireNotBlank(name, "name"));
        return this;
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this draft
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public RepositoryDraft description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return this;
    }

    /**
     * Sets whether the repository is private. Without this call Bitbucket decides.
     *
     * @param isPrivate whether it is private
     * @return this draft
     */
    @SuppressWarnings("PMD.LinguisticNaming")
    public RepositoryDraft isPrivate(final boolean isPrivate) {
        payload.isPrivate(isPrivate);
        return this;
    }

    /**
     * Sets the programming language.
     *
     * @param language the language
     * @return this draft
     * @throws NullPointerException if {@code language} is {@code null}
     */
    public RepositoryDraft language(final String language) {
        payload.language(requireNonNull(language, "language"));
        return this;
    }

    /**
     * Sets who may fork the repository.
     *
     * @param forkPolicy the fork policy
     * @return this draft
     * @throws NullPointerException if {@code forkPolicy} is {@code null}
     */
    public RepositoryDraft forkPolicy(final BitbucketRepositoryForkPolicy forkPolicy) {
        payload.forkPolicy(requireNonNull(forkPolicy, "forkPolicy"));
        return this;
    }

    /**
     * Sets the project the repository belongs to. Without one, Bitbucket puts it in the oldest project of the
     * workspace.
     *
     * @param key the project key
     * @return this draft
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     */
    public RepositoryDraft project(final String key) {
        payload.project(BitbucketProjectBuilder.builder()
                .key(requireNotBlank(key, "key"))
                .build());
        return this;
    }

    /**
     * Creates the repository ({@code POST /repositories/{workspace}/{repo_slug}}).
     *
     * @return the new repository, loaded with what Bitbucket returned
     * @throws IOException if the transport fails
     */
    public Repository send() throws IOException {
        final BitbucketRepository created =
                workspace.sdk().bitbucket().repositories().createRepository(workspace.slug(), slug, payload.build());
        return Repository.loaded(workspace, created);
    }
}
