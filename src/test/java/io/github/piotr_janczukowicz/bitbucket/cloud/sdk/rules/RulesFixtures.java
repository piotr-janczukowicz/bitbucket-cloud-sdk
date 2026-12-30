package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchMatchKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroup;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroupBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueueBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketMergeQueuePullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import java.util.List;
import org.jspecify.annotations.Nullable;

final class RulesFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";

    private RulesFixtures() {}

    static Repository repository(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    }

    static BitbucketBranchRestrictionBuilder restriction(final @Nullable Long id) {
        return BitbucketBranchRestrictionBuilder.builder()
                .id(id)
                .kind(BitbucketBranchRestrictionKind.PUSH)
                .branchMatchKind(BitbucketBranchRestrictionBranchMatchKind.GLOB)
                .pattern("main")
                .users(List.of())
                .groups(List.of());
    }

    static BitbucketAccount user(final @Nullable String uuid) {
        return BitbucketAccountBuilder.builder().uuid(uuid).build();
    }

    static BitbucketGroup group(final @Nullable String slug) {
        return BitbucketGroupBuilder.builder().slug(slug).build();
    }

    static BitbucketMergeQueueBuilder queue(final String uuid) {
        return BitbucketMergeQueueBuilder.builder().uuid(uuid).name("main").state("ACTIVE");
    }

    static BitbucketMergeQueuePullRequestBuilder queued(final @Nullable Long pullRequestId) {
        return BitbucketMergeQueuePullRequestBuilder.builder()
                .pullrequest(
                        BitbucketPullRequestBuilder.builder().id(pullRequestId).build());
    }
}
