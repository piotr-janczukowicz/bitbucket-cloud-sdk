package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.CACHE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.cache;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineCache;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineCacheBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineCacheContentUri;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class PipelineCacheTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PipelineCache sut = new PipelineCache(repository, cache(CACHE));

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoUuid(final String uuid) {
        final BitbucketPipelineCache response = cache(uuid);

        final Throwable thrown = catchThrowable(() -> new PipelineCache(repository, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no UUID");
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2026-01-01T10:00:00Z");
        final BitbucketPipelineCache response = BitbucketPipelineCacheBuilder.builder()
                .uuid(CACHE)
                .name("maven")
                .path("~/.m2")
                .fileSizeBytes(12L)
                .createdOn(created)
                .build();

        final PipelineCache result = new PipelineCache(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(result.id()).isEqualTo(CACHE);
            softly.assertThat(result.name()).contains("maven");
            softly.assertThat(result.path()).contains("~/.m2");
            softly.assertThat(result.size()).hasValue(12L);
            softly.assertThat(result.createdAt()).contains(created);
            softly.assertThat(result.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheUuid() {
        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEmpty();
            softly.assertThat(sut.path()).isEmpty();
            softly.assertThat(sut.size()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
        });
    }

    @Test
    void requestContentUri_shouldReturnTheAddress_whenBitbucketGivesOne() throws IOException {
        answers("https://storage.example/cache?signature=s");

        final Optional<URI> result = sut.requestContentUri();

        assertThat(result).contains(URI.create("https://storage.example/cache?signature=s"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void requestContentUri_shouldBeEmpty_whenTheAnswerNamesNone(final String uri) throws IOException {
        answers(uri);

        final Optional<URI> result = sut.requestContentUri();

        assertThat(result).isEmpty();
    }

    @Test
    void requestContentUri_shouldBeEmpty_whenTheCacheIsGone() throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineCacheContentUri(WORKSPACE, SLUG, CACHE))
                .thenReturn(Optional.empty());

        final Optional<URI> result = sut.requestContentUri();

        assertThat(result).isEmpty();
    }

    @Test
    void requestContentUri_shouldNotNameTheAddress_whenItIsNoUri() throws IOException {
        answers("https://storage.example/a b?signature=hidden-signature");

        final Throwable thrown = catchThrowable(sut::requestContentUri);

        assertSoftly(softly -> {
            softly.assertThat(thrown)
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessage("The content address of cache {k-1} is no URI")
                    .hasNoCause();
            softly.assertThat(thrown.getSuppressed()).isEmpty();
        });
    }

    @Test
    void delete_shouldDeleteByUuid_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.pipelines()).deleteRepositoryPipelineCache(WORKSPACE, SLUG, CACHE);
    }

    private void answers(final String uri) throws IOException {
        when(bitbucket.pipelines().getRepositoryPipelineCacheContentUri(WORKSPACE, SLUG, CACHE))
                .thenReturn(Optional.of(new BitbucketPipelineCacheContentUri(uri)));
    }
}
