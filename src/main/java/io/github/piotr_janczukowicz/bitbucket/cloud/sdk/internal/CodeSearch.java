package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodePaginationBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeQuery;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeQueryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseMatchedFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponsePagination;
import io.github.piotr_janczukowicz.pagination.PaginationConfiguration;
import io.github.piotr_janczukowicz.pagination.PaginationLimitExceededException;
import io.github.piotr_janczukowicz.pagination.PaginationLoopException;
import io.github.piotr_janczukowicz.util.IoUtils;
import io.github.piotr_janczukowicz.util.ListUtils;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.Spliterator;
import java.util.Spliterators;
import java.util.function.Consumer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.Nullable;

/** Searches the code of a workspace, following the cursor of the results from page to page. */
public final class CodeSearch {

    private CodeSearch() {
        throw new UnsupportedOperationException("Utility class");
    }

    /**
     * Streams the matching files of every page. A page is requested when the stream reaches it, and the filters are
     * copied when this is called. A transport failure is an {@link java.io.UncheckedIOException}, a cursor that comes
     * back is a {@link PaginationLoopException}, more pages than {@link PaginationConfiguration#DEFAULT_MAX_PAGES} are
     * a {@link PaginationLimitExceededException} and a {@code null} file is an {@link IllegalArgumentException}.
     *
     * @param bitbucket the client that sends the requests
     * @param workspace the slug of the workspace
     * @param query the search term
     * @param filters the filters, none when the map is empty
     * @return the matching files
     * @throws NullPointerException if {@code query} or {@code filters} is {@code null}
     * @throws IllegalArgumentException if {@code query} is blank
     */
    public static Stream<BitbucketSearchCodeResponseMatchedFile> files(
            final Bitbucket bitbucket, final String workspace, final String query, final Map<String, Object> filters) {
        return files(bitbucket, workspace, query, filters, PaginationConfiguration.DEFAULT_MAX_PAGES);
    }

    static Stream<BitbucketSearchCodeResponseMatchedFile> files(
            final Bitbucket bitbucket,
            final String workspace,
            final String query,
            final Map<String, Object> filters,
            final int maxPages) {
        requireNotBlank(query, "query");
        requireNonNull(filters, "filters");
        final BitbucketSearchCodeQuery search = BitbucketSearchCodeQueryBuilder.builder()
                .searchTerm(query)
                .filters(filters.isEmpty() ? null : filters)
                .build();
        return StreamSupport.stream(new Files(bitbucket, workspace, search, maxPages), false);
    }

    private static final class Files extends Spliterators.AbstractSpliterator<BitbucketSearchCodeResponseMatchedFile> {

        private final Bitbucket bitbucket;
        private final String workspace;
        private final BitbucketSearchCodeQuery query;
        private final int maxPages;
        private final Set<String> followed = new HashSet<>();
        private Iterator<BitbucketSearchCodeResponseMatchedFile> current = Collections.emptyIterator();
        private @Nullable String requestId;
        private @Nullable String cursor;
        private boolean isLast;
        private int pageCount;

        private Files(
                final Bitbucket bitbucket,
                final String workspace,
                final BitbucketSearchCodeQuery query,
                final int maxPages) {
            super(Long.MAX_VALUE, ORDERED);
            this.bitbucket = bitbucket;
            this.workspace = workspace;
            this.query = query;
            this.maxPages = maxPages;
        }

        @Override
        public boolean tryAdvance(final Consumer<? super BitbucketSearchCodeResponseMatchedFile> action) {
            while (!current.hasNext()) {
                if (isLast) {
                    return false;
                }
                loadNextPage();
            }
            action.accept(current.next());
            return true;
        }

        @Override
        public @Nullable Spliterator<BitbucketSearchCodeResponseMatchedFile> trySplit() {
            return null;
        }

        private void loadNextPage() {
            if (pageCount >= maxPages) {
                throw new PaginationLimitExceededException(maxPages, pageCount);
            }
            if (cursor != null && followed.contains(cursor)) {
                throw new PaginationLoopException("The next page repeated after " + pageCount + " page(s)");
            }
            final BitbucketSearchCodePayload payload = payload();
            final BitbucketSearchCodeResponse page =
                    IoUtils.uncheckedIo(() -> bitbucket.workspaces().searchCode(workspace, payload));
            if (cursor != null) {
                followed.add(cursor);
            }
            pageCount++;
            current = ListUtils.copyOf(ListUtils.orEmpty(page.matchedFiles()), "matchedFiles")
                    .iterator();
            continueFrom(page);
        }

        private BitbucketSearchCodePayload payload() {
            final BitbucketSearchCodePayloadBuilder payload =
                    BitbucketSearchCodePayloadBuilder.builder().query(query);
            if (cursor != null) {
                payload.requestId(requestId)
                        .pagination(BitbucketSearchCodePaginationBuilder.builder()
                                .nextCursor(cursor)
                                .build());
            }
            return payload.build();
        }

        // A page is continued only with both the cursor and the id of the response that gave it.
        private void continueFrom(final BitbucketSearchCodeResponse page) {
            requestId = page.id();
            cursor = nextCursor(page.pagination());
            isLast = isMissing(cursor) || isMissing(requestId);
        }

        private static @Nullable String nextCursor(final @Nullable BitbucketSearchCodeResponsePagination pagination) {
            return pagination != null && Boolean.TRUE.equals(pagination.hasMore()) ? pagination.nextCursor() : null;
        }

        private static boolean isMissing(final @Nullable String value) {
            return value == null || value.isBlank();
        }
    }
}
