package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDefaultReviewerAndType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroup;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUser;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Turns the user, repository and commit summaries of Bitbucket's responses into handles of the SDK. No request is made:
 * a handle holds what the summary names it by, and loads the rest when asked. A summary that lacks what a handle needs
 * is left out.
 */
public final class Handles {

    private static final int COMMIT_SEGMENTS = 5;

    private Handles() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Returns the id that names a user: the UUID, or the account id when there is no UUID.
     *
     * @param uuid the UUID, or {@code null} when Bitbucket sent none
     * @param accountId the account id, or {@code null} when Bitbucket sent none
     * @return the id, or empty when both are {@code null} or blank
     */
    public static Optional<String> userId(final @Nullable String uuid, final @Nullable String accountId) {
        return Stream.of(uuid, accountId)
                .filter(Objects::nonNull)
                .filter(id -> !id.isBlank())
                .findFirst();
    }

    /**
     * Returns the workspace slug of a repository's full name.
     *
     * @param fullName the full name, or {@code null} when Bitbucket sent none
     * @return the part before the slash, or empty when the full name is not two non-blank parts around one slash
     */
    public static Optional<String> workspaceSlug(final @Nullable String fullName) {
        return fullNamePart(fullName, 0);
    }

    /**
     * Returns the repository slug of a repository's full name.
     *
     * @param fullName the full name, or {@code null} when Bitbucket sent none
     * @return the part after the slash, or empty when the full name is not two non-blank parts around one slash
     */
    public static Optional<String> repositorySlug(final @Nullable String fullName) {
        return fullNamePart(fullName, 1);
    }

    /**
     * Returns a handle of the repository a summary names, addressed by its UUID, or by the slug of its full name when
     * there is no UUID.
     *
     * @param sdk the SDK the handle calls through
     * @param summary the summary, or {@code null} when Bitbucket sent none
     * @return the handle, or empty when the summary is {@code null} or lacks a full name
     */
    public static Optional<Repository> repository(final BitbucketSdk sdk, final @Nullable BitbucketRepository summary) {
        return summary == null
                ? Optional.empty()
                : workspaceSlug(summary.fullName())
                        .flatMap(workspace -> uuid(summary)
                                .or(() -> repositorySlug(summary.fullName()))
                                .map(id -> sdk.repository(workspace, id)));
    }

    /**
     * Returns the repository a summary in one of a repository's lists names. The lists can hold objects of another
     * repository, such as a fork. A summary with only a UUID gives a handle in the workspace of the listing repository.
     *
     * @param listing the repository whose list holds the summary
     * @param summary the summary, or {@code null} when Bitbucket sent none
     * @return {@code listing} itself when the summary names it or names no repository, otherwise a handle of the
     *     repository it names
     */
    public static Repository repositoryOr(final Repository listing, final @Nullable BitbucketRepository summary) {
        if (summary == null) {
            return listing;
        }
        final Optional<Repository> named = repository(Internals.sdk(listing), summary)
                .or(() -> uuid(summary).map(listing.workspace()::repository));
        return named.filter(repository -> !isNamedBy(listing, repository, summary))
                .orElse(listing);
    }

    /**
     * Returns a handle of the user an account names.
     *
     * @param sdk the SDK the handle calls through
     * @param summary the account, or {@code null} when Bitbucket sent none
     * @return the handle, or empty when the account is {@code null} or has no id
     */
    public static Optional<User> user(final BitbucketSdk sdk, final @Nullable BitbucketAccount summary) {
        return summary == null
                ? Optional.empty()
                : userId(summary.uuid(), summary.accountId())
                        .map(id -> Internals.userHandle(sdk, id, summary.displayName(), summary.nickname()));
    }

    /**
     * Returns a handle of the user a summary names.
     *
     * @param sdk the SDK the handle calls through
     * @param summary the summary, or {@code null} when Bitbucket sent none
     * @return the handle, or empty when the summary is {@code null} or has no id
     */
    public static Optional<User> user(final BitbucketSdk sdk, final @Nullable BitbucketUser summary) {
        return summary == null
                ? Optional.empty()
                : userId(summary.uuid(), summary.accountId())
                        .map(id -> Internals.userHandle(sdk, id, summary.displayName(), summary.nickname()));
    }

