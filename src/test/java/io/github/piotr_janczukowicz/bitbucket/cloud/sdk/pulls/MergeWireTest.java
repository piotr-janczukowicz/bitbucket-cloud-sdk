package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.json.JsonDecodeException;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.test.http.StubHttpServer.StubResponse;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
class MergeWireTest {

    private static final String PULL_REQUEST = StubServerFixtures.API_ROOT + WireTarget.REPO + "/pullrequests/7";
    private static final String MERGE = PULL_REQUEST + "/merge";
    private static final String TASK = MERGE + "/task-status/t-1";
    private static final String MERGED = "{\"type\":\"pullrequest\",\"id\":7,\"state\":\"MERGED\"}";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    @RegisterExtension
    static final StubHttpServer OTHER = HTTP.secondOrigin();

    private BitbucketClient client;
    private PullRequest pullRequest;

    @BeforeEach
    void openClient() {
        client = StubServerFixtures.client(HTTP);
        pullRequest = new PullRequest(WireTarget.repository(BitbucketSdk.of(client)), response());
    }

    @AfterEach
    void closeClient() {
        client.close();
    }

    @Test
    void merge_shouldHoldThePullRequest_whenBitbucketAnswers200() throws IOException {
        HTTP.stub(POST, MERGE, json(200, MERGED));

        final Merge result = pullRequest.merge();

        assertSoftly(softly -> {
            softly.assertThat(result.isPending()).isFalse();
            softly.assertThat(result.pullRequest())
                    .flatMap(PullRequest::state)
                    .contains(BitbucketPullRequestState.MERGED);
        });
        HTTP.verifyHeader(POST, MERGE, "Content-Type", "application/json");
        HTTP.verifyBody(POST, MERGE, "{\"type\":\"pullrequest_merge_parameters\"}");
        HTTP.verifyNoQueryParam(POST, MERGE, "async");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "<html></html>", "[]"})
    void merge_shouldSayThatItWasAccepted_whenTheAnswerCannotBeRead(final String body) {
        HTTP.stub(POST, MERGE, json(200, body));

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bitbucket accepted the merge of pull request 7 but its answer cannot be read; read the"
                        + " pull request to see its state");
    }

    @Test
    void merge_shouldThrowIllegalStateException_whenTheAnswerIsTheNullLiteral() {
        HTTP.stub(POST, MERGE, json(200, "null"));

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void merge_shouldBePending_whenBitbucketAnswers202() throws IOException {
        final Merge result = pending();

        assertSoftly(softly -> {
            softly.assertThat(result.isPending()).isTrue();
            softly.assertThat(result.pullRequest()).isEmpty();
            softly.assertThat(HTTP.requests()).hasSize(1);
        });
    }

    @Test
    void merge_shouldBePending_when202HasNoBody() throws IOException {
        HTTP.stub(
                POST,
                MERGE,
                StubHttpServer.status(202).header("Location", HTTP.uri(TASK).toString()));

        final Merge result = pullRequest.merge();

        assertThat(result.isPending()).isTrue();
    }

    @Test
    void send_shouldSendAsyncInTheQuery_whenItIsSet() throws IOException {
        HTTP.stub(POST, MERGE, accepted(HTTP));

        pullRequest.newMerge().async(true).send();

        HTTP.verifyQueryParam(POST, MERGE, "async", "true");
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"task_status\":\"PENDING\"}", "{\"task_status\":\"QUEUED\"}", "{}"})
    void refresh_shouldStayPending_whenTheTaskIsPending(final String body) throws IOException {
        final Merge pending = pending();
        HTTP.stub(GET, TASK, json(200, body));

        final Merge result = pending.refresh();

        assertThat(result.isPending()).isTrue();
        HTTP.verifyRequested(GET, TASK, 1);
    }

    @Test
    void refresh_shouldHoldThePullRequest_whenTheTaskSucceeded() throws IOException {
        final Merge pending = pending();
        HTTP.stub(GET, TASK, json(200, "{\"task_status\":\"SUCCESS\",\"merge_result\":" + MERGED + "}"));

        final Merge result = pending.refresh();

        assertThat(result.pullRequest()).flatMap(PullRequest::state).contains(BitbucketPullRequestState.MERGED);
        HTTP.verifyRequested(GET, PULL_REQUEST, 0);
    }

    @Test
    void refresh_shouldLoadThePullRequest_whenTheResultHasNone() throws IOException {
        final Merge pending = pending();
        HTTP.stub(GET, TASK, json(200, "{\"task_status\":\"SUCCESS\"}"));
        HTTP.stub(GET, PULL_REQUEST, json(200, MERGED));

        final Merge result = pending.refresh();

        assertThat(result.pullRequest()).flatMap(PullRequest::state).contains(BitbucketPullRequestState.MERGED);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"task_status\":\"SUCCESS\",\"merge_result\":{\"id\":\"seven\"}}", "<html></html>"})
    void refresh_shouldSayToReadThePullRequest_whenTheAnswerCannotBeRead(final String body) throws IOException {
        final Merge pending = pending();
        HTTP.stub(GET, TASK, json(200, body));

        final Throwable thrown = catchThrowable(pending::refresh);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bitbucket's answer about the merge of pull request 7 cannot be read; read the pull request"
                        + " to see its state")
                .hasCauseInstanceOf(JsonDecodeException.class);
    }

    @Test
    void refresh_shouldLoadThePullRequest_whenCalledAgainAfterTheReadFailed() throws IOException {
        final Merge pending = pending();
        HTTP.stub(GET, TASK, json(200, "{\"task_status\":\"SUCCESS\"}"));
        HTTP.stub(GET, PULL_REQUEST, StubHttpServer.connectionReset());
        final Throwable failed = catchThrowable(pending::refresh);
        HTTP.stub(GET, PULL_REQUEST, json(200, MERGED));

        final Merge result = pending.refresh();

        assertSoftly(softly -> {
            softly.assertThat(failed).isInstanceOf(IOException.class);
            softly.assertThat(result.isPending()).isFalse();
        });
    }

    @Test
    void refresh_shouldThrowTheClientsException_whenTheMergeFailed() throws IOException {
        final Merge pending = pending();
        HTTP.stub(GET, TASK, json(400, "{\"type\":\"error\",\"error\":{\"message\":\"Merge conflict\"}}"));

        final Throwable thrown = catchThrowable(pending::refresh);

        assertThat(thrown).isInstanceOf(BitbucketApiException.class).hasMessageContaining("Merge conflict");
    }

    @Test
    void refresh_shouldReturnItself_whenTheMergeIsDone() throws IOException {
        HTTP.stub(POST, MERGE, json(200, MERGED));
        final Merge done = pullRequest.merge();

        final Merge result = done.refresh();

        assertSoftly(softly -> {
            softly.assertThat(result).isSameAs(done);
            softly.assertThat(HTTP.requests()).hasSize(1);
        });
    }

    @Test
    void refresh_shouldAskOnlyTheConfiguredServer_whenTheLocationNamesAnotherHost() throws IOException {
        HTTP.stub(POST, MERGE, accepted(OTHER));
        HTTP.stub(GET, TASK, json(200, "{\"task_status\":\"PENDING\"}"));

        pullRequest.merge().refresh();

        HTTP.verifyRequested(GET, TASK, 1);
        assertThat(OTHER.requests()).isEmpty();
    }

    @Test
    void merge_shouldSayThatItWasAccepted_when202HasNoLocation() {
        HTTP.stub(POST, MERGE, 202);

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Bitbucket accepted the merge of pull request 7 but named no task; read the pull request to"
                        + " see its state");
    }

    @Test
    void merge_shouldThrowTheClientsException_whenBitbucketAnswers409() {
        HTTP.stub(POST, MERGE, 409);

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown)
                .isInstanceOfSatisfying(
                        BitbucketApiException.class,
                        exception -> assertThat(exception.statusCode()).isEqualTo(409));
    }

    @ParameterizedTest
    @ValueSource(ints = {500, 502, 503, 504, 555})
    void merge_shouldSendOneRequest_whenTheServerFails(final int status) {
        HTTP.stub(POST, MERGE, status);

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown).isInstanceOf(BitbucketApiException.class);
        HTTP.verifyRequested(POST, MERGE, 1);
    }

    @Test
    void merge_shouldSendOneRequest_whenTheConnectionBreaks() {
        HTTP.stub(POST, MERGE, StubHttpServer.connectionReset());

        final Throwable thrown = catchThrowable(pullRequest::merge);

        assertThat(thrown).isInstanceOf(IOException.class);
        HTTP.verifyRequested(POST, MERGE, 1);
    }

    private Merge pending() throws IOException {
        HTTP.stub(POST, MERGE, accepted(HTTP));
        return pullRequest.merge();
    }

    private static StubResponse accepted(final StubHttpServer server) {
        return json(202, "\"\"").header("Location", server.uri(TASK).toString());
    }

    private static StubResponse json(final int status, final String body) {
        return StubHttpServer.status(status)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
