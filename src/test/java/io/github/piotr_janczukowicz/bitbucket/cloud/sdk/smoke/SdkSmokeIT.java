package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.smoke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketAuthenticationProviders;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClients;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Branch;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.Merge;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestComment;
import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("smoke")
class SdkSmokeIT {

    private static final Duration MERGE_TIMEOUT = Duration.ofSeconds(60);
    private static final Duration MERGE_INTERVAL = Duration.ofSeconds(2);

    @Test
    void merge_shouldMergeTheReviewedChange_whenTheThreadIsResolved() throws Exception {
        final SmokeSettings settings = SmokeSettings.of(System.getenv());
        settings.requireConfigured();
        final String runId = "smoke-" + UUID.randomUUID().toString().substring(0, 8);
        final String destination = runId + "-destination";
        final String source = runId + "-source";
        try (BitbucketClient client = BitbucketClients.create(
                BitbucketAuthenticationProviders.apiToken(settings.email(), settings.token()),
                "bitbucket-cloud-sdk-smoke/1.0")) {
            final Repository repository =
                    BitbucketSdk.of(client).repository(settings.workspace(), settings.repository());
            try {
                final String head =
                        repository.commits().findFirst().orElseThrow().sha();
                repository.createBranch(destination, head);
                repository.createBranch(source, head);
                repository
                        .newCommit(source, "Add " + runId)
                        .writeFile(runId + ".txt", runId)
                        .send();
                final PullRequest opened = repository
                        .newPullRequest(runId, source)
                        .destination(destination)
                        .send();
                final PullRequestComment resolved = opened.comment(runId).resolve();

                final Merge merge = finished(opened.merge());

                final PullRequest merged = opened.refresh();
                assertSoftly(softly -> {
                    softly.assertThat(resolved.isResolved()).isTrue();
                    softly.assertThat(merge.isPending()).isFalse();
                    softly.assertThat(merge.pullRequest().map(PullRequest::id)).contains(opened.id());
                    softly.assertThat(merged.state()).contains(BitbucketPullRequestState.MERGED);
                });
            } finally {
                delete(repository, source);
                delete(repository, destination);
            }
            assertThat(repository.branches().map(Branch::name)).noneMatch(name -> name.startsWith(runId));
        }
    }

    private static Merge finished(final Merge accepted) throws IOException, InterruptedException {
        final long deadline = System.nanoTime() + MERGE_TIMEOUT.toNanos();
        Merge merge = accepted;
        while (merge.isPending() && System.nanoTime() < deadline) {
            Thread.sleep(MERGE_INTERVAL.toMillis());
            merge = merge.refresh();
        }
        return merge;
    }

    private static void delete(final Repository repository, final String name) throws IOException {
        final Optional<Branch> branch = repository.branch(name);
        if (branch.isPresent()) {
            branch.orElseThrow().delete();
        }
    }
}
