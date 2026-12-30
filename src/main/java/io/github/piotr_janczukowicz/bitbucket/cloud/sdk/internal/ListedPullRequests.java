package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpoint;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.util.IoUtils;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/** Loads the pull requests that Bitbucket's lists name, because the lists leave out the reviewers and participants. */
public final class ListedPullRequests {

    private ListedPullRequests() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Loads each listed pull request with one request as the stream reaches it. An entry is left out when it has no id,
     * when {@code owner} finds no repository for it, or when Bitbucket no longer has it. A transport failure is an
     * {@link java.io.UncheckedIOException}.
     *
     * @param listed the entries of the list
     * @param owner finds the repository to load an entry from by the summary of its destination repository, which is
     *     {@code null} when Bitbucket sent none
     * @return the loaded pull requests
     */
    public static Stream<PullRequest> load(
            final Stream<BitbucketPullRequest> listed,
            final Function<@Nullable BitbucketRepository, Optional<Repository>> owner) {
        return listed.flatMap(entry -> load(entry, owner).stream());
    }

    private static Optional<PullRequest> load(
            final BitbucketPullRequest entry,
            final Function<@Nullable BitbucketRepository, Optional<Repository>> owner) {
        final Long id = entry.id();
        if (id == null) {
            return Optional.empty();
        }
        final BitbucketPullRequestEndpoint destination = entry.destination();
        return owner.apply(destination == null ? null : destination.repository())
                .flatMap(repository -> IoUtils.uncheckedIo(() -> repository.pullRequest(id)));
    }
}
