package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.UUID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.variable;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreateRepositoryPipelineVariablePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class VariableTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);
    private final Variable sut = new Variable(repository, variable("plain", false));

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketPipelineVariable response = variable("plain", false);

        final Variable loaded = new Variable(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.repository()).isSameAs(repository);
            softly.assertThat(loaded.id()).isEqualTo(UUID);
            softly.assertThat(loaded.key()).isEqualTo("TOKEN");
            softly.assertThat(loaded.value()).contains("plain");
            softly.assertThat(loaded.isSecured()).isFalse();
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "sent-anyway"})
    void value_shouldBeEmpty_whenTheVariableIsSecured(final String value) {
        final Variable secured = new Variable(repository, variable(value, true));

        assertSoftly(softly -> {
            softly.assertThat(secured.value()).isEmpty();
            softly.assertThat(secured.isSecured()).isTrue();
        });
    }

    @Test
    void value_shouldBeTheEmptyText_whenAnUnsecuredVariableIsEmpty() {
        final Variable empty = new Variable(repository, variable("", (Boolean) null));

        assertSoftly(softly -> {
            softly.assertThat(empty.value()).contains("");
            softly.assertThat(empty.isSecured()).isFalse();
        });
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, KEY", "' ', KEY", "{v}, null", "{v}, ' '"},
            nullValues = "null")
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseNamesNoUuidOrKey(
            final String uuid, final String key) {
        final Throwable thrown = catchThrowable(() -> new Variable(repository, variable(uuid, key)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void variables_shouldSkipEntriesWithoutAUuidOrKey_whenListed() throws IOException {
        when(bitbucket.pipelines().listRepositoryPipelineVariables(WORKSPACE, SLUG).stream())
                .thenReturn(
                        Stream.of(variable((String) null, "A"), variable("{b}", (String) null), variable("{c}", "C")));

        final List<Variable> variables = repository.variables().toList();

        assertThat(variables).extracting(Variable::key).containsExactly("C");
    }

    @Test
    void variable_shouldFindTheExactKey_whenAnotherDiffersInCase() throws IOException {
        when(bitbucket.pipelines().listRepositoryPipelineVariables(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(variable("{lower}", "token"), variable("{upper}", "TOKEN")));

        final Optional<Variable> found = repository.variable("TOKEN");

        assertThat(found).map(Variable::id).contains("{upper}");
    }

    @Test
    void variable_shouldBeEmpty_whenNoKeyMatches() throws IOException {
        when(bitbucket.pipelines().listRepositoryPipelineVariables(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(variable("{lower}", "token")));

        final Optional<Variable> found = repository.variable("TOKEN");

        assertThat(found).isEmpty();
    }

    @Test
    void variable_shouldThrowBeforeARequest_whenTheKeyIsBlank() {
        final Throwable thrown = catchThrowable(() -> repository.variable(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("key");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createVariable_shouldSendNotSecured_whenNotToldToSecure() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryPipelineVariablePayload> payload = created(variable("v", false));

        final Variable result = repository.createVariable("TOKEN", "v");

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(UUID);
            softly.assertThat(payload.getValue().key()).isEqualTo("TOKEN");
            softly.assertThat(payload.getValue().value()).isEqualTo("v");
            softly.assertThat(payload.getValue().secured()).isFalse();
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void createVariable_shouldSendSecured_whenTold(final boolean isSecured) throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryPipelineVariablePayload> payload =
                created(variable("v", isSecured));

        repository.createVariable("TOKEN", "v", isSecured);

        assertThat(payload.getValue().secured()).isEqualTo(isSecured);
    }

    @Test
    void createVariable_shouldAcceptAnEmptyValue_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryPipelineVariablePayload> payload = created(variable("", false));

        repository.createVariable("TOKEN", "");

        assertThat(payload.getValue().value()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, v, key", "' ', v, key", "TOKEN, null, value"},
            nullValues = "null")
    void createVariable_shouldThrowBeforeARequest_whenAnArgumentIsMissing(
            final String key, final String value, final String named) {
        final Throwable thrown = catchThrowable(() -> repository.createVariable(key, value));

        assertThat(thrown)
                .isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class)
                .hasMessageContaining(named);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void refresh_shouldLoadTheVariableByUuid_whenCalled() throws IOException {
        final BitbucketPipelineVariable fresh = variable("new", false);
        when(bitbucket.pipelines().getRepositoryPipelineVariable(WORKSPACE, SLUG, UUID))
                .thenReturn(Optional.of(fresh));

        final Variable result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheVariableIsGone() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineVariable(WORKSPACE, SLUG, UUID))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Variable TOKEN is gone");
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pipelines()).deleteRepositoryPipelineVariable(WORKSPACE, SLUG, UUID);
    }

    private ArgumentCaptor<BitbucketCreateRepositoryPipelineVariablePayload> created(
            final BitbucketPipelineVariable response) throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryPipelineVariablePayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateRepositoryPipelineVariablePayload.class);
        when(bitbucket.pipelines().createRepositoryPipelineVariable(eq(WORKSPACE), eq(SLUG), payload.capture()))
                .thenReturn(response);
        return payload;
    }
}
