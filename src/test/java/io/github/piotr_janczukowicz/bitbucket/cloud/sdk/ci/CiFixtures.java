package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineStateCompletedResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineCache;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineCacheBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineKnownHost;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineKnownHostBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSshPublicKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStep;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import org.jspecify.annotations.Nullable;

final class CiFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";
    static final String HASH = "abcdef1234567";
    static final String PIPELINE = "{p-1}";
    static final String STEP = "{s-1}";
    static final String SCHEDULE = "{c-1}";
    static final String HOST = "{h-1}";
    static final String CACHE = "{k-1}";

    private CiFixtures() {}

    static Repository repository(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    }

    static BitbucketCommit commit(final @Nullable String hash) {
        return BitbucketCommitBuilder.builder().hash(hash).build();
    }

    static BitbucketPipeline pipeline(final @Nullable String uuid) {
        return BitbucketPipelineBuilder.builder().uuid(uuid).build();
    }

    static BitbucketPipeline pipeline(final @Nullable BitbucketPipelineState state) {
        return BitbucketPipelineBuilder.builder().uuid(PIPELINE).state(state).build();
    }

    static BitbucketPipeline pipeline(final @Nullable BitbucketPipelineTarget target) {
        return BitbucketPipelineBuilder.builder().uuid(PIPELINE).target(target).build();
    }

    static BitbucketPipelineSchedule schedule(final @Nullable String uuid) {
        return BitbucketPipelineScheduleBuilder.builder().uuid(uuid).build();
    }

    static BitbucketPipelineKnownHost knownHost(final @Nullable String uuid) {
        return BitbucketPipelineKnownHostBuilder.builder().uuid(uuid).build();
    }

    static BitbucketPipelineKnownHost knownHost(final @Nullable String keyType, final @Nullable String key) {
        return BitbucketPipelineKnownHostBuilder.builder()
                .uuid(HOST)
                .hostname("example.com")
                .publicKey(BitbucketPipelineSshPublicKeyBuilder.builder()
                        .keyType(keyType)
                        .key(key)
                        .md5Fingerprint("aa:bb")
                        .sha256Fingerprint("SHA256:abc")
                        .build())
                .build();
    }

    static BitbucketPipelineCache cache(final @Nullable String uuid) {
        return BitbucketPipelineCacheBuilder.builder().uuid(uuid).build();
    }

    static BitbucketPipelineState completed(final @Nullable BitbucketPipelineStateCompletedResult result) {
        return BitbucketPipelineStateCompletedBuilder.builder().result(result).build();
    }

    static BitbucketPipelineStep step(final @Nullable String uuid) {
        return BitbucketPipelineStepBuilder.builder().uuid(uuid).build();
    }

    static BitbucketPipelineStep step(final @Nullable BitbucketPipelineStepState state) {
        return BitbucketPipelineStepBuilder.builder().uuid(STEP).state(state).build();
    }
}
