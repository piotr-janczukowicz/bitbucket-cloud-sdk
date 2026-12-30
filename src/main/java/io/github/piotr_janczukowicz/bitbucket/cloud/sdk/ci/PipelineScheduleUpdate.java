package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdateRepositoryPipelineSchedulePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;

/**
 * Switches a {@link PipelineSchedule} on or off, which is all Bitbucket can change of a schedule. Nothing is sent until
 * {@link #send()}.
 */
public final class PipelineScheduleUpdate {

    private final PipelineSchedule schedule;
    private final BitbucketUpdateRepositoryPipelineSchedulePayloadBuilder payload =
            BitbucketUpdateRepositoryPipelineSchedulePayloadBuilder.builder();
    private final UpdateState changes = new UpdateState();

    PipelineScheduleUpdate(final PipelineSchedule schedule) {
        this.schedule = requireNonNull(schedule, "schedule");
    }

    /**
     * Sets whether the schedule is switched on.
     *
     * @param isActive whether the schedule is on
     * @return this update
     */
    public PipelineScheduleUpdate active(final boolean isActive) {
        payload.enabled(isActive);
        changes.mark();
        return this;
    }

    /**
     * Sends the change ({@code PUT /repositories/{workspace}/{repo_slug}/pipelines_config/schedules/{schedule_uuid}}).
     * The schedule this update was made from is not changed.
     *
     * @return the schedule as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set
     * @throws IOException if the transport fails
     */
    public PipelineSchedule send() throws IOException {
        changes.requireChange();
        final Repository repository = schedule.repository();
        return new PipelineSchedule(
                repository,
                Internals.bitbucket(repository)
                        .pipelines()
                        .updateRepositoryPipelineSchedule(
                                repository.workspace().slug(), repository.id(), schedule.id(), payload.build()));
    }
}
