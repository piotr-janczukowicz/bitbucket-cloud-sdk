package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import org.junit.jupiter.api.Test;

@UnitTest
class FilePathsTest {

    @Test
    void constructor_shouldThrowUnsupportedOperationException_whenCalled() throws ReflectiveOperationException {
        final Constructor<FilePaths> constructor = FilePaths.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void relative_shouldDropOneLeadingSlash_whenThereIsOne() {
        final String with = FilePaths.relative("/docs/a.md", "path");
        final String without = FilePaths.relative("docs/a.md", "path");

        assertSoftly(softly -> {
            softly.assertThat(with).isEqualTo("docs/a.md");
            softly.assertThat(without).isEqualTo("docs/a.md");
        });
    }

    @Test
    void relative_shouldRefuseTheValue_whenItIsNoFilePath() {
        final Throwable missing = catchThrowable(() -> FilePaths.relative(null, "path"));
        final Throwable folder = catchThrowable(() -> FilePaths.relative("docs/", "path"));

        assertSoftly(softly -> {
            softly.assertThat(missing).isInstanceOf(NullPointerException.class);
            softly.assertThat(folder).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void written_shouldRefuseTheValue_whenItCannotBeStoredUnderItsName() {
        final Throwable quoted = catchThrowable(() -> FilePaths.written("a\"b", "name"));
        final Throwable blank = catchThrowable(() -> FilePaths.written("docs/ ", "name"));

        assertSoftly(softly -> {
            softly.assertThat(quoted)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("name must not have a double quote: a\"b");
            softly.assertThat(blank)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("name names no file: docs/ ");
        });
    }

    @Test
    void fileName_shouldGiveTheLastSegment_whenThereAreFolders() {
        assertThat(FilePaths.fileName("docs/a.md")).isEqualTo("a.md");
    }
}
