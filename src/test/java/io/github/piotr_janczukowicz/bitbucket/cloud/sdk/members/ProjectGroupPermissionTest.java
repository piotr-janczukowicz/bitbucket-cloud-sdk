package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroupBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectGroupPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectGroupPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class ProjectGroupPermissionTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Project project =
            BitbucketSdk.of(bitbucket).workspace("my-workspace").project("PRJ");

    @Test
    void groupPermissions_shouldCarryThePermission_whenListed() throws IOException {
        final BitbucketProjectGroupPermission entry = named("devs")
                .permission(BitbucketProjectGroupPermissionLevel.WRITE)
                .build();
        when(bitbucket.projects().listExplicitGroupPermissionsForProject("my-workspace", "PRJ").stream())
                .thenReturn(Stream.of(entry));

        final List<ProjectGroupPermission> result = project.groupPermissions().toList();

        assertSoftly(softly -> {
            softly.assertThat(result).hasSize(1);
            softly.assertThat(result.getFirst().project()).isSameAs(project);
            softly.assertThat(result.getFirst().groupSlug()).isEqualTo("devs");
            softly.assertThat(result.getFirst().permission()).contains(BitbucketProjectGroupPermissionLevel.WRITE);
            softly.assertThat(result.getFirst().response()).isSameAs(entry);
        });
    }

    @Test
    void groupPermissions_shouldLeaveOutAnEntry_whenItNamesNoGroup() throws IOException {
        when(bitbucket.projects().listExplicitGroupPermissionsForProject("my-workspace", "PRJ").stream())
                .thenReturn(Stream.of(
                        unnamed().build(),
                        unnamed().group(BitbucketGroupBuilder.builder().build()).build(),
                        unnamed()
                                .group(BitbucketGroupBuilder.builder().slug(" ").build())
                                .build(),
                        named("devs").build()));

        final List<ProjectGroupPermission> result = project.groupPermissions().toList();

        assertThat(result).extracting(permission -> permission.groupSlug()).containsExactly("devs");
    }

    @Test
    void groupPermission_shouldKeepTheAskedSlug_whenTheAnswerNamesNoGroup() throws IOException {
        for (final BitbucketProjectGroupPermission answer : List.of(
                unnamed().build(),
                unnamed().group(BitbucketGroupBuilder.builder().build()).build(),
                unnamed()
                        .group(BitbucketGroupBuilder.builder().slug(" ").build())
                        .build())) {
            when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "devs"))
                    .thenReturn(Optional.of(answer));

            final Optional<ProjectGroupPermission> result = project.groupPermission("devs");

            assertThat(result).map(permission -> permission.groupSlug()).contains("devs");
        }
    }

    @Test
    void groupPermission_shouldUseTheAnswer_whenItNamesTheGroup() throws IOException {
        when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "{g-1}"))
                .thenReturn(Optional.of(named("devs").build()));

        final Optional<ProjectGroupPermission> result = project.groupPermission("{g-1}");

        assertSoftly(softly -> {
            softly.assertThat(result).map(permission -> permission.groupSlug()).contains("devs");
            softly.assertThat(result)
                    .flatMap(ProjectGroupPermission::permission)
                    .isEmpty();
        });
    }

    @Test
    void groupPermission_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "devs"))
                .thenReturn(Optional.empty());

        final Optional<ProjectGroupPermission> result = project.groupPermission("devs");

        assertThat(result).isEmpty();
    }

    @Test
    void grantGroupPermission_shouldSendThePermission_whenCalled() throws IOException {
        final BitbucketUpdateExplicitGroupPermissionForProjectPayload payload =
                new BitbucketUpdateExplicitGroupPermissionForProjectPayload(
                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE);
        when(bitbucket.projects().updateExplicitGroupPermissionForProject("my-workspace", "PRJ", "devs", payload))
                .thenReturn(unnamed()
                        .permission(BitbucketProjectGroupPermissionLevel.WRITE)
                        .build());

        final ProjectGroupPermission result =
                project.grantGroupPermission("devs", BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE);

        assertSoftly(softly -> {
            softly.assertThat(result.groupSlug()).isEqualTo("devs");
            softly.assertThat(result.permission()).contains(BitbucketProjectGroupPermissionLevel.WRITE);
        });
    }

    @Test
    void arguments_shouldBeChecked_whenNotValid() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> project.groupPermission(" ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> project.grantGroupPermission(
                            " ", BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> project.grantGroupPermission("devs", null)))
                    .isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void updatePermission_shouldKeepTheGroup_whenTheAnswerHasNone() throws IOException {
        when(bitbucket
                        .projects()
                        .updateExplicitGroupPermissionForProject(
                                "my-workspace",
                                "PRJ",
                                "devs",
                                new BitbucketUpdateExplicitGroupPermissionForProjectPayload(
                                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.ADMIN)))
                .thenReturn(unnamed()
                        .permission(BitbucketProjectGroupPermissionLevel.ADMIN)
                        .build());

        final ProjectGroupPermission result =
                permission().updatePermission(BitbucketUpdateExplicitGroupPermissionForProjectPermission.ADMIN);

        assertSoftly(softly -> {
            softly.assertThat(result.groupSlug()).isEqualTo("devs");
            softly.assertThat(result.permission()).contains(BitbucketProjectGroupPermissionLevel.ADMIN);
        });
    }

    @Test
    void remove_shouldDeleteThePermission_whenCalled() throws IOException {
        permission().remove();

        verify(bitbucket.projects()).deleteExplicitGroupPermissionForProject("my-workspace", "PRJ", "devs");
    }

    @Test
    void refresh_shouldLoadThePermissionAgain_whenItExists() throws IOException {
        when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "devs"))
                .thenReturn(Optional.of(named("devs")
                        .permission(BitbucketProjectGroupPermissionLevel.READ)
                        .build()));

        final ProjectGroupPermission result = permission().refresh();

        assertThat(result.permission()).contains(BitbucketProjectGroupPermissionLevel.READ);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenThePermissionIsGone() throws IOException {
        when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "devs"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> permission().refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("devs");
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseNamesNoGroup() {
        for (final BitbucketProjectGroupPermission response : List.of(
                unnamed().build(),
                unnamed().group(BitbucketGroupBuilder.builder().build()).build(),
                unnamed()
                        .group(BitbucketGroupBuilder.builder().slug(" ").build())
                        .build())) {
            final Throwable thrown = catchThrowable(() -> new ProjectGroupPermission(project, response));

            assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void groupName_shouldReadTheGroup_whenTheAnswerNamesIt() throws IOException {
        when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "devs"))
                .thenReturn(Optional.of(unnamed()
                        .group(BitbucketGroupBuilder.builder()
                                .name("Developers")
                                .build())
                        .build()));

        final Optional<ProjectGroupPermission> result = project.groupPermission("devs");

        assertSoftly(softly -> {
            softly.assertThat(result).flatMap(ProjectGroupPermission::groupName).contains("Developers");
            softly.assertThat(permission().groupName()).isEmpty();
        });
    }

    @Test
    void groupName_shouldBeEmpty_whenTheAnswerHasNoGroup() throws IOException {
        when(bitbucket
                        .projects()
                        .updateExplicitGroupPermissionForProject(
                                "my-workspace",
                                "PRJ",
                                "devs",
                                new BitbucketUpdateExplicitGroupPermissionForProjectPayload(
                                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ)))
                .thenReturn(unnamed().build());

        final var result =
                project.grantGroupPermission("devs", BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ);

        assertThat(result.groupName()).isEmpty();
    }

    @Test
    void followUpCalls_shouldKeepTheAskedIdentifier_whenTheLookupAnswersAnotherSlug() throws IOException {
        when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "{g-1}"))
                .thenReturn(Optional.of(named("developers").build()));
        when(bitbucket
                        .projects()
                        .updateExplicitGroupPermissionForProject(
                                "my-workspace",
                                "PRJ",
                                "{g-1}",
                                new BitbucketUpdateExplicitGroupPermissionForProjectPayload(
                                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ)))
                .thenReturn(named("developers").build());
        final ProjectGroupPermission found = project.groupPermission("{g-1}").orElseThrow();

        final ProjectGroupPermission refreshed = found.refresh().refresh();
        final ProjectGroupPermission updated =
                refreshed.updatePermission(BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ);
        updated.updatePermission(BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ)
                .refresh()
                .remove();

        assertSoftly(softly -> {
            softly.assertThat(found.groupSlug()).isEqualTo("developers");
            softly.assertThat(updated.groupSlug()).isEqualTo("developers");
        });
        verify(bitbucket.projects()).deleteExplicitGroupPermissionForProject("my-workspace", "PRJ", "{g-1}");
    }

    @Test
    void followUpCalls_shouldKeepTheAskedIdentifier_whenTheGrantAnswersAnotherSlug() throws IOException {
        when(bitbucket
                        .projects()
                        .updateExplicitGroupPermissionForProject(
                                "my-workspace",
                                "PRJ",
                                "{g-1}",
                                new BitbucketUpdateExplicitGroupPermissionForProjectPayload(
                                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE)))
                .thenReturn(named("developers").build());
        when(bitbucket.projects().getExplicitGroupPermissionForProject("my-workspace", "PRJ", "{g-1}"))
                .thenReturn(Optional.of(named("developers").build()));
        final ProjectGroupPermission granted =
                project.grantGroupPermission("{g-1}", BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE);

        granted.updatePermission(BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE)
                .remove();
        granted.refresh().remove();
        granted.remove();

        assertThat(granted.groupSlug()).isEqualTo("developers");
        verify(bitbucket.projects(), times(3)).deleteExplicitGroupPermissionForProject("my-workspace", "PRJ", "{g-1}");
    }

    @Test
    void remove_shouldUseTheSlug_whenThePermissionWasListed() throws IOException {
        when(bitbucket.projects().listExplicitGroupPermissionsForProject("my-workspace", "PRJ").stream())
                .thenReturn(Stream.of(named("developers").build()));

        project.groupPermissions().findFirst().orElseThrow().remove();

        verify(bitbucket.projects()).deleteExplicitGroupPermissionForProject("my-workspace", "PRJ", "developers");
    }

    private ProjectGroupPermission permission() {
        return new ProjectGroupPermission(project, named("devs").build());
    }

    private static BitbucketProjectGroupPermissionBuilder unnamed() {
        return BitbucketProjectGroupPermissionBuilder.builder().type("project_group_permission");
    }

    private static BitbucketProjectGroupPermissionBuilder named(final String slug) {
        return unnamed().group(BitbucketGroupBuilder.builder().slug(slug).build());
    }
}
