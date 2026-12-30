package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@UnitTest
class ListedVariablesTest {

    @Test
    void constructor_shouldThrowUnsupportedOperationException_whenCalled() throws ReflectiveOperationException {
        final Constructor<ListedVariables> constructor = ListedVariables.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @ParameterizedTest
    @CsvSource(
            value = {"null, KEY, false", "' ', KEY, false", "{v}, null, false", "{v}, ' ', false", "{v}, KEY, true"},
            nullValues = "null")
    void isNamed_shouldRequireAUuidAndAKey_whenAsked(final String uuid, final String key, final boolean expected) {
        assertThat(ListedVariables.isNamed(uuid, key)).isEqualTo(expected);
    }

    @Test
    void find_shouldReadNoFurther_whenItHasAMatch() throws IOException {
        final List<String> read = new ArrayList<>();

        final Optional<String> found =
                ListedVariables.find(Stream.of("a", "b", "c").peek(read::add), Function.identity(), "b");

        assertSoftly(softly -> {
            softly.assertThat(found).contains("b");
            softly.assertThat(read).containsExactly("a", "b");
        });
    }

    @Test
    void find_shouldBeEmpty_whenNothingMatches() throws IOException {
        final Optional<String> found = ListedVariables.find(Stream.of("A"), Function.identity(), "a");

        assertThat(found).isEmpty();
    }

    @Test
    void find_shouldThrowTheIOException_whenAPageCannotBeLoaded() {
        final IOException failure = new IOException("broken");
        final Stream<String> listed = Stream.of("a").map(item -> {
            throw new UncheckedIOException(failure);
        });

        final Throwable thrown = catchThrowable(() -> ListedVariables.find(listed, Function.identity(), "a"));

        assertThat(thrown).isSameAs(failure);
    }
}
