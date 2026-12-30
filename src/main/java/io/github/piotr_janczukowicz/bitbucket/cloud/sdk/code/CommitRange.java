package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketCommitsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketGetDiffBetweenCommitsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketListDiffStatsBetweenCommitsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDiffStat;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketFileConflict;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Two refs of a {@link Repository} to compare: the source, whose changes are shown, and the destination they are
 * compared with. Each is a branch name, a tag name or a commit hash. The object is immutable and holds no response.
 *
 * <p>{@link Repository#compare(String, String)} takes the destination first, in the order of {@code git diff}: the
 * changes of the branch {@code feature} against {@code main} are {@code compare("main", "feature")}, which git writes
 * as {@code git diff main...feature}.
 */
public final class CommitRange {

    private static final String FILTER = "filter";

    static {
        Internals.registerCommitRangeFactory(CommitRange::new);
    }

    private final Repository repository;
    private final String source;
    private final String destination;

    CommitRange(final Repository repository, final String source, final String destination) {
        this.repository = requireNonNull(repository, "repository");
        this.source = requireNotBlank(source, "source");
        this.destination = requireNotBlank(destination, "destination");
    }

    /**
     * Returns the repository of the refs.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the ref whose changes are shown.
     *
     * @return the source
     */
    public String source() {
        return source;
    }

    /**
     * Returns the ref the source is compared with.
     *
     * @return the destination
     */
    public String destination() {
        return destination;
    }

    /**
     * Returns the changes of the source since its merge base with the destination ({@code GET
     * /repositories/{workspace}/{repo_slug}/diff/{spec}}). Bitbucket gives up on a diff that takes too long to make, so
     * the call throws then.
     *
     * @return the diff as text
     * @throws IOException if the transport fails
     */
    public String diff() throws IOException {
        return commits().getDiffBetweenCommits(workspace(), repository.id(), spec());
    }

    /**
     * Returns the diff of the range as a filter asks for it ({@code GET
     * /repositories/{workspace}/{repo_slug}/diff/{spec}}). A filter with {@code topic(false)} compares the two refs
     * themselves instead of the source with the merge base. Bitbucket gives up on a diff that takes too long to make,
     * so the call throws then.
     *
     * @param filter the paths, the context and the kind of comparison
     * @return the diff as text
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the transport fails
     */
    public String diff(final BitbucketGetDiffBetweenCommitsFilter filter) throws IOException {
        return commits().getDiffBetweenCommits(workspace(), repository.id(), spec(), requireNonNull(filter, FILTER));
    }

    /**
     * Returns the commits of the source that the destination does not have as a series of patches, each with its author
     * and message ({@code GET /repositories/{workspace}/{repo_slug}/patch/{spec}}). Bitbucket gives up on a patch that
     * takes too long to make, so the call throws then.
     *
     * @return the patches as text
     * @throws IOException if the transport fails
     */
    public String patch() throws IOException {
        return commits().getPatchBetweenCommits(workspace(), repository.id(), spec());
    }

    /**
     * Lists the changed files with the number of lines added and removed, in Bitbucket's default comparison of the two
     * refs ({@code GET /repositories/{workspace}/{repo_slug}/diffstat/{spec}}). Bitbucket gives up on a comparison that
     * takes too long to make, so the call throws then. The stream is lazy and can be used once.
     *
     * @return one entry for each changed file
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketDiffStat> diffStat() throws IOException {
        return commits().listDiffStatsBetweenCommits(workspace(), repository.id(), spec()).stream();
    }

    /**
     * Lists the changed files as a filter asks for them ({@code GET
     * /repositories/{workspace}/{repo_slug}/diffstat/{spec}}). The filter's {@code topic} chooses whether the source is
     * compared with the merge base or with the destination itself. Bitbucket gives up on a comparison that takes too
     * long to make, so the call throws then. The stream is lazy and can be used once.
     *
     * @param filter the paths and the kind of comparison
     * @return one entry for each changed file
     * @throws NullPointerException if {@code filter} is {@code null}
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketDiffStat> diffStat(final BitbucketListDiffStatsBetweenCommitsFilter filter)
            throws IOException {
        return commits()
                .listDiffStatsBetweenCommits(workspace(), repository.id(), spec(), requireNonNull(filter, FILTER))
                .stream();
    }

    /**
     * Lists the files that conflict between the two refs ({@code GET
     * /repositories/{workspace}/{repo_slug}/file-conflicts/{spec}}). A ref that does not exist makes the call throw.
     * The stream is lazy and can be used once.
     *
     * @return the conflicts
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<BitbucketFileConflict> conflicts() throws IOException {
        return commits().listFileConflictsBetweenCommits(workspace(), repository.id(), spec()).stream();
    }

    /**
     * Loads the best common ancestor of the two refs ({@code GET
     * /repositories/{workspace}/{repo_slug}/merge-base/{revspec}}). Bitbucket refuses a user without access to the
     * repository, so the call throws then.
     *
     * @return the commit, or empty when Bitbucket answers HTTP 404, as it does for a ref that does not exist, or names
     *     no hash
     * @throws IOException if the transport fails
     */
    public Optional<Commit> mergeBase() throws IOException {
        return commits()
                .getMergeBaseOfCommits(workspace(), repository.id(), spec())
                .filter(found -> found.hash() != null)
                .map(found -> new Commit(repository, found));
    }

    private String spec() {
        return source + ".." + destination;
    }

    private String workspace() {
        return repository.workspace().slug();
    }

    private BitbucketCommitsApi commits() {
        return Internals.bitbucket(repository).commits();
    }
}
