package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static java.nio.charset.StandardCharsets.UTF_8;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippet;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import java.io.IOException;
import java.io.InputStream;
import org.jspecify.annotations.Nullable;

final class SnippetsFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String ID = "kypj";
    static final String SHA = "abc1234";

    private SnippetsFixtures() {}

    static Workspace workspace(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).workspace(WORKSPACE);
    }

    static BitbucketSnippet snippet(final @Nullable String id) {
        return BitbucketSnippetBuilder.builder().id(id).build();
    }

    static Snippet sdkSnippet(final Bitbucket bitbucket) {
        return new Snippet(workspace(bitbucket), snippet(ID));
    }

    static BitbucketSnippetComment comment(final @Nullable Long id) {
        return BitbucketSnippetCommentBuilder.builder().id(id).build();
    }

    static BitbucketSnippetCommit commit(final @Nullable String hash) {
        return BitbucketSnippetCommitBuilder.builder().hash(hash).build();
    }

    static BitbucketAccount account(final String uuid) {
        return BitbucketAccountBuilder.builder().type("user").uuid(uuid).build();
    }

    static BitbucketApiException failure(final int status) {
        return new BitbucketApiException(status, "refused", null, HttpHeaders.empty(), null, null);
    }

    static String text(final MultipartFormData form) throws IOException {
        try (InputStream body = form.body().openStream()) {
            return new String(body.readAllBytes(), UTF_8);
        }
    }
}
