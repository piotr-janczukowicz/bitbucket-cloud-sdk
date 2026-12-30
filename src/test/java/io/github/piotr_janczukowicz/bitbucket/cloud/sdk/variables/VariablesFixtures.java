package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineVariableBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeploymentVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeploymentVariableBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Environment;
import org.jspecify.annotations.Nullable;

final class VariablesFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";
    static final String UUID = "{v-1}";

    private VariablesFixtures() {}

    static Environment environment(final Repository repository) {
        return new Environment(
                repository,
                BitbucketDeploymentEnvironmentBuilder.builder().uuid("{e-1}").build());
    }

    static BitbucketDeploymentVariable deploymentVariable(final @Nullable String uuid, final @Nullable String key) {
        return BitbucketDeploymentVariableBuilder.builder().uuid(uuid).key(key).build();
    }

    static BitbucketDeploymentVariable deploymentVariable(
            final @Nullable String value, final @Nullable Boolean isSecured) {
        return BitbucketDeploymentVariableBuilder.builder()
                .uuid(UUID)
                .key("TOKEN")
                .value(value)
                .secured(isSecured)
                .build();
    }

    static BitbucketPipelineVariable variable(final @Nullable String uuid, final @Nullable String key) {
        return BitbucketPipelineVariableBuilder.builder().uuid(uuid).key(key).build();
    }

    static BitbucketPipelineVariable variable(final @Nullable String value, final @Nullable Boolean isSecured) {
        return BitbucketPipelineVariableBuilder.builder()
                .uuid(UUID)
                .key("TOKEN")
                .value(value)
                .secured(isSecured)
                .build();
    }
}
