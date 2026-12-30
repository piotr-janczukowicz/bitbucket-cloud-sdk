package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketUpdateBranchRestrictionRulePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.UpdateState;
import java.io.IOException;
import java.util.Collection;

/**
 * Collects changes to a {@link BranchRestriction} and sends them in one request. Bitbucket empties the users of an
 * update that leaves them out, which locks everybody out of a restriction on pushes. The request therefore also carries
 * the kind, the pattern or the branch type, the value, the users, the groups and the source branches that the
 * restriction this update was made from holds, unless others are set here. Nothing is sent until {@link #send()}.
 *
 * <p>With {@link BitbucketBranchRestrictionKind#PUSH} nobody may push, and with
 * {@link BitbucketBranchRestrictionKind#RESTRICT_MERGES} nobody may merge, when no users and no groups are named. For
 * these kinds, {@link #send()} refuses a list that the restriction does not carry and that is not set here.
 */
public final class BranchRestrictionUpdate {

    private final BranchRestriction restriction;
    private final RestrictionFields fields = RestrictionFields.empty();
    private final UpdateState changes = new UpdateState();

    BranchRestrictionUpdate(final BranchRestriction restriction) {
        this.restriction = requireNonNull(restriction, "restriction");
    }

    /**
     * Matches the branches by a pattern, in place of the pattern or the branch type the restriction has.
     *
     * @param pattern the pattern
     * @return this update
     * @throws NullPointerException if {@code pattern} is {@code null}
     * @throws IllegalArgumentException if {@code pattern} is blank
     */
    public BranchRestrictionUpdate pattern(final String pattern) {
        fields.pattern(pattern);
        return changed();
    }

    /**
     * Matches the branches by their type in the branching model, in place of the pattern or the branch type the
     * restriction has.
     *
     * @param branchType the branch type
     * @return this update
     * @throws NullPointerException if {@code branchType} is {@code null}
     * @throws IllegalArgumentException if {@code branchType} is
     *     {@link BitbucketBranchRestrictionBranchType#UNRECOGNIZED}
     */
    public BranchRestrictionUpdate branchType(final BitbucketBranchRestrictionBranchType branchType) {
        fields.branchType(branchType);
        return changed();
    }

    /**
     * Sets the number the kind asks for, such as the number of approvals.
     *
     * @param value the value
     * @return this update
     */
    public BranchRestrictionUpdate value(final int value) {
        fields.value(value);
        return changed();
    }

    /**
     * Sets the users the restriction exempts or allows, in place of those set before. Bitbucket finds a user only by
     * UUID here and drops an account id without an error, so an account id is refused.
     *
     * @param userIds the UUIDs of the users, with their curly braces; an empty collection names no user
     * @return this update
     * @throws NullPointerException if {@code userIds} or one of them is {@code null}
     * @throws IllegalArgumentException if one of them is blank or is not in curly braces
     */
    public BranchRestrictionUpdate users(final Collection<String> userIds) {
        fields.users(userIds);
        return changed();
    }

    /**
     * Sets the groups the restriction exempts or allows, in place of those set before.
     *
     * @param groupSlugs the slugs of the groups; an empty collection names no group
     * @return this update
     * @throws NullPointerException if {@code groupSlugs} or one of them is {@code null}
     * @throws IllegalArgumentException if one of them is blank
     */
    public BranchRestrictionUpdate groups(final Collection<String> groupSlugs) {
        fields.groups(groupSlugs);
        return changed();
    }

    /**
     * Sets the source branches that may push back to the restricted branch, in place of those set before.
     *
     * @param sourceBranches the names of the source branches
     * @return this update
     * @throws NullPointerException if {@code sourceBranches} or one of them is {@code null}
     * @throws IllegalArgumentException if one of them is blank
     */
    public BranchRestrictionUpdate sourceBranches(final Collection<String> sourceBranches) {
        fields.sourceBranches(sourceBranches);
        return changed();
    }

    /**
     * Sends the changes ({@code PUT /repositories/{workspace}/{repo_slug}/branch-restrictions/{id}}). The restriction
     * this update was made from is not changed. What it holds replaces newer values that another client has set since,
     * when they were not set here. Bitbucket refuses a request it finds invalid, such as one with an unknown user or
     * group, so the call throws then.
     *
     * @return the restriction as Bitbucket returned it after the update
     * @throws IllegalStateException if nothing was set, or if a value the restriction holds cannot be sent and is not
     *     replaced: a kind, a match or a branch type the client does not know, a user without a UUID, a group without a
     *     slug, or, for the kinds that restrict pushes and merges, users or groups that it does not carry
     * @throws IOException if the transport fails
     */
    public BranchRestriction send() throws IOException {
        changes.requireChange();
        final Repository repository = restriction.repository();
        final BitbucketUpdateBranchRestrictionRulePayload payload =
                fields.over(restriction.response()).updatePayload();
        return new BranchRestriction(
                repository,
                Internals.bitbucket(repository)
                        .branchRestrictions()
                        .updateBranchRestrictionRule(
                                repository.workspace().slug(),
                                repository.id(),
                                String.valueOf(restriction.id()),
                                payload));
    }

    private BranchRestrictionUpdate changed() {
        changes.mark();
        return this;
    }
}
