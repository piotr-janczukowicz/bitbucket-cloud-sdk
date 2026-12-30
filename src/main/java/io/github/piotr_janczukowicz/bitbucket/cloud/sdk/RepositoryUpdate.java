package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProjectBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryForkPolicy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositoryPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/**
 * Collects changes to a {@link Repository} and sends them in one request. Only the fields that were set are sent, and
 * nothing is sent until {@link #send()}.
 */
public final class RepositoryUpdate {

    private final Repository repository;
    private final BitbucketUpdateRepositoryPayloadBuilder payload = BitbucketUpdateRepositoryPayloadBuilder.builder();
    private final UpdateState state = new UpdateState();

    RepositoryUpdate(final Repository repository) {
        this.repository = requireNonNull(repository, "repository");
    }

    /**
     * Sets the name. Bitbucket derives the slug from it, so a new name moves the repository, and it refuses a name
     * whose slug another repository of the workspace has. After a rename go on with the repository that {@link #send()}
     * returns: one that is named by its slug keeps the old slug, and another update of it would create a repository
     * there.
     *
     * @param name the name
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public RepositoryUpdate name(final String name) {
        payload.name(requireNotBlank(name, "name"));
        return changed();
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this update
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public RepositoryUpdate description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return changed();
    }

    /**
     * Sets whether the repository is private.
     *
     * @param isPrivate whether it is private
     * @return this update
     */
    @SuppressWarnings("PMD.LinguisticNaming")
    public RepositoryUpdate isPrivate(final boolean isPrivate) {
        payload.isPrivate(isPrivate);
        return changed();
    }

    /**
     * Sets the programming language.
     *
     * @param language the language
     * @return this update
     * @throws NullPointerException if {@code language} is {@code null}
     */
    public RepositoryUpdate language(final String language) {
        payload.language(requireNonNull(language, "language"));
        return changed();
    }

    /**
     * Sets who may fork the repository.
     *
     * @param forkPolicy the fork policy
     * @return this update
     * @throws NullPointerException if {@code forkPolicy} is {@code null}
     */
    public RepositoryUpdate forkPolicy(final BitbucketRepositoryForkPolicy forkPolicy) {
        payload.forkPolicy(requireNonNull(forkPolicy, "forkPolicy"));
        return changed();
    }

    /**
     * Moves the repository to a project.
     *
     * @param key the project key
     * @return this update
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     */
    public RepositoryUpdate project(final String key) {
        payload.project(BitbucketProjectBuilder.builder()
                .key(requireNotBlank(key, "key"))
                .build());
        return changed();
    }

    /**
     * Sets the default branch.
     *
     * @param defaultBranch the name of an existing branch
     * @return this update
     * @throws NullPointerException if {@code defaultBranch} is {@code null}
     * @throws IllegalArgumentException if {@code defaultBranch} is blank
     */
    public RepositoryUpdate defaultBranch(final String defaultBranch) {
        payload.mainbranch(BitbucketBranchBuilder.builder()
                .name(requireNotBlank(defaultBranch, "defaultBranch"))
                .build());
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /repositories/{workspace}/{repo_slug}}). The repository this update was made from
     * is not changed. Bitbucket's endpoint also creates: when it has no repository here, a new one is created. Call
     * {@link Repository#find()} first to change only an existing one.
     *
     * @return the repository as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public Repository send() throws IOException {
        state.requireChange();
        return repository.apply(payload.build());
    }

    private RepositoryUpdate changed() {
        state.mark();
        return this;
    }
}
