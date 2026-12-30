package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateProjectPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/**
 * Collects changes to a {@link Project} and sends them in one request. Only the fields that were set are sent, and
 * nothing is sent until {@link #send()}.
 */
public final class ProjectUpdate {

    private final Project project;
    private final BitbucketUpdateProjectPayloadBuilder payload = BitbucketUpdateProjectPayloadBuilder.builder();
    private final UpdateState state = new UpdateState();

    ProjectUpdate(final Project project) {
        this.project = requireNonNull(project, "project");
    }

    /**
     * Sets the name.
     *
     * @param name the name
     * @return this update
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public ProjectUpdate name(final String name) {
        payload.name(requireNotBlank(name, "name"));
        return changed();
    }

    /**
     * Sets the key, which changes what names the project.
     *
     * @param key the new key
     * @return this update
     * @throws NullPointerException if {@code key} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank
     */
    public ProjectUpdate key(final String key) {
        payload.key(requireNotBlank(key, "key"));
        return changed();
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this update
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public ProjectUpdate description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return changed();
    }

    /**
     * Sets whether the project is private.
     *
     * @param isPrivate whether it is private
     * @return this update
     */
    @SuppressWarnings("PMD.LinguisticNaming")
    public ProjectUpdate isPrivate(final boolean isPrivate) {
        payload.isPrivate(isPrivate);
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /workspaces/{workspace}/projects/{project_key}}). The project this update was made
     * from is not changed. Bitbucket's endpoint also creates: when the workspace has no project with this key and a
     * name is set, a new project is created. Call {@link Project#find()} first to change only an existing one.
     *
     * @return the project as Bitbucket returned it after the update, under its new key when the key changed
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public Project send() throws IOException {
        state.requireChange();
        return project.apply(payload.build());
    }

    private ProjectUpdate changed() {
        state.mark();
        return this;
    }
}
