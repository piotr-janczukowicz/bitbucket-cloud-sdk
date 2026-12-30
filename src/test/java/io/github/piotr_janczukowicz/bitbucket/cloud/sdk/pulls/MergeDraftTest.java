package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestMergeStrategy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketMergePullRequestPayload;
import io.github.piotr_janczukowicz.bitbucket.json.BitbucketJsonCodecs;
import io.github.piotr_janczukowicz.http.HttpHeaders;
import io.github.piotr_janczukowicz.http.HttpResponse;
import io.github.piotr_janczukowicz.http.client.HttpResult;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class MergeDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final PullRequest pullRequest = new PullRequest(repository(bitbucket), response());
    private final MergeDraft sut = pullRequest.newMerge();

    @Test
    void send_shouldSendOnlyTheType_whenNothingWasSet() throws IOException {
        merges();

        final Merge result = sut.send();

        final String body = sentBody();
        final BitbucketMergePullRequestFilter filter = sentFilter();
        assertSoftly(softly -> {
            softly.assertThat(result.isPending()).isFalse();
            softly.assertThat(body).isEqualTo("{\"type\":\"pullrequest_merge_parameters\"}");
            softly.assertThat(filter).isEqualTo(BitbucketMergePullRequestFilter.empty());
        });
    }

    @Test
    void merge_shouldSendOnlyTheType_whenCalled() throws IOException {
        merges();

        final Merge result = pullRequest.merge();

        final String body = sentBody();
        assertSoftly(softly -> {
            softly.assertThat(result.isPending()).isFalse();
            softly.assertThat(body).isEqualTo("{\"type\":\"pullrequest_merge_parameters\"}");
        });
    }

    @Test
    void send_shouldSendStrategyAndMessage_whenBothAreSet() throws IOException {
        merges();

        sut.strategy(BitbucketMergePullRequestMergeStrategy.SQUASH)
                .message("Add login")
                .send();

        assertThat(sentBody())
                .isEqualTo("{\"type\":\"pullrequest_merge_parameters\",\"message\":\"Add login\","
                        + "\"merge_strategy\":\"squash\"}");
    }

    @Test
    void send_shouldSendCloseSourceBranch_whenItIsFalse() throws IOException {
        merges();

        sut.removeSourceBranchOnMerge(false).send();

        assertThat(sentBody()).isEqualTo("{\"type\":\"pullrequest_merge_parameters\",\"close_source_branch\":false}");
    }

    @Test
    void send_shouldSendAsyncInTheQuery_whenItIsSet() throws IOException {
        merges();

        sut.async(true).send();

        assertThat(sentFilter()).isEqualTo(filter(true));
    }

    @Test
    void send_shouldSendAsyncInTheQuery_whenItIsFalse() throws IOException {
        merges();

        sut.async(false).send();

        assertThat(sentFilter()).isEqualTo(filter(false));
    }

    @Test
    void setters_shouldRefuseAMissingValue_whenCalled() {
        final Throwable blank = catchThrowable(() -> sut.message(" "));
        final Throwable message = catchThrowable(() -> sut.message(null));
        final Throwable strategy = catchThrowable(() -> sut.strategy(null));

        assertSoftly(softly -> {
            softly.assertThat(blank)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("message");
            softly.assertThat(message).isInstanceOf(NullPointerException.class).hasMessageContaining("message");
            softly.assertThat(strategy).isInstanceOf(NullPointerException.class).hasMessageContaining("strategy");
        });
        verifyNoInteractions(bitbucket);
    }

    private void merges() throws IOException {
        when(bitbucket
                        .pullRequests()
                        .mergePullRequest(
                                eq(WORKSPACE),
                                eq(SLUG),
                                eq(ID),
                                any(BitbucketMergePullRequestPayload.class),
                                any(BitbucketMergePullRequestFilter.class)))
                .thenReturn(new HttpResult<>(new HttpResponse(200, HttpHeaders.empty(), null), response()));
    }

    private String sentBody() throws IOException {
        final ArgumentCaptor<BitbucketMergePullRequestPayload> payload =
                ArgumentCaptor.forClass(BitbucketMergePullRequestPayload.class);
        verify(bitbucket.pullRequests()).mergePullRequest(eq(WORKSPACE), eq(SLUG), eq(ID), payload.capture(), any());
        return new String(BitbucketJsonCodecs.cloud().encode(payload.getValue()), UTF_8);
    }

    private BitbucketMergePullRequestFilter sentFilter() throws IOException {
        final ArgumentCaptor<BitbucketMergePullRequestFilter> filter =
                ArgumentCaptor.forClass(BitbucketMergePullRequestFilter.class);
        verify(bitbucket.pullRequests()).mergePullRequest(eq(WORKSPACE), eq(SLUG), eq(ID), any(), filter.capture());
        return filter.getValue();
    }

    private static BitbucketMergePullRequestFilter filter(final boolean isAsync) {
        return BitbucketMergePullRequestFilterBuilder.builder().async(isAsync).build();
    }
}
