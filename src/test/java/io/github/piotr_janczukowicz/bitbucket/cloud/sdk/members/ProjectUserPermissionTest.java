package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUserBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectUserPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectUserPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectUserPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitUserPermissionForProjectPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class ProjectUserPermissionTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Project project =
            BitbucketSdk.of(bitbucket).workspace("my-workspace").project("PRJ");

    @Test
    void userPermissions_shouldCarryThePermission_whenListed() throws IOException {
        final BitbucketProjectUserPermission entry = named("{u-1}")
                .permission(BitbucketProjectUserPermissionLevel.WRITE)
                .build();
        when(bitbucket.projects().listExplicitUserPermissionsForProject("my-workspace", "PRJ").stream())
                .thenReturn(Stream.of(entry));

        final List<ProjectUserPermission> result = project.userPermissions().toList();

        assertSoftly(softly -> {
            softly.assertThat(result).hasSize(1);
            softly.assertThat(result.getFirst().project()).isSameAs(project);
            softly.assertThat(result.getFirst().user().id()).isEqualTo("{u-1}");
            softly.assertThat(result.getFirst().permission()).contains(BitbucketProjectUserPermissionLevel.WRITE);
            softly.assertThat(result.getFirst().response()).isSameAs(entry);
        });
    }

    @Test
    void userPermissions_shouldLeaveOutAnEntry_whenItNamesNoUser() throws IOException {
        when(bitbucket.projects().listExplicitUserPermissionsForProject("my-workspace", "PRJ").stream())
                .thenReturn(Stream.of(
                        unnamed().build(),
                        unnamed().user(BitbucketUserBuilder.builder().build()).build(),
                        named("{u-1}").build()));

        final List<ProjectUserPermission> result = project.userPermissions().toList();

        assertThat(result).extracting(permission -> permission.user().id()).containsExactly("{u-1}");
    }

    @Test
    void userPermission_shouldUseTheAnswer_whenItNamesTheUser() throws IOException {
        when(bitbucket.projects().getExplicitUserPermissionForProject("my-workspace", "PRJ", "123:abc"))
                .thenReturn(Optional.of(named("{u-1}").build()));

        final Optional<ProjectUserPermission> result = project.userPermission("123:abc");

        assertSoftly(softly -> {
            softly.assertThat(result).map(permission -> permission.user().id()).contains("{u-1}");
            softly.assertThat(result).flatMap(ProjectUserPermission::permission).isEmpty();
        });
    }

    @Test
    void userPermission_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.projects().getExplicitUserPermissionForProject("my-workspace", "PRJ", "{u-1}"))
                .thenReturn(Optional.empty());

        final Optional<ProjectUserPermission> result = project.userPermission("{u-1}");

        assertThat(result).isEmpty();
    }

    @Test
    void grantUserPermission_shouldSendThePermission_whenCalled() throws IOException {
        final BitbucketUpdateExplicitUserPermissionForProjectPayload payload =
                new BitbucketUpdateExplicitUserPermissionForProjectPayload(
                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE);
        when(bitbucket.projects().updateExplicitUserPermissionForProject("my-workspace", "PRJ", "{u-1}", payload))
                .thenReturn(named("{u-1}")
                        .permission(BitbucketProjectUserPermissionLevel.WRITE)
                        .build());

        final ProjectUserPermission result =
                project.grantUserPermission("{u-1}", BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE);

        assertSoftly(softly -> {
            softly.assertThat(result.user().id()).isEqualTo("{u-1}");
            softly.assertThat(result.permission()).contains(BitbucketProjectUserPermissionLevel.WRITE);
        });
    }

    @Test
    void arguments_shouldBeChecked_whenNotValid() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> project.userPermission(" ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> project.grantUserPermission(
                            " ", BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> project.grantUserPermission("{u-1}", null)))
                    .isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void updatePermission_shouldGrantThePermissionAgain_whenCalled() throws IOException {
        when(bitbucket
                        .projects()
                        .updateExplicitUserPermissionForProject(
                                "my-workspace",
                                "PRJ",
                                "{u-1}",
                                new BitbucketUpdateExplicitUserPermissionForProjectPayload(
                                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.ADMIN)))
                .thenReturn(named("{u-1}")
                        .permission(BitbucketProjectUserPermissionLevel.ADMIN)
                        .build());

        final ProjectUserPermission held = new ProjectUserPermission(
                project,
                unnamed()
                        .user(BitbucketUserBuilder.builder()
                                .uuid("{u-1}")
                                .displayName("Jane")
                                .build())
                        .build());

        final ProjectUserPermission result =
                held.updatePermission(BitbucketUpdateExplicitGroupPermissionForProjectPermission.ADMIN);

        assertSoftly(softly -> {
            softly.assertThat(result.user().id()).isEqualTo("{u-1}");
            softly.assertThat(result.permission()).contains(BitbucketProjectUserPermissionLevel.ADMIN);
        });
    }

    @Test
    void remove_shouldDeleteThePermission_whenCalled() throws IOException {
        permission().remove();

        verify(bitbucket.projects()).deleteExplicitUserPermissionForProject("my-workspace", "PRJ", "{u-1}");
    }

    @Test
    void refresh_shouldLoadThePermissionAgain_whenItExists() throws IOException {
        when(bitbucket.projects().getExplicitUserPermissionForProject("my-workspace", "PRJ", "{u-1}"))
                .thenReturn(Optional.of(named("{u-1}")
                        .permission(BitbucketProjectUserPermissionLevel.READ)
                        .build()));

        final ProjectUserPermission result = permission().refresh();

        assertThat(result.permission()).contains(BitbucketProjectUserPermissionLevel.READ);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenThePermissionIsGone() throws IOException {
        when(bitbucket.projects().getExplicitUserPermissionForProject("my-workspace", "PRJ", "{u-1}"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> permission().refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("{u-1}");
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseNamesNoUser() {
        for (final BitbucketProjectUserPermission response : List.of(
                unnamed().build(),
                unnamed().user(BitbucketUserBuilder.builder().build()).build())) {
            final Throwable thrown = catchThrowable(() -> new ProjectUserPermission(project, response));

            assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        }
    }

    private ProjectUserPermission permission() {
        return new ProjectUserPermission(project, named("{u-1}").build());
    }

    private static BitbucketProjectUserPermissionBuilder unnamed() {
        return BitbucketProjectUserPermissionBuilder.builder().type("project_user_permission");
    }

    private static BitbucketProjectUserPermissionBuilder named(final String id) {
        return unnamed().user(BitbucketUserBuilder.builder().uuid(id).build());
    }
}
