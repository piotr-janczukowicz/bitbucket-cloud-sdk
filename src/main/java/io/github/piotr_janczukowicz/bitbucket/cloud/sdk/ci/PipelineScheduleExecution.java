package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineError;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecution;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecutionErrored;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleExecutionExecuted;
import java.util.Optional;

/**
 * One time a {@link PipelineSchedule} was due: it started a pipeline or failed to. {@link #response()} gives
 * Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class PipelineScheduleExecution {

    private final PipelineSchedule schedule;
    private final BitbucketPipelineScheduleExecution response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param schedule the schedule the execution belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     */
    public PipelineScheduleExecution(
            final PipelineSchedule schedule, final BitbucketPipelineScheduleExecution response) {
        this.schedule = requireNonNull(schedule, "schedule");
        this.response = requireNonNull(response, "response");
    }

    /**
     * Returns the schedule the execution belongs to.
     *
     * @return the schedule
     */
    public PipelineSchedule schedule() {
        return schedule;
    }

    /**
     * Returns the pipeline the execution started, as Bitbucket describes it in the list, which can leave out fields;
     * {@link Pipeline#refresh()} loads all of them.
     *
     * @return the pipeline, or empty when the execution failed, is of an unknown kind or names no pipeline with a UUID
     */
    public Optional<Pipeline> pipeline() {
        final BitbucketPipeline pipeline = response instanceof final BitbucketPipelineScheduleExecutionExecuted executed
                ? executed.pipeline()
                : null;
        return Optional.ofNullable(pipeline)
                .filter(PipelineScheduleExecution::isIdentified)
                .map(identified -> new Pipeline(schedule.repository(), identified));
    }

    /**
     * Returns whether the schedule failed to start a pipeline. It says nothing about how a started pipeline ended.
     *
     * @return {@code true} only when Bitbucket reports the execution as errored
     */
    public boolean isFailed() {
        return response instanceof BitbucketPipelineScheduleExecutionErrored;
    }

    /**
     * Returns why no pipeline was started.
     *
     * @return the message, or empty when the execution did not fail or Bitbucket gives none
     */
    public Optional<String> errorMessage() {
        final BitbucketPipelineError error =
                response instanceof final BitbucketPipelineScheduleExecutionErrored errored ? errored.error() : null;
        return Optional.ofNullable(error).map(BitbucketPipelineError::message);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipelineScheduleExecution response() {
        return response;
    }

    private static boolean isIdentified(final BitbucketPipeline pipeline) {
        final String uuid = pipeline.uuid();
        return uuid != null && !uuid.isBlank();
    }
}
