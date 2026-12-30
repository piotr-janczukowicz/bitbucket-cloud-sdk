package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Collection;
import org.jspecify.annotations.Nullable;

/**
 * Collects what a new {@link BranchRestriction} holds and sends it in one request. For the kinds
 * {@link BitbucketBranchRestrictionKind#PUSH} and {@link BitbucketBranchRestrictionKind#RESTRICT_MERGES}, no users and
 * no groups means that nobody may push or merge. Nothing is sent until {@link #send()}.
 */
public final class BranchRestrictionDraft {

    static {
        Internals.registerBranchRestrictionDraftFactory(BranchRestrictionDraft::new);
    }

    private final Repository repository;
    private final RestrictionFields fields = RestrictionFields.empty();

    BranchRestrictionDraft(
            final Repository repository,
            final BitbucketBranchRestrictionKind kind,
            final @Nullable String pattern,
            final @Nullable BitbucketBranchRestrictionBranchType branchType) {
        this.repository = requireNonNull(repository, "repository");
        fields.kind(kind);
        if (pattern == null) {
            fields.branchType(requireNonNull(branchType, "branchType"));
        } else {
            fields.pattern(pattern);
        }
    }

    /**
     * Sets the number the kind asks for, such as the number of approvals.
     *
     * @param value the value
     * @return this draft
     */
    public BranchRestrictionDraft value(final int value) {
        fields.value(value);
        return this;
    }

    /**
     * Sets the users the restriction exempts or allows, in place of those set before. Bitbucket finds a user only by
     * UUID here and drops an account id without an error, so an account id is refused.
     *
     * @param userIds the UUIDs of the users, with their curly braces; an empty collection names no user
     * @return this draft
     * @throws NullPointerException if {@code userIds} or one of them is {@code null}
     * @throws IllegalArgumentException if one of them is blank or is not in curly braces
     */
    public BranchRestrictionDraft users(final Collection<String> userIds) {
        fields.users(userIds);
        return this;
    }

    /**
     * Sets the groups the restriction exempts or allows, in place of those set before.
     *
     * @param groupSlugs the slugs of the groups; an empty collection names no group
     * @return this draft
     * @throws NullPointerException if {@code groupSlugs} or one of them is {@code null}
     * @throws IllegalArgumentException if one of them is blank
     */
    public BranchRestrictionDraft groups(final Collection<String> groupSlugs) {
        fields.groups(groupSlugs);
        return this;
    }

    /**
     * Sets the source branches that may push back to the restricted branch, in place of those set before.
     *
     * @param sourceBranches the names of the source branches
     * @return this draft
     * @throws NullPointerException if {@code sourceBranches} or one of them is {@code null}
     * @throws IllegalArgumentException if one of them is blank
     */
    public BranchRestrictionDraft sourceBranches(final Collection<String> sourceBranches) {
        fields.sourceBranches(sourceBranches);
        return this;
    }

    /**
     * Creates the restriction ({@code POST /repositories/{workspace}/{repo_slug}/branch-restrictions}). Bitbucket
     * refuses a request it finds invalid, such as one with an unknown user or group, or one that requires approvals
     * without a value, so the call throws then.
     *
     * @return the new restriction, of the repository the draft was made for
     * @throws IOException if the transport fails
     */
    public BranchRestriction send() throws IOException {
        return new BranchRestriction(
                repository,
                Internals.bitbucket(repository)
                        .branchRestrictions()
                        .createBranchRestrictionRule(
                                repository.workspace().slug(), repository.id(), fields.createPayload()));
    }
}
