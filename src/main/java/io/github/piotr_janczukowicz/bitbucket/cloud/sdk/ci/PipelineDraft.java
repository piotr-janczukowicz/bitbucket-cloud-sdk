package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineCommitTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineCommitTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelinePullRequestTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelinePullRequestTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelector;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineVariableBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreatePipelineForRepositoryPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Collects what a new {@link Pipeline} runs and sends it in one request. It starts with what it was made for: a branch
 * or tag of a repository, a commit with a custom pipeline, or a pull request. Nothing is sent until {@link #send()}.
 */
public final class PipelineDraft {

    static {
        Internals.registerPipelineDraftFactory(PipelineDraft::new);
    }

    private final Repository repository;
    private final BitbucketPipelineTarget start;
    private final Map<String, BitbucketPipelineVariable> variables = new LinkedHashMap<>();
    private @Nullable BitbucketCommit commit;
    private @Nullable BitbucketPipelineSelector selector;

    PipelineDraft(final Repository repository, final BitbucketPipelineTarget start) {
        this.repository = requireNonNull(repository, "repository");
        this.start = requireNonNull(start, "target");
    }

    /**
     * Sets the commit a pipeline of a branch or tag runs on, instead of the latest one of the branch or tag. The branch
     * or tag still decides which definition of the YAML file is run, unless {@link #custom} or {@link #selector}
     * chooses one.
     *
     * @param sha the hash of the commit, at least seven lowercase hexadecimal digits and not a branch name
     * @return this draft
     * @throws NullPointerException if {@code sha} is {@code null}
     * @throws IllegalArgumentException if {@code sha} is blank or has no run of at least seven lowercase hexadecimal
     *     digits
     * @throws IllegalStateException if this draft does not start a pipeline of a branch or tag
     */
    public PipelineDraft commit(final String sha) {
        requireNotBlank(sha, "sha");
        if (!(start instanceof BitbucketPipelineRefTarget)) {
            throw new IllegalStateException("A commit can be set only on a pipeline of a branch or tag; this draft"
                    + " starts a pipeline of "
                    + (start instanceof BitbucketPipelineCommitTarget ? "a commit" : "a pull request"));
        }
        commit = BitbucketCommitBuilder.builder().type("commit").hash(sha).build();
        return this;
    }

    /**
     * Runs a custom pipeline of the YAML file, in place of the definition chosen before.
     *
     * @param name the name of the custom pipeline
     * @return this draft
     * @throws NullPointerException if {@code name} is {@code null}
     * @throws IllegalArgumentException if {@code name} is blank
     */
    public PipelineDraft custom(final String name) {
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
    public PipelineDraft selector(final BitbucketPipelineSelectorType type, final String pattern) {
        selector = BitbucketPipelineSelectorBuilder.builder()
                .type(requireNonNull(type, "type"))
                .pattern(requireNotBlank(pattern, "pattern"))
                .build();
        return this;
    }

    /**
     * Adds a variable of this run without saying whether it is secured, so Bitbucket's default applies, which is not
     * secured.
     *
     * @param key the key, compared with the other keys of this draft case-sensitively
     * @param value the value, which can be empty
     * @return this draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank or already set
     */
    public PipelineDraft variable(final String key, final String value) {
        return add(key, variablePayload(key, value).build());
    }

    /**
     * Adds a variable of this run.
     *
     * @param key the key, compared with the other keys of this draft case-sensitively
     * @param value the value, which can be empty
     * @param isSecured whether the value is hidden
     * @return this draft
     * @throws NullPointerException if {@code key} or {@code value} is {@code null}
     * @throws IllegalArgumentException if {@code key} is blank or already set
     */
    public PipelineDraft variable(final String key, final String value, final boolean isSecured) {
        return add(key, variablePayload(key, value).secured(isSecured).build());
    }

    /**
     * Starts the pipeline ({@code POST /repositories/{workspace}/{repo_slug}/pipelines}), with the variables in the
     * order they were added. Bitbucket refuses the call with HTTP 400 when the account or the repository is not enabled
     * for pipelines, when the revision has no YAML file, and for a request it finds invalid, so the call throws then.
     * Every call starts another pipeline.
     *
     * @return the new pipeline, of the repository the draft was made for
     * @throws IOException if the transport fails
     */
    public Pipeline send() throws IOException {
        final BitbucketCreatePipelineForRepositoryPayloadBuilder payload =
                BitbucketCreatePipelineForRepositoryPayloadBuilder.builder().target(target());
        if (!variables.isEmpty()) {
            payload.variables(List.copyOf(variables.values()));
        }
        return new Pipeline(
                repository,
                Internals.bitbucket(repository)
                        .pipelines()
                        .createPipelineForRepository(repository.workspace().slug(), repository.id(), payload.build()));
    }

    private PipelineDraft add(final String key, final BitbucketPipelineVariable variable) {
        if (variables.putIfAbsent(key, variable) != null) {
            throw new IllegalArgumentException("Variable " + key + " is set twice");
        }
        return this;
    }

    private BitbucketPipelineTarget target() {
        final BitbucketPipelineSelector chosen = selector;
        return switch (start) {
            case final BitbucketPipelineRefTarget target -> refTarget(target);
            case final BitbucketPipelineCommitTarget target
            when chosen != null ->
                BitbucketPipelineCommitTargetBuilder.builder(target)
                        .selector(chosen)
                        .build();
            case final BitbucketPipelinePullRequestTarget target
            when chosen != null ->
                BitbucketPipelinePullRequestTargetBuilder.builder(target)
                        .selector(chosen)
                        .build();
            default -> start;
        };
    }

    private BitbucketPipelineRefTarget refTarget(final BitbucketPipelineRefTarget target) {
        final BitbucketPipelineRefTargetBuilder builder = BitbucketPipelineRefTargetBuilder.builder(target);
        if (commit != null) {
            builder.commit(commit);
        }
        if (selector != null) {
            builder.selector(selector);
        }
        return builder.build();
    }

    private static BitbucketPipelineVariableBuilder variablePayload(final String key, final String value) {
        return BitbucketPipelineVariableBuilder.builder()
                .key(requireNotBlank(key, "key"))
                .value(requireNonNull(value, "value"));
    }
}
