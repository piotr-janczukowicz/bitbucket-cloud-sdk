package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStep;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompleted;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStateCompletedSuccessful;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStatePending;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStatePendingStage;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepStatePendingStageName;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;

/**
 * A step of a {@link Pipeline}, identified by its UUID. The object is immutable: it keeps the state of the moment it
 * was loaded, so call {@link #refresh()} to see how the step goes on. {@link #response()} gives Bitbucket's complete
 * response for every field the accessors here do not cover.
 */
public final class PipelineStep {

    private final Pipeline pipeline;
    private final String id;
    private final BitbucketPipelineStep response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param pipeline the pipeline the step belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public PipelineStep(final Pipeline pipeline, final BitbucketPipelineStep response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.pipeline = requireNonNull(pipeline, "pipeline");
        this.response = response;
    }

    /**
     * Returns the pipeline the step belongs to.
     *
     * @return the pipeline
     */
    public Pipeline pipeline() {
        return pipeline;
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
     * Returns the name.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> name() {
        return Optional.ofNullable(response.name());
    }

    /**
     * Returns the state of the step, with the stage or the result Bitbucket gives with it.
     *
     * @return the state, or empty when Bitbucket gives none
     */
    public Optional<BitbucketPipelineStepState> status() {
        return Optional.ofNullable(response.state());
    }

    /**
     * Returns whether the step is over, however it ended. A step that was not run is over.
     *
     * @return {@code true} only when the state is completed
     */
    public boolean isCompleted() {
        return response.state() instanceof BitbucketPipelineStepStateCompleted;
    }

    /**
     * Returns whether the step is over and succeeded.
     *
     * @return {@code true} only when the state is completed with a successful result
     */
    public boolean isSuccessful() {
        return response.state() instanceof final BitbucketPipelineStepStateCompleted completed
                && completed.result() instanceof BitbucketPipelineStepStateCompletedSuccessful;
    }

    /**
     * Returns whether the step waits to be started or resumed, as a manual step does; {@link #start()} does that.
     *
     * @return {@code true} only when the step is pending and its stage is paused or halted
     */
    public boolean isPaused() {
        if (response.state() instanceof final BitbucketPipelineStepStatePending pending) {
            final BitbucketPipelineStepStatePendingStage stage = pending.stage();
            return stage != null
                    && (stage.name() == BitbucketPipelineStepStatePendingStageName.PAUSED
                            || stage.name() == BitbucketPipelineStepStatePendingStageName.HALTED);
        }
        return false;
    }

    /**
     * Returns the time the step started.
     *
     * @return the time, or empty when Bitbucket gives none, as for a step that has not started
     */
    public Optional<Instant> startedAt() {
        return Optional.ofNullable(response.startedOn());
    }

    /**
     * Returns the time the step ended.
     *
     * @return the time, or empty when Bitbucket gives none, as for a step that is not over
     */
    public Optional<Instant> completedAt() {
        return Optional.ofNullable(response.completedOn());
    }

    /**
     * Returns the whole log of the step as text ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}/steps/{step_uuid}/log}). Bitbucket answers HTTP
     * 404 when there is no log, as for a step that has not run, so the call throws then.
     *
     * @return the log
     * @throws IOException if the transport fails
     */
    public String log() throws IOException {
        final Repository repository = pipeline.repository();
        return pipelines()
                .getPipelineStepLogForRepository(repository.workspace().slug(), repository.id(), pipeline.id(), id);
    }

    /**
     * Returns the whole log of one container of the step as text ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}/steps/{step_uuid}/logs/{log_uuid}}). Bitbucket
     * answers HTTP 404 when there is no such log, so the call throws then.
     *
     * @param containerId the UUID of a service container, or the UUID of the step for its build container
     * @return the log
     * @throws NullPointerException if {@code containerId} is {@code null}
     * @throws IllegalArgumentException if {@code containerId} is blank
     * @throws IOException if the transport fails
     */
    public String log(final String containerId) throws IOException {
        requireNotBlank(containerId, "containerId");
        final Repository repository = pipeline.repository();
        return pipelines()
                .getPipelineContainerLog(
                        repository.workspace().slug(), repository.id(), pipeline.id(), id, containerId);
    }

    /**
     * Asks Bitbucket to start or resume a paused step ({@code POST
     * /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}/steps/{step_uuid}/start}). Bitbucket only accepts
     * the request (HTTP 202) and starts the step afterwards, so call {@link #refresh()} to see it. Bitbucket answers
     * HTTP 409 when the step is not paused, so the call throws then.
     *
     * @throws IOException if the transport fails
     */
    public void start() throws IOException {
        final Repository repository = pipeline.repository();
        pipelines().startPipelineStepForRepository(repository.workspace().slug(), repository.id(), pipeline.id(), id);
    }

    /**
     * Loads the step again ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines/{pipeline_uuid}/steps/{step_uuid}}). This object is not changed.
     *
     * @return the step as Bitbucket holds it now
     * @throws IllegalStateException if the step is gone
     * @throws IOException if the transport fails
     */
    public PipelineStep refresh() throws IOException {
        return requirePresent(pipeline.step(id), "Step " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipelineStep response() {
        return response;
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(pipeline.repository()).pipelines();
    }

    private static String idOf(final BitbucketPipelineStep response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
