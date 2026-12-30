package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineCommitTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelinePullRequestTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompleted;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedSuccessful;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Stream;

/**
 * A pipeline of a {@link Repository}: one run of its build, identified by its UUID. The object is immutable: it keeps
 * the state of the moment it was loaded, so call {@link #refresh()} to see how the run goes on. The SDK does not wait
 * for a pipeline. {@link #response()} gives Bitbucket's complete response for every field the accessors here do not
 * cover.
 */
public final class Pipeline {

    private final Repository repository;
    private final String id;
    private final BitbucketPipeline response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the pipeline belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public Pipeline(final Repository repository, final BitbucketPipeline response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the pipeline belongs to.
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
     * Returns the number of the run within the repository.
     *
     * @return the number, or empty when Bitbucket gives none
     */
    public OptionalInt buildNumber() {
        final Integer number = response.buildNumber();
        return number == null ? OptionalInt.empty() : OptionalInt.of(number);
    }

    /**
     * Returns the state of the run, with the stage or the result Bitbucket gives with it.
     *
     * @return the state, or empty when Bitbucket gives none
     */
    public Optional<BitbucketPipelineState> status() {
        return Optional.ofNullable(response.state());
    }

    /**
     * Returns whether the run is over, however it ended.
     *
     * @return {@code true} only when the state is completed
     */
    public boolean isCompleted() {
        return response.state() instanceof BitbucketPipelineStateCompleted;
    }

    /**
     * Returns whether the run is over and succeeded.
     *
     * @return {@code true} only when the state is completed with a successful result
     */
    public boolean isSuccessful() {
        return response.state() instanceof final BitbucketPipelineStateCompleted completed
                && completed.result() instanceof BitbucketPipelineStateCompletedSuccessful;
    }

    /**
     * Returns the name of the branch or tag the pipeline runs for. For a pipeline of a pull request it is the source
     * branch.
     *
     * @return the name, or empty when the pipeline runs for a commit alone, Bitbucket gives none or the kind of target
     *     is unknown; {@link #response()} still holds the target
     */
    public Optional<String> ref() {
        return switch (response.target()) {
            case final BitbucketPipelineRefTarget target -> Optional.ofNullable(target.refName());
            case final BitbucketPipelinePullRequestTarget target -> Optional.ofNullable(target.source());
            case null, default -> Optional.empty();
        };
    }

    /**
     * Returns the commit the pipeline runs on, as a handle; call {@link Commit#find()} to load it. The commit belongs
     * to the repository Bitbucket names for it, which can be a fork, or to {@link #repository()} when it names none.
     *
     * @return the commit, or empty when Bitbucket names none or the kind of target is unknown; {@link #response()}
     *     still holds the target
     */
    public Optional<Commit> commit() {
        final BitbucketCommit summary = switch (response.target()) {
            case final BitbucketPipelineRefTarget target -> target.commit();
            case final BitbucketPipelineCommitTarget target -> target.commit();
            case final BitbucketPipelinePullRequestTarget target -> target.commit();
            case null, default -> null;
        };
        return summary == null
                ? Optional.empty()
                : Handles.commit(Handles.repositoryOr(repository, summary.repository()), summary);
    }

    /**
     * Returns the user who started the pipeline, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when Bitbucket names none
     */
    public Optional<User> creator() {
        return Handles.user(Internals.sdk(repository), response.creator());
    }

    /**
     * Returns the time the pipeline was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the run ended.
     *
     * @return the time, or empty when Bitbucket gives none, as for a run that is not over
     */
    public Optional<Instant> completedAt() {
        return Optional.ofNullable(response.completedOn());
    }

    /**
     * Lists the steps of the pipeline ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}/steps}). An entry without a UUID is left out. The
     * stream is lazy and can be used once.
     *
     * @return the steps
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PipelineStep> steps() throws IOException {
        return pipelines().listPipelineStepsForRepository(repository.workspace().slug(), repository.id(), id).stream()
                .filter(step -> {
                    final String uuid = step.uuid();
                    return uuid != null && !uuid.isBlank();
                })
                .map(step -> new PipelineStep(this, step));
    }

    /**
     * Loads a step of the pipeline ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}/steps/{step_uuid}}).
     *
     * @param stepId the UUID of the step, with its curly braces
     * @return the step, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code stepId} is {@code null}
     * @throws IllegalArgumentException if {@code stepId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<PipelineStep> step(final String stepId) throws IOException {
        requireNotBlank(stepId, "stepId");
        return pipelines()
                .getPipelineStepForRepository(repository.workspace().slug(), repository.id(), id, stepId)
                .map(found -> new PipelineStep(this, found));
    }

    /**
     * Stops the run ({@code POST /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}/stopPipeline}) and
     * loads the pipeline again ({@code GET /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}}). This
     * object is not changed. Bitbucket answers HTTP 400 for a pipeline that is over, so the call throws then. The run
     * may still be stopping when the pipeline is loaded, so the result need not be completed. When only the loading
     * fails, Bitbucket has already been asked to stop the run, and {@link #refresh()} loads the pipeline.
     *
     * @return the pipeline as Bitbucket holds it after the request
     * @throws IllegalStateException if the pipeline is gone after the request
     * @throws IOException if the transport fails
     */
    public Pipeline cancel() throws IOException {
        pipelines().stopPipeline(repository.workspace().slug(), repository.id(), id);
        return refresh();
    }

    /**
     * Loads the pipeline again ({@code GET /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}}). This
     * object is not changed.
     *
     * @return the pipeline as Bitbucket holds it now
     * @throws IllegalStateException if the pipeline is gone
     * @throws IOException if the transport fails
     */
    public Pipeline refresh() throws IOException {
        return requirePresent(
                pipelines()
                        .getPipelineForRepository(repository.workspace().slug(), repository.id(), id)
                        .map(reloaded -> new Pipeline(repository, reloaded)),
                "Pipeline " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipeline response() {
        return response;
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(repository).pipelines();
    }

    private static String idOf(final BitbucketPipeline response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
