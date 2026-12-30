package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketCreatePipelineVariableForWorkspacePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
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
class WorkspaceVariableTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = BitbucketSdk.of(bitbucket).workspace(WORKSPACE);
    private final WorkspaceVariable sut = new WorkspaceVariable(workspace, variable("plain", false));

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketPipelineVariable response = variable("plain", false);

        final WorkspaceVariable loaded = new WorkspaceVariable(workspace, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.workspace()).isSameAs(workspace);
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
        final WorkspaceVariable secured = new WorkspaceVariable(workspace, variable(value, true));

        assertSoftly(softly -> {
            softly.assertThat(secured.value()).isEmpty();
            softly.assertThat(secured.isSecured()).isTrue();
        });
    }

    @Test
    void value_shouldBeTheEmptyText_whenAnUnsecuredVariableIsEmpty() {
        final WorkspaceVariable empty = new WorkspaceVariable(workspace, variable("", (Boolean) null));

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
        final Throwable thrown = catchThrowable(() -> new WorkspaceVariable(workspace, variable(uuid, key)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void variables_shouldSkipEntriesWithoutAUuidOrKey_whenListed() throws IOException {
        when(bitbucket.pipelines().listPipelineVariablesForWorkspace(WORKSPACE).stream())
                .thenReturn(
                        Stream.of(variable((String) null, "A"), variable("{b}", (String) null), variable("{c}", "C")));

        final List<WorkspaceVariable> variables = workspace.variables().toList();

        assertThat(variables).extracting(WorkspaceVariable::key).containsExactly("C");
    }

    @Test
    void variable_shouldFindTheExactKey_whenAnotherDiffersInCase() throws IOException {
        when(bitbucket.pipelines().listPipelineVariablesForWorkspace(WORKSPACE).stream())
                .thenReturn(Stream.of(variable("{lower}", "token"), variable("{upper}", "TOKEN")));

        final Optional<WorkspaceVariable> found = workspace.variable("TOKEN");

        assertThat(found).map(WorkspaceVariable::id).contains("{upper}");
    }

    @Test
    void variable_shouldBeEmpty_whenNoKeyMatches() throws IOException {
        when(bitbucket.pipelines().listPipelineVariablesForWorkspace(WORKSPACE).stream())
                .thenReturn(Stream.of(variable("{lower}", "token")));

        final Optional<WorkspaceVariable> found = workspace.variable("TOKEN");

        assertThat(found).isEmpty();
    }

    @Test
    void variable_shouldThrowBeforeARequest_whenTheKeyIsBlank() {
        final Throwable thrown = catchThrowable(() -> workspace.variable(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("key");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createVariable_shouldSendNotSecured_whenNotToldToSecure() throws IOException {
        final ArgumentCaptor<BitbucketCreatePipelineVariableForWorkspacePayload> payload =
                created(variable("v", false));

        final WorkspaceVariable result = workspace.createVariable("TOKEN", "v");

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
        final ArgumentCaptor<BitbucketCreatePipelineVariableForWorkspacePayload> payload =
                created(variable("v", isSecured));

        workspace.createVariable("TOKEN", "v", isSecured);

        assertThat(payload.getValue().secured()).isEqualTo(isSecured);
    }

    @Test
    void createVariable_shouldAcceptAnEmptyValue_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreatePipelineVariableForWorkspacePayload> payload = created(variable("", false));

        workspace.createVariable("TOKEN", "");

        assertThat(payload.getValue().value()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, v, key", "' ', v, key", "TOKEN, null, value"},
            nullValues = "null")
    void createVariable_shouldThrowBeforeARequest_whenAnArgumentIsMissing(
            final String key, final String value, final String named) {
        final Throwable thrown = catchThrowable(() -> workspace.createVariable(key, value));

        assertThat(thrown)
                .isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class)
                .hasMessageContaining(named);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void refresh_shouldLoadTheVariableByUuid_whenCalled() throws IOException {
        final BitbucketPipelineVariable fresh = variable("new", false);
        when(bitbucket.pipelines().getPipelineVariableForWorkspace(WORKSPACE, UUID))
                .thenReturn(Optional.of(fresh));

        final WorkspaceVariable result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheVariableIsGone() throws IOException {
        when(bitbucket.pipelines().getPipelineVariableForWorkspace(WORKSPACE, UUID))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Variable TOKEN is gone");
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pipelines()).deletePipelineVariableForWorkspace(WORKSPACE, UUID);
    }

    private ArgumentCaptor<BitbucketCreatePipelineVariableForWorkspacePayload> created(
            final BitbucketPipelineVariable response) throws IOException {
        final ArgumentCaptor<BitbucketCreatePipelineVariableForWorkspacePayload> payload =
                ArgumentCaptor.forClass(BitbucketCreatePipelineVariableForWorkspacePayload.class);
        when(bitbucket.pipelines().createPipelineVariableForWorkspace(eq(WORKSPACE), payload.capture()))
                .thenReturn(response);
        return payload;
    }
}
