package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.branch;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranch;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketCreateBranchPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketListBranchesFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketListBranchesFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class BranchTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoName() {
        final BitbucketBranch nameless = branch(null);
        final BitbucketBranch blank = branch(" ");

        final Throwable missing = catchThrowable(() -> new Branch(repository, nameless));
        final Throwable empty = catchThrowable(() -> new Branch(repository, blank));

        assertSoftly(softly -> {
            softly.assertThat(missing).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(empty).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void commit_shouldBeAHandleOfTheCommit_whenTheBranchHasOne() {
        final BitbucketBranch response = BitbucketBranchBuilder.builder()
                .name("main")
                .target(commit(HASH))
                .build();

        final Branch sut = new Branch(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEqualTo("main");
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.response()).isSameAs(response);
            softly.assertThat(sut.commit().map(Commit::sha)).contains(HASH);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void commit_shouldBeEmpty_whenTheBranchHasNone() {
        final Branch sut = new Branch(repository, branch("main"));

        final Optional<Commit> commit = sut.commit();

        assertThat(commit).isEmpty();
    }

    @Test
    void refresh_shouldLoadTheBranchByName_whenCalled() throws IOException {
        final BitbucketBranch fresh = branch("feature/login");
        when(bitbucket.refs().getBranch(WORKSPACE, SLUG, "feature/login")).thenReturn(Optional.of(fresh));

        final Branch result = new Branch(repository, branch("feature/login")).refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheBranchIsGone() throws IOException {
        when(bitbucket.refs().getBranch(WORKSPACE, SLUG, "main")).thenReturn(Optional.empty());
        final Branch sut = new Branch(repository, branch("main"));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Branch main is gone");
    }

    @Test
    void delete_shouldDeleteTheBranchByName_whenCalled() throws IOException {
        final Branch sut = new Branch(repository, branch("main"));

        sut.delete();

        verify(bitbucket.refs()).deleteBranch(WORKSPACE, SLUG, "main");
    }

    @Test
    void branches_shouldLeaveOutAnEntryWithoutAName_whenListed() throws IOException {
        when(bitbucket.refs().listBranches(WORKSPACE, SLUG).stream())
                .thenReturn(Stream.of(branch(null), branch(" "), branch("main")));

        final List<String> names = repository.branches().map(Branch::name).toList();

        assertThat(names).containsExactly("main");
    }

    @Test
    void branches_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListBranchesFilter filter =
                BitbucketListBranchesFilterBuilder.builder().q("name ~ \"a\"").build();
        when(bitbucket.refs().listBranches(WORKSPACE, SLUG, filter).stream()).thenReturn(Stream.of(branch("a")));

        final List<String> names = repository.branches(filter).map(Branch::name).toList();

        assertThat(names).containsExactly("a");
    }

    @Test
    void branch_shouldReturnTheBranch_whenBitbucketHasIt() throws IOException {
        when(bitbucket.refs().getBranch(WORKSPACE, SLUG, "main")).thenReturn(Optional.of(branch("main")));

        final Optional<Branch> result = repository.branch("main");

        assertThat(result.map(Branch::name)).contains("main");
    }

    @Test
    void createBranch_shouldSendTheNameAndTheTarget_whenCalled() throws IOException {
        final ArgumentCaptor<BitbucketCreateBranchPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateBranchPayload.class);
        final BitbucketBranch created = branch("next");
        when(bitbucket.refs().createBranch(any(), any(), payload.capture())).thenReturn(created);

        final Branch result = repository.createBranch("next", "main");

        assertSoftly(softly -> {
            softly.assertThat(result.response()).isSameAs(created);
            softly.assertThat(payload.getValue().name()).isEqualTo("next");
            softly.assertThat(payload.getValue().target().hash()).isEqualTo("main");
        });
    }

    @Test
    void createBranch_shouldThrowIllegalArgumentException_whenAnArgumentIsBlank() {
        final Throwable name = catchThrowable(() -> repository.createBranch(" ", HASH));
        final Throwable target = catchThrowable(() -> repository.createBranch("next", " "));
        final Throwable lookup = catchThrowable(() -> repository.branch(" "));

        assertSoftly(softly -> {
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(target).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(lookup).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket.refs());
    }
}
