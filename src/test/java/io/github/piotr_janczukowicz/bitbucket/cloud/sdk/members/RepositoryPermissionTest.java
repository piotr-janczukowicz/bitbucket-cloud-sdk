package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUserBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketListRepositoryPermissionsInWorkspaceForUserFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListAllRepositoryPermissionsForWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListRepositoryPermissionsForWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class RepositoryPermissionTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = BitbucketSdk.of(bitbucket).workspace("my-workspace");

    @Test
    void repository_shouldBeAHandle_whenThePermissionNamesOne() {
        final BitbucketRepositoryPermission response = entry().repository(BitbucketRepositoryBuilder.builder()
                        .fullName("my-workspace/my-repo")
                        .uuid("{r-1}")
                        .build())
                .user(BitbucketUserBuilder.builder().uuid("{u-1}").build())
                .permission(BitbucketRepositoryPermissionLevel.ADMIN)
                .build();

        final RepositoryPermission sut = new RepositoryPermission(workspace, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.workspace()).isSameAs(workspace);
            softly.assertThat(sut.repository()).map(Repository::id).contains("{r-1}");
            softly.assertThat(
                            catchThrowable(() -> sut.repository().orElseThrow().response()))
                    .isInstanceOf(IllegalStateException.class);
            softly.assertThat(sut.user()).map(User::id).contains("{u-1}");
            softly.assertThat(sut.permission()).contains(BitbucketRepositoryPermissionLevel.ADMIN);
            softly.assertThat(sut.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenThePermissionNamesNothing() {
        final RepositoryPermission sut = new RepositoryPermission(workspace, entry().build());

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isEmpty();
            softly.assertThat(sut.user()).isEmpty();
            softly.assertThat(sut.permission()).isEmpty();
        });
    }

    @Test
    void repositoryPermissions_shouldListEveryEntry_whenCalled() throws IOException {
        when(bitbucket.workspaces().listAllRepositoryPermissionsForWorkspace("my-workspace").stream())
                .thenReturn(Stream.of(entry().build(), entry().build()));

        final Stream<RepositoryPermission> result = workspace.repositoryPermissions();

        assertThat(result).hasSize(2);
    }

    @Test
    void repositoryPermissions_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListAllRepositoryPermissionsForWorkspaceFilter filter =
                BitbucketListAllRepositoryPermissionsForWorkspaceFilter.empty();
        when(bitbucket.workspaces().listAllRepositoryPermissionsForWorkspace("my-workspace", filter).stream())
                .thenReturn(Stream.of(entry().build()));

        final Stream<RepositoryPermission> result = workspace.repositoryPermissions(filter);

        assertThat(result).hasSize(1);
    }

    @Test
    void myRepositoryPermissions_shouldListTheCallersPermissions_whenCalled() throws IOException {
        when(bitbucket.repositories().listRepositoryPermissionsInWorkspaceForUser("my-workspace").stream())
                .thenReturn(Stream.of(entry().build()));

        final Stream<RepositoryPermission> result = workspace.myRepositoryPermissions();

        assertThat(result).hasSize(1);
    }

    @Test
    void myRepositoryPermissions_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListRepositoryPermissionsInWorkspaceForUserFilter filter =
                BitbucketListRepositoryPermissionsInWorkspaceForUserFilter.empty();
        when(bitbucket.repositories().listRepositoryPermissionsInWorkspaceForUser("my-workspace", filter).stream())
                .thenReturn(Stream.of(entry().build()));

        final Stream<RepositoryPermission> result = workspace.myRepositoryPermissions(filter);

        assertThat(result).hasSize(1);
    }

    @Test
    void effectivePermissions_shouldListThePermissionsOfTheRepository_whenCalled() throws IOException {
        when(bitbucket.workspaces().listRepositoryPermissionsForWorkspace("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(entry().build()));

        final List<RepositoryPermission> result =
                workspace.repository("my-repo").effectivePermissions().toList();

        assertThat(result).extracting(RepositoryPermission::workspace).containsExactly(workspace);
    }

    @Test
    void effectivePermissions_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListRepositoryPermissionsForWorkspaceFilter filter =
                BitbucketListRepositoryPermissionsForWorkspaceFilter.empty();
        when(bitbucket.workspaces().listRepositoryPermissionsForWorkspace("my-workspace", "my-repo", filter).stream())
                .thenReturn(Stream.of(entry().build()));

        final Stream<RepositoryPermission> result =
                workspace.repository("my-repo").effectivePermissions(filter);

        assertThat(result).hasSize(1);
    }

    @Test
    void lists_shouldThrowNullPointerException_whenTheFilterIsNull() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> workspace.repositoryPermissions(null)))
                    .isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> workspace.myRepositoryPermissions(null)))
                    .isInstanceOf(NullPointerException.class);
            softly.assertThat(
                            catchThrowable(() -> workspace.repository("my-repo").effectivePermissions(null)))
                    .isInstanceOf(NullPointerException.class);
        });
    }

    private static BitbucketRepositoryPermissionBuilder entry() {
        return BitbucketRepositoryPermissionBuilder.builder().type("repository_permission");
    }
}
