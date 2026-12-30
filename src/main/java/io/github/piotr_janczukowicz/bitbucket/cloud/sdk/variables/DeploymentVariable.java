package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeploymentVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Environment;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ListedVariables;
import java.io.IOException;
import java.util.Optional;

/**
 * A variable of a deployment {@link Environment}, identified by its UUID. The object is immutable, and
 * {@link #response()} gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class DeploymentVariable {

    private final Environment environment;
    private final String id;
    private final String key;
    private final BitbucketDeploymentVariable response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param environment the environment the variable belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID or no key
     */
    public DeploymentVariable(final Environment environment, final BitbucketDeploymentVariable response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.key = keyOf(response);
        this.environment = requireNonNull(environment, "environment");
        this.response = response;
    }

    /**
     * Returns the environment the variable belongs to.
     *
     * @return the environment
     */
    public Environment environment() {
        return environment;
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
     * Starts a change of the variable. Nothing is sent until {@link DeploymentVariableUpdate#send()}. The update sends
     * the key, the secured flag and, unless the variable is secured, the value of this object along, unless it sets
     * others, and they replace newer ones that another client has set since.
     *
     * @return the update builder
     */
    public DeploymentVariableUpdate update() {
        return new DeploymentVariableUpdate(this);
    }

    /**
     * Deletes the variable ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/deployments_config/environments/{environment_uuid}/variables/{variable_uuid}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        final Repository repository = environment.repository();
        pipelines().deleteDeploymentVariable(repository.workspace().slug(), repository.id(), environment.id(), id);
    }

    /**
     * Loads the variable again. Bitbucket has no operation that loads one variable of an environment, so this reads the
     * list ({@code GET
     * /repositories/{workspace}/{repo_slug}/deployments_config/environments/{environment_uuid}/variables}) page by page
     * until it finds the UUID. The call throws when Bitbucket refuses the list. This object is not changed.
     *
     * @return the variable as Bitbucket holds it now
     * @throws IllegalStateException if the variable is gone
     * @throws IOException if the transport fails
     */
    public DeploymentVariable refresh() throws IOException {
        return requirePresent(
                ListedVariables.find(environment.variables(), DeploymentVariable::id, id), "Variable " + key);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketDeploymentVariable response() {
        return response;
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(environment.repository()).pipelines();
    }

    private static String idOf(final BitbucketDeploymentVariable response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }

    private static String keyOf(final BitbucketDeploymentVariable response) {
        final String key = response.key();
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("response has no key");
        }
        return key;
    }
}
