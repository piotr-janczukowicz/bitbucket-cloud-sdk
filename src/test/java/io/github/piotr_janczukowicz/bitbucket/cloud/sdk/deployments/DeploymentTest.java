package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeployment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentRelease;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentReleaseBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateCompletedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateCompletedStatusFailedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateCompletedStatusStoppedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateCompletedStatusSuccessfulBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateCompletedStatusUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateInProgressBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateUndeployedBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class DeploymentTest {

    private static final String WORKSPACE = "my-workspace";
    private static final String SLUG = "my-repo";
    private static final String ID = "{d-1}";
    private static final Instant STARTED = Instant.parse("2026-01-01T10:00:00Z");
    private static final Instant COMPLETED = Instant.parse("2026-01-01T10:05:00Z");

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);

    @Test
    void accessors_shouldReadTheResponse_whenTheDeploymentIsCompleted() {
        final BitbucketDeploymentState state = BitbucketDeploymentStateCompletedBuilder.builder()
                .status(BitbucketDeploymentStateCompletedStatusSuccessfulBuilder.builder()
                        .build())
                .deployer(deployer())
                .startDate(STARTED)
                .completionDate(COMPLETED)
                .build();
        final BitbucketDeployment response = BitbucketDeploymentBuilder.builder()
                .uuid(ID)
                .state(state)
                .release(release("build 7", commit(null)))
                .build();

        final Deployment sut = new Deployment(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.id()).isEqualTo(ID);
            softly.assertThat(sut.status()).containsSame(state);
            softly.assertThat(sut.isCompleted()).isTrue();
            softly.assertThat(sut.isSuccessful()).isTrue();
            softly.assertThat(sut.releaseName()).contains("build 7");
            softly.assertThat(sut.commit()).map(Commit::sha).contains("abc1234");
            softly.assertThat(sut.deployer()).map(User::id).contains("{u-1}");
            softly.assertThat(sut.startedAt()).contains(STARTED);
            softly.assertThat(sut.completedAt()).contains(COMPLETED);
            softly.assertThat(sut.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldReadTheState_whenTheDeploymentIsInProgress() {
        final Deployment sut = deployment(BitbucketDeploymentStateInProgressBuilder.builder()
                .deployer(deployer())
                .startDate(STARTED)
                .build());

        assertSoftly(softly -> {
            softly.assertThat(sut.isCompleted()).isFalse();
            softly.assertThat(sut.deployer()).map(User::id).contains("{u-1}");
            softly.assertThat(sut.startedAt()).contains(STARTED);
            softly.assertThat(sut.completedAt()).isEmpty();
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasTheUuidAlone() {
        final Deployment sut = deployment(null);

        assertSoftly(softly -> {
            softly.assertThat(sut.environment()).isEmpty();
            softly.assertThat(sut.status()).isEmpty();
            softly.assertThat(sut.isCompleted()).isFalse();
            softly.assertThat(sut.commit()).isEmpty();
            softly.assertThat(sut.deployer()).isEmpty();
            softly.assertThat(sut.releaseName()).isEmpty();
            softly.assertThat(sut.startedAt()).isEmpty();
            softly.assertThat(sut.completedAt()).isEmpty();
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final String uuid) {
        final Throwable thrown = catchThrowable(() -> new Deployment(
                repository, BitbucketDeploymentBuilder.builder().uuid(uuid).build()));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("UUID");
    }

    @Test
    void environment_shouldBeAHandle_whenTheDeploymentNamesOne() {
        final Deployment sut = new Deployment(
                repository,
                BitbucketDeploymentBuilder.builder()
                        .uuid(ID)
                        .environment(BitbucketDeploymentEnvironmentBuilder.builder()
                                .uuid("{e-1}")
                                .name("QA")
                                .build())
                        .build());

        final Environment environment = sut.environment().orElseThrow();
        final Throwable thrown = catchThrowable(environment::name);

        assertSoftly(softly -> {
            softly.assertThat(environment.id()).isEqualTo("{e-1}");
            softly.assertThat(environment.repository()).isSameAs(repository);
            softly.assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("find()");
        });
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void environment_shouldBeEmpty_whenItHasNoUuid(final String uuid) {
        final Deployment sut = new Deployment(
                repository,
                BitbucketDeploymentBuilder.builder()
                        .uuid(ID)
                        .environment(BitbucketDeploymentEnvironmentBuilder.builder()
                                .uuid(uuid)
                                .build())
                        .build());

        assertThat(sut.environment()).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("unsuccessfulStates")
    void isSuccessful_shouldBeFalse_whenTheStateIsNotCompleted(final @Nullable BitbucketDeploymentState state) {
        final Deployment sut = deployment(state);

        assertThat(sut.isSuccessful()).isFalse();
    }

    static List<@Nullable BitbucketDeploymentState> unsuccessfulStates() {
        return Arrays.asList(
                null,
                BitbucketDeploymentStateUndeployedBuilder.builder().build(),
                BitbucketDeploymentStateInProgressBuilder.builder().build(),
                new BitbucketDeploymentStateUnknown(Map.of()),
                BitbucketDeploymentStateCompletedBuilder.builder()
                        .status(BitbucketDeploymentStateCompletedStatusFailedBuilder.builder()
                                .build())
                        .build(),
                BitbucketDeploymentStateCompletedBuilder.builder()
                        .status(BitbucketDeploymentStateCompletedStatusStoppedBuilder.builder()
                                .build())
                        .build(),
                BitbucketDeploymentStateCompletedBuilder.builder()
                        .status(new BitbucketDeploymentStateCompletedStatusUnknown(Map.of()))
                        .build(),
                BitbucketDeploymentStateCompletedBuilder.builder().build());
    }

    @ParameterizedTest
    @MethodSource("completedUnsuccessfulStates")
    void isCompleted_shouldBeTrue_whenTheDeploymentDidNotSucceed(final BitbucketDeploymentState state) {
        final Deployment sut = deployment(state);

        assertThat(sut.isCompleted()).isTrue();
    }

    static Stream<BitbucketDeploymentState> completedUnsuccessfulStates() {
        return Stream.of(
                BitbucketDeploymentStateCompletedBuilder.builder()
                        .status(BitbucketDeploymentStateCompletedStatusFailedBuilder.builder()
                                .build())
                        .build(),
                BitbucketDeploymentStateCompletedBuilder.builder()
                        .status(BitbucketDeploymentStateCompletedStatusStoppedBuilder.builder()
                                .build())
                        .build(),
                BitbucketDeploymentStateCompletedBuilder.builder()
                        .status(new BitbucketDeploymentStateCompletedStatusUnknown(Map.of()))
                        .build(),
                BitbucketDeploymentStateCompletedBuilder.builder().build());
    }

    @ParameterizedTest
    @MethodSource("uncompletedStates")
    void isCompleted_shouldBeFalse_whenTheStateIsNotCompleted(final BitbucketDeploymentState state) {
        final Deployment sut = deployment(state);

        assertThat(sut.isCompleted()).isFalse();
    }

    static Stream<BitbucketDeploymentState> uncompletedStates() {
        return Stream.of(
                BitbucketDeploymentStateUndeployedBuilder.builder().build(),
                new BitbucketDeploymentStateUnknown(Map.of()));
    }

    @Test
    void deployer_shouldBeEmpty_whenTheDeploymentHasNotStarted() {
        final Deployment sut =
                deployment(BitbucketDeploymentStateUndeployedBuilder.builder().build());

        assertSoftly(softly -> {
            softly.assertThat(sut.deployer()).isEmpty();
            softly.assertThat(sut.startedAt()).isEmpty();
            softly.assertThat(sut.completedAt()).isEmpty();
        });
    }

    @Test
    void commit_shouldBeEmpty_whenTheReleaseNamesNone() {
        final Deployment sut = released(release("build 7", null));

        assertThat(sut.commit()).isEmpty();
    }

    @Test
    void commit_shouldBelongToTheNamedRepository_whenTheCommitNamesAnotherOne() {
        final BitbucketRepository fork = mock(BitbucketRepository.class);
        when(fork.fullName()).thenReturn("other/fork");
        final Deployment sut = released(release("build 7", commit(fork)));

        final Optional<Commit> commit = sut.commit();

        assertThat(commit).map(found -> found.repository().id()).contains("fork");
    }

    @Test
    void commit_shouldBelongToTheRepository_whenTheCommitNamesNone() {
        final Deployment sut = released(release(null, commit(null)));

        final Optional<Commit> commit = sut.commit();

        assertThat(commit).map(Commit::repository).containsSame(repository);
    }

    @Test
    void deployments_shouldLeaveOutEntries_whenTheyHaveNoUuid() throws IOException {
        when(bitbucket.deployments().listDeploymentsForRepository(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(
                        BitbucketDeploymentBuilder.builder().build(),
                        BitbucketDeploymentBuilder.builder().uuid(" ").build(),
                        BitbucketDeploymentBuilder.builder().uuid(ID).build()));

        final List<Deployment> deployments = repository.deployments().toList();

        assertThat(deployments).extracting(Deployment::id).containsExactly(ID);
    }

    @Test
    void deployment_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.deployments().getDeploymentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.empty());

        final Optional<Deployment> found = repository.deployment(ID);

        assertThat(found).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void deployment_shouldSendNoRequest_whenTheIdIsMissing(final String id) {
        final Throwable thrown = catchThrowable(() -> repository.deployment(id));

        assertThat(thrown).hasMessageContaining("deploymentId");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void refresh_shouldLoadTheDeploymentByUuid_whenCalled() throws IOException {
        final BitbucketDeployment fresh =
                BitbucketDeploymentBuilder.builder().uuid(ID).build();
        when(bitbucket.deployments().getDeploymentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.of(fresh));

        final Deployment result = deployment(null).refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheDeploymentIsGone() throws IOException {
        when(bitbucket.deployments().getDeploymentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(() -> deployment(null).refresh());

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Deployment {d-1} is gone");
    }

    private Deployment deployment(final @Nullable BitbucketDeploymentState state) {
        return new Deployment(
                repository,
                BitbucketDeploymentBuilder.builder().uuid(ID).state(state).build());
    }

    private Deployment released(final BitbucketDeploymentRelease release) {
        return new Deployment(
                repository,
                BitbucketDeploymentBuilder.builder().uuid(ID).release(release).build());
    }

    private static BitbucketDeploymentRelease release(
            final @Nullable String name, final @Nullable BitbucketCommit commit) {
        return BitbucketDeploymentReleaseBuilder.builder()
                .name(name)
                .commit(commit)
                .build();
    }

    private static BitbucketCommit commit(final @Nullable BitbucketRepository named) {
        return BitbucketCommitBuilder.builder()
                .hash("abc1234")
                .repository(named)
                .build();
    }

    private static BitbucketAccount deployer() {
        final BitbucketAccount account = mock(BitbucketAccount.class);
        when(account.uuid()).thenReturn("{u-1}");
        return account;
    }
}
