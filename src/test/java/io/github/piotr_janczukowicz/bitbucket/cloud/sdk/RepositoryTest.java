package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDefaultReviewerAndType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryForkPolicy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketTagBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUser;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeployKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.downloads.BitbucketDownloadsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineScheduleBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketListRepositoryPullRequestsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestActivity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryForkPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoriesApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryInheritanceState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryInheritanceStateBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositorySettingsInheritancePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositorySettingsInheritancePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.Pipeline;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.PipelineSchedule;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Branch;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Tag;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys.DeployKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Deployment;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Environment;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.Runner;
import io.github.piotr_janczukowicz.http.MultipartFormData;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class RepositoryTest {

    private static final String WORKSPACE = "my-workspace";
    private static final String SLUG = "my-repo";
    private static final String FULL_NAME = "my-workspace/my-repo";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);
    private final Repository sut = sdk.repository(WORKSPACE, SLUG);

    @Test
    void id_shouldBeTheSlugTheCallerPassed_whenTheRepositoryIsAHandle() {
        final String id = sut.id();

        assertSoftly(softly -> {
            softly.assertThat(id).isEqualTo(SLUG);
            softly.assertThat(sut.workspace().slug()).isEqualTo(WORKSPACE);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void id_shouldBeTheUuid_whenBitbucketReturnedTheRepository() throws IOException {
        found(response(FULL_NAME, "{r-1}"));

        final Repository loaded = sut.refresh();

        assertThat(loaded.id()).isEqualTo("{r-1}");
    }

    @Test
    void workspace_shouldComeFromTheFullName_whenTheForkIsInAnotherOne() throws IOException {
        final BitbucketRepository forked = response("other/my-fork", "{r-2}");
        when(bitbucket.repositories().createRepositoryFork(eq(WORKSPACE), eq(SLUG), any()))
                .thenReturn(forked);

        final Repository fork = sut.fork("other", "my-fork");

        assertSoftly(softly -> {
            softly.assertThat(fork.workspace().slug()).isEqualTo("other");
            softly.assertThat(fork.id()).isEqualTo("{r-2}");
        });
    }

    @Test
    void find_shouldAddressTheRepositoryByUuid_whenCalledOnAHandle() throws IOException {
        final BitbucketRepository response = response(FULL_NAME, "{r-1}");
        found(response);

        final Repository result = sut.find().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo("{r-1}");
            softly.assertThat(result.response()).isSameAs(response);
            softly.assertThat(sut.id()).isEqualTo(SLUG);
        });
    }

    @Test
    void find_shouldKeepTheWorkspace_whenTheResponseHasNoFullName() throws IOException {
        found(response(null, "{r-1}"));

        final Repository result = sut.find().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(result.workspace().slug()).isEqualTo(WORKSPACE);
            softly.assertThat(result.id()).isEqualTo("{r-1}");
        });
    }

    @Test
    void find_shouldThrowIllegalArgumentException_whenTheResponseNamesNoRepository() throws IOException {
        found(response(null, " "));

        final Throwable thrown = catchThrowable(() -> sut.find());

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no id");
    }

    @Test
    void find_shouldUseTheSlugOfTheFullName_whenTheResponseHasNoUuid() throws IOException {
        found(response("my-workspace/renamed", " "));

        final Repository result = sut.find().orElseThrow();

        assertThat(result.id()).isEqualTo("renamed");
    }

    @Test
    void find_shouldBeEmpty_whenBitbucketHasNoRepository() throws IOException {
        when(bitbucket.repositories().getRepository(WORKSPACE, SLUG)).thenReturn(Optional.empty());

        final Optional<Repository> result = sut.find();

        assertThat(result).isEmpty();
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheRepositoryIsGone() throws IOException {
        when(bitbucket.repositories().getRepository(WORKSPACE, SLUG)).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Repository my-workspace/my-repo is gone");
    }

    @Test
    void response_shouldThrowIllegalStateException_whenTheRepositoryIsAHandle() {
        final Throwable thrown = catchThrowable(sut::response);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Repository my-workspace/my-repo is not loaded; call find()");
    }

    @Test
    void accessors_shouldReadTheResponse_whenTheRepositoryIsLoaded() throws IOException {
        final BitbucketRepository response = response(FULL_NAME, "{r-1}");
        final BitbucketBranch main = mock(BitbucketBranch.class);
        when(main.name()).thenReturn("main");
        when(response.name()).thenReturn("My repo");
        when(response.description()).thenReturn("About");
        when(response.language()).thenReturn("java");
        when(response.isPrivate()).thenReturn(true);
        when(response.size()).thenReturn(42L);
        when(response.forkPolicy()).thenReturn(BitbucketRepositoryForkPolicy.NO_FORKS);
        when(response.mainbranch()).thenReturn(main);
        when(response.createdOn()).thenReturn(Instant.parse("2020-01-02T03:04:05Z"));
        when(response.updatedOn()).thenReturn(Instant.parse("2021-01-02T03:04:05Z"));
        found(response);

        final Repository loaded = sut.refresh();

        assertSoftly(softly -> {
            softly.assertThat(loaded.fullName()).contains(FULL_NAME);
            softly.assertThat(loaded.name()).contains("My repo");
            softly.assertThat(loaded.description()).contains("About");
            softly.assertThat(loaded.language()).contains("java");
            softly.assertThat(loaded.isPrivate()).isTrue();
            softly.assertThat(loaded.size()).hasValue(42L);
            softly.assertThat(loaded.forkPolicy()).contains(BitbucketRepositoryForkPolicy.NO_FORKS);
            softly.assertThat(loaded.defaultBranch()).contains("main");
            softly.assertThat(loaded.createdAt()).contains(Instant.parse("2020-01-02T03:04:05Z"));
            softly.assertThat(loaded.updatedAt()).contains(Instant.parse("2021-01-02T03:04:05Z"));
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasNoValues() throws IOException {
        final BitbucketRepository response = response(null, "{r-1}");
        when(response.size()).thenReturn(null);
        when(response.isPrivate()).thenReturn(null);
        found(response);

        final Repository loaded = sut.refresh();

        assertSoftly(softly -> {
            softly.assertThat(loaded.fullName()).isEmpty();
            softly.assertThat(loaded.name()).isEmpty();
            softly.assertThat(loaded.description()).isEmpty();
            softly.assertThat(loaded.language()).isEmpty();
            softly.assertThat(loaded.isPrivate()).isFalse();
            softly.assertThat(loaded.size()).isEmpty();
            softly.assertThat(loaded.forkPolicy()).isEmpty();
            softly.assertThat(loaded.defaultBranch()).isEmpty();
            softly.assertThat(loaded.createdAt()).isEmpty();
            softly.assertThat(loaded.updatedAt()).isEmpty();
        });
    }

    @Test
    void defaultBranch_shouldBeEmpty_whenTheBranchHasNoName() throws IOException {
        final BitbucketRepository response = response(FULL_NAME, "{r-1}");
        final BitbucketBranch unnamed = mock(BitbucketBranch.class);
        when(response.mainbranch()).thenReturn(unnamed);
        found(response);

        final Repository loaded = sut.refresh();

        assertThat(loaded.defaultBranch()).isEmpty();
    }

    @Test
    void project_shouldBeAHandleInTheSameWorkspace_whenTheResponseHasOne() throws IOException {
        final BitbucketRepository response = response(FULL_NAME, "{r-1}");
        final BitbucketProject project = project("PRJ");
        when(response.project()).thenReturn(project);
        found(response);

        final Project result = sut.refresh().project().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(result.key()).isEqualTo("PRJ");
            softly.assertThat(result.workspace().slug()).isEqualTo(WORKSPACE);
            softly.assertThat(catchThrowable(result::response)).isInstanceOf(IllegalStateException.class);
        });
    }

    @Test
    void project_shouldBeEmpty_whenTheResponseHasNone() throws IOException {
        found(response(FULL_NAME, "{r-1}"));

        final Optional<Project> result = sut.refresh().project();

        assertThat(result).isEmpty();
    }

    @Test
    void project_shouldBeEmpty_whenTheKeyIsMissingOrBlank() throws IOException {
        final BitbucketRepository response = response(FULL_NAME, "{r-1}");
        final BitbucketProject keyless = project(null);
        final BitbucketProject blank = project(" ");
        when(response.project()).thenReturn(keyless, blank);
        found(response);
        final Repository loaded = sut.refresh();

        final Optional<Project> first = loaded.project();
        final Optional<Project> second = loaded.project();

        assertSoftly(softly -> {
            softly.assertThat(first).isEmpty();
            softly.assertThat(second).isEmpty();
        });
    }

    @Test
    void parent_shouldBeAHandle_whenTheResponseNamesOne() throws IOException {
        final BitbucketRepository response = response(FULL_NAME, "{r-1}");
        final BitbucketRepository parent = response("upstream/repo", "{r-0}");
        when(response.parent()).thenReturn(parent);
        found(response);

        final Repository result = sut.refresh().parent().orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(result.workspace().slug()).isEqualTo("upstream");
            softly.assertThat(result.id()).isEqualTo("{r-0}");
            softly.assertThat(catchThrowable(result::response))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Repository upstream/{r-0} is not loaded; call find()");
        });
    }

    @Test
    void parent_shouldBeEmpty_whenTheResponseHasNone() throws IOException {
        found(response(FULL_NAME, "{r-1}"));

        final Optional<Repository> result = sut.refresh().parent();

        assertThat(result).isEmpty();
    }

    @Test
    void delete_shouldSendOneRequest_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.repositories()).deleteRepository(WORKSPACE, SLUG);
    }

    @Test
    void fork_shouldSendTheNameAndTheSourceWorkspace_whenNoWorkspaceIsGiven() throws IOException {
        final BitbucketRepository forked = response("my-workspace/my-fork", "{r-2}");
        when(bitbucket.repositories().createRepositoryFork(eq(WORKSPACE), eq(SLUG), any()))
                .thenReturn(forked);

        final Repository fork = sut.fork("my-fork");

        final BitbucketCreateRepositoryForkPayload payload = sentFork();
        assertSoftly(softly -> {
            softly.assertThat(payload.name()).isEqualTo("my-fork");
            softly.assertThat(payload.workspace().slug()).isEqualTo(WORKSPACE);
            softly.assertThat(fork.response()).isSameAs(forked);
        });
    }

    @Test
    void fork_shouldSendTheTargetWorkspace_whenOneIsGiven() throws IOException {
        final BitbucketRepository forked = response("other/my-fork", "{r-2}");
        when(bitbucket.repositories().createRepositoryFork(eq(WORKSPACE), eq(SLUG), any()))
                .thenReturn(forked);

        sut.fork("other", "my-fork");

        assertThat(sentFork().workspace().slug()).isEqualTo("other");
    }

    @Test
    void fork_shouldReturnARepositoryOfTheTargetWorkspace_whenTheResponseHasNoFullName() throws IOException {
        final BitbucketRepository forked = response(null, "{r-2}");
        when(bitbucket.repositories().createRepositoryFork(eq(WORKSPACE), eq(SLUG), any()))
                .thenReturn(forked);

        final Repository fork = sut.fork("other", "my-fork");

        assertSoftly(softly -> {
            softly.assertThat(fork.workspace().slug()).isEqualTo("other");
            softly.assertThat(fork.id()).isEqualTo("{r-2}");
        });
    }

    @Test
    void fork_shouldThrowBeforeAnyRequest_whenAnArgumentIsBlank() {
        final BitbucketRepositoriesApi api = bitbucket.repositories();

        final Throwable workspace = catchThrowable(() -> sut.fork(" ", "my-fork"));
        final Throwable name = catchThrowable(() -> sut.fork(" "));

        assertSoftly(softly -> {
            softly.assertThat(workspace)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("workspace");
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
        });
        verifyNoInteractions(api);
    }

    @Test
    void forks_shouldReturnLoadedRepositories_whenTheyNameThemselves() throws IOException {
        final BitbucketRepository fork = response("other/my-fork", "{r-2}");
        final BitbucketRepository nameless =
                BitbucketRepositoryBuilder.builder().uuid("{r-3}").build();
        when(bitbucket.repositories().listRepositoryForks(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(nameless, fork));

        final List<Repository> forks = sut.forks().toList();

        assertSoftly(softly -> {
            softly.assertThat(forks).extracting(Repository::id).containsExactly("{r-2}");
            softly.assertThat(forks)
                    .extracting(entry -> entry.workspace().slug())
                    .containsExactly("other");
            softly.assertThat(forks).extracting(Repository::response).containsExactly(fork);
        });
    }

    @Test
    void watchers_shouldReturnUserHandles_whenTheAccountsHaveAnId() throws IOException {
        final BitbucketAccount watcher = account("{u-1}");
        final BitbucketAccount nameless = account(null);
        when(bitbucket.repositories().listRepositoryWatchers(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(watcher, nameless));

        final Stream<User> watchers = sut.watchers();

        assertThat(watchers).extracting(User::id).containsExactly("{u-1}");
    }

    @Test
    void defaultReviewers_shouldReturnUserHandles_whenTheAccountsHaveAnId() throws IOException {
        final BitbucketAccount reviewer = account("{u-1}");
        final BitbucketAccount nameless = account(null);
        when(bitbucket.pullRequests().listDefaultReviewers(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(reviewer, nameless));

        final Stream<User> reviewers = sut.defaultReviewers();

        assertThat(reviewers).extracting(User::id).containsExactly("{u-1}");
    }

    @Test
    void effectiveDefaultReviewers_shouldLeaveOutEntries_whenTheyHaveNoUser() throws IOException {
        final BitbucketUser user = mock(BitbucketUser.class);
        when(user.uuid()).thenReturn("{u-1}");
        final BitbucketDefaultReviewerAndType reviewer = mock(BitbucketDefaultReviewerAndType.class);
        when(reviewer.user()).thenReturn(user);
        final BitbucketDefaultReviewerAndType userless = mock(BitbucketDefaultReviewerAndType.class);
        when(bitbucket.pullRequests().listEffectiveDefaultReviewers(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(userless, reviewer));

        final Stream<User> reviewers = sut.effectiveDefaultReviewers();

        assertThat(reviewers).extracting(User::id).containsExactly("{u-1}");
    }

    @Test
    void defaultReviewer_shouldReturnAUserHandle_whenTheUserIsOne() throws IOException {
        final BitbucketAccount reviewer = account("{u-1}");
        when(bitbucket.pullRequests().getDefaultReviewer(WORKSPACE, SLUG, "{u-1}"))
                .thenReturn(Optional.of(reviewer));

        final Optional<User> result = sut.defaultReviewer("{u-1}");

        assertThat(result.map(User::id)).contains("{u-1}");
    }

    @Test
    void defaultReviewer_shouldBeEmpty_whenTheUserIsNone() throws IOException {
        when(bitbucket.pullRequests().getDefaultReviewer(WORKSPACE, SLUG, "{u-1}"))
                .thenReturn(Optional.empty());

        final Optional<User> result = sut.defaultReviewer("{u-1}");

        assertThat(result).isEmpty();
    }

    @Test
    void addDefaultReviewer_shouldReturnAHandle_whenBitbucketAddsTheUser() throws IOException {
        final BitbucketAccount added = account("{u-1}");
        when(added.displayName()).thenReturn("Ada");
        when(added.nickname()).thenReturn("ada");
        when(bitbucket.pullRequests().addDefaultReviewer(WORKSPACE, SLUG, "{u-1}"))
                .thenReturn(added);

        final User result = sut.addDefaultReviewer("{u-1}");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo("{u-1}");
            softly.assertThat(result.displayName()).contains("Ada");
            softly.assertThat(result.nickname()).contains("ada");
        });
    }

    @Test
    void removeDefaultReviewer_shouldSendOneRequest_whenCalled() throws IOException {
        sut.removeDefaultReviewer("{u-1}");

        verify(bitbucket.pullRequests()).deleteDefaultReviewer(WORKSPACE, SLUG, "{u-1}");
    }

    @Test
    void defaultReviewerCalls_shouldThrowBeforeAnyRequest_whenTheUserIdIsBlank() {
        final BitbucketPullRequestsApi api = bitbucket.pullRequests();

        final Throwable get = catchThrowable(() -> sut.defaultReviewer(" "));
        final Throwable add = catchThrowable(() -> sut.addDefaultReviewer(" "));
        final Throwable remove = catchThrowable(() -> sut.removeDefaultReviewer(" "));

        assertSoftly(softly -> {
            softly.assertThat(get).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("userId");
            softly.assertThat(add).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("userId");
            softly.assertThat(remove)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("userId");
        });
        verifyNoInteractions(api);
    }

    @Test
    void uploadDownload_shouldSendOneForm_whenCalled() throws IOException {
        sut.uploadDownload("a.zip", new byte[] {1});

        final ArgumentCaptor<MultipartFormData> form = ArgumentCaptor.forClass(MultipartFormData.class);
        verify(bitbucket.downloads()).createDownloadArtifact(eq(WORKSPACE), eq(SLUG), form.capture());
        assertThat(form.getValue().contentType()).startsWith("multipart/form-data");
    }

    @Test
    void uploadDownload_shouldThrowIllegalArgumentException_whenTheNameHasADoubleQuote() {
        final Throwable thrown = catchThrowable(() -> sut.uploadDownload("a\"b.zip", new byte[0]));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("double quote");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void download_shouldReturnTheNumberOfBytes_whenBitbucketHasTheFile() throws IOException {
        final OutputStream out = new ByteArrayOutputStream();
        when(bitbucket.downloads().getDownloadArtifactLink(WORKSPACE, SLUG, "a.zip", out))
                .thenReturn(7L);

        final long written = sut.download("a.zip", out);

        assertThat(written).isEqualTo(7L);
    }

    @Test
    void deleteDownload_shouldSendOneRequest_whenCalled() throws IOException {
        sut.deleteDownload("a.zip");

        verify(bitbucket.downloads()).deleteDownloadArtifact(WORKSPACE, SLUG, "a.zip");
    }

    @Test
    void downloadCalls_shouldThrowBeforeAnyRequest_whenAnArgumentIsMissing() {
        final BitbucketDownloadsApi api = bitbucket.downloads();

        final Throwable name = catchThrowable(() -> sut.uploadDownload(" ", new byte[0]));
        final Throwable content = catchThrowable(() -> sut.uploadDownload("a.zip", null));
        final Throwable out = catchThrowable(() -> sut.download("a.zip", null));
        final Throwable downloaded = catchThrowable(() -> sut.download(" ", new ByteArrayOutputStream()));
        final Throwable deleted = catchThrowable(() -> sut.deleteDownload(" "));

        assertSoftly(softly -> {
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("filename");
            softly.assertThat(content).isInstanceOf(NullPointerException.class).hasMessageContaining("content");
            softly.assertThat(out).isInstanceOf(NullPointerException.class).hasMessageContaining("out");
            softly.assertThat(downloaded)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("filename");
            softly.assertThat(deleted)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("filename");
        });
        verifyNoInteractions(api);
    }

    @Test
    void pullRequest_shouldReturnThePullRequest_whenBitbucketHasIt() throws IOException {
        final BitbucketPullRequest response = pullRequest(7L);
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 7L)).thenReturn(Optional.of(response));

        final PullRequest result = sut.pullRequest(7L).orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(result.repository()).isSameAs(sut);
            softly.assertThat(result.id()).isEqualTo(7L);
            softly.assertThat(result.response()).isSameAs(response);
        });
    }

    @Test
    void pullRequest_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 7L)).thenReturn(Optional.empty());

        final Optional<PullRequest> result = sut.pullRequest(7L);

        assertThat(result).isEmpty();
    }

    @Test
    void pullRequests_shouldLoadEachOne_whenStreamed() throws IOException {
        listed(pullRequest(1L), pullRequest(2L), pullRequest(3L));
        final BitbucketPullRequest first = pullRequest(1L);
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 1L)).thenReturn(Optional.of(first));
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 2L)).thenReturn(Optional.of(pullRequest(2L)));

        final List<PullRequest> result = sut.pullRequests().limit(2).toList();

        assertSoftly(softly -> {
            softly.assertThat(result).extracting(PullRequest::id).containsExactly(1L, 2L);
            softly.assertThat(result.getFirst().response()).isSameAs(first);
        });
        verify(bitbucket.pullRequests()).getPullRequest(WORKSPACE, SLUG, 1L);
        verify(bitbucket.pullRequests()).getPullRequest(WORKSPACE, SLUG, 2L);
        verify(bitbucket.pullRequests(), never()).getPullRequest(WORKSPACE, SLUG, 3L);
    }

    @Test
    void pullRequests_shouldSkipOne_whenItIsGoneBeforeItIsLoaded() throws IOException {
        listed(pullRequest(1L), pullRequest(null), pullRequest(2L));
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 1L)).thenReturn(Optional.empty());
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 2L)).thenReturn(Optional.of(pullRequest(2L)));

        final Stream<PullRequest> result = sut.pullRequests();

        assertThat(result).extracting(PullRequest::id).containsExactly(2L);
    }

    @Test
    void pullRequests_shouldSendNoLookup_whenTheStreamIsNotConsumed() throws IOException {
        listed(pullRequest(1L));

        final Stream<PullRequest> result = sut.pullRequests();

        assertThat(result).isNotNull();
        verify(bitbucket.pullRequests(), never()).getPullRequest(any(), any(), anyLong());
    }

    @Test
    void pullRequests_shouldThrowUncheckedIOException_whenALookupFails() throws IOException {
        listed(pullRequest(1L));
        final IOException failure = new IOException("broken");
        when(bitbucket.pullRequests().getPullRequest(WORKSPACE, SLUG, 1L)).thenThrow(failure);
        final Stream<PullRequest> result = sut.pullRequests();

        final Throwable thrown = catchThrowable(result::toList);

        assertThat(thrown).isInstanceOf(UncheckedIOException.class).hasCause(failure);
    }

    @Test
    void pullRequests_shouldThrowNullPointerException_whenTheFilterIsNull() {
        final Throwable thrown = catchThrowable(() -> sut.pullRequests(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("filter");
    }

    @Test
    void newPullRequest_shouldThrowBeforeAnyRequest_whenAnArgumentIsBlank() {
        final Throwable title = catchThrowable(() -> sut.newPullRequest(" ", "feature"));
        final Throwable branch = catchThrowable(() -> sut.newPullRequest("Title", " "));

        assertSoftly(softly -> {
            softly.assertThat(title)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("title");
            softly.assertThat(branch)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("sourceBranch");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void pullRequestActivity_shouldReturnTheEntries_whenBitbucketListsThem() throws IOException {
        final BitbucketPullRequestActivity entry = new BitbucketPullRequestActivity(null, null, null, null);
        when(bitbucket.pullRequests().listRepositoryPullRequestActivityLog(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(entry));

        final Stream<BitbucketPullRequestActivity> result = sut.pullRequestActivity();

        assertThat(result).containsExactly(entry);
    }

    @Test
    void pipelineSchedules_shouldLeaveOutEntries_whenTheyHaveNoUuid() throws IOException {
        when(bitbucket.pipelines().listRepositoryPipelineSchedules("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(
                        BitbucketPipelineScheduleBuilder.builder().build(),
                        BitbucketPipelineScheduleBuilder.builder().uuid(" ").build(),
                        BitbucketPipelineScheduleBuilder.builder().uuid("{c-1}").build()));

        final var result = BitbucketSdk.of(bitbucket)
                .repository("my-workspace", "my-repo")
                .pipelineSchedules()
                .toList();

        assertThat(result).extracting(PipelineSchedule::id).containsExactly("{c-1}");
    }

    @Test
    void pipelineSchedule_shouldGiveTheSchedule_whenItExists() throws IOException {
        final BitbucketPipelineSchedule found =
                BitbucketPipelineScheduleBuilder.builder().uuid("{c-1}").build();
        when(bitbucket.pipelines().getRepositoryPipelineSchedule(WORKSPACE, SLUG, "{c-1}"))
                .thenReturn(Optional.of(found));

        final var result =
                BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG).pipelineSchedule("{c-1}");

        assertThat(result)
                .hasValueSatisfying(schedule -> assertThat(schedule.response()).isSameAs(found));
    }

    @Test
    void pipelineSchedule_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineSchedule("my-workspace", "my-repo", "{c-1}"))
                .thenReturn(Optional.empty());

        final var result =
                BitbucketSdk.of(bitbucket).repository("my-workspace", "my-repo").pipelineSchedule("{c-1}");

        assertThat(result).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void pipelineSchedule_shouldSendNoRequest_whenTheIdIsMissing(final String id) {
        final Throwable thrown = catchThrowable(() ->
                BitbucketSdk.of(bitbucket).repository("my-workspace", "my-repo").pipelineSchedule(id));

        assertThat(thrown).hasMessageContaining("scheduleId");
        verifyNoInteractions(bitbucket);
    }

    private void listed(final BitbucketPullRequest... pullRequests) throws IOException {
        when(bitbucket
                        .pullRequests()
                        .listRepositoryPullRequests(WORKSPACE, SLUG, BitbucketListRepositoryPullRequestsFilter.empty())
                        .stream())
                .thenReturn(Stream.of(pullRequests));
    }

    private static BitbucketPullRequest pullRequest(final Long id) {
        return BitbucketPullRequestBuilder.builder().id(id).build();
    }

    private void found(final BitbucketRepository response) throws IOException {
        when(bitbucket.repositories().getRepository(WORKSPACE, SLUG)).thenReturn(Optional.of(response));
    }

    private BitbucketCreateRepositoryForkPayload sentFork() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryForkPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateRepositoryForkPayload.class);
        verify(bitbucket.repositories()).createRepositoryFork(eq(WORKSPACE), eq(SLUG), payload.capture());
        return payload.getValue();
    }

    private static BitbucketRepository response(final String fullName, final String uuid) {
        final BitbucketRepository response = mock(BitbucketRepository.class);
        when(response.fullName()).thenReturn(fullName);
        when(response.uuid()).thenReturn(uuid);
        return response;
    }

    private static BitbucketProject project(final String key) {
        final BitbucketProject project = mock(BitbucketProject.class);
        when(project.key()).thenReturn(key);
        return project;
    }

    private static BitbucketAccount account(final String uuid) {
        final BitbucketAccount account = mock(BitbucketAccount.class);
        when(account.uuid()).thenReturn(uuid);
        return account;
    }

    @Test
    void pipeline_shouldReturnTheObject_whenBitbucketHasIt() throws IOException {
        when(bitbucket.pipelines().getPipelineForRepository(WORKSPACE, SLUG, "{p-1}"))
                .thenReturn(Optional.of(
                        BitbucketPipelineBuilder.builder().uuid("{p-1}").build()));
        when(bitbucket.pipelines().getRepositoryPipelineSchedule(WORKSPACE, SLUG, "{s-1}"))
                .thenReturn(Optional.of(
                        BitbucketPipelineScheduleBuilder.builder().uuid("{s-1}").build()));
        when(bitbucket.pipelines().getRepositoryRunner(WORKSPACE, SLUG, "{r-1}"))
                .thenReturn(Optional.of(
                        BitbucketPipelineRunnerBuilder.builder().uuid("{r-1}").build()));

        final Optional<Pipeline> pipeline = sut.pipeline("{p-1}");
        final Optional<PipelineSchedule> schedule = sut.pipelineSchedule("{s-1}");
        final Optional<Runner> runner = sut.runner("{r-1}");

        assertSoftly(softly -> {
            softly.assertThat(pipeline).map(Pipeline::id).contains("{p-1}");
            softly.assertThat(schedule).map(PipelineSchedule::id).contains("{s-1}");
            softly.assertThat(runner).map(Runner::id).contains("{r-1}");
        });
    }

    @Test
    void environment_shouldReturnTheObject_whenBitbucketHasIt() throws IOException {
        when(bitbucket.deployments().getEnvironmentForRepository(WORKSPACE, SLUG, "{e-1}"))
                .thenReturn(Optional.of(BitbucketDeploymentEnvironmentBuilder.builder()
                        .uuid("{e-1}")
                        .build()));
        when(bitbucket.deployments().getDeploymentForRepository(WORKSPACE, SLUG, "{d-1}"))
                .thenReturn(Optional.of(
                        BitbucketDeploymentBuilder.builder().uuid("{d-1}").build()));

        final Optional<Environment> environment = sut.environment("{e-1}");
        final Optional<Deployment> deployment = sut.deployment("{d-1}");

        assertSoftly(softly -> {
            softly.assertThat(environment).map(Environment::id).contains("{e-1}");
            softly.assertThat(deployment).map(Deployment::id).contains("{d-1}");
        });
    }

    @Test
    void branch_shouldReturnTheObject_whenBitbucketHasIt() throws IOException {
        when(bitbucket.refs().getBranch(WORKSPACE, SLUG, "main"))
                .thenReturn(Optional.of(
                        BitbucketBranchBuilder.builder().name("main").build()));
        when(bitbucket.refs().getTag(WORKSPACE, SLUG, "v1"))
                .thenReturn(Optional.of(BitbucketTagBuilder.builder().name("v1").build()));
        when(bitbucket.commits().getCommit(WORKSPACE, SLUG, "abc1234"))
                .thenReturn(Optional.of(
                        BitbucketCommitBuilder.builder().hash("abc1234").build()));

        final Optional<Branch> branch = sut.branch("main");
        final Optional<Tag> tag = sut.tag("v1");
        final Optional<Commit> commit = sut.commit("abc1234");

        assertSoftly(softly -> {
            softly.assertThat(branch).map(Branch::name).contains("main");
            softly.assertThat(tag).map(Tag::name).contains("v1");
            softly.assertThat(commit).map(Commit::sha).contains("abc1234");
        });
    }

    @Test
    void deployKeys_shouldLeaveOutAnEntryWithoutAnId_whenListed() throws IOException {
        when(bitbucket.deployments().listRepositoryDeployKeys(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(
                        BitbucketDeployKeyBuilder.builder().build(),
                        BitbucketDeployKeyBuilder.builder().id(7L).build()));

        final List<Long> ids = sut.deployKeys().map(DeployKey::id).toList();

        assertThat(ids).containsExactly(7L);
    }

    @Test
    void deployKey_shouldReturnTheKey_whenBitbucketHasIt() throws IOException {
        when(bitbucket.deployments().getRepositoryDeployKey(WORKSPACE, SLUG, "7"))
                .thenReturn(
                        Optional.of(BitbucketDeployKeyBuilder.builder().id(7L).build()));

        final Optional<DeployKey> found = sut.deployKey(7);

        assertThat(found).map(DeployKey::id).contains(7L);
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
        when(bitbucket.deployments().getRepositoryDeployKey(WORKSPACE, SLUG, "7"))
                .thenReturn(Optional.empty());

        final Optional<DeployKey> found = sut.deployKey(7);

        assertThat(found).isEmpty();
    }

    @Test
    void addDeployKey_shouldReturnTheKey_whenBitbucketCreatesIt() throws IOException {
        when(bitbucket.deployments().createRepositoryDeployKey(eq(WORKSPACE), eq(SLUG), any()))
                .thenReturn(BitbucketDeployKeyBuilder.builder().id(7L).build());

        final DeployKey added = sut.addDeployKey("ci", "ssh-ed25519 AAAA");

        assertThat(added.id()).isEqualTo(7L);
    }

    @Test
    void settingsInheritance_shouldGiveTheFlags_whenBitbucketHasThem() throws IOException {
        final BitbucketRepositoryInheritanceState state = BitbucketRepositoryInheritanceStateBuilder.builder()
                .branchingModel(true)
                .build();
        when(bitbucket.repositories().getRepositorySettingsInheritance(WORKSPACE, SLUG))
                .thenReturn(Optional.of(state));

        final Optional<BitbucketRepositoryInheritanceState> result = sut.settingsInheritance();

        assertThat(result).containsSame(state);
    }

    @Test
    void settingsInheritance_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.repositories().getRepositorySettingsInheritance(WORKSPACE, SLUG))
                .thenReturn(Optional.empty());

        final Optional<BitbucketRepositoryInheritanceState> result = sut.settingsInheritance();

        assertThat(result).isEmpty();
    }

    @Test
    void updateSettingsInheritance_shouldSendTheSettings_whenCalled() throws IOException {
        final BitbucketUpdateRepositorySettingsInheritancePayload settings =
                BitbucketUpdateRepositorySettingsInheritancePayloadBuilder.builder()
                        .branchingModel(true)
                        .build();

        sut.updateSettingsInheritance(settings);

        verify(bitbucket.repositories()).updateRepositorySettingsInheritance(WORKSPACE, SLUG, settings);
    }

    @Test
    void updateSettingsInheritance_shouldThrowNullPointerException_whenTheSettingsAreNull() {
        final Throwable thrown = catchThrowable(() -> sut.updateSettingsInheritance(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }
}
