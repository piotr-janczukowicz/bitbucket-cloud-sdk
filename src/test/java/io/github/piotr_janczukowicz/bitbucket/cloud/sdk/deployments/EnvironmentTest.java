package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketCreateEnvironmentPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironment;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentRestrictionsBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentTypeBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateDeploymentVariablePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeploymentVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeploymentVariableBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.DeploymentVariable;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class EnvironmentTest {

    private static final String WORKSPACE = "my-workspace";
    private static final String SLUG = "my-repo";
    private static final String ID = "{e-1}";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    private final Environment sut = new Environment(repository, environment(ID));

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketDeploymentEnvironment response = BitbucketDeploymentEnvironmentBuilder.builder()
                .type("deployment_environment")
                .uuid(ID)
                .name("QA")
                .slug("qa")
                .environmentType(BitbucketDeploymentEnvironmentTypeBuilder.builder()
                        .name("Test")
                        .build())
                .restrictions(BitbucketDeploymentEnvironmentRestrictionsBuilder.builder()
                        .adminOnly(true)
                        .build())
                .build();

        final Environment loaded = new Environment(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.repository()).isSameAs(repository);
            softly.assertThat(loaded.id()).isEqualTo(ID);
            softly.assertThat(loaded.name()).contains("QA");
            softly.assertThat(loaded.slug()).contains("qa");
            softly.assertThat(loaded.type()).contains("Test");
            softly.assertThat(loaded.isAdminOnly()).isTrue();
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasTheUuidAlone() {
        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEmpty();
            softly.assertThat(sut.slug()).isEmpty();
            softly.assertThat(sut.type()).isEmpty();
            softly.assertThat(sut.isAdminOnly()).isFalse();
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(booleans = false)
    void isAdminOnly_shouldBeFalse_whenTheRestrictionsDoNotSayTrue(final Boolean adminOnly) {
        final Environment open = new Environment(
                repository,
                BitbucketDeploymentEnvironmentBuilder.builder()
                        .uuid(ID)
                        .restrictions(BitbucketDeploymentEnvironmentRestrictionsBuilder.builder()
                                .adminOnly(adminOnly)
                                .build())
                        .build());

        assertThat(open.isAdminOnly()).isFalse();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final String uuid) {
        final Throwable thrown = catchThrowable(() -> new Environment(repository, environment(uuid)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("UUID");
    }

    @Test
    void environments_shouldLeaveOutEntries_whenTheyHaveNoUuid() throws IOException {
        when(bitbucket.deployments().listEnvironmentsForRepository(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(environment(null), environment(" "), environment(ID)));

        final List<Environment> environments = repository.environments().toList();

        assertThat(environments).extracting(Environment::id).containsExactly(ID);
    }

    @Test
    void environment_shouldLoadByUuid_whenCalled() throws IOException {
        final BitbucketDeploymentEnvironment response = environment(ID);
        when(bitbucket.deployments().getEnvironmentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.of(response));

        final Optional<Environment> found = repository.environment(ID);

        assertThat(found).map(Environment::response).containsSame(response);
    }

    @Test
    void environment_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.deployments().getEnvironmentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.empty());

        final Optional<Environment> found = repository.environment(ID);

        assertThat(found).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void environment_shouldSendNoRequest_whenTheIdIsMissing(final String id) {
        final Throwable thrown = catchThrowable(() -> repository.environment(id));

        assertThat(thrown).hasMessageContaining("environmentId");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createEnvironment_shouldSendTheTypeByName_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateEnvironmentPayload> payload = createdEnvironment(environment(ID));

        final Environment result = repository.createEnvironment("QA", "Test");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(ID);
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(payload.getValue().name()).isEqualTo("QA");
            softly.assertThat(payload.getValue().environmentType().name()).isEqualTo("Test");
        });
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, Test, name", "' ', Test, name", "QA, null, type", "QA, ' ', type"},
            nullValues = "null")
    void createEnvironment_shouldThrowBeforeARequest_whenAnArgumentIsMissing(
            final String name, final String type, final String named) {
        final Throwable thrown = catchThrowable(() -> repository.createEnvironment(name, type));

        assertThat(thrown)
                .isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class)
                .hasMessageContaining(named);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void find_shouldLoadTheEnvironment_whenCalledOnAHandle() throws IOException {
        final BitbucketDeploymentEnvironment response = environment(ID);
        when(bitbucket.deployments().getEnvironmentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.of(response));

        final Optional<Environment> found = handle().find();

        assertThat(found).map(Environment::response).containsSame(response);
    }

    @Test
    void response_shouldThrowIllegalStateException_whenTheEnvironmentIsAHandle() {
        final Environment handle = handle();

        final Throwable thrown = catchThrowable(handle::response);

        assertSoftly(softly -> {
            softly.assertThat(handle.id()).isEqualTo(ID);
            softly.assertThat(handle.repository()).isSameAs(repository);
            softly.assertThat(thrown)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("Environment {e-1} is not loaded; call find()");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void refresh_shouldLoadTheEnvironmentByUuid_whenCalled() throws IOException {
        final BitbucketDeploymentEnvironment fresh = environment(ID);
        when(bitbucket.deployments().getEnvironmentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.of(fresh));

        final Environment result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheEnvironmentIsGone() throws IOException {
        when(bitbucket.deployments().getEnvironmentForRepository(WORKSPACE, SLUG, ID))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Environment {e-1} is gone");
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.deployments()).deleteEnvironmentForRepository(WORKSPACE, SLUG, ID);
    }

    @Test
    void variables_shouldSkipEntriesWithoutAUuidOrKey_whenListed() throws IOException {
        listed(variable(null, "A"), variable("{b}", null), variable("{c}", "C"));

        final List<DeploymentVariable> variables = sut.variables().toList();

        assertSoftly(softly -> {
            softly.assertThat(variables).extracting(DeploymentVariable::key).containsExactly("C");
            softly.assertThat(variables)
                    .extracting(DeploymentVariable::environment)
                    .containsExactly(sut);
        });
    }

    @Test
    void variable_shouldFindTheExactKey_whenAnotherDiffersInCase() throws IOException {
        listed(variable("{lower}", "token"), variable("{upper}", "TOKEN"));

        final Optional<DeploymentVariable> found = sut.variable("TOKEN");

        assertThat(found).map(DeploymentVariable::id).contains("{upper}");
    }

    @Test
    void variable_shouldBeEmpty_whenNoKeyMatches() throws IOException {
        listed(variable("{lower}", "token"));

        final Optional<DeploymentVariable> found = sut.variable("TOKEN");

        assertThat(found).isEmpty();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = " ")
    void variable_shouldThrowBeforeARequest_whenTheKeyIsMissing(final String key) {
        final Throwable thrown = catchThrowable(() -> sut.variable(key));

        assertThat(thrown).hasMessageContaining("key");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createVariable_shouldSendNotSecured_whenNotToldToSecure() throws IOException {
        final ArgumentCaptor<BitbucketCreateDeploymentVariablePayload> payload =
                createdVariable(variable("{v-1}", "TOKEN"));

        final DeploymentVariable result = sut.createVariable("TOKEN", "");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo("{v-1}");
            softly.assertThat(result.environment()).isSameAs(sut);
            softly.assertThat(payload.getValue().key()).isEqualTo("TOKEN");
            softly.assertThat(payload.getValue().value()).isEmpty();
            softly.assertThat(payload.getValue().secured()).isFalse();
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void createVariable_shouldSendSecured_whenTold(final boolean isSecured) throws IOException {
        final ArgumentCaptor<BitbucketCreateDeploymentVariablePayload> payload =
                createdVariable(variable("{v-1}", "TOKEN"));

        sut.createVariable("TOKEN", "v", isSecured);

        assertThat(payload.getValue().secured()).isEqualTo(isSecured);
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, v, key", "' ', v, key", "TOKEN, null, value"},
            nullValues = "null")
    void createVariable_shouldThrowBeforeARequest_whenAnArgumentIsMissing(
            final String key, final String value, final String named) {
        final Throwable thrown = catchThrowable(() -> sut.createVariable(key, value));

        assertThat(thrown)
                .isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class)
                .hasMessageContaining(named);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void environmentHandle_shouldThrowIllegalArgumentException_whenTheIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> Internals.environmentHandle(repository, " "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("id");
    }

    private Environment handle() {
        return new Deployment(
                        repository,
                        BitbucketDeploymentBuilder.builder()
                                .uuid("{d-1}")
                                .environment(environment(ID))
                                .build())
                .environment()
                .orElseThrow();
    }

    private void listed(final BitbucketDeploymentVariable... variables) throws IOException {
        when(bitbucket.pipelines().listDeploymentVariables(WORKSPACE, SLUG, ID).stream())
                .thenReturn(Stream.of(variables));
    }

    private ArgumentCaptor<BitbucketCreateEnvironmentPayload> createdEnvironment(
            final BitbucketDeploymentEnvironment response) throws IOException {
        final ArgumentCaptor<BitbucketCreateEnvironmentPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateEnvironmentPayload.class);
        when(bitbucket.deployments().createEnvironment(eq(WORKSPACE), eq(SLUG), payload.capture()))
                .thenReturn(response);
        return payload;
    }

    private ArgumentCaptor<BitbucketCreateDeploymentVariablePayload> createdVariable(
            final BitbucketDeploymentVariable response) throws IOException {
        final ArgumentCaptor<BitbucketCreateDeploymentVariablePayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateDeploymentVariablePayload.class);
        when(bitbucket.pipelines().createDeploymentVariable(eq(WORKSPACE), eq(SLUG), eq(ID), payload.capture()))
                .thenReturn(response);
        return payload;
    }

    private static BitbucketDeploymentEnvironment environment(final @Nullable String uuid) {
        return BitbucketDeploymentEnvironmentBuilder.builder().uuid(uuid).build();
    }

    private static BitbucketDeploymentVariable variable(final @Nullable String uuid, final @Nullable String key) {
        return BitbucketDeploymentVariableBuilder.builder().uuid(uuid).key(key).build();
    }
}