    /**
     * Returns handles of the users a list of accounts names, in order.
     *
     * @param sdk the SDK the handles call through
     * @param summaries the accounts, or {@code null} when Bitbucket sent none
     * @return an unmodifiable list without the accounts {@link #user(BitbucketSdk, BitbucketAccount)} leaves out
     */
    public static List<User> users(final BitbucketSdk sdk, final @Nullable List<BitbucketAccount> summaries) {
        return summaries == null ? List.of() : users(sdk, summaries.stream()).toList();
    }

    /**
     * Returns handles of the users a stream of accounts names, in order. The stream is lazy.
     *
     * @param sdk the SDK the handles call through
     * @param summaries the accounts
     * @return the handles, without the accounts {@link #user(BitbucketSdk, BitbucketAccount)} leaves out
     */
    public static Stream<User> users(final BitbucketSdk sdk, final Stream<BitbucketAccount> summaries) {
        return summaries.flatMap(summary -> user(sdk, summary).stream());
    }

    /**
     * Returns handles of the users a stream of default reviewers names, in order. The stream is lazy.
     *
     * @param sdk the SDK the handles call through
     * @param reviewers the default reviewers
     * @return the handles, without the reviewers whose user {@link #user(BitbucketSdk, BitbucketUser)} leaves out
     */
    public static Stream<User> reviewers(
            final BitbucketSdk sdk, final Stream<BitbucketDefaultReviewerAndType> reviewers) {
        return reviewers.flatMap(reviewer -> user(sdk, reviewer.user()).stream());
    }

    /**
     * Returns the slug of a group.
     *
     * @param group the group, or {@code null} when Bitbucket sent none
     * @return the slug, or empty when the group is {@code null} or its slug is {@code null} or blank
     */
    public static Optional<String> groupSlug(final @Nullable BitbucketGroup group) {
        return Optional.ofNullable(group).map(BitbucketGroup::slug).filter(slug -> !slug.isBlank());
    }

    /**
     * Returns the identity of a record that has an id its creator chose and a UUID.
     *
     * @param externalId the id the creator chose, or {@code null} when Bitbucket sent none
     * @param uuid the UUID, or {@code null} when Bitbucket sent none
     * @return the external id, or else the UUID, or empty when both are {@code null} or blank
     */
    public static Optional<String> externalIdOrUuid(final @Nullable String externalId, final @Nullable String uuid) {
        return Stream.of(externalId, uuid)
                .filter(Objects::nonNull)
                .filter(id -> !id.isBlank())
                .findFirst();
    }

    /**
     * Returns a handle of the commit a summary names.
     *
     * @param repository the repository of the commit
     * @param summary the summary, or {@code null} when Bitbucket sent none
     * @return the handle, or empty when the summary is {@code null} or has no hash
     */
    public static Optional<Commit> commit(final Repository repository, final @Nullable BitbucketCommit summary) {
        return Optional.ofNullable(summary)
                .map(BitbucketCommit::hash)
                .map(hash -> Internals.commitHandle(repository, hash));
    }

    /**
     * Returns a handle of the commit an API address names. The address, not the caller, says which repository the
     * commit is in, because a commit of a pull request can be in a fork.
     *
     * @param sdk the SDK the handle calls through
     * @param address an address that ends in {@code /repositories/{workspace}/{repo_slug}/commit/{commit}}, or
     *     {@code null} when Bitbucket sent none
     * @return the handle, or empty when the address is {@code null} or names no commit
     */
    public static Optional<Commit> commitAt(final BitbucketSdk sdk, final @Nullable String address) {
        final List<String> segments = address == null ? List.of() : ApiAddresses.segments(address);
        return segments.size() == COMMIT_SEGMENTS && "commit".equals(segments.get(3))
                ? Optional.of(Internals.commitHandle(sdk.repository(segments.get(1), segments.get(2)), segments.get(4)))
                : Optional.empty();
    }

    private static Optional<String> uuid(final BitbucketRepository summary) {
        return Optional.ofNullable(summary.uuid()).filter(uuid -> !uuid.isBlank());
    }

    private static boolean isNamedBy(
            final Repository listing, final Repository named, final BitbucketRepository summary) {
        return listing.workspace().slug().equals(named.workspace().slug())
                && (listing.id().equals(named.id())
                        || repositorySlug(summary.fullName())
                                .filter(listing.id()::equals)
                                .isPresent());
    }

    private static Optional<String> fullNamePart(final @Nullable String fullName, final int index) {
        if (fullName == null) {
            return Optional.empty();
        }
        final String[] parts = fullName.split("/", -1);
        return parts.length == 2 && !parts[0].isBlank() && !parts[1].isBlank()
                ? Optional.of(parts[index])
                : Optional.empty();
    }
}
