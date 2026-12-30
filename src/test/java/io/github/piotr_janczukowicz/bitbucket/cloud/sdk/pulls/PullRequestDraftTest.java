package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketCreatePullRequestPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class PullRequestDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PullRequestDraft sut = repository.newPullRequest("Add login", "feature/login");

    @Test
    void send_shouldLeaveOutTheDestination_whenItIsNotSet() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestPayload> payload = created();

        final PullRequest result = sut.send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(ID);
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(payload.getValue().title()).isEqualTo("Add login");
            softly.assertThat(payload.getValue().source().branch().name()).isEqualTo("feature/login");
            softly.assertThat(payload.getValue().source().repository()).isNull();
            softly.assertThat(payload.getValue().destination()).isNull();
            softly.assertThat(payload.getValue().reviewers()).isNull();
            softly.assertThat(payload.getValue().draft()).isNull();
            softly.assertThat(payload.getValue().closeSourceBranch()).isNull();
            softly.assertThat(payload.getValue().additionalProperties()).isEmpty();
        });
    }

    @Test
    void send_shouldSendTheDescriptionAsItsOwnField_whenItIsSet() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestPayload> payload = created();

        sut.description("*About*").send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().description()).isEqualTo("*About*");
            softly.assertThat(payload.getValue().summary()).isNull();
        });
    }

    @Test
    void send_shouldSendReviewersByUuidOrAccountId_whenBothKindsAreGiven() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestPayload> payload = created();

        sut.reviewers(List.of("{u}", "557058:1")).send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().reviewers())
                    .extracting(BitbucketAccount::uuid)
                    .containsExactly("{u}", null);
            softly.assertThat(payload.getValue().reviewers())
                    .extracting(BitbucketAccount::accountId)
                    .containsExactly(null, "557058:1");
        });
    }

    @Test
    void send_shouldSendEveryField_whenAllAreSet() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestPayload> payload = created();

        sut.sourceRepository("other/fork")
                .destination("develop")
                .removeSourceBranchOnMerge(true)
                .draft(true)
                .send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().source().repository().fullName())
                    .isEqualTo("other/fork");
            softly.assertThat(payload.getValue().source().branch().name()).isEqualTo("feature/login");
            softly.assertThat(payload.getValue().destination().branch().name()).isEqualTo("develop");
            softly.assertThat(payload.getValue().closeSourceBranch()).isTrue();
            softly.assertThat(payload.getValue().draft()).isTrue();
        });
    }

    @Test
    void setters_shouldRefuseAMissingValue_whenCalled() {
        final Throwable description = catchThrowable(() -> sut.description(null));
        final Throwable destination = catchThrowable(() -> sut.destination(" "));
        final Throwable sourceRepository = catchThrowable(() -> sut.sourceRepository(" "));
        final Throwable reviewers = catchThrowable(() -> sut.reviewers(null));
        final Throwable reviewer = catchThrowable(() -> sut.reviewers(Arrays.asList("{u}", " ")));

        assertSoftly(softly -> {
            softly.assertThat(description).isInstanceOf(NullPointerException.class);
            softly.assertThat(destination).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(sourceRepository).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(reviewers).isInstanceOf(NullPointerException.class);
            softly.assertThat(reviewer).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @ValueSource(strings = {" ", "fork", "other/", "/fork", "other/fork/x"})
    void sourceRepository_shouldThrowIllegalArgumentException_whenTheFullNameIsNotTwoParts(final String fullName) {
        final Throwable thrown = catchThrowable(() -> sut.sourceRepository(fullName));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("fullName");
        verifyNoInteractions(bitbucket);
    }

    private ArgumentCaptor<BitbucketCreatePullRequestPayload> created() throws IOException {
        final ArgumentCaptor<BitbucketCreatePullRequestPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreatePullRequestPayload.class);
        when(bitbucket.pullRequests().createPullRequest(eq(WORKSPACE), eq(SLUG), payload.capture()))
                .thenReturn(response());
        return payload;
    }
}
