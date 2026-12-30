package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelector;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineSchedulePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineScheduleTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineScheduleTargetRefType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineScheduleTargetType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import org.jspecify.annotations.Nullable;

/**
 * Collects what a new {@link PipelineSchedule} runs and sends it in one request. Only a branch can have a schedule.
 * Unless another definition of the YAML file is chosen, the schedule runs the one of the {@code branches} section whose
 * pattern is the name of the branch. Nothing is sent until {@link #send()}.
 */
public final class PipelineScheduleDraft {

    static {
        Internals.registerPipelineScheduleDraftFactory(PipelineScheduleDraft::new);
    }

    private final Repository repository;
    private final String ref;
    private final String cron;
    private BitbucketPipelineSelector selector;
    private @Nullable Boolean isActive;

    PipelineScheduleDraft(final Repository repository, final String ref, final String cron) {
        this.repository = requireNonNull(repository, "repository");
        this.ref = requireNotBlank(ref, "ref");
        this.cron = requireNotBlank(cron, "cron");
        this.selector = selectorOf(BitbucketPipelineSelectorType.BRANCHES, ref);
    }

    /**
     * Runs a custom pipeline of the YAML file, in place of the definition chosen before.
     *
     * @param name the name of the custom pipeline
     * @return this draft
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public PipelineScheduleDraft custom(final String name) {
        return selector(BitbucketPipelineSelectorType.CUSTOM, requireNotBlank(name, "name"));
    }

    /**
     * Chooses the definition of the YAML file that is run, in place of the one chosen before.
     *
     * @param type the section of the YAML file
     * @param pattern the name of the definition in that section, such as a branch pattern
     * @return this draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code pattern} is blank
     */
    public PipelineScheduleDraft selector(final BitbucketPipelineSelectorType type, final String pattern) {
        selector = selectorOf(type, pattern);
        return this;
    }

    /**
     * Sets whether the schedule is switched on from the start. When this is not set, Bitbucket decides.
     *
     * @param isActive whether the schedule is on
     * @return this draft
     */
    public PipelineScheduleDraft active(final boolean isActive) {
        this.isActive = isActive;
        return this;
    }

    /**
     * Creates the schedule ({@code POST /repositories/{workspace}/{repo_slug}/pipelines_config/schedules}). Bitbucket
     * refuses the call with HTTP 400 for a request it finds invalid, and with HTTP 401 when the repository already has
     * as many schedules as it may have, so the call throws then. Every call creates another schedule.
     *
     * @return the new schedule, of the repository the draft was made for
     * @throws IOException if the transport fails
     */
    public PipelineSchedule send() throws IOException {
        final BitbucketCreateRepositoryPipelineSchedulePayloadBuilder payload =
                BitbucketCreateRepositoryPipelineSchedulePayloadBuilder.builder()
                        .target(BitbucketCreateRepositoryPipelineScheduleTargetBuilder.builder()
                                .type(BitbucketCreateRepositoryPipelineScheduleTargetType.PIPELINE_REF_TARGET)
                                .selector(selector)
                                .refName(ref)
                                .refType(BitbucketCreateRepositoryPipelineScheduleTargetRefType.BRANCH)
                                .build())
                        .cronPattern(cron)
                        .enabled(isActive);
        return new PipelineSchedule(
                repository,
                Internals.bitbucket(repository)
                        .pipelines()
                        .createRepositoryPipelineSchedule(
                                repository.workspace().slug(), repository.id(), payload.build()));
    }

    private static BitbucketPipelineSelector selectorOf(
            final BitbucketPipelineSelectorType type, final String pattern) {
        return BitbucketPipelineSelectorBuilder.builder()
                .type(requireNonNull(type, "type"))
                .pattern(requireNotBlank(pattern, "pattern"))
                .build();
    }
}
