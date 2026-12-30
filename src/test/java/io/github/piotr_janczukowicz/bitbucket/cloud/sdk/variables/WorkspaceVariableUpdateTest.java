package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.UUID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.variable;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketUpdatePipelineVariableForWorkspacePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class WorkspaceVariableUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = BitbucketSdk.of(bitbucket).workspace(WORKSPACE);
    private final WorkspaceVariable sut = new WorkspaceVariable(workspace, variable("old", true));

    @Test
    void send_shouldReturnTheVariable_whenBitbucketAnswers() throws IOException {
        final BitbucketPipelineVariable answer = variable("v", false);
        when(bitbucket.pipelines().updatePipelineVariableForWorkspace(eq(WORKSPACE), eq(UUID), any()))
                .thenReturn(answer);

        final WorkspaceVariable result = sut.update().value("v").send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(UUID);
            softly.assertThat(result.key()).isEqualTo("TOKEN");
            softly.assertThat(result.response()).isSameAs(answer);
        });
    }

    @Test
    void send_shouldLeaveOutTheValue_whenOnlyTheKeyChanged() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        final WorkspaceVariable result = sut.update().key("NEW").send();

        assertSoftly(softly -> {
            softly.assertThat(result.workspace()).isSameAs(workspace);
            softly.assertThat(payload.getValue().key()).isEqualTo("NEW");
            softly.assertThat(payload.getValue().value()).isNull();
            softly.assertThat(payload.getValue().secured()).isTrue();
        });
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void send_shouldSendTheKeyAndTheHeldSecuredFlag_whenOnlyTheValueChanged(final boolean isSecured)
            throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        new WorkspaceVariable(workspace, variable("old", isSecured))
                .update()
                .value("v")
                .send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().key()).isEqualTo("TOKEN");
            softly.assertThat(payload.getValue().value()).isEqualTo("v");
            softly.assertThat(payload.getValue().secured()).isEqualTo(isSecured);
        });
    }

    @Test
    void send_shouldLeaveOutSecured_whenBitbucketSentNone() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        new WorkspaceVariable(workspace, variable("old", (Boolean) null))
                .update()
                .value("v")
                .send();

        assertThat(payload.getValue().secured()).isNull();
    }

    @Test
    void send_shouldSendAnEmptyValue_whenTheValueIsSetToEmpty() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        sut.update().value("").send();

        assertThat(payload.getValue().value()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void send_shouldSendSecured_whenItIsSet(final boolean isSecured) throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        sut.update().secured(isSecured).send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().secured()).isEqualTo(isSecured);
            softly.assertThat(payload.getValue().value()).isNull();
        });
    }

    @Test
    void send_shouldSendTheHeldValue_whenOnlyTheKeyOfAPlainVariableChanged() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        new WorkspaceVariable(workspace, variable("old", false))
                .update()
                .key("NEW")
                .send();

        assertThat(payload.getValue().value()).isEqualTo("old");
    }

    @Test
    void send_shouldSendTheHeldValue_whenAPlainVariableIsOnlySecured() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        new WorkspaceVariable(workspace, variable("old", false))
                .update()
                .secured(true)
                .send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().value()).isEqualTo("old");
            softly.assertThat(payload.getValue().secured()).isTrue();
        });
    }

    @Test
    void send_shouldSendTheSetValue_whenAPlainVariableHoldsAnother() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload = updated();

        new WorkspaceVariable(workspace, variable("old", false))
                .update()
                .value("new")
                .send();

        assertThat(payload.getValue().value()).isEqualTo("new");
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingWasSetOnAPlainVariable() {
        final Throwable thrown = catchThrowable(() -> new WorkspaceVariable(workspace, variable("old", false))
                .update()
                .send());

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingWasSet() {
        final Throwable thrown = catchThrowable(() -> sut.update().send());

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void key_shouldThrow_whenTheKeyIsMissing(final String key) {
        final Throwable thrown = catchThrowable(() -> sut.update().key(key));

        assertThat(thrown)
                .isInstanceOfAny(NullPointerException.class, IllegalArgumentException.class)
                .hasMessageContaining("key");
    }

    @Test
    void value_shouldThrowNullPointerException_whenTheValueIsNull() {
        final Throwable thrown = catchThrowable(() -> sut.update().value(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("value");
    }

    private ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> updated() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePipelineVariableForWorkspacePayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdatePipelineVariableForWorkspacePayload.class);
        final BitbucketPipelineVariable response = variable("v", false);
        when(bitbucket.pipelines().updatePipelineVariableForWorkspace(eq(WORKSPACE), eq(UUID), payload.capture()))
                .thenReturn(response);
        return payload;
    }
}
