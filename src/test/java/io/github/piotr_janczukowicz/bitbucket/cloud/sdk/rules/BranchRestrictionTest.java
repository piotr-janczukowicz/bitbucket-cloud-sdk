package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.group;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.restriction;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestriction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketListBranchRestrictionsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketListBranchRestrictionsFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroup;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

@UnitTest
class BranchRestrictionTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final BitbucketGroup group = group("developers");
        final BitbucketBranchRestriction response = restriction(7L)
                .branchType(BitbucketBranchRestrictionBranchType.RELEASE)
                .value(2)
                .users(List.of(user("{u-1}"), user(null)))
                .groups(List.of(group))
                .pipelinesSourceBranches(List.of("release/*"))
                .build();

        final BranchRestriction sut = new BranchRestriction(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.id()).isEqualTo(7L);
            softly.assertThat(sut.kind()).contains(BitbucketBranchRestrictionKind.PUSH);
            softly.assertThat(sut.pattern()).contains("main");
            softly.assertThat(sut.branchType()).contains(BitbucketBranchRestrictionBranchType.RELEASE);
            softly.assertThat(sut.value()).hasValue(2);
            softly.assertThat(sut.users()).extracting(User::id).containsExactly("{u-1}");
            softly.assertThat(sut.groups()).containsExactly(group);
            softly.assertThat(sut.sourceBranches()).containsExactly("release/*");
            softly.assertThat(sut.response()).isSameAs(response);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasNoOptionalField() {
        final BranchRestriction sut = new BranchRestriction(
                repository, restriction(7L).pattern("").users(null).groups(null).build());

        assertSoftly(softly -> {
            softly.assertThat(sut.pattern()).isEmpty();
            softly.assertThat(sut.branchType()).isEmpty();
            softly.assertThat(sut.value()).isEmpty();
            softly.assertThat(sut.users()).isEmpty();
            softly.assertThat(sut.groups()).isEmpty();
            softly.assertThat(sut.sourceBranches()).isEmpty();
        });
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final BitbucketBranchRestriction response = restriction(null).build();

        final Throwable thrown = catchThrowable(() -> new BranchRestriction(repository, response));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no id");
    }

    @Test
    void delete_shouldDeleteByTheId_whenCalled() throws IOException {
        new BranchRestriction(repository, restriction(7L).build()).delete();

        verify(bitbucket.branchRestrictions()).deleteBranchRestrictionRule("my-workspace", "my-repo", "7");
    }

    @Test
    void refresh_shouldReturnTheReloadedRestriction_whenItExists() throws IOException {
        when(bitbucket.branchRestrictions().getBranchRestrictionRule("my-workspace", "my-repo", "7"))
                .thenReturn(Optional.of(restriction(7L).pattern("dev").build()));

        final BranchRestriction result =
                new BranchRestriction(repository, restriction(7L).build()).refresh();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(7L);
            softly.assertThat(result.pattern()).contains("dev");
        });
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheRestrictionIsGone() throws IOException {
        when(bitbucket.branchRestrictions().getBranchRestrictionRule("my-workspace", "my-repo", "7"))
                .thenReturn(Optional.empty());
        final BranchRestriction sut =
                new BranchRestriction(repository, restriction(7L).build());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void branchRestriction_shouldBeEmpty_whenBitbucketHasNone() throws IOException {
        when(bitbucket.branchRestrictions().getBranchRestrictionRule("my-workspace", "my-repo", "7"))
                .thenReturn(Optional.empty());

        final Optional<BranchRestriction> result = repository.branchRestriction(7L);

        assertThat(result).isEmpty();
    }

    @Test
    void branchRestriction_shouldReturnTheRestriction_whenBitbucketHasIt() throws IOException {
        when(bitbucket.branchRestrictions().getBranchRestrictionRule("my-workspace", "my-repo", "7"))
                .thenReturn(Optional.of(restriction(7L).build()));

        final Optional<BranchRestriction> result = repository.branchRestriction(7L);

        assertThat(result).map(BranchRestriction::id).contains(7L);
    }

    @Test
    void branchRestrictions_shouldLeaveOutEntries_whenTheyHaveNoId() throws IOException {
        when(bitbucket.branchRestrictions().listBranchRestrictions("my-workspace", "my-repo").stream())
                .thenReturn(Stream.of(restriction(null).build(), restriction(7L).build()));

        final Stream<BranchRestriction> result = repository.branchRestrictions();

        assertThat(result).extracting(BranchRestriction::id).containsExactly(7L);
    }

    @Test
    void branchRestrictions_shouldPassTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListBranchRestrictionsFilter filter = BitbucketListBranchRestrictionsFilterBuilder.builder()
                .kind("push")
                .build();
        when(bitbucket.branchRestrictions().listBranchRestrictions("my-workspace", "my-repo", filter).stream())
                .thenReturn(Stream.of(restriction(7L).build(), restriction(null).build()));

        final Stream<BranchRestriction> result = repository.branchRestrictions(filter);

        assertThat(result).extracting(BranchRestriction::id).containsExactly(7L);
    }
}
