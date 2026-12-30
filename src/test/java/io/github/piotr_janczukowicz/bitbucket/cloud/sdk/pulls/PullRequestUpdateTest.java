package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketUpdatePullRequestPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class PullRequestUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final PullRequestUpdate sut = new PullRequest(repository, response()).update();

    @Test
    void send_shouldThrowIllegalStateException_whenNothingWasSet() {
        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendOnlyTheTitle_whenOnlyTheTitleIsSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestPayload> payload = updated();

        final PullRequest result = sut.title("Add login").send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(ID);
            softly.assertThat(result.repository()).isSameAs(repository);
            softly.assertThat(payload.getValue().title()).isEqualTo("Add login");
            softly.assertThat(payload.getValue().destination()).isNull();
            softly.assertThat(payload.getValue().reviewers()).isNull();
            softly.assertThat(payload.getValue().closeSourceBranch()).isNull();
            softly.assertThat(payload.getValue().draft()).isNull();
            softly.assertThat(payload.getValue().additionalProperties()).isEmpty();
        });
    }

    @Test
    void send_shouldKeepTheReviewers_whenNoneAreSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestPayload> payload = updated();

        reviewed().title("Add login").send();

        assertThat(payload.getValue().reviewers())
                .extracting(BitbucketAccount::uuid, BitbucketAccount::accountId)
                .containsExactly(tuple("{u-1}", null), tuple(null, "557058:2"));
    }

    @Test
    void send_shouldReplaceTheReviewers_whenOthersAreSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestPayload> payload = updated();

        reviewed().reviewers(List.of()).send();

        assertThat(payload.getValue().reviewers()).isEmpty();
    }

    @Test
    void send_shouldThrowIllegalStateException_whenOnlyHeldReviewersWouldBeSent() {
        final PullRequestUpdate update = reviewed();

        final Throwable thrown = catchThrowable(update::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendEveryField_whenAllAreSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestPayload> payload = updated();

        sut.description("*About*")
                .destination("develop")
                .reviewers(List.of("{u}", "557058:1"))
                .removeSourceBranchOnMerge(false)
                .draft(false)
                .send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().title()).isNull();
            softly.assertThat(payload.getValue().description()).isEqualTo("*About*");
            softly.assertThat(payload.getValue().destination().branch().name()).isEqualTo("develop");
            softly.assertThat(payload.getValue().reviewers())
                    .extracting(BitbucketAccount::uuid)
                    .containsExactly("{u}", null);
            softly.assertThat(payload.getValue().reviewers())
                    .extracting(BitbucketAccount::accountId)
                    .containsExactly(null, "557058:1");
            softly.assertThat(payload.getValue().closeSourceBranch()).isFalse();
            softly.assertThat(payload.getValue().draft()).isFalse();
        });
    }

    @Test
    void setters_shouldRefuseAMissingValue_whenCalled() {
        final Throwable title = catchThrowable(() -> sut.title(" "));
        final Throwable description = catchThrowable(() -> sut.description(null));
        final Throwable destination = catchThrowable(() -> sut.destination(" "));
        final Throwable reviewers = catchThrowable(() -> sut.reviewers(null));

        assertSoftly(softly -> {
            softly.assertThat(title).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(description).isInstanceOf(NullPointerException.class);
            softly.assertThat(destination).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(reviewers).isInstanceOf(NullPointerException.class);
        });
    }

    private PullRequestUpdate reviewed() {
        final BitbucketPullRequest response = BitbucketPullRequestBuilder.builder()
                .id(ID)
                .reviewers(List.of(
                        BitbucketAccountBuilder.builder()
                                .uuid("{u-1}")
                                .accountId("557058:1")
                                .build(),
                        BitbucketAccountBuilder.builder().accountId("557058:2").build()))
                .build();
        return new PullRequest(repository, response).update();
    }

    private ArgumentCaptor<BitbucketUpdatePullRequestPayload> updated() throws IOException {
        final ArgumentCaptor<BitbucketUpdatePullRequestPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdatePullRequestPayload.class);
        when(bitbucket.pullRequests().updatePullRequest(eq(WORKSPACE), eq(SLUG), eq(ID), payload.capture()))
                .thenReturn(response());
        return payload;
    }
}
