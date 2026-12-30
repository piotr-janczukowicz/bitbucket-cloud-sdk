package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceMembership;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceMembershipPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/**
 * A member of a workspace. The object is immutable: it keeps the state of the moment it was loaded, so call
 * {@link #refresh()} to load the member again. {@link #response()} gives Bitbucket's complete response for every field
 * the accessors here do not cover.
 */
public final class Member {

    private final Workspace workspace;
    private final @Nullable User user;
    private final BitbucketWorkspaceMembership response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param workspace the workspace of the membership
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     */
    public Member(final Workspace workspace, final BitbucketWorkspaceMembership response) {
        this.user = Handles.user(
                        Internals.sdk(requireNonNull(workspace, "workspace")),
                        requireNonNull(response, "response").user())
                .orElse(null);
        this.workspace = workspace;
        this.response = response;
    }

    /**
     * Returns the workspace of the membership.
     *
     * @return the workspace
     */
    public Workspace workspace() {
        return workspace;
    }

    /**
     * Returns the user who is the member, as a handle; call {@link User#find()} to load it.
     *
     * @return the user, or empty when Bitbucket names none
     */
    public Optional<User> user() {
        return Optional.ofNullable(user);
    }

    /**
     * Returns the permission the member has on the workspace. The members of {@link Workspace#members()} and
     * {@link Workspace#myMembership()} carry it. A member of {@link Workspace#member(String)}, and so of
     * {@link #refresh()}, does not, because Bitbucket's answer to that call has none.
     *
     * @return the permission, or empty when Bitbucket gives none
     */
    public Optional<BitbucketWorkspaceMembershipPermission> permission() {
        return Optional.ofNullable(response.permission());
    }

    /**
     * Loads the member again ({@code GET /workspaces/{workspace}/members/{member}}). This object is not changed. The
     * result has no {@link #permission()}, because Bitbucket's answer to this call has none.
     *
     * @return the member as Bitbucket holds it now
     * @throws IllegalStateException if the member names no user, or is gone
     * @throws IOException if the transport fails
     */
    public Member refresh() throws IOException {
        final User held = user;
        if (held == null) {
            throw new IllegalStateException("The member of workspace " + workspace.slug() + " names no user");
        }
        return requirePresent(workspace.member(held.id()), "Member " + held.id());
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketWorkspaceMembership response() {
        return response;
    }
}
