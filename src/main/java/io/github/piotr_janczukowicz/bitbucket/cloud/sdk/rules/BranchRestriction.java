package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestriction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroup;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * A branch restriction of a {@link Repository}, identified by its number. It matches branches by a pattern or by their
 * type in the branching model. The object is immutable, and {@link #response()} gives Bitbucket's complete response for
 * every field the accessors here do not cover.
 */
public final class BranchRestriction {

    private final Repository repository;
    private final long id;
    private final BitbucketBranchRestriction response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param repository the repository the restriction belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has no id
     */
    public BranchRestriction(final Repository repository, final BitbucketBranchRestriction response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.repository = requireNonNull(repository, "repository");
        this.response = response;
    }

    /**
     * Returns the repository the restriction belongs to.
     *
     * @return the repository
     */
    public Repository repository() {
        return repository;
    }

    /**
     * Returns the number of the restriction.
     *
     * @return the id
     */
    public long id() {
        return id;
    }

    /**
     * Returns what is restricted or required.
     *
     * @return the kind, or empty when Bitbucket gives none
     */
    public Optional<BitbucketBranchRestrictionKind> kind() {
        return Optional.ofNullable(response.kind());
    }

    /**
     * Returns the pattern the branches are matched by.
     *
     * @return the pattern, or empty when Bitbucket gives none or an empty one, as for a restriction of a branch type
     */
    public Optional<String> pattern() {
        return Optional.ofNullable(response.pattern()).filter(pattern -> !pattern.isBlank());
    }

    /**
     * Returns the type in the branching model that the branches are matched by.
     *
     * @return the branch type, or empty when Bitbucket gives none
     */
    public Optional<BitbucketBranchRestrictionBranchType> branchType() {
        return Optional.ofNullable(response.branchType());
    }

    /**
     * Returns the number the kind asks for, such as the number of approvals.
     *
     * @return the value, or empty when Bitbucket gives none
     */
    public OptionalInt value() {
        final Integer value = response.value();
        return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }

    /**
     * Returns the users the restriction exempts or allows. The users are handles; call {@link User#find()} to load one.
     * An entry without an id is left out.
     *
     * @return the users, empty when Bitbucket gives none
     */
    public List<User> users() {
        return Handles.users(Internals.sdk(repository), response.users());
    }

    /**
     * Returns the groups the restriction exempts or allows.
     *
     * @return the groups, empty when Bitbucket gives none
     */
    public List<BitbucketGroup> groups() {
        return Optional.ofNullable(response.groups()).orElseGet(List::of);
    }

    /**
     * Returns the source branches that may push back to the restricted branch.
     *
     * @return the names of the source branches, empty when Bitbucket gives none
     */
    public List<String> sourceBranches() {
        return Optional.ofNullable(response.pipelinesSourceBranches()).orElseGet(List::of);
    }

    /**
     * Starts a change of the restriction. Nothing is sent until {@link BranchRestrictionUpdate#send()}.
     *
     * @return the update
     */
    public BranchRestrictionUpdate update() {
        return new BranchRestrictionUpdate(this);
    }

    /**
     * Deletes the restriction ({@code DELETE /repositories/{workspace}/{repo_slug}/branch-restrictions/{id}}).
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        restrictions().deleteBranchRestrictionRule(repository.workspace().slug(), repository.id(), String.valueOf(id));
    }

    /**
     * Loads the restriction again ({@code GET /repositories/{workspace}/{repo_slug}/branch-restrictions/{id}}). This
     * object is not changed.
     *
     * @return the restriction as Bitbucket holds it now
     * @throws IllegalStateException if the restriction is gone
     * @throws IOException if the transport fails
     */
    public BranchRestriction refresh() throws IOException {
        return requirePresent(repository.branchRestriction(id), "Branch restriction " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketBranchRestriction response() {
        return response;
    }

    private BitbucketBranchRestrictionsApi restrictions() {
        return Internals.bitbucket(repository).branchRestrictions();
    }

    private static long idOf(final BitbucketBranchRestriction response) {
        final Long id = response.id();
        if (id == null) {
            throw new IllegalArgumentException("response has no id");
        }
        return id;
    }
}
