package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAuthor;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAuthorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitComment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitCommentContentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketTag;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketTagBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.source.BitbucketTreeEntry;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.source.BitbucketTreeEntryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import org.jspecify.annotations.Nullable;

final class CodeFixtures {

    static final String WORKSPACE = "my-workspace";
    static final String SLUG = "my-repo";
    static final String HASH = "abcdef1234567";

    private CodeFixtures() {}

    static Repository repository(final Bitbucket bitbucket) {
        return BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    }

    static BitbucketAccount account(final String uuid) {
        return BitbucketAccountBuilder.builder().uuid(uuid).build();
    }

    static BitbucketAuthor author(final @Nullable String raw, final @Nullable BitbucketAccount user) {
        return BitbucketAuthorBuilder.builder().raw(raw).user(user).build();
    }

    static BitbucketCommit commit(final @Nullable String hash) {
        return BitbucketCommitBuilder.builder().hash(hash).build();
    }

    static BitbucketBranch branch(final @Nullable String name) {
        return BitbucketBranchBuilder.builder().name(name).build();
    }

    static BitbucketTag tag(final @Nullable String name) {
        return BitbucketTagBuilder.builder().name(name).build();
    }

    static BitbucketCommitComment comment(final @Nullable Long id) {
        return BitbucketCommitCommentBuilder.builder().id(id).build();
    }

    static BitbucketCommitComment comment(final long id, final String text) {
        return BitbucketCommitCommentBuilder.builder()
                .id(id)
                .content(
                        BitbucketCommitCommentContentBuilder.builder().raw(text).build())
                .build();
    }

    static BitbucketCommitStatus status(final String key) {
        return BitbucketCommitStatusBuilder.builder()
                .key(key)
                .state(BitbucketCommitStatusState.INPROGRESS)
                .build();
    }

    static BitbucketTreeEntry treeEntry(
            final String type, final @Nullable String path, final @Nullable BitbucketCommit commit) {
        return BitbucketTreeEntryBuilder.builder()
                .type(type)
                .path(path)
                .commit(commit)
                .build();
    }
}
