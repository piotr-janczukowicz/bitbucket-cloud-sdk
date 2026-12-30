package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class ApiAddressesTest {

    @Test
    void constructor_shouldThrowUnsupportedOperationException_whenCalled() throws ReflectiveOperationException {
        final Constructor<ApiAddresses> constructor = ApiAddresses.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void segments_shouldStartAtTheFirstRepositories_whenARepositoryHasThatName() {
        final List<String> segments =
                ApiAddresses.segments("https://proxy.example.com/api/2.0/repositories/w/repositories/diffstat/a");

        assertThat(segments).containsExactly("repositories", "w", "repositories", "diffstat", "a");
    }

    @Test
    void segments_shouldDecodeEachSegment_whenTheAddressIsEncoded() {
        final List<String> segments = ApiAddresses.segments("/2.0/repositories/w/r/commit/a+b%2Fc%20d%0D");

        assertThat(segments).containsExactly("repositories", "w", "r", "commit", "a+b/c d\r");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://bitbucket.org/account/signin",
                "/2.0/repositories/",
                "/2.0/repositories/w//commit/a",
                "/2.0/repositories/w/r/commit/",
                "/2.0/repositories/w/%20/commit/a",
                "/2.0/repositories/w/./commit/a",
                "/2.0/repositories/w/../commit/a",
                "/2.0/repositories/w/%2E%2E/commit/a",
                "/2.0/repositories/w/r/commit/%FF",
                "https://api.bitbucket.org/2.0/repositories/w/r/commit/%zz",
                "https://api.bitbucket.org/2.0/repositories/w/r/commit/%",
                "https://api.bitbucket.org/2.0/users/ada?next=/repositories/w/r/commit/abcdef1",
                "https://api.bitbucket.org/2.0/users/ada#/repositories/w/r/commit/abcdef1"
            })
    void segments_shouldBeEmpty_whenTheAddressIsNotUsable(final String address) {
        final List<String> segments = ApiAddresses.segments(address);

        assertThat(segments).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "?a=b/c", "?a=%zz", "#a/b", "?a=b#c?d"})
    void segments_shouldLeaveOutTheQueryAndTheFragment_whenTheAddressHasThem(final String suffix) {
        final List<String> segments =
                ApiAddresses.segments("https://api.bitbucket.org/2.0/repositories/w/r/commit/abcdef1" + suffix);

        assertThat(segments).containsExactly("repositories", "w", "r", "commit", "abcdef1");
    }
}
