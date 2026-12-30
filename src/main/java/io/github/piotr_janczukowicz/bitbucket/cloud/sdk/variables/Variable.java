package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;

/**
 * A pipeline variable of a {@link Repository}, identified by its UUID. The object is immutable, and {@link #response()}
 * gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class Variable {

    private final Repository repository;
    private final String id;
    private final String key;
    private final BitbucketPipelineVariable response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the variable belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID or no key
     */
    public Variable(final Repository repository, final BitbucketPipelineVariable response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.key = keyOf(response);
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the variable belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the UUID, with its curly braces.
     *
     * @return the UUID
     */
    public String id() {
        return id;
    }

    /**
     * Returns the key, the name a pipeline reads the variable by.
     *
     * @return the key
     */
    public String key() {
        return key;
    }

    /**
     * Returns the value. The value of a secured variable cannot be read.
     *
     * @return the value, or empty when the variable is secured or Bitbucket gives none
     */
    public Optional<String> value() {
        return isSecured() ? Optional.empty() : Optional.ofNullable(response.value());
    }

    /**
     * Returns whether the variable is secured: its value is hidden.
     *
     * @return {@code true} only when Bitbucket says the variable is secured
     */
    public boolean isSecured() {
        return Boolean.TRUE.equals(response.secured());
    }

    /**
     * Starts a change of the variable. Nothing is sent until {@link VariableUpdate#send()}. The update sends the key,
     * the secured flag and, unless the variable is secured, the value of this object along, unless it sets others, and
     * they replace newer ones that another client has set since.
     *
     * @return the update builder
     */
    public VariableUpdate update() {
        return new VariableUpdate(this);
    }

    /**
     * Deletes the variable ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pipelines_config/variables/{variable_uuid}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        pipelines().deleteRepositoryPipelineVariable(repository.workspace().slug(), repository.id(), id);
    }

    /**
     * Loads the variable again ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/variables/{variable_uuid}}). This object is not changed.
     *
     * @return the variable as Bitbucket holds it now
     * @throws IllegalStateException if the variable is gone
     * @throws IOException if the transport fails
     */
    public Variable refresh() throws IOException {
        return requirePresent(
                pipelines()
                        .getRepositoryPipelineVariable(repository.workspace().slug(), repository.id(), id)
                        .map(reloaded -> new Variable(repository, reloaded)),
                "Variable " + key);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipelineVariable response() {
        return response;
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(repository).pipelines();
    }

    private static String idOf(final BitbucketPipelineVariable response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }

    private static String keyOf(final BitbucketPipelineVariable response) {
        final String key = response.key();
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("response has no key");
        }
        return key;
    }
}
