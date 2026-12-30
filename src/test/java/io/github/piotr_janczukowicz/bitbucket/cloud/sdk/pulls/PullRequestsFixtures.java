package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTask;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTaskBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTaskContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestCommentTaskState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

final class PullRequestsFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";
    static final long ID = 7L;
    static final Instant CREATED = Instant.parse("2020-01-01T00:00:00Z");
    static final Instant UPDATED = Instant.parse("2020-01-02T00:00:00Z");

    private PullRequestsFixtures() {}

    static Repository repository(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    }

    static BitbucketPullRequest response() {
        return BitbucketPullRequestBuilder.builder().id(ID).build();
    }

    static BitbucketPullRequest responseWithoutId() {
        return BitbucketPullRequestBuilder.builder().build();
    }

    static BitbucketPullRequestComment comment(final @Nullable Long id) {
        return BitbucketPullRequestCommentBuilder.builder().id(id).build();
    }

    static BitbucketPullRequestCommentTask task(final @Nullable Long id) {
        return taskBuilder(id).build();
    }

    static BitbucketPullRequestCommentTaskBuilder taskBuilder(final @Nullable Long id) {
        return BitbucketPullRequestCommentTaskBuilder.builder()
                .id(id)
                .createdOn(CREATED)
                .updatedOn(UPDATED)
                .state(BitbucketPullRequestCommentTaskState.UNRESOLVED)
                .content(BitbucketPullRequestCommentTaskContentBuilder.builder().build());
    }
}
