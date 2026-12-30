package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentRestrictions;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateDeploymentVariablePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateDeploymentVariablePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.ListedVariables;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.DeploymentVariable;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A deployment environment of a {@link Repository}, identified by its UUID. The object is immutable and is either
 * loaded or a handle. A loaded environment holds Bitbucket's response, and {@link #response()} gives it complete for
 * every field the accessors here do not cover. A handle holds only the repository and the UUID: {@link #repository()},
 * {@link #id()}, {@link #find()}, {@link #refresh()}, {@link #delete()} and the operations on the variables work on it,
 * and {@link #name()}, {@link #slug()}, {@link #type()}, {@link #isAdminOnly()} and {@link #response()} throw
 * {@link IllegalStateException} until {@link #find()} loads the environment.
 */
public final class Environment {

    static {
        Internals.registerEnvironmentFactory(
                (repository, id) -> new Environment(repository, requireNotBlank(id, "id"), null));
    }

    private final Repository repository;
    private final String id;
    private final @Nullable BitbucketDeploymentEnvironment response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the environment belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public Environment(final Repository repository, final BitbucketDeploymentEnvironment response) {
        this(repository, idOf(requireNonNull(response, "response")), response);
    }

    private Environment(
            final Repository repository, final String id, final @Nullable BitbucketDeploymentEnvironment response) {
        this.repository = requireNonNull(repository, "repository");
        this.id = id;
        this.response = response;
    }

    /**
     * Returns the repository the environment belongs to.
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
     * Loads the environment ({@code GET /repositories/{workspace}/{repo_slug}/environments/{environment_uuid}}). This
     * object is not changed.
     *
     * @return the loaded environment, or empty when Bitbucket answers HTTP 404
     * @throws IOException if the transport fails
     */
    public Optional<Environment> find() throws IOException {
        return Internals.bitbucket(repository)
                .deployments()
                .getEnvironmentForRepository(repository.workspace().slug(), repository.id(), id)
                .map(found -> new Environment(repository, found));
    }

    /**
     * Loads the environment again ({@code GET /repositories/{workspace}/{repo_slug}/environments/{environment_uuid}}),
     * or for the first time when this is a handle. This object is not changed.
     *
     * @return the loaded environment
     * @throws IllegalStateException if the environment is gone
     * @throws IOException if the transport fails
     */
    public Environment refresh() throws IOException {
        return requirePresent(find(), "Environment " + id);
    }

    /**
     * Returns the name.
     *
     * @return the name, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> name() {
        return Optional.ofNullable(response().name());
    }

    /**
     * Returns the slug.
     *
     * @return the slug, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> slug() {
        return Optional.ofNullable(response().slug());
    }

    /**
     * Returns the name of the environment type, such as {@code Test}, {@code Staging} or {@code Production}.
     *
     * @return the type, or empty when Bitbucket gives none
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public Optional<String> type() {
        return Optional.ofNullable(response().environmentType()).map(BitbucketDeploymentEnvironmentType::name);
    }

    /**
     * Returns whether the restrictions of the environment mark it as for administrators only.
     *
     * @return {@code true} only when Bitbucket says so
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public boolean isAdminOnly() {
        final BitbucketDeploymentEnvironmentRestrictions restrictions =
                response().restrictions();
        return restrictions != null && Boolean.TRUE.equals(restrictions.adminOnly());
    }

    /**
     * Lists the variables of the environment ({@code GET
     * /repositories/{workspace}/{repo_slug}/deployments_config/environments/{environment_uuid}/variables}). An entry
     * without a UUID or a key is left out. The stream is lazy and can be used once.
     *
     * @return the variables
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<DeploymentVariable> variables() throws IOException {
        return pipelines().listDeploymentVariables(repository.workspace().slug(), repository.id(), id).stream()
                .filter(entry -> ListedVariables.isNamed(entry.uuid(), entry.key()))
                .map(entry -> new DeploymentVariable(this, entry));
    }

    /**
     * Finds a variable of the environment by its key. Bitbucket has no lookup by key, so this reads the list
     * ({@code GET /repositories/{workspace}/{repo_slug}/deployments_config/environments/{environment_uuid}/variables})
     * page by page until it finds the key. The key is compared exactly, with its case. The call throws when Bitbucket
     * refuses the list. An entry without a UUID is not found.
     *
     * @param key the key
     * @return the variable, or empty when the environment has none with that key
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public Optional<DeploymentVariable> variable(final String key) throws IOException {
        requireNotBlank(key, "key");
        return ListedVariables.find(variables(), DeploymentVariable::key, key);
    }

    /**
     * Creates a variable of the environment whose value everyone who sees the variables can read ({@code POST
     * /repositories/{workspace}/{repo_slug}/deployments_config/environments/{environment_uuid}/variables}). Create a
     * secret with {@link #createVariable(String, String, boolean)} and {@code true}. Bitbucket refuses a key that is
     * already in use, so the call throws then.
     *
     * @param key the key
     * @param value the value, which can be empty
     * @return the variable as Bitbucket returned it
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public DeploymentVariable createVariable(final String key, final String value) throws IOException {
        return createVariable(key, value, false);
    }

    /**
     * Creates a variable of the environment ({@code POST
     * /repositories/{workspace}/{repo_slug}/deployments_config/environments/{environment_uuid}/variables}). Bitbucket
     * refuses a key that is already in use, so the call throws then.
     *
     * @param key the key
     * @param value the value, which can be empty
     * @param isSecured whether the value is hidden
     * @return the variable as Bitbucket returned it
     * @throws NullPointerException if {@code key} or {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     * @throws IOException if the transport fails
     */
    public DeploymentVariable createVariable(final String key, final String value, final boolean isSecured)
            throws IOException {
        return postVariable(variablePayload(key, value).secured(isSecured).build());
    }

    /**
     * Deletes the environment ({@code DELETE /repositories/{workspace}/{repo_slug}/environments/{environment_uuid}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        Internals.bitbucket(repository)
                .deployments()
                .deleteEnvironmentForRepository(repository.workspace().slug(), repository.id(), id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     * @throws IllegalStateException if this is a handle that was not loaded with {@link #find()}
     */
    public BitbucketDeploymentEnvironment response() {
        if (response == null) {
            throw new IllegalStateException("Environment " + id + " is not loaded; call find()");
        }
        return response;
    }

    private DeploymentVariable postVariable(final BitbucketCreateDeploymentVariablePayload payload) throws IOException {
        return new DeploymentVariable(
                this,
                pipelines().createDeploymentVariable(repository.workspace().slug(), repository.id(), id, payload));
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(repository).pipelines();
    }

    private static BitbucketCreateDeploymentVariablePayloadBuilder variablePayload(
            final String key, final String value) {
        return BitbucketCreateDeploymentVariablePayloadBuilder.builder()
                .key(requireNotBlank(key, "key"))
                .value(requireNonNull(value, "value"));
    }

    private static String idOf(final BitbucketDeploymentEnvironment response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
