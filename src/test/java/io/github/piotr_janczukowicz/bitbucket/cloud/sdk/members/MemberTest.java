package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListUserPermissionsInWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceMembership;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceMembershipBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceMembershipPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class MemberTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = BitbucketSdk.of(bitbucket).workspace("my-workspace");

    @Test
    void members_shouldCarryThePermission_whenListed() throws IOException {
        final BitbucketWorkspaceMembership entry = membership("{u-1}")
                .permission(BitbucketWorkspaceMembershipPermission.OWNER)
                .build();
        when(bitbucket.workspaces().listUserPermissionsInWorkspace("my-workspace").stream())
                .thenReturn(Stream.of(entry));

        final List<Member> result = workspace.members().toList();

        assertSoftly(softly -> {
            softly.assertThat(result).hasSize(1);
            softly.assertThat(result.getFirst().workspace()).isSameAs(workspace);
            softly.assertThat(result.getFirst().user()).map(User::id).contains("{u-1}");
            softly.assertThat(result.getFirst().permission()).contains(BitbucketWorkspaceMembershipPermission.OWNER);
            softly.assertThat(result.getFirst().response()).isSameAs(entry);
        });
    }

    @Test
    void members_shouldLeaveOutAnEntry_whenItNamesNoUser() throws IOException {
        when(bitbucket.workspaces().listUserPermissionsInWorkspace("my-workspace").stream())
                .thenReturn(Stream.of(
                        membership(null).build(),
                        BitbucketWorkspaceMembershipBuilder.builder().build(),
                        membership("{u-1}").build()));

        final List<Member> result = workspace.members().toList();

        assertThat(result).extracting(member -> member.user().map(User::id)).containsExactly(Optional.of("{u-1}"));
    }

    @Test
    void members_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListUserPermissionsInWorkspaceFilter filter =
                BitbucketListUserPermissionsInWorkspaceFilter.empty();
        when(bitbucket.workspaces().listUserPermissionsInWorkspace("my-workspace", filter).stream())
                .thenReturn(
                        Stream.of(membership("{u-1}").build(), membership(null).build()));

        final List<Member> result = workspace.members(filter).toList();

        assertThat(result).hasSize(1);
    }

    @Test
    void members_shouldThrowNullPointerException_whenTheFilterIsNull() {
        final Throwable thrown = catchThrowable(() -> workspace.members(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }

    @Test
    void permission_shouldBeEmpty_whenTheMemberWasLookedUp() throws IOException {
        when(bitbucket.workspaces().getUserMembershipForWorkspace("my-workspace", "{u-1}"))
                .thenReturn(Optional.of(membership("{u-1}").build()));

        final Optional<Member> result = workspace.member("{u-1}");

        assertSoftly(softly -> {
            softly.assertThat(result).flatMap(Member::permission).isEmpty();
            softly.assertThat(result).flatMap(Member::user).map(User::id).contains("{u-1}");
        });
    }

    @Test
    void member_shouldReturnTheMember_whenBitbucketHasIt() throws IOException {
        when(bitbucket.workspaces().getUserMembershipForWorkspace("my-workspace", "123:abc"))
                .thenReturn(Optional.of(membership("123:abc").build()));

        final Optional<Member> result = workspace.member("123:abc");

        assertThat(result).flatMap(Member::user).map(User::id).contains("123:abc");
    }

    @Test
    void member_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.workspaces().getUserMembershipForWorkspace("my-workspace", "{u-1}"))
                .thenReturn(Optional.empty());

        final Optional<Member> result = workspace.member("{u-1}");

        assertThat(result).isEmpty();
    }

    @Test
    void member_shouldThrowIllegalArgumentException_whenTheIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> workspace.member(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refresh_shouldGiveNoPermission_whenTheAnswerHasNone() throws IOException {
        final Member sut = new Member(
                workspace,
                membership("{u-1}")
                        .permission(BitbucketWorkspaceMembershipPermission.OWNER)
                        .build());
        when(bitbucket.workspaces().getUserMembershipForWorkspace("my-workspace", "{u-1}"))
                .thenReturn(Optional.of(membership("{u-1}").build()));

        final Member result = sut.refresh();

        assertThat(result.permission()).isEmpty();
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheMemberHasNoUser() {
        final Member sut = new Member(
                workspace, BitbucketWorkspaceMembershipBuilder.builder().build());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheMemberIsGone() throws IOException {
        final Member sut = new Member(workspace, membership("{u-1}").build());
        when(bitbucket.workspaces().getUserMembershipForWorkspace("my-workspace", "{u-1}"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("{u-1}");
    }

    @Test
    void myMembership_shouldStillGiveThePermission_whenTheAnswerNamesNoUser() throws IOException {
        when(bitbucket.workspaces().getUserPermissionOnWorkspace("my-workspace"))
                .thenReturn(Optional.of(BitbucketWorkspaceMembershipBuilder.builder()
                        .permission(BitbucketWorkspaceMembershipPermission.MEMBER)
                        .build()));

        final Optional<Member> result = workspace.myMembership();

        assertSoftly(softly -> {
            softly.assertThat(result).flatMap(Member::user).isEmpty();
            softly.assertThat(result)
                    .flatMap(Member::permission)
                    .contains(BitbucketWorkspaceMembershipPermission.MEMBER);
        });
    }

    @Test
    void myMembership_shouldUseTheWorkspaceOfTheOwner_whenCalled() throws IOException {
        when(bitbucket.workspaces().getUserPermissionOnWorkspace("my-workspace"))
                .thenReturn(Optional.of(membership("{u-1}").build()));

        final Optional<Member> result = workspace.myMembership();

        assertThat(result).map(Member::workspace).containsSame(workspace);
    }

    @Test
    void myMembership_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.workspaces().getUserPermissionOnWorkspace("my-workspace"))
                .thenReturn(Optional.empty());

        final Optional<Member> result = workspace.myMembership();

        assertThat(result).isEmpty();
    }

    private static BitbucketWorkspaceMembershipBuilder membership(final String uuid) {
        return BitbucketWorkspaceMembershipBuilder.builder()
                .user(BitbucketAccountBuilder.builder().uuid(uuid).build());
    }
}
