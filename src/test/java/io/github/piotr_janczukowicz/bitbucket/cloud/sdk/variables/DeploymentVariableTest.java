package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.UUID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.deploymentVariable;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.environment;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeploymentVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments.Environment;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class DeploymentVariableTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Environment environment =
            environment(BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG));
    private final DeploymentVariable sut = new DeploymentVariable(environment, deploymentVariable(UUID, "TOKEN"));

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketDeploymentVariable response = deploymentVariable("plain", false);

        final DeploymentVariable loaded = new DeploymentVariable(environment, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.environment()).isSameAs(environment);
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
        final DeploymentVariable secured = new DeploymentVariable(environment, deploymentVariable(value, true));

        assertSoftly(softly -> {
            softly.assertThat(secured.value()).isEmpty();
            softly.assertThat(secured.isSecured()).isTrue();
        });
    }

    @Test
    void value_shouldBeTheEmptyText_whenAnUnsecuredVariableIsEmpty() {
        final DeploymentVariable empty = new DeploymentVariable(environment, deploymentVariable("", (Boolean) null));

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
        final Throwable thrown =
                catchThrowable(() -> new DeploymentVariable(environment, deploymentVariable(uuid, key)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void refresh_shouldReadTheList_whenCalledOnADeploymentVariable() throws IOException {
        final BitbucketDeploymentVariable fresh = deploymentVariable(UUID, "RENAMED");
        listed(deploymentVariable("{v-2}", "TOKEN"), fresh);

        final DeploymentVariable result = sut.refresh();

        assertSoftly(softly -> {
            softly.assertThat(result.response()).isSameAs(fresh);
            softly.assertThat(result.environment()).isSameAs(environment);
        });
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheVariableIsGone() throws IOException {
        listed(deploymentVariable("{v-2}", "TOKEN"));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Variable TOKEN is gone");
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pipelines()).deleteDeploymentVariable(WORKSPACE, SLUG, "{e-1}", UUID);
    }

    private void listed(final BitbucketDeploymentVariable... variables) throws IOException {
        when(bitbucket.pipelines().listDeploymentVariables(WORKSPACE, SLUG, "{e-1}").stream())
                .thenReturn(Stream.of(variables));
    }
}
