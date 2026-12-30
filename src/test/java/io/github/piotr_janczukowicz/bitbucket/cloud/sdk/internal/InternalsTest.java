package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.mock;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModel;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketEffectiveRepoBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineTarget;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CommitDraft;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import org.junit.jupiter.api.Test;

@UnitTest
class InternalsTest {

    @Test
    void constructor_shouldThrowUnsupportedOperationException_whenCalled() throws ReflectiveOperationException {
        final Constructor<Internals> constructor = Internals.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void bitbucket_shouldReturnTheClientOfTheSdk_whenTheSdkIsCreated() {
        final Bitbucket bitbucket = mock(Bitbucket.class);
        final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);

        final Bitbucket result = Internals.bitbucket(sdk);

        assertThat(result).isSameAs(bitbucket);
    }

    @Test
    void registerSdkAccess_shouldKeepTheFirstAccess_whenAnotherOneIsRegisteredLater() {
        final Bitbucket bitbucket = mock(Bitbucket.class);
        final Bitbucket other = mock(Bitbucket.class);
        final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);

        Internals.registerSdkAccess(ignored -> other);

        assertThat(Internals.bitbucket(sdk)).isSameAs(bitbucket);
    }

    @Test
    void registerUserFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final BitbucketSdk sdk = BitbucketSdk.of(mock(Bitbucket.class));
        Internals.userHandle(sdk, "octocat", null, null);

        Internals.registerUserFactory((owner, id, displayName, nickname) -> null);

        assertThat(Internals.userHandle(sdk, "octocat", null, null)).isNotNull();
    }

    @Test
    void sdk_shouldReturnTheSdkOfTheWorkspace_whenWorkspaceIsGiven() {
        final Bitbucket bitbucket = mock(Bitbucket.class);
        final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);
        final Workspace workspace = sdk.workspace("my-workspace");

        assertSoftly(softly -> {
            softly.assertThat(Internals.sdk(workspace)).isSameAs(sdk);
            softly.assertThat(Internals.bitbucket(Internals.sdk(workspace))).isSameAs(bitbucket);
        });
    }

    @Test
    void registerWorkspaceAccess_shouldKeepTheFirstAccess_whenAnotherOneIsRegisteredLater() {
        final BitbucketSdk sdk = BitbucketSdk.of(mock(Bitbucket.class));
        final BitbucketSdk other = BitbucketSdk.of(mock(Bitbucket.class));
        final Workspace workspace = sdk.workspace("my-workspace");

        Internals.registerWorkspaceAccess(ignored -> other);

        assertThat(Internals.sdk(workspace)).isSameAs(sdk);
    }

    @Test
    void sdk_shouldReturnTheSdkOfTheRepository_whenRepositoryIsGiven() {
        final Bitbucket bitbucket = mock(Bitbucket.class);
        final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);
        final Repository repository = sdk.repository("octocat", "hello-world");

        assertSoftly(softly -> {
            softly.assertThat(Internals.sdk(repository)).isSameAs(sdk);
            softly.assertThat(Internals.bitbucket(repository)).isSameAs(bitbucket);
        });
    }

    @Test
    void registerCommitFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("octocat", "hello-world");
        Internals.commitHandle(repository, "abc123");

        Internals.registerCommitFactory((owner, sha) -> null);

        assertThat(Internals.commitHandle(repository, "abc123")).isNotNull();
    }

    @Test
    void registerEnvironmentFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("my-workspace", "my-repo");
        Internals.environmentHandle(repository, "{e-1}");

        Internals.registerEnvironmentFactory((owner, id) -> null);

        assertThat(Internals.environmentHandle(repository, "{e-1}")).isNotNull();
    }

    @Test
    void registerPipelineSettingsFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("my-workspace", "my-repo");
        Internals.pipelineSettings(repository);

        Internals.registerPipelineSettingsFactory(owner -> null);

        assertThat(Internals.pipelineSettings(repository)).isNotNull();
    }

    @Test
    void newCommitDraft_shouldReturnADraft_whenTheArgumentsAreValid() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("octocat", "hello-world");

        final CommitDraft draft = Internals.newCommitDraft(repository, "main", "Message");

        assertThat(draft).isNotNull();
    }

    @Test
    void newCommitDraft_shouldThrowIllegalArgumentException_whenTheBranchIsBlank() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("octocat", "hello-world");

        final Throwable thrown = catchThrowable(() -> Internals.newCommitDraft(repository, " ", "Message"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("branch");
    }

    @Test
    void registerCommitDraftFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("octocat", "hello-world");
        Internals.newCommitDraft(repository, "main", "Message");

        Internals.registerCommitDraftFactory((owner, branch, message) -> null);

        assertThat(Internals.newCommitDraft(repository, "main", "Message")).isNotNull();
    }

    @Test
    void registerPipelineScheduleDraftFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("my-workspace", "my-repo");
        Internals.newPipelineScheduleDraft(repository, "main", "0 0 12 * * ? *");

        Internals.registerPipelineScheduleDraftFactory((owner, ref, cron) -> null);

        assertThat(Internals.newPipelineScheduleDraft(repository, "main", "0 0 12 * * ? *"))
                .isNotNull();
    }

    @Test
    void registerCommitRangeFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("my-workspace", "my-repo");
        Internals.commitRange(repository, "feature", "main");

        Internals.registerCommitRangeFactory((owner, source, destination) -> null);

        assertThat(Internals.commitRange(repository, "feature", "main")).isNotNull();
    }

    @Test
    void registerPullRequestDraftFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("my-workspace", "my-repo");
        Internals.newPullRequestDraft(repository, "Title", "feature");

        Internals.registerPullRequestDraftFactory((owner, title, sourceBranch) -> null);

        assertThat(Internals.newPullRequestDraft(repository, "Title", "feature"))
                .isNotNull();
    }

    @Test
    void registerPipelineDraftFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("my-workspace", "my-repo");
        final BitbucketPipelineTarget target =
                BitbucketPipelineRefTargetBuilder.builder().build();
        Internals.newPipelineDraft(repository, target);

        Internals.registerPipelineDraftFactory((owner, started) -> null);

        assertThat(Internals.newPipelineDraft(repository, target)).isNotNull();
    }

    @Test
    void registerEffectiveBranchingModelFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Repository repository = BitbucketSdk.of(mock(Bitbucket.class)).repository("my-workspace", "my-repo");
        final BitbucketEffectiveRepoBranchingModel response =
                BitbucketEffectiveRepoBranchingModelBuilder.builder().build();
        Internals.effectiveBranchingModel(repository, response);

        Internals.registerEffectiveBranchingModelFactory((owner, found) -> null);

        assertThat(Internals.effectiveBranchingModel(repository, response)).isNotNull();
    }

    @Test
    void initialize_shouldThrowIllegalStateException_whenTheClassIsNotAccessible() throws ClassNotFoundException {
        final Class<?> hidden =
                Class.forName("io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks.WebhookFields");

        final Throwable thrown = catchThrowable(() -> Internals.initialize(hidden));

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("WebhookFields");
    }

    @Test
    void registerSnippetDraftFactory_shouldKeepTheFirstFactory_whenAnotherOneIsRegisteredLater() {
        final Workspace workspace = BitbucketSdk.of(mock(Bitbucket.class)).workspace("my-workspace");
        Internals.newSnippetDraft(workspace, "Notes");

        Internals.registerSnippetDraftFactory((owner, title) -> null);

        assertThat(Internals.newSnippetDraft(workspace, "Notes")).isNotNull();
    }
}
