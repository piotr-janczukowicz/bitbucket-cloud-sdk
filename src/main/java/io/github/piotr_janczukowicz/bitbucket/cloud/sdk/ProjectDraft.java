package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketCreateProjectPayloadBuilder;
import java.io.IOException;

/** Collects the fields of a new project and creates it in one request. Nothing is sent until {@link #send()}. */
public final class ProjectDraft {

    private final Workspace workspace;
    private final BitbucketCreateProjectPayloadBuilder payload = BitbucketCreateProjectPayloadBuilder.builder();

    ProjectDraft(final Workspace workspace, final String key, final String name) {
        this.workspace = requireNonNull(workspace, "workspace");
        payload.key(requireNotBlank(key, "key")).name(requireNotBlank(name, "name"));
    }

    /**
     * Sets the description.
     *
     * @param description the description
     * @return this draft
     * @throws NullPointerException if {@code description} is {@code null}
     */
    public ProjectDraft description(final String description) {
        payload.description(requireNonNull(description, "description"));
        return this;
    }

    /**
     * Sets whether the project is private. Without this call Bitbucket decides.
     *
     * @param isPrivate whether it is private
     * @return this draft
     */
    @SuppressWarnings("PMD.LinguisticNaming")
    public ProjectDraft isPrivate(final boolean isPrivate) {
        payload.isPrivate(isPrivate);
        return this;
    }

    /**
     * Creates the project ({@code POST /workspaces/{workspace}/projects}).
     *
     * @return the new project, loaded with what Bitbucket returned
     * @throws IOException if the transport fails
     */
    public Project send() throws IOException {
        final BitbucketProject created =
                workspace.sdk().bitbucket().projects().createProject(workspace.slug(), payload.build());
        return Project.loaded(workspace, created);
    }
}
