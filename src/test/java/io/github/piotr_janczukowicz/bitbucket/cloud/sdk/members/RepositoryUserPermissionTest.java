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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryUserPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryUserPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryUserPermissionLevel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitGroupPermissionForRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitUserPermissionForRepositoryPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class RepositoryUserPermissionTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository("my-workspace", "my-repo");

    @Test
    void userPermissions_shouldCarryThePermission_whenListed() throws IOException {
        final BitbucketRepositoryUserPermission entry = named("{u-1}")
                .permission(BitbucketRepositoryUserPermissionLevel.WRITE)
                .build();
        when(bitbucket.repositories().listExplicitUserPermissionsForRepository("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(entry));

        final List<RepositoryUserPermission> result =
                repository.userPermissions().toList();

        assertSoftly(softly -> {
            softly.assertThat(result).hasSize(1);
            softly.assertThat(result.getFirst().repository()).isSameAs(repository);
            softly.assertThat(result.getFirst().user().id()).isEqualTo("{u-1}");
            softly.assertThat(result.getFirst().permission()).contains(BitbucketRepositoryUserPermissionLevel.WRITE);
            softly.assertThat(result.getFirst().response()).isSameAs(entry);
        });
    }

    @Test
    void userPermissions_shouldLeaveOutAnEntry_whenItNamesNoUser() throws IOException {
        when(bitbucket.repositories().listExplicitUserPermissionsForRepository("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(
                        unnamed().build(),
                        unnamed().user(BitbucketUserBuilder.builder().build()).build(),
                        named("{u-1}").build()));

        final List<RepositoryUserPermission> result =
                repository.userPermissions().toList();

        assertThat(result).extracting(permission -> permission.user().id()).containsExactly("{u-1}");
    }

    @Test
    void userPermission_shouldUseTheAnswer_whenItNamesTheUser() throws IOException {
        when(bitbucket.repositories().getExplicitUserPermissionForRepository("my-workspace", "my-repo", "123:abc"))
                .thenReturn(Optional.of(named("{u-1}").build()));

        final Optional<RepositoryUserPermission> result = repository.userPermission("123:abc");

        assertSoftly(softly -> {
            softly.assertThat(result).map(permission -> permission.user().id()).contains("{u-1}");
            softly.assertThat(result)
                    .flatMap(RepositoryUserPermission::permission)
                    .isEmpty();
        });
    }

    @Test
    void userPermission_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.repositories().getExplicitUserPermissionForRepository("my-workspace", "my-repo", "{u-1}"))
                .thenReturn(Optional.empty());

        final Optional<RepositoryUserPermission> result = repository.userPermission("{u-1}");

        assertThat(result).isEmpty();
    }

    @Test
    void grantUserPermission_shouldSendThePermission_whenCalled() throws IOException {
        final BitbucketUpdateExplicitUserPermissionForRepositoryPayload payload =
                new BitbucketUpdateExplicitUserPermissionForRepositoryPayload(
                        BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE);
        when(bitbucket
                        .repositories()
                        .updateExplicitUserPermissionForRepository("my-workspace", "my-repo", "{u-1}", payload))
                .thenReturn(named("{u-1}")
                        .permission(BitbucketRepositoryUserPermissionLevel.WRITE)
                        .build());

        final RepositoryUserPermission result = repository.grantUserPermission(
                "{u-1}", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE);

        assertSoftly(softly -> {
            softly.assertThat(result.user().id()).isEqualTo("{u-1}");
            softly.assertThat(result.permission()).contains(BitbucketRepositoryUserPermissionLevel.WRITE);
        });
    }

    @Test
    void arguments_shouldBeChecked_whenNotValid() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> repository.userPermission(" ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> repository.grantUserPermission(
                            " ", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> repository.grantUserPermission("{u-1}", null)))
                    .isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void updatePermission_shouldGrantThePermissionAgain_whenCalled() throws IOException {
        when(bitbucket
                        .repositories()
                        .updateExplicitUserPermissionForRepository(
                                "my-workspace",
                                "my-repo",
                                "{u-1}",
                                new BitbucketUpdateExplicitUserPermissionForRepositoryPayload(
                                        BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.ADMIN)))
                .thenReturn(named("{u-1}")
                        .permission(BitbucketRepositoryUserPermissionLevel.ADMIN)
                        .build());

        final RepositoryUserPermission held = new RepositoryUserPermission(
                repository,
                unnamed()
                        .user(BitbucketUserBuilder.builder()
                                .uuid("{u-1}")
                                .displayName("Jane")
                                .build())
                        .build());

        final RepositoryUserPermission result =
                held.updatePermission(BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.ADMIN);

        assertSoftly(softly -> {
            softly.assertThat(result.user().id()).isEqualTo("{u-1}");
            softly.assertThat(result.permission()).contains(BitbucketRepositoryUserPermissionLevel.ADMIN);
        });
    }

    @Test
    void remove_shouldDeleteThePermission_whenCalled() throws IOException {
        permission().remove();

        verify(bitbucket.repositories()).deleteExplicitUserPermissionForRepository("my-workspace", "my-repo", "{u-1}");
    }

    @Test
    void refresh_shouldLoadThePermissionAgain_whenItExists() throws IOException {
        when(bitbucket.repositories().getExplicitUserPermissionForRepository("my-workspace", "my-repo", "{u-1}"))
                .thenReturn(Optional.of(named("{u-1}")
                        .permission(BitbucketRepositoryUserPermissionLevel.READ)
                        .build()));

        final RepositoryUserPermission result = permission().refresh();

        assertThat(result.permission()).contains(BitbucketRepositoryUserPermissionLevel.READ);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenThePermissionIsGone() throws IOException {
        when(bitbucket.repositories().getExplicitUserPermissionForRepository("my-workspace", "my-repo", "{u-1}"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> permission().refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("{u-1}");
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseNamesNoUser() {
        for (final BitbucketRepositoryUserPermission response : List.of(
                unnamed().build(),
                unnamed().user(BitbucketUserBuilder.builder().build()).build())) {
            final Throwable thrown = catchThrowable(() -> new RepositoryUserPermission(repository, response));

            assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        }
    }

    private RepositoryUserPermission permission() {
        return new RepositoryUserPermission(repository, named("{u-1}").build());
    }

    private static BitbucketRepositoryUserPermissionBuilder unnamed() {
        return BitbucketRepositoryUserPermissionBuilder.builder().type("repository_user_permission");
    }

    private static BitbucketRepositoryUserPermissionBuilder named(final String id) {
        return unnamed().user(BitbucketUserBuilder.builder().uuid(id).build());
    }
}
