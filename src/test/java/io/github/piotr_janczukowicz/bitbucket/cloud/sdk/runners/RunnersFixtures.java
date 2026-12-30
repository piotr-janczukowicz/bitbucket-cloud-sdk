package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunner;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerOauthClientBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerStateBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerStateStatus;
import java.util.List;
import org.jspecify.annotations.Nullable;

final class RunnersFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";
    static final String UUID = "{r-1}";
    static final String SECRET = "oauth-secret-text";

    private RunnersFixtures() {}

    static BitbucketPipelineRunner runner(final @Nullable String uuid) {
        return BitbucketPipelineRunnerBuilder.builder().uuid(uuid).build();
    }

    static BitbucketPipelineRunner runner(final @Nullable String name, final @Nullable List<String> labels) {
        return BitbucketPipelineRunnerBuilder.builder()
                .uuid(UUID)
                .name(name)
                .labels(labels)
                .build();
    }

    static BitbucketPipelineRunner runner(final @Nullable BitbucketPipelineRunnerStateStatus status) {
        return BitbucketPipelineRunnerBuilder.builder()
                .uuid(UUID)
                .state(BitbucketPipelineRunnerStateBuilder.builder()
                        .status(status)
                        .build())
                .build();
    }

    static BitbucketPipelineRunner created(final @Nullable String uuid) {
        return BitbucketPipelineRunnerBuilder.builder()
                .uuid(uuid)
                .name("linux-1")
                .labels(List.of("self.hosted", "linux"))
                .oauthClient(BitbucketPipelineRunnerOauthClientBuilder.builder()
                        .id("client-id")
                        .secret(SECRET)
                        .build())
                .build();
    }
}
