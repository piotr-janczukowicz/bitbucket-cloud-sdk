package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class ResourcesTest {

    @Test
    void constructor_shouldThrowUnsupportedOperationException_whenCalled() throws ReflectiveOperationException {
        final Constructor<Resources> constructor = Resources.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void requirePresent_shouldReturnTheValue_whenPresent() {
        final String value = Resources.requirePresent(Optional.of("found"), "Thing 1");

        assertThat(value).isEqualTo("found");
    }

    @Test
    void requirePresent_shouldThrowIllegalStateException_whenEmpty() {
        final Throwable thrown = catchThrowable(() -> Resources.requirePresent(Optional.empty(), "Thing 1"));

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Thing 1 is gone");
    }

    @Test
    void requirePresent_shouldThrowNullPointerException_whenFoundIsNull() {
        final Throwable thrown = catchThrowable(() -> Resources.requirePresent(null, "Thing 1"));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessage("found must not be null");
    }

    @Test
    void emptyIfGone_shouldGiveWhatIsLoaded_whenNothingIsThrown() throws IOException {
        final Optional<String> found = Resources.emptyIfGone(() -> Optional.of("found"));

        assertThat(found).contains("found");
    }

    @Test
    void emptyIfGone_shouldBeEmpty_whenBitbucketAnswers410() throws IOException {
        final Optional<String> found = Resources.emptyIfGone(() -> {
            throw failure(410);
        });

        assertThat(found).isEmpty();
    }

    @Test
    void emptyIfGone_shouldThrow_whenBitbucketAnswersAnotherStatus() {
        final BitbucketApiException failure = failure(403);

        final Throwable thrown = catchThrowable(() -> Resources.emptyIfGone(() -> {
            throw failure;
        }));

        assertThat(thrown).isSameAs(failure);
    }

    private static BitbucketApiException failure(final int status) {
        return new BitbucketApiException(status, "refused", null, HttpHeaders.empty(), null, null);
    }
}
