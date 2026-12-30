package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelinesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * A schedule of a {@link Repository}: it runs a pipeline of a branch at the times its cron expression names. It is
 * identified by its UUID. The object is immutable: it keeps the state of the moment it was loaded. {@link #response()}
 * gives Bitbucket's complete response for every field the accessors here do not cover.
 */
public final class PipelineSchedule {

    private final Repository repository;
    private final String id;
    private final BitbucketPipelineSchedule response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the schedule belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no UUID
     */
    public PipelineSchedule(final Repository repository, final BitbucketPipelineSchedule response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the schedule belongs to.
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
     * Returns the name of the branch the pipeline runs for.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> ref() {
        final BitbucketPipelineRefTarget target = response.target();
        return target == null ? Optional.empty() : Optional.ofNullable(target.refName());
    }

    /**
     * Returns the cron expression. It has seven fields starting with seconds and is read in UTC. For noon every day it
     * is {@code 0 0 12 * * ? *}.
     *
     * @return the expression, or empty when Bitbucket gives none
     */
    public Optional<String> cron() {
        return Optional.ofNullable(response.cronPattern());
    }

    /**
     * Returns whether the schedule is switched on.
     *
     * @return {@code true} only when Bitbucket says it is
     */
    public boolean isActive() {
        return Boolean.TRUE.equals(response.enabled());
    }

    /**
     * Returns the time the schedule was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the schedule was last updated.
     *
     * @return the time of the last update, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Lists the executions of the schedule ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/schedules/{schedule_uuid}/executions}), the failed ones
     * among them. The stream is lazy and can be used once.
     *
     * @return the executions
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<PipelineScheduleExecution> executions() throws IOException {
        return pipelines()
                .listRepositoryPipelineScheduleExecutions(repository.workspace().slug(), repository.id(), id)
                .stream()
                .map(execution -> new PipelineScheduleExecution(this, execution));
    }

    /**
     * Starts a change of the schedule, which can only switch it on or off. Nothing is sent until
     * {@link PipelineScheduleUpdate#send()}.
     *
     * @return the update builder
     */
    public PipelineScheduleUpdate update() {
        return new PipelineScheduleUpdate(this);
    }

    /**
     * Deletes the schedule ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/pipelines_config/schedules/{schedule_uuid}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        pipelines().deleteRepositoryPipelineSchedule(repository.workspace().slug(), repository.id(), id);
    }

    /**
     * Loads the schedule again ({@code GET
     * /repositories/{workspace}/{repo_slug}/pipelines_config/schedules/{schedule_uuid}}). This object is not changed.
     *
     * @return the schedule as Bitbucket holds it now
     * @throws IllegalStateException if the schedule is gone
     * @throws IOException if the transport fails
     */
    public PipelineSchedule refresh() throws IOException {
        return requirePresent(
                pipelines()
                        .getRepositoryPipelineSchedule(repository.workspace().slug(), repository.id(), id)
                        .map(reloaded -> new PipelineSchedule(repository, reloaded)),
                "Pipeline schedule " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketPipelineSchedule response() {
        return response;
    }

    private BitbucketPipelinesApi pipelines() {
        return Internals.bitbucket(repository).pipelines();
    }

    private static String idOf(final BitbucketPipelineSchedule response) {
        final String uuid = response.uuid();
        if (uuid == null || uuid.isBlank()) {
            throw new IllegalArgumentException("response has no UUID");
        }
        return uuid;
    }
}
