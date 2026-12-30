package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDefaultReviewerAndType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroupBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUser;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.lang.reflect.Constructor;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class HandlesTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class);
    private final BitbucketSdk sdk = BitbucketSdk.of(bitbucket);

    @Test
    void constructor_shouldThrowUnsupportedOperationException_whenCalled() throws ReflectiveOperationException {
        final Constructor<Handles> constructor = Handles.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        final Throwable thrown = catchThrowable(constructor::newInstance);

        assertThat(thrown).hasCauseInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void user_shouldReturnAHandleWithTheSummaryFields_whenTheAccountHasThem() {
        final BitbucketAccount account = summary("{u-1}", "557058:1");
        when(account.displayName()).thenReturn("Ada Lovelace");
        when(account.nickname()).thenReturn("ada");

        final User handle = Handles.user(sdk, account).orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(handle.id()).isEqualTo("{u-1}");
            softly.assertThat(handle.displayName()).contains("Ada Lovelace");
            softly.assertThat(handle.nickname()).contains("ada");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void user_shouldBeEmpty_whenSummaryIsNull() {
        final Optional<User> user = Handles.user(sdk, (BitbucketAccount) null);

        assertThat(user).isEmpty();
    }

    @Test
    void user_shouldBeEmpty_whenSummaryHasNoId() {
        final BitbucketAccount listed = summary(null, " ");

        final Optional<User> user = Handles.user(sdk, listed);

        assertThat(user).isEmpty();
    }

    @Test
    void user_shouldReturnAHandleWithTheSummaryFields_whenTheUserSummaryHasThem() {
        final BitbucketUser summary = mock(BitbucketUser.class);
        when(summary.accountId()).thenReturn("557058:1");
        when(summary.displayName()).thenReturn("Ada Lovelace");
        when(summary.nickname()).thenReturn("ada");

        final User handle = Handles.user(sdk, summary).orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(handle.id()).isEqualTo("557058:1");
            softly.assertThat(handle.displayName()).contains("Ada Lovelace");
            softly.assertThat(handle.nickname()).contains("ada");
        });
    }

    @Test
    void user_shouldBeEmpty_whenTheUserSummaryIsNull() {
        final Optional<User> handle = Handles.user(sdk, (BitbucketUser) null);

        assertThat(handle).isEmpty();
    }

    @Test
    void user_shouldBeEmpty_whenTheUserSummaryHasNoId() {
        final Optional<User> handle = Handles.user(sdk, mock(BitbucketUser.class));

        assertThat(handle).isEmpty();
    }

    @Test
    void users_shouldLeaveOutIncompleteSummaries_whenListGiven() {
        final List<BitbucketAccount> listed =
                Arrays.asList(summary("{u-1}", null), null, summary(null, null), summary("{u-2}", null));

        final List<User> users = Handles.users(sdk, listed);

        assertThat(users).extracting(User::id).containsExactly("{u-1}", "{u-2}");
    }

    @Test
    void users_shouldBeEmpty_whenListIsNull() {
        final List<User> users = Handles.users(sdk, (List<BitbucketAccount>) null);

        assertThat(users).isEmpty();
    }

    @Test
    void users_shouldLeaveOutIncompleteSummaries_whenStreamGiven() {
        final Stream<BitbucketAccount> listed = Stream.of(summary("{u-1}", null), summary(null, null));

        final List<User> users = Handles.users(sdk, listed).toList();

        assertThat(users).extracting(User::id).containsExactly("{u-1}");
    }

    @Test
    void reviewers_shouldSkipEntriesWithoutAUser_whenTheStreamHasOne() {
        final BitbucketUser user = mock(BitbucketUser.class);
        when(user.uuid()).thenReturn("{u-1}");
        final BitbucketDefaultReviewerAndType reviewer = mock(BitbucketDefaultReviewerAndType.class);
        when(reviewer.user()).thenReturn(user);
        final BitbucketDefaultReviewerAndType userless = mock(BitbucketDefaultReviewerAndType.class);

        final Stream<User> handles = Handles.reviewers(sdk, Stream.of(userless, reviewer));

        assertThat(handles).extracting(User::id).containsExactly("{u-1}");
    }

    @Test
    void repository_shouldReturnAHandleByUuid_whenTheSummaryNamesTheRepository() {
        final BitbucketRepository summary = repository("my-workspace/my-repo", "{r-1}");

        final Repository handle = Handles.repository(sdk, summary).orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(handle.workspace().slug()).isEqualTo("my-workspace");
            softly.assertThat(handle.id()).isEqualTo("{r-1}");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void repository_shouldBeEmpty_whenTheFullNameIsNotUsable() {
        final List<BitbucketRepository> summaries = List.of(
                repository(null, "{r-1}"),
                repository("my-repo", "{r-1}"),
                repository("/my-repo", "{r-1}"),
                repository("my-workspace/", "{r-1}"),
                repository("a/b/c", "{r-1}"));

        final List<Optional<Repository>> handles = summaries.stream()
                .map(summary -> Handles.repository(sdk, summary))
                .toList();
        final Optional<Repository> missing = Handles.repository(sdk, null);

        assertSoftly(softly -> {
            softly.assertThat(handles).allMatch(Optional::isEmpty);
            softly.assertThat(missing).isEmpty();
        });
    }

    @Test
    void repository_shouldReturnAHandleBySlug_whenTheSummaryHasNoUuid() {
        final Optional<Repository> missing = Handles.repository(sdk, repository("my-workspace/my-repo", null));
        final Optional<Repository> blank = Handles.repository(sdk, repository("my-workspace/my-repo", " "));

        assertSoftly(softly -> {
            softly.assertThat(missing.map(Repository::id)).contains("my-repo");
            softly.assertThat(blank.map(Repository::id)).contains("my-repo");
        });
    }

    @Test
    void repositoryOr_shouldReturnTheListingRepository_whenTheSummaryNamesItOrNone() {
        final Repository bySlug = sdk.repository("my-workspace", "my-repo");
        final Repository byUuid = sdk.repository("my-workspace", "{r-1}");
        final BitbucketRepository same = repository("my-workspace/my-repo", "{r-1}");

        assertSoftly(softly -> {
            softly.assertThat(Handles.repositoryOr(bySlug, same)).isSameAs(bySlug);
            softly.assertThat(Handles.repositoryOr(byUuid, same)).isSameAs(byUuid);
            softly.assertThat(Handles.repositoryOr(bySlug, null)).isSameAs(bySlug);
            softly.assertThat(Handles.repositoryOr(bySlug, repository(null, " ")))
                    .isSameAs(bySlug);
        });
    }

    @Test
    void repositoryOr_shouldReturnAHandleOfTheOther_whenTheSummaryNamesAnotherRepository() {
        final Repository listing = sdk.repository("my-workspace", "my-repo");

        final Repository inOtherWorkspace = Handles.repositoryOr(listing, repository("other/my-repo", "{r-2}"));
        final Repository inSameWorkspace = Handles.repositoryOr(listing, repository("my-workspace/fork", null));
        final Repository byUuidOnly = Handles.repositoryOr(listing, repository(null, "{r-3}"));

        assertSoftly(softly -> {
            softly.assertThat(inOtherWorkspace.workspace().slug()).isEqualTo("other");
            softly.assertThat(inOtherWorkspace.id()).isEqualTo("{r-2}");
            softly.assertThat(inSameWorkspace.id()).isEqualTo("fork");
            softly.assertThat(byUuidOnly.workspace().slug()).isEqualTo("my-workspace");
            softly.assertThat(byUuidOnly.id()).isEqualTo("{r-3}");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void workspaceSlug_shouldBeTheFirstPart_whenTheFullNameHasTwo() {
        final Optional<String> workspace = Handles.workspaceSlug("my-workspace/my-repo");
        final Optional<String> repository = Handles.repositorySlug("my-workspace/my-repo");

        assertSoftly(softly -> {
            softly.assertThat(workspace).contains("my-workspace");
            softly.assertThat(repository).contains("my-repo");
        });
    }

    private static BitbucketRepository repository(final String fullName, final String uuid) {
        final BitbucketRepository summary = mock(BitbucketRepository.class);
        lenient().when(summary.fullName()).thenReturn(fullName);
        lenient().when(summary.uuid()).thenReturn(uuid);
        return summary;
    }

    @Test
    void commit_shouldReturnHandleOfTheRepository_whenSummaryHasSha() {
        final Repository repository = sdk.repository("my-workspace", "my-repo");

        final Commit handle = Handles.commit(
                        repository,
                        BitbucketCommitBuilder.builder().hash("abcdef1").build())
                .orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(handle.sha()).isEqualTo("abcdef1");
            softly.assertThat(handle.repository()).isSameAs(repository);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void commit_shouldBeEmpty_whenSummaryIsNull() {
        final Optional<Commit> commit = Handles.commit(sdk.repository("my-workspace", "my-repo"), null);

        assertThat(commit).isEmpty();
    }

    @Test
    void commit_shouldBeEmpty_whenSummaryHasNoSha() {
        final BitbucketCommit summary = BitbucketCommitBuilder.builder().build();

        final Optional<Commit> commit = Handles.commit(sdk.repository("my-workspace", "my-repo"), summary);

        assertThat(commit).isEmpty();
    }

    @Test
    void commitAt_shouldReturnAHandleInTheNamedRepository_whenTheAddressNamesACommit() {
        final Commit handle = Handles.commitAt(
                        sdk, "https://api.bitbucket.org/2.0/repositories/other/%7Br-1%7D/commit/abcdef1")
                .orElseThrow();

        assertSoftly(softly -> {
            softly.assertThat(handle.sha()).isEqualTo("abcdef1");
            softly.assertThat(handle.repository().workspace().slug()).isEqualTo("other");
            softly.assertThat(handle.repository().id()).isEqualTo("{r-1}");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void commitAt_shouldLeaveOutTheQuery_whenTheAddressHasOne() {
        final Optional<Commit> handle = Handles.commitAt(
                sdk, "https://api.bitbucket.org/2.0/repositories/other/fork/commit/abcdef1?fields=hash");

        assertThat(handle.map(Commit::sha)).contains("abcdef1");
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "https://api.bitbucket.org/2.0/users/ada",
                "https://api.bitbucket.org/2.0/repositories/other/fork/commit",
                "https://api.bitbucket.org/2.0/repositories/other/fork/diff/abcdef1",
                "https://api.bitbucket.org/2.0/repositories/other/fork/commit/%zz"
            })
    void commitAt_shouldBeEmpty_whenTheAddressNamesNoCommit(final String address) {
        final Optional<Commit> handle = Handles.commitAt(sdk, address);

        assertThat(handle).isEmpty();
    }

    private static BitbucketAccount summary(final String uuid, final String accountId) {
        final BitbucketAccount account = mock(BitbucketAccount.class);
        when(account.uuid()).thenReturn(uuid);
        when(account.accountId()).thenReturn(accountId);
        return account;
    }

    @Test
    void groupSlug_shouldBeEmpty_whenThereIsNoGroupOrNoSlug() {
        assertSoftly(softly -> {
            softly.assertThat(Handles.groupSlug(null)).isEmpty();
            softly.assertThat(Handles.groupSlug(BitbucketGroupBuilder.builder().build()))
                    .isEmpty();
            softly.assertThat(Handles.groupSlug(
                            BitbucketGroupBuilder.builder().slug(" ").build()))
                    .isEmpty();
        });
    }

    @Test
    void groupSlug_shouldGiveTheSlug_whenTheGroupHasOne() {
        final Optional<String> slug =
                Handles.groupSlug(BitbucketGroupBuilder.builder().slug("devs").build());

        assertThat(slug).contains("devs");
    }

    @ParameterizedTest
    @CsvSource(
            value = {"a, {u}, a", "NULL, {u}, {u}", "' ', {u}, {u}", "NULL, NULL, NULL", "NULL, ' ', NULL"},
            nullValues = "NULL")
    void externalIdOrUuid_shouldPreferTheExternalId_whenItNamesOne(
            final String externalId, final String uuid, final String expected) {
        final Optional<String> result = Handles.externalIdOrUuid(externalId, uuid);

        assertThat(result).isEqualTo(Optional.ofNullable(expected));
    }
}
