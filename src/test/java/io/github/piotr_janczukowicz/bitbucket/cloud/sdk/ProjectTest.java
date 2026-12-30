package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDefaultReviewerAndType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUser;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketProjectDeployKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys.ProjectDeployKey;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class ProjectTest {

    private static final String SLUG = "my-workspace";
    private static final String KEY = "PRJ";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Project sut = BitbucketSdk.of(bitbucket).workspace(SLUG).project(KEY);

    @Test
    void find_shouldReturnALoadedProject_whenBitbucketHasIt() throws IOException {
        final BitbucketProject response = response("NEW");
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.of(response));

        final Optional<Project> found = sut.find();

        assertSoftly(softly -> {
            softly.assertThat(found.map(Project::response)).containsSame(response);
            softly.assertThat(found.map(Project::key)).contains("NEW");
        });
    }

    @Test
    void find_shouldBeEmpty_whenBitbucketHasNoProject() throws IOException {
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.empty());

        final Optional<Project> found = sut.find();

        assertThat(found).isEmpty();
    }

    @Test
    void refresh_shouldReturnTheLoadedProject_whenBitbucketHasIt() throws IOException {
        final BitbucketProject response = response(KEY);
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.of(response));

        final Project refreshed = sut.refresh();

        assertThat(refreshed.response()).isSameAs(response);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheProjectIsGone() throws IOException {
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Project PRJ is gone");
    }

    @Test
    void accessors_shouldReadTheResponse_whenTheProjectIsLoaded() throws IOException {
        final BitbucketProject response = response(KEY);
        when(response.name()).thenReturn("My project");
        when(response.description()).thenReturn("About");
        when(response.isPrivate()).thenReturn(false);
        when(response.createdOn()).thenReturn(Instant.parse("2020-01-02T03:04:05Z"));
        when(response.updatedOn()).thenReturn(Instant.parse("2021-01-02T03:04:05Z"));
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.of(response));

        final Project loaded = sut.refresh();

        assertSoftly(softly -> {
            softly.assertThat(loaded.name()).contains("My project");
            softly.assertThat(loaded.description()).contains("About");
            softly.assertThat(loaded.isPrivate()).isFalse();
            softly.assertThat(loaded.createdAt()).contains(Instant.parse("2020-01-02T03:04:05Z"));
            softly.assertThat(loaded.updatedAt()).contains(Instant.parse("2021-01-02T03:04:05Z"));
        });
    }

    @Test
    void isPrivate_shouldBeTrue_whenBitbucketSendsTrue() throws IOException {
        final BitbucketProject response = response(KEY);
        when(response.isPrivate()).thenReturn(true);
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.of(response));

        final boolean isPrivate = sut.refresh().isPrivate();

        assertThat(isPrivate).isTrue();
    }

    @Test
    void isPrivate_shouldBeFalse_whenBitbucketSendsFalse() throws IOException {
        final BitbucketProject response = response(KEY);
        when(response.isPrivate()).thenReturn(false);
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.of(response));

        final boolean isPrivate = sut.refresh().isPrivate();

        assertThat(isPrivate).isFalse();
    }

    @Test
    void isPrivate_shouldBeFalse_whenBitbucketDoesNotSendIt() throws IOException {
        final BitbucketProject response = response(KEY);
        when(response.isPrivate()).thenReturn(null);
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.of(response));

        final boolean isPrivate = sut.refresh().isPrivate();

        assertThat(isPrivate).isFalse();
    }

    @Test
    void accessors_shouldBeEmpty_whenBitbucketLeavesTheFieldsOut() throws IOException {
        final BitbucketProject response = response(KEY);
        when(bitbucket.projects().getProject(SLUG, KEY)).thenReturn(Optional.of(response));

        final Project loaded = sut.refresh();

        assertSoftly(softly -> {
            softly.assertThat(loaded.name()).isEmpty();
            softly.assertThat(loaded.description()).isEmpty();
            softly.assertThat(loaded.createdAt()).isEmpty();
            softly.assertThat(loaded.updatedAt()).isEmpty();
        });
    }

    @Test
    void response_shouldThrowIllegalStateException_whenTheProjectIsAHandle() {
        final Throwable thrown = catchThrowable(sut::response);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Project PRJ is not loaded; call find()");
    }

    @Test
    void delete_shouldDeleteTheProject_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.projects()).deleteProject(SLUG, KEY);
    }

    @Test
    void defaultReviewers_shouldReturnHandles_whenBitbucketListsUsers() throws IOException {
        final BitbucketDefaultReviewerAndType entry = entry(user("{u-1}"));
        when(bitbucket.projects().listProjectDefaultReviewers(SLUG, KEY).stream())
                .thenReturn(Stream.of(entry));

        final List<User> reviewers = sut.defaultReviewers().toList();

        assertThat(reviewers).extracting(User::id).containsExactly("{u-1}");
    }

    @Test
    void defaultReviewers_shouldSkipEntriesWithoutAUser_whenOneHasNone() throws IOException {
        final BitbucketDefaultReviewerAndType without = entry(null);
        final BitbucketDefaultReviewerAndType with = entry(user("{u-2}"));
        when(bitbucket.projects().listProjectDefaultReviewers(SLUG, KEY).stream())
                .thenReturn(Stream.of(without, with));

        final List<User> reviewers = sut.defaultReviewers().toList();

        assertThat(reviewers).extracting(User::id).containsExactly("{u-2}");
    }

    @Test
    void defaultReviewer_shouldReturnAHandle_whenTheUserIsAReviewer() throws IOException {
        final BitbucketUser user = user("{u-1}");
        when(user.displayName()).thenReturn("Ada Lovelace");
        when(bitbucket.projects().getProjectDefaultReviewer(SLUG, KEY, "{u-1}")).thenReturn(Optional.of(user));

        final Optional<User> reviewer = sut.defaultReviewer("{u-1}");

        assertSoftly(softly -> {
            softly.assertThat(reviewer.map(User::id)).contains("{u-1}");
            softly.assertThat(reviewer.flatMap(User::displayName)).contains("Ada Lovelace");
        });
    }

    @Test
    void defaultReviewer_shouldBeEmpty_whenBitbucketAnswersNotFound() throws IOException {
        when(bitbucket.projects().getProjectDefaultReviewer(SLUG, KEY, "{u-1}")).thenReturn(Optional.empty());

        final Optional<User> reviewer = sut.defaultReviewer("{u-1}");

        assertThat(reviewer).isEmpty();
    }

    @Test
    void defaultReviewer_shouldThrowIllegalArgumentException_whenTheUserIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> sut.defaultReviewer(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("userId");
    }

    @Test
    void addDefaultReviewer_shouldReturnAHandle_whenBitbucketAddsTheUser() throws IOException {
        final BitbucketUser user = user("{u-1}");
        when(bitbucket.projects().addProjectDefaultReviewer(SLUG, KEY, "{u-1}")).thenReturn(user);

        final User added = sut.addDefaultReviewer("{u-1}");

        assertThat(added.id()).isEqualTo("{u-1}");
    }

    @Test
    void addDefaultReviewer_shouldThrowNullPointerException_whenTheUserIdIsNull() {
        final Throwable thrown = catchThrowable(() -> sut.addDefaultReviewer(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("userId");
    }

    @Test
    void removeDefaultReviewer_shouldDeleteTheReviewer_whenCalled() throws IOException {
        sut.removeDefaultReviewer("{u-1}");

        verify(bitbucket.projects()).deleteProjectDefaultReviewer(SLUG, KEY, "{u-1}");
    }

    @Test
    void removeDefaultReviewer_shouldThrowIllegalArgumentException_whenTheUserIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> sut.removeDefaultReviewer(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("userId");
    }

    private static BitbucketProject response(final String key) {
        final BitbucketProject response = mock(BitbucketProject.class);
        when(response.key()).thenReturn(key);
        return response;
    }

    private static BitbucketUser user(final String uuid) {
        final BitbucketUser user = mock(BitbucketUser.class);
        when(user.uuid()).thenReturn(uuid);
        return user;
    }

    private static BitbucketDefaultReviewerAndType entry(final BitbucketUser user) {
        final BitbucketDefaultReviewerAndType entry = mock(BitbucketDefaultReviewerAndType.class);
        when(entry.user()).thenReturn(user);
        return entry;
    }

    @Test
    void deployKeys_shouldLeaveOutAnEntryWithoutAnId_whenListed() throws IOException {
        when(bitbucket.deployments().listProjectDeployKeys(SLUG, KEY).stream())
                .thenReturn(Stream.of(
                        BitbucketProjectDeployKeyBuilder.builder().build(),
                        BitbucketProjectDeployKeyBuilder.builder().id(7L).build()));

        final List<Long> ids = sut.deployKeys().map(ProjectDeployKey::id).toList();

        assertThat(ids).containsExactly(7L);
    }

    @Test
    void deployKey_shouldReturnTheKey_whenBitbucketHasIt() throws IOException {
        when(bitbucket.deployments().getProjectDeployKey(SLUG, KEY, "7"))
                .thenReturn(Optional.of(
                        BitbucketProjectDeployKeyBuilder.builder().id(7L).build()));

        final Optional<ProjectDeployKey> found = sut.deployKey(7);

        assertThat(found).map(ProjectDeployKey::id).contains(7L);
    }

    @Test
    void addDeployKey_shouldNotNameTheKey_whenAnArgumentIsBlank() {
        final Throwable title = catchThrowable(() -> sut.addDeployKey(" ", "ssh-ed25519 AAAA"));
        final Throwable key = catchThrowable(() -> sut.addDeployKey("ci", " "));

        assertSoftly(softly -> {
            softly.assertThat(title)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageNotContaining("AAAA");
            softly.assertThat(key).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("key");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void deployKey_shouldBeEmpty_whenBitbucketHasNoSuchKey() throws IOException {
        when(bitbucket.deployments().getProjectDeployKey(SLUG, KEY, "7")).thenReturn(Optional.empty());

        final Optional<ProjectDeployKey> found = sut.deployKey(7);

        assertThat(found).isEmpty();
    }

    @Test
    void addDeployKey_shouldReturnTheKey_whenBitbucketCreatesIt() throws IOException {
        when(bitbucket.deployments().createProjectDeployKey(eq(SLUG), eq(KEY), any()))
                .thenReturn(BitbucketProjectDeployKeyBuilder.builder().id(7L).build());

        final ProjectDeployKey added = sut.addDeployKey("ci", "ssh-ed25519 AAAA");

        assertThat(added.id()).isEqualTo(7L);
    }
}
