package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscription;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import java.util.List;
import org.jspecify.annotations.Nullable;

final class WebhooksFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";
    static final String ID = "{w-1}";
    static final String URL = "https://example.com/hook";

    private WebhooksFixtures() {}

    static Repository repository(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    }

    static Workspace workspace(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).workspace(WORKSPACE);
    }

    static BitbucketWebhookSubscription subscription(final @Nullable String uuid) {
        return BitbucketWebhookSubscriptionBuilder.builder().uuid(uuid).build();
    }

    static BitbucketWebhookSubscriptionBuilder held() {
        return BitbucketWebhookSubscriptionBuilder.builder()
                .uuid(ID)
                .url(URL)
                .description("CI")
                .active(true)
                .secretSet(true)
                .skipCertVerification(true)
                .events(List.of(
                        BitbucketWebhookSubscriptionEvent.ISSUE_CREATED, BitbucketWebhookSubscriptionEvent.REPO_PUSH));
    }
}
