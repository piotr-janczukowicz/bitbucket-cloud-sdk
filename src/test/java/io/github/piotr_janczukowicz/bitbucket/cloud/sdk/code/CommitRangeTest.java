package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketGetDiffBetweenCommitsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketGetDiffBetweenCommitsFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketListDiffStatsBetweenCommitsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commits.BitbucketListDiffStatsBetweenCommitsFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDiffStat;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDiffStatBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketFileConflict;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketFileConflictBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class CommitRangeTest {

    private static final String SPEC = "feature..main";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final CommitRange sut = repository.compare("main", "feature");

    @Test
    void accessors_shouldReturnTheRepositoryAndTheRefs_whenCreated() {
        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.source()).isEqualTo("feature");
            softly.assertThat(sut.destination()).isEqualTo("main");
        });
    }

    @Test
    void compare_shouldThrowIllegalArgumentException_whenARefIsBlank() {
        final Throwable destination = catchThrowable(() -> repository.compare(" ", "feature"));
        final Throwable source = catchThrowable(() -> repository.compare("main", " "));

        assertSoftly(softly -> {
            softly.assertThat(destination)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("destination");
            softly.assertThat(source)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("source");
        });
    }

    @Test
    void diff_shouldPutTheSourceFirst_whenCalled() throws IOException {
        when(bitbucket.commits().getDiffBetweenCommits(WORKSPACE, SLUG, SPEC)).thenReturn("diff");

        final String result = sut.diff();

        assertThat(result).isEqualTo("diff");
    }

    @Test
    void diff_shouldPassTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketGetDiffBetweenCommitsFilter filter = BitbucketGetDiffBetweenCommitsFilterBuilder.builder()
                .topic(false)
                .build();
        when(bitbucket.commits().getDiffBetweenCommits(WORKSPACE, SLUG, SPEC, filter))
                .thenReturn("diff");

        final String result = sut.diff(filter);

        assertThat(result).isEqualTo("diff");
    }

    @Test
    void patch_shouldReturnThePatch_whenCalled() throws IOException {
        when(bitbucket.commits().getPatchBetweenCommits(WORKSPACE, SLUG, SPEC)).thenReturn("patch");

        final String result = sut.patch();

        assertThat(result).isEqualTo("patch");
    }

    @Test
    void diffStat_shouldReturnTheEntries_whenCalled() throws IOException {
        final BitbucketDiffStat entry =
                BitbucketDiffStatBuilder.builder().type("diffstat").build();
        when(bitbucket.commits().listDiffStatsBetweenCommits(WORKSPACE, SLUG, SPEC).stream())
                .thenReturn(Stream.of(entry));

        final List<BitbucketDiffStat> result = sut.diffStat().toList();

        assertThat(result).containsExactly(entry);
    }

    @Test
    void diffStat_shouldPassTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketDiffStat entry =
                BitbucketDiffStatBuilder.builder().type("diffstat").build();
        final BitbucketListDiffStatsBetweenCommitsFilter filter =
                BitbucketListDiffStatsBetweenCommitsFilterBuilder.builder()
                        .topic(false)
                        .build();
        when(bitbucket.commits().listDiffStatsBetweenCommits(WORKSPACE, SLUG, SPEC, filter).stream())
                .thenReturn(Stream.of(entry));

        final List<BitbucketDiffStat> result = sut.diffStat(filter).toList();

        assertThat(result).containsExactly(entry);
    }

    @Test
    void filters_shouldThrowNullPointerException_whenNull() {
        final Throwable diff = catchThrowable(() -> sut.diff(null));
        final Throwable diffStat = catchThrowable(() -> sut.diffStat(null));

        assertSoftly(softly -> {
            softly.assertThat(diff).isInstanceOf(NullPointerException.class);
            softly.assertThat(diffStat).isInstanceOf(NullPointerException.class);
        });
    }

    @Test
    void conflicts_shouldReturnTheEntries_whenCalled() throws IOException {
        final BitbucketFileConflict entry =
                BitbucketFileConflictBuilder.builder().path("a").build();
        when(bitbucket.commits().listFileConflictsBetweenCommits(WORKSPACE, SLUG, SPEC).stream())
                .thenReturn(Stream.of(entry));

        final List<BitbucketFileConflict> result = sut.conflicts().toList();

        assertThat(result).containsExactly(entry);
    }

    @Test
    void mergeBase_shouldReturnTheLoadedCommit_whenBitbucketFindsOne() throws IOException {
        when(bitbucket.commits().getMergeBaseOfCommits(WORKSPACE, SLUG, SPEC)).thenReturn(Optional.of(commit(HASH)));

        final Optional<Commit> result = sut.mergeBase();

        assertSoftly(softly -> {
            softly.assertThat(result.map(Commit::sha)).contains(HASH);
            softly.assertThat(result.map(Commit::response)).contains(commit(HASH));
        });
    }

    @Test
    void mergeBase_shouldBeEmpty_whenBitbucketFindsNone() throws IOException {
        when(bitbucket.commits().getMergeBaseOfCommits(WORKSPACE, SLUG, SPEC)).thenReturn(Optional.empty());

        final Optional<Commit> result = sut.mergeBase();

        assertThat(result).isEmpty();
    }

    @Test
    void mergeBase_shouldBeEmpty_whenTheCommitHasNoHash() throws IOException {
        when(bitbucket.commits().getMergeBaseOfCommits(WORKSPACE, SLUG, SPEC)).thenReturn(Optional.of(commit(null)));

        final Optional<Commit> result = sut.mergeBase();

        assertThat(result).isEmpty();
    }
}
