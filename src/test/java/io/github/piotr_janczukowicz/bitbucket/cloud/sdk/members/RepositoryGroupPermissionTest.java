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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryGroupPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryGroupPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryGroupPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitGroupPermissionForRepositoryPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitGroupPermissionForRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class RepositoryGroupPermissionTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository("my-workspace", "my-repo");

    @Test
    void groupPermissions_shouldCarryThePermission_whenListed() throws IOException {
        final BitbucketRepositoryGroupPermission entry = named("devs")
                .permission(BitbucketRepositoryGroupPermissionLevel.WRITE)
                .build();
        when(bitbucket.repositories().listExplicitGroupPermissionsForRepository("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(entry));

        final List<RepositoryGroupPermission> result =
                repository.groupPermissions().toList();

        assertSoftly(softly -> {
            softly.assertThat(result).hasSize(1);
            softly.assertThat(result.getFirst().repository()).isSameAs(repository);
            softly.assertThat(result.getFirst().groupSlug()).isEqualTo("devs");
            softly.assertThat(result.getFirst().permission()).contains(BitbucketRepositoryGroupPermissionLevel.WRITE);
            softly.assertThat(result.getFirst().response()).isSameAs(entry);
        });
    }

    @Test
    void groupPermissions_shouldLeaveOutAnEntry_whenItNamesNoGroup() throws IOException {
        when(bitbucket.repositories().listExplicitGroupPermissionsForRepository("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(
                        unnamed().build(),
                        unnamed().group(BitbucketGroupBuilder.builder().build()).build(),
                        unnamed()
                                .group(BitbucketGroupBuilder.builder().slug(" ").build())
                                .build(),
                        named("devs").build()));

        final List<RepositoryGroupPermission> result =
                repository.groupPermissions().toList();

        assertThat(result).extracting(permission -> permission.groupSlug()).containsExactly("devs");
    }

    @Test
    void groupPermission_shouldKeepTheAskedSlug_whenTheAnswerNamesNoGroup() throws IOException {
        for (final BitbucketRepositoryGroupPermission answer : List.of(
                unnamed().build(),
                unnamed().group(BitbucketGroupBuilder.builder().build()).build(),
                unnamed()
                        .group(BitbucketGroupBuilder.builder().slug(" ").build())
                        .build())) {
            when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "devs"))
                    .thenReturn(Optional.of(answer));

            final Optional<RepositoryGroupPermission> result = repository.groupPermission("devs");

            assertThat(result).map(permission -> permission.groupSlug()).contains("devs");
        }
    }

    @Test
    void groupPermission_shouldUseTheAnswer_whenItNamesTheGroup() throws IOException {
        when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "{g-1}"))
                .thenReturn(Optional.of(named("devs").build()));

        final Optional<RepositoryGroupPermission> result = repository.groupPermission("{g-1}");

        assertSoftly(softly -> {
            softly.assertThat(result).map(permission -> permission.groupSlug()).contains("devs");
            softly.assertThat(result)
                    .flatMap(RepositoryGroupPermission::permission)
                    .isEmpty();
        });
    }

    @Test
    void groupPermission_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "devs"))
                .thenReturn(Optional.empty());

        final Optional<RepositoryGroupPermission> result = repository.groupPermission("devs");

        assertThat(result).isEmpty();
    }

    @Test
    void grantGroupPermission_shouldSendThePermission_whenCalled() throws IOException {
        final BitbucketUpdateExplicitGroupPermissionForRepositoryPayload payload =
                new BitbucketUpdateExplicitGroupPermissionForRepositoryPayload(
                        BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE);
        when(bitbucket
                        .repositories()
                        .updateExplicitGroupPermissionForRepository("my-workspace", "my-repo", "devs", payload))
                .thenReturn(unnamed()
                        .permission(BitbucketRepositoryGroupPermissionLevel.WRITE)
                        .build());

        final RepositoryGroupPermission result = repository.grantGroupPermission(
                "devs", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE);

        assertSoftly(softly -> {
            softly.assertThat(result.groupSlug()).isEqualTo("devs");
            softly.assertThat(result.permission()).contains(BitbucketRepositoryGroupPermissionLevel.WRITE);
        });
    }

    @Test
    void arguments_shouldBeChecked_whenNotValid() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> repository.groupPermission(" ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> repository.grantGroupPermission(
                            " ", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> repository.grantGroupPermission("devs", null)))
                    .isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void updatePermission_shouldKeepTheGroup_whenTheAnswerHasNone() throws IOException {
        when(bitbucket
                        .repositories()
                        .updateExplicitGroupPermissionForRepository(
                                "my-workspace",
                                "my-repo",
                                "devs",
                                new BitbucketUpdateExplicitGroupPermissionForRepositoryPayload(
                                        BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.ADMIN)))
                .thenReturn(unnamed()
                        .permission(BitbucketRepositoryGroupPermissionLevel.ADMIN)
                        .build());

        final RepositoryGroupPermission result =
                permission().updatePermission(BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.ADMIN);

        assertSoftly(softly -> {
            softly.assertThat(result.groupSlug()).isEqualTo("devs");
            softly.assertThat(result.permission()).contains(BitbucketRepositoryGroupPermissionLevel.ADMIN);
        });
    }

    @Test
    void remove_shouldDeleteThePermission_whenCalled() throws IOException {
        permission().remove();

        verify(bitbucket.repositories()).deleteExplicitGroupPermissionForRepository("my-workspace", "my-repo", "devs");
    }

    @Test
    void refresh_shouldLoadThePermissionAgain_whenItExists() throws IOException {
        when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "devs"))
                .thenReturn(Optional.of(named("devs")
                        .permission(BitbucketRepositoryGroupPermissionLevel.READ)
                        .build()));

        final RepositoryGroupPermission result = permission().refresh();

        assertThat(result.permission()).contains(BitbucketRepositoryGroupPermissionLevel.READ);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenThePermissionIsGone() throws IOException {
        when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "devs"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> permission().refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("devs");
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseNamesNoGroup() {
        for (final BitbucketRepositoryGroupPermission response : List.of(
                unnamed().build(),
                unnamed().group(BitbucketGroupBuilder.builder().build()).build(),
                unnamed()
                        .group(BitbucketGroupBuilder.builder().slug(" ").build())
                        .build())) {
            final Throwable thrown = catchThrowable(() -> new RepositoryGroupPermission(repository, response));

            assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void groupName_shouldReadTheGroup_whenTheAnswerNamesIt() throws IOException {
        when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "devs"))
                .thenReturn(Optional.of(unnamed()
                        .group(BitbucketGroupBuilder.builder()
                                .name("Developers")
                                .build())
                        .build()));

        final Optional<RepositoryGroupPermission> result = repository.groupPermission("devs");

        assertSoftly(softly -> {
            softly.assertThat(result)
                    .flatMap(RepositoryGroupPermission::groupName)
                    .contains("Developers");
            softly.assertThat(permission().groupName()).isEmpty();
        });
    }

    @Test
    void groupName_shouldBeEmpty_whenTheAnswerHasNoGroup() throws IOException {
        when(bitbucket
                        .repositories()
                        .updateExplicitGroupPermissionForRepository(
                                "my-workspace",
                                "my-repo",
                                "devs",
                                new BitbucketUpdateExplicitGroupPermissionForRepositoryPayload(
                                        BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ)))
                .thenReturn(unnamed().build());

        final var result = repository.grantGroupPermission(
                "devs", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ);

        assertThat(result.groupName()).isEmpty();
    }

    @Test
    void followUpCalls_shouldKeepTheAskedIdentifier_whenTheLookupAnswersAnotherSlug() throws IOException {
        when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "{g-1}"))
                .thenReturn(Optional.of(named("developers").build()));
        when(bitbucket
                        .repositories()
                        .updateExplicitGroupPermissionForRepository(
                                "my-workspace",
                                "my-repo",
                                "{g-1}",
                                new BitbucketUpdateExplicitGroupPermissionForRepositoryPayload(
                                        BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ)))
                .thenReturn(named("developers").build());
        final RepositoryGroupPermission found =
                repository.groupPermission("{g-1}").orElseThrow();

        final RepositoryGroupPermission refreshed = found.refresh().refresh();
        final RepositoryGroupPermission updated =
                refreshed.updatePermission(BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ);
        updated.updatePermission(BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ)
                .refresh()
                .remove();

        assertSoftly(softly -> {
            softly.assertThat(found.groupSlug()).isEqualTo("developers");
            softly.assertThat(updated.groupSlug()).isEqualTo("developers");
        });
        verify(bitbucket.repositories()).deleteExplicitGroupPermissionForRepository("my-workspace", "my-repo", "{g-1}");
    }

    @Test
    void followUpCalls_shouldKeepTheAskedIdentifier_whenTheGrantAnswersAnotherSlug() throws IOException {
        when(bitbucket
                        .repositories()
                        .updateExplicitGroupPermissionForRepository(
                                "my-workspace",
                                "my-repo",
                                "{g-1}",
                                new BitbucketUpdateExplicitGroupPermissionForRepositoryPayload(
                                        BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE)))
                .thenReturn(named("developers").build());
        when(bitbucket.repositories().getExplicitGroupPermissionForRepository("my-workspace", "my-repo", "{g-1}"))
                .thenReturn(Optional.of(named("developers").build()));
        final RepositoryGroupPermission granted = repository.grantGroupPermission(
                "{g-1}", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE);

        granted.updatePermission(BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE)
                .remove();
        granted.refresh().remove();
        granted.remove();

        assertThat(granted.groupSlug()).isEqualTo("developers");
        verify(bitbucket.repositories(), times(3))
                .deleteExplicitGroupPermissionForRepository("my-workspace", "my-repo", "{g-1}");
    }

    @Test
    void remove_shouldUseTheSlug_whenThePermissionWasListed() throws IOException {
        when(bitbucket.repositories().listExplicitGroupPermissionsForRepository("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(named("developers").build()));

        repository.groupPermissions().findFirst().orElseThrow().remove();

        verify(bitbucket.repositories())
                .deleteExplicitGroupPermissionForRepository("my-workspace", "my-repo", "developers");
    }

    private RepositoryGroupPermission permission() {
        return new RepositoryGroupPermission(repository, named("devs").build());
    }

    private static BitbucketRepositoryGroupPermissionBuilder unnamed() {
        return BitbucketRepositoryGroupPermissionBuilder.builder().type("repository_group_permission");
    }

    private static BitbucketRepositoryGroupPermissionBuilder named(final String slug) {
        return unnamed().group(BitbucketGroupBuilder.builder().slug(slug).build());
    }
}
