package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketProjectDeployKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A deploy key of a project, identified by its number. The object is immutable: it keeps the state of the moment it was
 * loaded, so call {@link #refresh()} to load the key again. Bitbucket has no call that changes a project's key.
 * {@link #response()} gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class ProjectDeployKey {

    private final Project project;
    private final long id;
    private final BitbucketProjectDeployKey response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param project the project the key belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public ProjectDeployKey(final Project project, final BitbucketProjectDeployKey response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.project = requireNonNull(project, "project");
        this.response = response;
    }

    /**
     * Returns the project the key belongs to.
     *
     * @return the project
     */
    public Project project() {
        return project;
    }

    /**
     * Returns the number of the key.
     *
     * @return the id
     */
    public long id() {
        return id;
    }

    /**
     * Returns the title, which Bitbucket calls the label.
     *
     * @return the title, or empty when Bitbucket gives none
     */
    public Optional<String> title() {
        return Optional.ofNullable(response.label());
    }

    /**
     * Returns the public key.
     *
     * @return the key text, or empty when Bitbucket gives none
     */
    public Optional<String> key() {
        return Optional.ofNullable(response.key());
    }

    /**
     * Returns the comment.
     *
     * @return the comment, or empty when Bitbucket gives none
     */
    public Optional<String> comment() {
        return Optional.ofNullable(response.comment());
    }

    /**
     * Returns the time the key was added.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.addedOn());
    }

    /**
     * Returns the time the key was last used.
     *
     * @return the time, or empty when Bitbucket gives none
     */
    public Optional<Instant> lastUsedAt() {
        return Optional.ofNullable(response.lastUsed());
    }

    /**
     * Deletes the key ({@code DELETE /workspaces/{workspace}/projects/{project_key}/deploy-keys/{key_id}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        Internals.bitbucket(Internals.sdk(project.workspace()))
                .deployments()
                .deleteProjectDeployKey(project.workspace().slug(), project.key(), String.valueOf(id));
    }

    /**
     * Loads the key again ({@code GET /workspaces/{workspace}/projects/{project_key}/deploy-keys/{key_id}}). This
     * object is not changed.
     *
     * @return the key as Bitbucket holds it now
     * @throws IllegalStateException if the key is gone
     * @throws IOException if the transport fails
     */
    public ProjectDeployKey refresh() throws IOException {
        return requirePresent(project.deployKey(id), "Deploy key " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketProjectDeployKey response() {
        return response;
    }

    private static long idOf(final BitbucketProjectDeployKey response) {
        final Long id = response.id();
        if (id == null) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }
}
