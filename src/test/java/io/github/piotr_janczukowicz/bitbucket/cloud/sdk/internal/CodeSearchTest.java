package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseMatchedFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseMatchedFileBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponsePaginationBuilder;
import io.github.piotr_janczukowicz.pagination.PaginationLimitExceededException;
import io.github.piotr_janczukowicz.pagination.PaginationLoopException;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Spliterator;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class CodeSearchTest {

    private static final String WORKSPACE = "my-workspace";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);

    @Test
    void searchCode_shouldAskForTheNextPage_whenThereIsMore() throws IOException {
        answer(
                page("r-1", true, "c-2", file("a")),
                page("r-2", true, "c-3", file("b")),
                page("r-3", false, null, file("c")));

        final List<String> paths = search(Map.of())
                .map(BitbucketSearchCodeResponseMatchedFile::path)
                .toList();

        final List<BitbucketSearchCodePayload> sent = sent(3);
        assertSoftly(softly -> {
            softly.assertThat(paths).containsExactly("a", "b", "c");
            softly.assertThat(sent)
                    .extracting(payload -> payload.query().searchTerm())
                    .containsOnly("logr");
            softly.assertThat(sent)
                    .extracting(BitbucketSearchCodePayload::requestId)
                    .containsExactly(null, "r-1", "r-2");
            softly.assertThat(sent)
                    .extracting(payload -> payload.pagination() == null
                            ? null
                            : payload.pagination().nextCursor())
                    .containsExactly(null, "c-2", "c-3");
            softly.assertThat(sent)
                    .extracting(BitbucketSearchCodePayload::config)
                    .containsOnlyNulls();
            softly.assertThat(sent)
                    .extracting(payload -> payload.query().filters())
                    .containsOnlyNulls();
        });
    }

    @Test
    void searchCode_shouldSendNoRequest_whenTheStreamIsNotRead() {
        final Stream<BitbucketSearchCodeResponseMatchedFile> files = search(Map.of());

        assertThat(files).isNotNull();
        verifyNoInteractions(bitbucket);
    }

    @Test
    void searchCode_shouldNotAskForTheNextPage_whenTheLimitIsReached() throws IOException {
        answer(page("r-1", true, "c-2", file("a"), file("b")));

        final List<BitbucketSearchCodeResponseMatchedFile> files =
                search(Map.of()).limit(2).toList();

        assertThat(files).hasSize(2);
        sent(1);
    }

    @Test
    void searchCode_shouldNotAskForTheNextPage_whenReadByAnIteratorThatStops() throws IOException {
        answer(page("r-1", true, "c-2", file("a")));

        final Iterator<BitbucketSearchCodeResponseMatchedFile> files =
                search(Map.of()).iterator();
        final BitbucketSearchCodeResponseMatchedFile first = files.next();

        assertThat(first.path()).isEqualTo("a");
        sent(1);
    }

    @Test
    void searchCode_shouldReadOn_whenAPageWithMoreHasNoFiles() throws IOException {
        answer(page("r-1", true, "c-2"), page("r-2", false, null, file("b")));

        final List<BitbucketSearchCodeResponseMatchedFile> files =
                search(Map.of()).toList();

        assertThat(files)
                .extracting(BitbucketSearchCodeResponseMatchedFile::path)
                .containsExactly("b");
    }

    static Stream<Arguments> lastPages() {
        return Stream.of(
                Arguments.of("r-1", false, "c-2"),
                Arguments.of("r-1", null, "c-2"),
                Arguments.of("r-1", true, null),
                Arguments.of("r-1", true, " "),
                Arguments.of(null, true, "c-2"),
                Arguments.of(" ", true, "c-2"));
    }

    @ParameterizedTest
    @MethodSource("lastPages")
    void searchCode_shouldStop_whenHasMoreIsFalseOrTheCursorIsMissing(
            final @Nullable String id, final @Nullable Boolean hasMore, final @Nullable String cursor)
            throws IOException {
        answer(page(id, hasMore, cursor, file("a")));

        final List<BitbucketSearchCodeResponseMatchedFile> files =
                search(Map.of()).toList();

        assertThat(files).hasSize(1);
        sent(1);
    }

    @Test
    void searchCode_shouldBeEmpty_whenTheAnswerHasNeitherFilesNorPagination() throws IOException {
        answer(BitbucketSearchCodeResponseBuilder.builder().build());

        final List<BitbucketSearchCodeResponseMatchedFile> files =
                search(Map.of()).toList();

        assertThat(files).isEmpty();
        sent(1);
    }

    @Test
    void searchCode_shouldSendTheSameFilters_whenTheMapChangesBetweenPages() throws IOException {
        answer(page("r-1", true, "c-2", file("a")), page("r-2", false, null, file("b")));
        final List<Object> alternatives = new ArrayList<>(Arrays.asList("go", null, "java"));
        final Map<String, Object> filters = new LinkedHashMap<>();
        filters.put("or", alternatives);
        final Map<String, Object> nested = new HashMap<>();
        nested.put("eq", null);
        filters.put("and", nested);
        final Iterator<BitbucketSearchCodeResponseMatchedFile> files =
                search(filters).iterator();
        alternatives.add("before the first page");

        files.next();
        alternatives.clear();
        nested.put("attribute", "path");
        filters.clear();
        files.next();

        assertThat(sent(2))
                .extracting(payload -> payload.query().filters().toString())
                .containsExactly("{or=[go, null, java], and={eq=null}}", "{or=[go, null, java], and={eq=null}}");
    }

    @Test
    void searchCode_shouldThrowPaginationLoopException_whenACursorComesBack() throws IOException {
        answer(
                page("r-1", true, "c-2", file("a")),
                page("r-2", true, "c-3", file("b")),
                page("r-3", true, "c-2", file("c")));
        final List<String> paths = new ArrayList<>();

        final Throwable thrown = catchThrowable(() -> search(Map.of()).forEach(file -> paths.add(file.path())));

        assertSoftly(softly -> {
            softly.assertThat(thrown)
                    .isInstanceOf(PaginationLoopException.class)
                    .hasMessage("The next page repeated after 3 page(s)");
            softly.assertThat(paths).containsExactly("a", "b", "c");
        });
        sent(3);
    }

    @Test
    void searchCode_shouldThrowPaginationLimitExceededException_whenThereIsMoreAfterTheLastAllowedPage()
            throws IOException {
        answer(page("r-1", true, "c-2", file("a")), page("r-2", true, "c-3", file("b")));
        final List<String> paths = new ArrayList<>();

        final Throwable thrown = catchThrowable(() ->
                CodeSearch.files(bitbucket, WORKSPACE, "logr", Map.of(), 2).forEach(file -> paths.add(file.path())));

        assertSoftly(softly -> {
            softly.assertThat(thrown)
                    .isInstanceOf(PaginationLimitExceededException.class)
                    .hasMessage("pagination exceeded maxPages (2) after 2 page(s)");
            softly.assertThat(paths).containsExactly("a", "b");
        });
        sent(2);
    }

    @Test
    void searchCode_shouldEnd_whenTheLastAllowedPageIsTheLast() throws IOException {
        answer(page("r-1", true, "c-2", file("a")), page("r-2", false, null, file("b")));

        final List<BitbucketSearchCodeResponseMatchedFile> files =
                CodeSearch.files(bitbucket, WORKSPACE, "logr", Map.of(), 2).toList();

        assertThat(files).hasSize(2);
        sent(2);
    }

    @Test
    void searchCode_shouldThrowIllegalArgumentException_whenAPageHoldsANullFile() throws IOException {
        answer(BitbucketSearchCodeResponseBuilder.builder()
                .matchedFiles(Arrays.asList(file("a"), null))
                .build());

        final Throwable thrown = catchThrowable(() -> search(Map.of()).toList());

        assertThat(thrown)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("matchedFiles must not contain null elements");
    }

    @Test
    void searchCode_shouldGiveTheFirstPageAndThrowUncheckedIOException_whenTheSecondFails() throws IOException {
        final IOException failure = new IOException("broken");
        when(bitbucket.workspaces().searchCode(eq(WORKSPACE), any()))
                .thenReturn(page("r-1", true, "c-2", file("a")))
                .thenThrow(failure);
        final List<String> paths = new ArrayList<>();

        final Throwable thrown = catchThrowable(() -> search(Map.of()).forEach(file -> paths.add(file.path())));

        assertSoftly(softly -> {
            softly.assertThat(thrown).isInstanceOf(UncheckedIOException.class).hasCause(failure);
            softly.assertThat(paths).containsExactly("a");
        });
    }

    @Test
    void searchCode_shouldGiveTheFirstPageAndThrowTheClientException_whenTheSecondIsRefused() throws IOException {
        final BitbucketApiException refusal = mock(BitbucketApiException.class);
        when(bitbucket.workspaces().searchCode(eq(WORKSPACE), any()))
                .thenReturn(page("r-1", true, "c-2", file("a")))
                .thenThrow(refusal);
        final List<String> paths = new ArrayList<>();

        final Throwable thrown = catchThrowable(() -> search(Map.of()).forEach(file -> paths.add(file.path())));

        assertSoftly(softly -> {
            softly.assertThat(thrown).isSameAs(refusal);
            softly.assertThat(paths).containsExactly("a");
        });
    }

    @Test
    void searchCode_shouldThrowUncheckedIOException_whenTheTransportFails() throws IOException {
        final IOException failure = new IOException("broken");
        when(bitbucket.workspaces().searchCode(eq(WORKSPACE), any())).thenThrow(failure);

        final Throwable thrown = catchThrowable(() -> search(Map.of()).toList());

        assertThat(thrown).isInstanceOf(UncheckedIOException.class).hasCause(failure);
    }

    @Test
    void searchCode_shouldThrowIllegalArgumentException_whenTheQueryIsBlank() {
        final Throwable thrown = catchThrowable(() -> CodeSearch.files(bitbucket, WORKSPACE, " ", Map.of()));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("query");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void searchCode_shouldThrowNullPointerException_whenAnArgumentIsNull() {
        final Throwable query = catchThrowable(() -> CodeSearch.files(bitbucket, WORKSPACE, null, Map.of()));
        final Throwable filters = catchThrowable(() -> CodeSearch.files(bitbucket, WORKSPACE, "logr", null));

        assertSoftly(softly -> {
            softly.assertThat(query).isInstanceOf(NullPointerException.class).hasMessageContaining("query");
            softly.assertThat(filters).isInstanceOf(NullPointerException.class).hasMessageContaining("filters");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void searchCode_shouldNotSplit_whenAsked() {
        final Spliterator<BitbucketSearchCodeResponseMatchedFile> files =
                search(Map.of()).spliterator();

        assertThat(files.trySplit()).isNull();
        verifyNoInteractions(bitbucket);
    }

    @Test
    void codeSearch_shouldThrowUnsupportedOperationException_whenConstructed() throws NoSuchMethodException {
        final Constructor<CodeSearch> constructor = CodeSearch.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown)
                .isInstanceOf(InvocationTargetException.class)
                .hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    private Stream<BitbucketSearchCodeResponseMatchedFile> search(final Map<String, Object> filters) {
        return CodeSearch.files(bitbucket, WORKSPACE, "logr", filters);
    }

    private void answer(final BitbucketSearchCodeResponse first, final BitbucketSearchCodeResponse... others)
            throws IOException {
        when(bitbucket.workspaces().searchCode(eq(WORKSPACE), any())).thenReturn(first, others);
    }

    private List<BitbucketSearchCodePayload> sent(final int requests) throws IOException {
        final ArgumentCaptor<BitbucketSearchCodePayload> payload =
                ArgumentCaptor.forClass(BitbucketSearchCodePayload.class);
        verify(bitbucket.workspaces(), times(requests)).searchCode(eq(WORKSPACE), payload.capture());
        return payload.getAllValues();
    }

    private static BitbucketSearchCodeResponseMatchedFile file(final String path) {
        return BitbucketSearchCodeResponseMatchedFileBuilder.builder()
                .path(path)
                .build();
    }

    private static BitbucketSearchCodeResponse page(
            final @Nullable String id,
            final @Nullable Boolean hasMore,
            final @Nullable String cursor,
            final BitbucketSearchCodeResponseMatchedFile... files) {
        return BitbucketSearchCodeResponseBuilder.builder()
                .id(id)
                .pagination(BitbucketSearchCodeResponsePaginationBuilder.builder()
                        .hasMore(hasMore)
                        .nextCursor(cursor)
                        .build())
                .matchedFiles(List.of(files))
                .build();
    }
}
