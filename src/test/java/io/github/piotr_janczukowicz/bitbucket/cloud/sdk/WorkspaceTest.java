package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpoint;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWorkspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcConfigurationResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcKeysResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcKeysResponseKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketListRepositoriesInWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.snippets.BitbucketListSnippetsInWorkspaceFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketGetWorkspaceSystemGpgPublicKeyResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListWorkspacePullRequestsForUserFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketListWorkspacePullRequestsForUserFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseMatchedFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceAccess;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceBase;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.Snippet;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class WorkspaceTest {

    private static final String SLUG = "my-workspace";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);

    @Test
    void workspace_shouldReturnAHandleWithoutARequest_whenCalled() {
        final Workspace workspace = sdk.workspace(SLUG);

        assertThat(workspace.slug()).isEqualTo(SLUG);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void workspace_shouldThrowNullPointerException_whenTheSlugIsNull() {
        final Throwable thrown = catchThrowable(() -> sdk.workspace(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("slug");
    }

    @Test
    void workspace_shouldThrowIllegalArgumentException_whenTheSlugIsBlank() {
        final Throwable thrown = catchThrowable(() -> sdk.workspace(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("slug");
    }

    @Test
    void workspaces_shouldReturnHandlesBySlug_whenBitbucketListsThem() throws IOException {
        final BitbucketWorkspaceAccess first = access("first");
        final BitbucketWorkspaceAccess second = access("second");
        when(bitbucket.workspaces().listWorkspacesForCurrentUser().stream()).thenReturn(Stream.of(first, second));

        final List<Workspace> workspaces = sdk.workspaces().toList();

        assertThat(workspaces).extracting(Workspace::slug).containsExactly("first", "second");
    }

    @Test
    void workspaces_shouldSkipEntriesWithoutASlug_whenOneHasNone() throws IOException {
        final BitbucketWorkspaceAccess withoutWorkspace = mock(BitbucketWorkspaceAccess.class);
        final BitbucketWorkspaceAccess withoutSlug = access(null);
        final BitbucketWorkspaceAccess blank = access(" ");
        final BitbucketWorkspaceAccess named = access(SLUG);
        when(bitbucket.workspaces().listWorkspacesForCurrentUser().stream())
                .thenReturn(Stream.of(withoutWorkspace, withoutSlug, blank, named));

        final List<Workspace> workspaces = sdk.workspaces().toList();

        assertThat(workspaces).extracting(Workspace::slug).containsExactly(SLUG);
    }

    @Test
    void find_shouldReturnALoadedWorkspace_whenBitbucketHasIt() throws IOException {
        final BitbucketWorkspace response = response("renamed");
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.of(response));

        final Optional<Workspace> found = sdk.workspace(SLUG).find();

        assertSoftly(softly -> {
            softly.assertThat(found.map(Workspace::response)).containsSame(response);
            softly.assertThat(found.map(Workspace::slug)).contains("renamed");
        });
    }

    @Test
    void find_shouldBeEmpty_whenBitbucketHasNoWorkspace() throws IOException {
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.empty());

        final Optional<Workspace> found = sdk.workspace(SLUG).find();

        assertThat(found).isEmpty();
    }

    @Test
    void refresh_shouldReturnTheLoadedWorkspace_whenBitbucketHasIt() throws IOException {
        final BitbucketWorkspace response = response(SLUG);
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.of(response));

        final Workspace refreshed = sdk.workspace(SLUG).refresh();

        assertThat(refreshed.response()).isSameAs(response);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheWorkspaceIsGone() throws IOException {
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> sdk.workspace(SLUG).refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Workspace my-workspace is gone");
    }

    @Test
    void accessors_shouldReadTheResponse_whenTheWorkspaceIsLoaded() throws IOException {
        final BitbucketWorkspace response = response(SLUG);
        when(response.name()).thenReturn("My workspace");
        when(response.uuid()).thenReturn("{w-1}");
        when(response.isPrivate()).thenReturn(true);
        when(response.createdOn()).thenReturn(Instant.parse("2020-01-02T03:04:05Z"));
        when(response.updatedOn()).thenReturn(Instant.parse("2021-01-02T03:04:05Z"));
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.of(response));

        final Workspace sut = sdk.workspace(SLUG).refresh();

        assertSoftly(softly -> {
            softly.assertThat(sut.name()).contains("My workspace");
            softly.assertThat(sut.uuid()).contains("{w-1}");
            softly.assertThat(sut.isPrivate()).isTrue();
            softly.assertThat(sut.createdAt()).contains(Instant.parse("2020-01-02T03:04:05Z"));
            softly.assertThat(sut.updatedAt()).contains(Instant.parse("2021-01-02T03:04:05Z"));
        });
    }

    @Test
    void isPrivate_shouldBeTrue_whenBitbucketSendsTrue() throws IOException {
        final BitbucketWorkspace response = response(SLUG);
        when(response.isPrivate()).thenReturn(true);
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.of(response));

        final boolean isPrivate = sdk.workspace(SLUG).refresh().isPrivate();

        assertThat(isPrivate).isTrue();
    }

    @Test
    void isPrivate_shouldBeFalse_whenBitbucketSendsFalse() throws IOException {
        final BitbucketWorkspace response = response(SLUG);
        when(response.isPrivate()).thenReturn(false);
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.of(response));

        final boolean isPrivate = sdk.workspace(SLUG).refresh().isPrivate();

        assertThat(isPrivate).isFalse();
    }

    @Test
    void isPrivate_shouldBeFalse_whenBitbucketDoesNotSendIt() throws IOException {
        final BitbucketWorkspace response = response(SLUG);
        when(response.isPrivate()).thenReturn(null);
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.of(response));

        final boolean isPrivate = sdk.workspace(SLUG).refresh().isPrivate();

        assertThat(isPrivate).isFalse();
    }

    @Test
    void accessors_shouldBeEmpty_whenBitbucketLeavesTheFieldsOut() throws IOException {
        final BitbucketWorkspace response = response(SLUG);
        when(bitbucket.workspaces().getWorkspace(SLUG)).thenReturn(Optional.of(response));

        final Workspace sut = sdk.workspace(SLUG).refresh();

        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEmpty();
            softly.assertThat(sut.uuid()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void name_shouldThrowIllegalStateException_whenTheWorkspaceIsAHandle() {
        final Workspace sut = sdk.workspace(SLUG);

        final Throwable thrown = catchThrowable(sut::name);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Workspace my-workspace is not loaded; call find()");
    }

    @Test
    void project_shouldReturnAHandleWithoutARequest_whenCalled() {
        final Workspace sut = sdk.workspace(SLUG);

        final Project project = sut.project("PRJ");

        assertSoftly(softly -> {
            softly.assertThat(project.key()).isEqualTo("PRJ");
            softly.assertThat(project.workspace()).isSameAs(sut);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void project_shouldThrowIllegalArgumentException_whenTheKeyIsBlank() {
        final Throwable thrown = catchThrowable(() -> sdk.workspace(SLUG).project(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("key");
    }

    @Test
    void projects_shouldReturnLoadedProjects_whenBitbucketListsThem() throws IOException {
        final BitbucketProject listed = mock(BitbucketProject.class);
        when(listed.key()).thenReturn("PRJ");
        when(bitbucket.workspaces().listProjects(SLUG).stream()).thenReturn(Stream.of(listed));

        final List<Project> projects = sdk.workspace(SLUG).projects().toList();

        assertSoftly(softly -> {
            softly.assertThat(projects).extracting(Project::key).containsExactly("PRJ");
            softly.assertThat(projects).extracting(Project::response).containsExactly(listed);
        });
    }

    @Test
    void projects_shouldSkipEntriesWithoutAKey_whenOneHasNone() throws IOException {
        final BitbucketProject withoutKey = mock(BitbucketProject.class);
        final BitbucketProject blank = mock(BitbucketProject.class);
        when(blank.key()).thenReturn(" ");
        when(bitbucket.workspaces().listProjects(SLUG).stream()).thenReturn(Stream.of(withoutKey, blank));

        final List<Project> projects = sdk.workspace(SLUG).projects().toList();

        assertThat(projects).isEmpty();
    }

    @Test
    void newProject_shouldThrowIllegalArgumentException_whenTheKeyIsBlank() {
        final Throwable thrown = catchThrowable(() -> sdk.workspace(SLUG).newProject(" ", "Name"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("key");
    }

    @Test
    void newProject_shouldThrowNullPointerException_whenTheNameIsNull() {
        final Throwable thrown = catchThrowable(() -> sdk.workspace(SLUG).newProject("PRJ", null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("name");
    }

    private static BitbucketWorkspaceAccess access(final String slug) {
        final BitbucketWorkspaceBase workspace = mock(BitbucketWorkspaceBase.class);
        when(workspace.slug()).thenReturn(slug);
        final BitbucketWorkspaceAccess access = mock(BitbucketWorkspaceAccess.class);
        when(access.workspace()).thenReturn(workspace);
        return access;
    }

    private static BitbucketWorkspace response(final String slug) {
        final BitbucketWorkspace response = mock(BitbucketWorkspace.class);
        when(response.slug()).thenReturn(slug);
        return response;
    }

    @Test
    void repository_shouldReturnAHandleWithoutARequest_whenCalled() {
        final Workspace sut = sdk.workspace(SLUG);

        final Repository repository = sut.repository("my-repo");

        assertSoftly(softly -> {
            softly.assertThat(repository.workspace()).isSameAs(sut);
            softly.assertThat(repository.id()).isEqualTo("my-repo");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void repositories_shouldReturnLoadedRepositories_whenBitbucketListsThem() throws IOException {
        final BitbucketRepository listed = mock(BitbucketRepository.class);
        when(listed.fullName()).thenReturn(SLUG + "/my-repo");
        when(listed.uuid()).thenReturn("{r-1}");
        final BitbucketRepository nameless = mock(BitbucketRepository.class);
        when(bitbucket.repositories().listRepositoriesInWorkspace(SLUG).stream())
                .thenReturn(Stream.of(nameless, listed));
        final Workspace sut = sdk.workspace(SLUG);

        final List<Repository> repositories = sut.repositories().toList();

        assertSoftly(softly -> {
            softly.assertThat(repositories).extracting(Repository::response).containsExactly(listed);
            softly.assertThat(repositories).extracting(Repository::id).containsExactly("{r-1}");
            softly.assertThat(repositories).extracting(Repository::workspace).containsExactly(sut);
        });
    }

    @Test
    void repositories_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListRepositoriesInWorkspaceFilter filter = BitbucketListRepositoriesInWorkspaceFilter.empty();
        final BitbucketRepository listed = mock(BitbucketRepository.class);
        when(listed.fullName()).thenReturn(SLUG + "/my-repo");
        when(listed.uuid()).thenReturn("{r-1}");
        when(bitbucket.repositories().listRepositoriesInWorkspace(SLUG, filter).stream())
                .thenReturn(Stream.of(listed));

        final Stream<Repository> repositories = sdk.workspace(SLUG).repositories(filter);

        assertThat(repositories).extracting(Repository::id).containsExactly("{r-1}");
    }

    @Test
    void repositories_shouldThrowNullPointerException_whenTheFilterIsNull() {
        final Workspace sut = sdk.workspace(SLUG);

        final Throwable thrown = catchThrowable(() -> sut.repositories(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("filter");
    }

    @Test
    void pullRequestsOf_shouldLoadEachOneInItsDestinationRepository_whenStreamed() throws IOException {
        final BitbucketPullRequestEndpoint destination = BitbucketPullRequestEndpointBuilder.builder()
                .repository(BitbucketRepositoryBuilder.builder()
                        .fullName(SLUG + "/my-repo")
                        .uuid("{r-1}")
                        .build())
                .build();
        final BitbucketPullRequest noId =
                BitbucketPullRequestBuilder.builder().destination(destination).build();
        final BitbucketPullRequest noDestination =
                BitbucketPullRequestBuilder.builder().id(5L).build();
        final BitbucketPullRequest noRepository = BitbucketPullRequestBuilder.builder()
                .id(6L)
                .destination(BitbucketPullRequestEndpointBuilder.builder().build())
                .build();
        final BitbucketPullRequest gone = BitbucketPullRequestBuilder.builder()
                .id(8L)
                .destination(destination)
                .build();
        final BitbucketPullRequest listed = BitbucketPullRequestBuilder.builder()
                .id(7L)
                .destination(destination)
                .build();
        final BitbucketPullRequest loaded =
                BitbucketPullRequestBuilder.builder().id(7L).title("Loaded").build();
        when(bitbucket
                        .workspaces()
                        .listWorkspacePullRequestsForUser(
                                SLUG, "{u-1}", BitbucketListWorkspacePullRequestsForUserFilter.empty())
                        .stream())
                .thenReturn(Stream.of(noId, noDestination, noRepository, gone, listed));
        when(bitbucket.pullRequests().getPullRequest(SLUG, "{r-1}", 7L)).thenReturn(Optional.of(loaded));
        when(bitbucket.pullRequests().getPullRequest(SLUG, "{r-1}", 8L)).thenReturn(Optional.empty());

        final List<PullRequest> result =
                sdk.workspace(SLUG).pullRequestsOf("{u-1}").toList();

        assertSoftly(softly -> {
            softly.assertThat(result).extracting(PullRequest::response).containsExactly(loaded);
            softly.assertThat(result)
                    .extracting(pullRequest -> pullRequest.repository().id())
                    .containsExactly("{r-1}");
        });
    }

    @Test
    void pullRequestsOf_shouldAddressTheRepositoryBySlug_whenItsUuidIsMissing() throws IOException {
        final BitbucketPullRequest listed = BitbucketPullRequestBuilder.builder()
                .id(7L)
                .destination(BitbucketPullRequestEndpointBuilder.builder()
                        .repository(BitbucketRepositoryBuilder.builder()
                                .fullName(SLUG + "/my-repo")
                                .build())
                        .build())
                .build();
        when(bitbucket
                        .workspaces()
                        .listWorkspacePullRequestsForUser(
                                SLUG, "{u-1}", BitbucketListWorkspacePullRequestsForUserFilter.empty())
                        .stream())
                .thenReturn(Stream.of(listed));
        when(bitbucket.pullRequests().getPullRequest(SLUG, "my-repo", 7L)).thenReturn(Optional.of(listed));

        final Stream<PullRequest> result = sdk.workspace(SLUG).pullRequestsOf("{u-1}");

        assertThat(result)
                .extracting(pullRequest -> pullRequest.repository().id())
                .containsExactly("my-repo");
    }

    @Test
    void pullRequestsOf_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListWorkspacePullRequestsForUserFilter filter =
                BitbucketListWorkspacePullRequestsForUserFilterBuilder.builder()
                        .sort("-updated_on")
                        .build();
        final BitbucketPullRequest listed = BitbucketPullRequestBuilder.builder()
                .id(7L)
                .destination(BitbucketPullRequestEndpointBuilder.builder()
                        .repository(BitbucketRepositoryBuilder.builder()
                                .fullName(SLUG + "/my-repo")
                                .build())
                        .build())
                .build();
        when(bitbucket.workspaces().listWorkspacePullRequestsForUser(SLUG, "{u-1}", filter).stream())
                .thenReturn(Stream.of(listed));
        when(bitbucket.pullRequests().getPullRequest(SLUG, "my-repo", 7L)).thenReturn(Optional.of(listed));

        final Stream<PullRequest> result = sdk.workspace(SLUG).pullRequestsOf("{u-1}", filter);

        assertThat(result).extracting(PullRequest::id).containsExactly(7L);
    }

    @Test
    void pullRequestsOf_shouldThrowBeforeAnyRequest_whenAnArgumentIsMissing() {
        final Workspace sut = sdk.workspace(SLUG);

        final Throwable userId = catchThrowable(() -> sut.pullRequestsOf(" "));
        final Throwable filter = catchThrowable(() -> sut.pullRequestsOf("{u-1}", null));

        assertSoftly(softly -> {
            softly.assertThat(userId)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("userId");
            softly.assertThat(filter).isInstanceOf(NullPointerException.class).hasMessageContaining("filter");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void newRepository_shouldThrowIllegalArgumentException_whenTheSlugIsBlank() {
        final Workspace sut = sdk.workspace(SLUG);

        final Throwable thrown = catchThrowable(() -> sut.newRepository(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("slug");
    }

    @Test
    void snippets_shouldLeaveOutAnEntryWithoutAnId_whenListed() throws IOException {
        when(bitbucket.snippets().listSnippetsInWorkspace(SLUG).stream())
                .thenReturn(Stream.of(
                        BitbucketSnippetBuilder.builder().build(),
                        BitbucketSnippetBuilder.builder().id(" ").build(),
                        BitbucketSnippetBuilder.builder().id("kypj").build()));

        assertThat(sdk.workspace(SLUG).snippets()).extracting(Snippet::id).containsExactly("kypj");
    }

    @Test
    void snippets_shouldPassTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListSnippetsInWorkspaceFilter filter = BitbucketListSnippetsInWorkspaceFilter.empty();
        when(bitbucket.snippets().listSnippetsInWorkspace(SLUG, filter).stream())
                .thenReturn(
                        Stream.of(BitbucketSnippetBuilder.builder().id("kypj").build()));

        assertThat(sdk.workspace(SLUG).snippets(filter)).extracting(Snippet::id).containsExactly("kypj");
    }

    @Test
    void snippets_shouldRefuseANullFilter_whenCalled() {
        final Throwable thrown = catchThrowable(() -> sdk.workspace(SLUG).snippets(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class);
    }

    @Test
    void snippet_shouldReturnTheSnippet_whenBitbucketHasIt() throws IOException {
        when(bitbucket.snippets().getSnippet(SLUG, "kypj"))
                .thenReturn(
                        Optional.of(BitbucketSnippetBuilder.builder().id("kypj").build()));

        final Optional<Snippet> found = sdk.workspace(SLUG).snippet("kypj");

        assertThat(found.map(Snippet::id)).contains("kypj");
    }

    @Test
    void snippet_shouldBeEmpty_whenNothingIsFound() throws IOException {
        when(bitbucket.snippets().getSnippet(SLUG, "kypj")).thenReturn(Optional.empty());

        assertThat(sdk.workspace(SLUG).snippet("kypj")).isEmpty();
    }

    @Test
    void snippet_shouldRefuseABlankId_whenCalled() {
        final Throwable thrown = catchThrowable(() -> sdk.workspace(SLUG).snippet(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void searchCode_shouldSearchTheWorkspaceWithoutFilters_whenNoneAreGiven() throws IOException {
        final BitbucketSearchCodeResponseMatchedFile file = mock(BitbucketSearchCodeResponseMatchedFile.class);
        final BitbucketSearchCodeResponse response = mock(BitbucketSearchCodeResponse.class);
        when(response.matchedFiles()).thenReturn(List.of(file));
        when(bitbucket.workspaces().searchCode(eq(SLUG), any())).thenReturn(response);

        final List<BitbucketSearchCodeResponseMatchedFile> files =
                sdk.workspace(SLUG).searchCode("logr").toList();

        final ArgumentCaptor<BitbucketSearchCodePayload> payload =
                ArgumentCaptor.forClass(BitbucketSearchCodePayload.class);
        verify(bitbucket.workspaces()).searchCode(eq(SLUG), payload.capture());
        assertSoftly(softly -> {
            softly.assertThat(files).containsExactly(file);
            softly.assertThat(payload.getValue().query().searchTerm()).isEqualTo("logr");
            softly.assertThat(payload.getValue().query().filters()).isNull();
        });
    }

    @Test
    void searchCode_shouldSendTheFilters_whenTheyAreGiven() throws IOException {
        final BitbucketSearchCodeResponse response = mock(BitbucketSearchCodeResponse.class);
        when(bitbucket.workspaces().searchCode(eq(SLUG), any())).thenReturn(response);

        final List<BitbucketSearchCodeResponseMatchedFile> files = sdk.workspace(SLUG)
                .searchCode("logr", Map.of("attribute", "language", "eq", "go"))
                .toList();

        final ArgumentCaptor<BitbucketSearchCodePayload> payload =
                ArgumentCaptor.forClass(BitbucketSearchCodePayload.class);
        verify(bitbucket.workspaces()).searchCode(eq(SLUG), payload.capture());
        assertSoftly(softly -> {
            softly.assertThat(files).isEmpty();
            softly.assertThat(payload.getValue().query().filters())
                    .containsOnly(entry("attribute", "language"), entry("eq", "go"));
        });
    }

    @Test
    void oidcConfiguration_shouldReturnTheDocument_whenBitbucketHasIt() throws IOException {
        final BitbucketGetOidcConfigurationResponse document = mock(BitbucketGetOidcConfigurationResponse.class);
        when(bitbucket.pipelines().getOidcConfiguration(SLUG)).thenReturn(Optional.of(document));

        final Optional<BitbucketGetOidcConfigurationResponse> found =
                sdk.workspace(SLUG).oidcConfiguration();

        assertThat(found).containsSame(document);
    }

    @Test
    void oidcConfiguration_shouldBeEmpty_whenBitbucketAnswers404() throws IOException {
        when(bitbucket.pipelines().getOidcConfiguration(SLUG)).thenReturn(Optional.empty());

        final Optional<BitbucketGetOidcConfigurationResponse> found =
                sdk.workspace(SLUG).oidcConfiguration();

        assertThat(found).isEmpty();
    }

    @Test
    void oidcKeys_shouldReturnTheKeys_whenBitbucketListsThem() throws IOException {
        final BitbucketGetOidcKeysResponseKey key = mock(BitbucketGetOidcKeysResponseKey.class);
        final BitbucketGetOidcKeysResponse response = mock(BitbucketGetOidcKeysResponse.class);
        when(response.keys()).thenReturn(List.of(key));
        when(bitbucket.pipelines().getOidcKeys(SLUG)).thenReturn(Optional.of(response));

        final List<BitbucketGetOidcKeysResponseKey> keys = sdk.workspace(SLUG).oidcKeys();

        assertThat(keys).containsExactly(key);
    }

    @Test
    void oidcKeys_shouldBeEmpty_whenBitbucketAnswers404() throws IOException {
        when(bitbucket.pipelines().getOidcKeys(SLUG)).thenReturn(Optional.empty());

        final List<BitbucketGetOidcKeysResponseKey> keys = sdk.workspace(SLUG).oidcKeys();

        assertThat(keys).isEmpty();
    }

    @Test
    void oidcKeys_shouldBeEmpty_whenTheAnswerLeavesTheListOut() throws IOException {
        final BitbucketGetOidcKeysResponse response = mock(BitbucketGetOidcKeysResponse.class);
        when(response.keys()).thenReturn(null);
        when(bitbucket.pipelines().getOidcKeys(SLUG)).thenReturn(Optional.of(response));

        final List<BitbucketGetOidcKeysResponseKey> keys = sdk.workspace(SLUG).oidcKeys();

        assertThat(keys).isEmpty();
    }

    @Test
    void systemGpgKeys_shouldReturnEveryKey_whenBitbucketListsThem() throws IOException {
        final BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue current =
                mock(BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue.class);
        final BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue next =
                mock(BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue.class);
        final BitbucketGetWorkspaceSystemGpgPublicKeyResponse response =
                mock(BitbucketGetWorkspaceSystemGpgPublicKeyResponse.class);
        when(response.values()).thenReturn(List.of(current, next));
        when(bitbucket.workspaces().getWorkspaceSystemGpgPublicKey(SLUG)).thenReturn(Optional.of(response));

        final List<BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue> keys =
                sdk.workspace(SLUG).systemGpgKeys();

        assertThat(keys).containsExactly(current, next);
    }

    @Test
    void systemGpgKeys_shouldBeEmpty_whenBitbucketAnswers404() throws IOException {
        when(bitbucket.workspaces().getWorkspaceSystemGpgPublicKey(SLUG)).thenReturn(Optional.empty());

        final List<BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue> keys =
                sdk.workspace(SLUG).systemGpgKeys();

        assertThat(keys).isEmpty();
    }

    @Test
    void systemGpgKeys_shouldBeEmpty_whenTheAnswerLeavesTheListOut() throws IOException {
        final BitbucketGetWorkspaceSystemGpgPublicKeyResponse response =
                mock(BitbucketGetWorkspaceSystemGpgPublicKeyResponse.class);
        when(response.values()).thenReturn(null);
        when(bitbucket.workspaces().getWorkspaceSystemGpgPublicKey(SLUG)).thenReturn(Optional.of(response));

        final List<BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue> keys =
                sdk.workspace(SLUG).systemGpgKeys();

        assertThat(keys).isEmpty();
    }

    @Test
    void oidcKeys_shouldKeepANullEntry_whenTheAnswerHoldsOne() throws IOException {
        final BitbucketGetOidcKeysResponse response = mock(BitbucketGetOidcKeysResponse.class);
        when(response.keys()).thenReturn(Collections.singletonList(null));
        when(bitbucket.pipelines().getOidcKeys(SLUG)).thenReturn(Optional.of(response));

        final List<BitbucketGetOidcKeysResponseKey> keys = sdk.workspace(SLUG).oidcKeys();

        assertSoftly(softly -> {
            softly.assertThat(keys).containsExactly((BitbucketGetOidcKeysResponseKey) null);
            softly.assertThatThrownBy(keys::clear).isInstanceOf(UnsupportedOperationException.class);
        });
    }

    @Test
    void systemGpgKeys_shouldKeepANullEntry_whenTheAnswerHoldsOne() throws IOException {
        final BitbucketGetWorkspaceSystemGpgPublicKeyResponse response =
                mock(BitbucketGetWorkspaceSystemGpgPublicKeyResponse.class);
        when(response.values()).thenReturn(Collections.singletonList(null));
        when(bitbucket.workspaces().getWorkspaceSystemGpgPublicKey(SLUG)).thenReturn(Optional.of(response));

        final List<BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue> keys =
                sdk.workspace(SLUG).systemGpgKeys();

        assertSoftly(softly -> {
            softly.assertThat(keys).containsExactly((BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue) null);
            softly.assertThatThrownBy(keys::clear).isInstanceOf(UnsupportedOperationException.class);
        });
    }
}
