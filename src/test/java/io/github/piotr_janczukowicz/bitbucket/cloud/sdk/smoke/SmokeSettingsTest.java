package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.smoke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.opentest4j.TestAbortedException;

@UnitTest
class SmokeSettingsTest {

    private static final Map<String, String> COMPLETE = Map.of(
            SmokeSettings.EMAIL,
            "someone@example.test",
            SmokeSettings.TOKEN,
            " hidden-token\n",
            SmokeSettings.REPOSITORY,
            "my-workspace/my-smoke-repo");

    @ParameterizedTest
    @ValueSource(strings = {"my-workspace/my-repo", "my-smoke-workspace/prod", "smoke", "a/b/smoke", "/smoke"})
    void of_shouldThrowIllegalStateException_whenTheRepositoryIsNoSandbox(final String repository) {
        final Map<String, String> env = Map.of(SmokeSettings.REPOSITORY, repository);

        final Throwable thrown = catchThrowable(() -> SmokeSettings.of(env));

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(SmokeSettings.REPOSITORY)
                .hasMessageContaining(repository);
    }

    @Test
    void of_shouldReadTheVariables_whenAllAreSet() {
        final SmokeSettings settings = SmokeSettings.of(COMPLETE);

        assertSoftly(softly -> {
            softly.assertThat(settings.isConfigured()).isTrue();
            softly.assertThat(settings.email()).isEqualTo("someone@example.test");
            softly.assertThat(settings.token()).isEqualTo("hidden-token");
            softly.assertThat(settings.workspace()).isEqualTo("my-workspace");
            softly.assertThat(settings.repository()).isEqualTo("my-smoke-repo");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {SmokeSettings.EMAIL, SmokeSettings.TOKEN, SmokeSettings.REPOSITORY})
    void requireConfigured_shouldSkipTheTest_whenAVariableIsMissing(final String missing) {
        final Map<String, String> env = new HashMap<>(COMPLETE);
        env.remove(missing);
        final SmokeSettings settings = SmokeSettings.of(env);

        final Throwable thrown = catchThrowable(settings::requireConfigured);

        assertThat(thrown).isInstanceOf(TestAbortedException.class);
    }

    @Test
    void isConfigured_shouldBeFalse_whenTheTokenIsMissing() {
        final Map<String, String> env = new HashMap<>(COMPLETE);
        env.put(SmokeSettings.TOKEN, " ");

        final boolean configured = SmokeSettings.of(env).isConfigured();

        assertThat(configured).isFalse();
    }

    @Test
    void toString_shouldNotHoldTheToken_whenConfigured() {
        final String text = SmokeSettings.of(COMPLETE).toString();

        assertThat(text)
                .contains("my-workspace/my-smoke-repo")
                .doesNotContain("hidden-token")
                .doesNotContain("someone@example.test");
    }
}
