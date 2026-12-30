package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReport;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotation;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import org.jspecify.annotations.Nullable;

final class ReportFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";
    static final String HASH = "abcdef1234567";

    private ReportFixtures() {}

    static Commit commit(final Bitbucket bitbucket) {
        return commit(repository(bitbucket), HASH);
    }

    static Repository repository(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    }

    static Commit commit(final Repository repository, final String hash) {
        return Internals.commitHandle(repository, hash);
    }

    static BitbucketReport report(final @Nullable String externalId, final @Nullable String uuid) {
        return BitbucketReportBuilder.builder()
                .externalId(externalId)
                .uuid(uuid)
                .build();
    }

    static BitbucketReportAnnotation annotation(final @Nullable String externalId, final @Nullable String uuid) {
        return BitbucketReportAnnotationBuilder.builder()
                .externalId(externalId)
                .uuid(uuid)
                .build();
    }
}
