package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.pipeline;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.step;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineRefTargetRefType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpoint;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBranchBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPullRequestEndpointCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketListPipelinesForRepositoryFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketListPipelinesForRepositorySort;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequest;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class PipelineWireTest {

    private static final String PIPELINES = WireTarget.REPO + "/pipelines";
    private static final String PIPELINE = PIPELINES + "/%7Bp-1%7D";
    private static final String STEPS = PIPELINE + "/steps";
    private static final String STEP = STEPS + "/%7Bs-1%7D";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    @RegisterExtension
    static final StubHttpServer STORAGE = HTTP.secondOrigin();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("repository.pipelines", PIPELINES, sdk -> repository(sdk).pipelines()),
                get("repository.pipeline", PIPELINE, sdk -> repository(sdk).pipeline("{p-1}")),
                post(
                        "pipeline.cancel",
                        PIPELINE + "/stopPipeline",
                        sdk -> pipelineOf(sdk).cancel()),
                get("pipeline.refresh", PIPELINE, sdk -> pipelineOf(sdk).refresh()),
                get("pipeline.steps", STEPS, sdk -> pipelineOf(sdk).steps()),
                get("pipeline.step", STEP, sdk -> pipelineOf(sdk).step("{s-1}")),
                get("step.refresh", STEP, sdk -> stepOf(sdk).refresh()),
                get("step.log", STEP + "/log", sdk -> stepOf(sdk).log()),
                get(
                        "step.log(container)",
                        STEP + "/logs/%7Bc-1%7D",
                        sdk -> stepOf(sdk).log("{c-1}")),
                post("step.start", STEP + "/start", sdk -> stepOf(sdk).start()),
                post(
                        "repository.createPipeline",
                        PIPELINES,
                        sdk -> repository(sdk).createPipeline("main")),
                post(
                        "pipelineDraft.send",
                        PIPELINES,
                        sdk -> repository(sdk).newPipeline("main").send()),
                post(
                        "commit.newCustomPipeline",
                        PIPELINES,
                        sdk -> commitOf(sdk).newCustomPipeline("smoke").send()),
                post(
                        "pullRequest.createPipeline",
                        PIPELINES,
                        sdk -> pullRequestOf(sdk).createPipeline()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void pipelines_shouldSendTheQueryAndTheOrder_whenGivenAFilter() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PIPELINES;
        HTTP.stub(GET, path, json("{\"values\":[]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .pipelines(BitbucketListPipelinesForRepositoryFilterBuilder.builder()
                            .targetBranch("main")
                            .sort(BitbucketListPipelinesForRepositorySort.CREATED_ON)
                            .build())
                    .toList();

            HTTP.verifyQueryParam(GET, path, "target.branch", "main");
            HTTP.verifyQueryParam(GET, path, "sort", "created_on");
        }
    }

    @Test
    void pipeline_shouldReadTheSourceBranchAndCommit_whenItRunsAPullRequest() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + PIPELINE, json("""
            {"uuid":"{p-1}",
             "target":{"type":"pipeline_pullrequest_target","source":"feature/login","destination":"main",
                       "commit":{"type":"commit","hash":"abc1234"}},
             "state":{"type":"pipeline_state_completed","name":"COMPLETED",
                      "result":{"type":"pipeline_state_completed_successful","name":"SUCCESSFUL"}}}
            """));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Pipeline found =
                    repository(BitbucketSdk.of(client)).pipeline("{p-1}").orElseThrow();

            assertSoftly(softly -> {
                softly.assertThat(found.ref()).contains("feature/login");
                softly.assertThat(found.commit().map(Commit::sha)).contains("abc1234");
                softly.assertThat(found.isSuccessful()).isTrue();
            });
        }
    }

    @Test
    void pipeline_shouldNotBeCompleted_whenItsStateAndTargetAreUnknown() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + PIPELINE, json("""
            {"uuid":"{p-1}","target":{"type":"pipeline_new_target"},"state":{"type":"pipeline_state_new"}}
            """));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Pipeline found =
                    repository(BitbucketSdk.of(client)).pipeline("{p-1}").orElseThrow();

            assertSoftly(softly -> {
                softly.assertThat(found.status()).isPresent();
                softly.assertThat(found.isCompleted()).isFalse();
                softly.assertThat(found.isSuccessful()).isFalse();
                softly.assertThat(found.ref()).isEmpty();
                softly.assertThat(found.commit()).isEmpty();
            });
        }
    }

    @Test
    void step_shouldBePaused_whenBitbucketSendsThePausedStage() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + STEP, json("""
            {"uuid":"{s-1}",
             "state":{"type":"pipeline_step_state_pending","name":"PENDING","stage":{"name":"PAUSED"}}}
            """));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final PipelineStep found =
                    pipelineOf(BitbucketSdk.of(client)).step("{s-1}").orElseThrow();

            assertThat(found.isPaused()).isTrue();
        }
    }

    @Test
    void log_shouldFollowTheRedirectWithoutTheCredentials_whenTheLogIsInStorage() throws IOException {
        final String stored = "/logs/step.log";
        HTTP.stub(
                GET,
                StubServerFixtures.API_ROOT + STEP + "/log",
                StubHttpServer.status(307)
                        .header("Location", STORAGE.uri(stored).toString()));
        STORAGE.stub(GET, stored, StubHttpServer.status(200).body("stored log".getBytes(UTF_8)));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final String log = stepOf(BitbucketSdk.of(client)).log();

            assertSoftly(softly -> {
                softly.assertThat(log).isEqualTo("stored log");
                softly.assertThat(STORAGE.requests().getLast().header("Authorization"))
                        .isEmpty();
            });
        }
    }

    @Test
    void createPipeline_shouldRunTheBranch_whenCalledWithAName() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Pipeline started = repository(BitbucketSdk.of(client)).createPipeline("feature/login");

            assertThat(started.id()).isEqualTo("{p-1}");
            HTTP.verifyBody(POST, path, """
                {"target":{"type":"pipeline_ref_target","ref_type":"branch","ref_name":"feature/login"}}\
                """);
        }
    }

    @Test
    void send_shouldRunTheTag_whenTheTypeIsTag() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPipeline("v1", BitbucketPipelineRefTargetRefType.TAG)
                    .send();

            HTTP.verifyBody(POST, path, """
                {"target":{"type":"pipeline_ref_target","ref_type":"tag","ref_name":"v1"}}\
                """);
        }
    }

    @Test
    void send_shouldNameTheCommit_whenItIsSet() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPipeline("main")
                    .commit("abc1234")
                    .send();

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"target\":{\"type\":\"pipeline_ref_target\",\"ref_type\":\"branch\",\"ref_name\":\"main\","
                            + "\"commit\":{\"type\":\"commit\",\"hash\":\"abc1234\"}}}");
        }
    }

    @Test
    void send_shouldSendTheSameCompleteBody_whenTheDraftIsSentTwice() throws IOException {
        startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final PipelineDraft draft = repository(BitbucketSdk.of(client))
                    .newPipeline("main")
                    .commit("abc1234")
                    .custom("a")
                    .custom("b");

            draft.send();
            draft.send();

            final String body =
                    "{\"target\":{\"type\":\"pipeline_ref_target\",\"ref_type\":\"branch\",\"ref_name\":\"main\","
                            + "\"commit\":{\"type\":\"commit\",\"hash\":\"abc1234\"},"
                            + "\"selector\":{\"type\":\"custom\",\"pattern\":\"b\"}}}";
            assertThat(HTTP.requests())
                    .extracting(StubHttpServer.RecordedRequest::bodyText)
                    .containsExactly(body, body);
        }
    }

    @Test
    void send_shouldRunTheCustomPipeline_whenItIsNamed() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPipeline("main")
                    .custom("smoke")
                    .send();

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"target\":{\"type\":\"pipeline_ref_target\",\"ref_type\":\"branch\",\"ref_name\":\"main\","
                            + "\"selector\":{\"type\":\"custom\",\"pattern\":\"smoke\"}}}");
        }
    }

    @Test
    void send_shouldSendTheVariablesInOrder_whenTwoAreSet() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPipeline("main")
                    .variable("ZONE", "")
                    .variable("TOKEN", "t", true)
                    .variable("token", "u", false)
                    .send();

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"target\":{\"type\":\"pipeline_ref_target\",\"ref_type\":\"branch\",\"ref_name\":\"main\"},"
                            + "\"variables\":[{\"key\":\"ZONE\",\"value\":\"\"},"
                            + "{\"key\":\"TOKEN\",\"value\":\"t\",\"secured\":true},"
                            + "{\"key\":\"token\",\"value\":\"u\",\"secured\":false}]}");
        }
    }

    @Test
    void newCustomPipeline_shouldRunTheCommit_whenCalled() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            commitOf(BitbucketSdk.of(client)).newCustomPipeline("smoke").send();

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"target\":{\"type\":\"pipeline_commit_target\","
                            + "\"commit\":{\"type\":\"commit\",\"hash\":\"abcdef1234567\"},"
                            + "\"selector\":{\"type\":\"custom\",\"pattern\":\"smoke\"}}}");
        }
    }

    @Test
    void send_shouldReplaceTheSelector_whenTheCommitDraftNamesAnotherOne() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            commitOf(BitbucketSdk.of(client))
                    .newCustomPipeline("smoke")
                    .selector(BitbucketPipelineSelectorType.BRANCHES, "feature/*")
                    .send();

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"target\":{\"type\":\"pipeline_commit_target\","
                            + "\"commit\":{\"type\":\"commit\",\"hash\":\"abcdef1234567\"},"
                            + "\"selector\":{\"type\":\"branches\",\"pattern\":\"feature/*\"}}}");
        }
    }

    @Test
    void createPipeline_shouldRunThePullRequest_whenCalledOnOne() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final BitbucketSdk sdk = BitbucketSdk.of(client);

            final Pipeline started = pullRequestOf(sdk).createPipeline();

            assertThat(started.repository().id()).isEqualTo(repository(sdk).id());
            HTTP.verifyBody(POST, path, pullRequestBody("**"));
        }
    }

    @Test
    void send_shouldRunAnotherPullRequestPipeline_whenItsPatternIsSelected() throws IOException {
        final String path = startsAPipeline();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            pullRequestOf(BitbucketSdk.of(client))
                    .newPipeline()
                    .selector(BitbucketPipelineSelectorType.PULL_REQUESTS, "feature/*")
                    .send();

            HTTP.verifyBody(POST, path, pullRequestBody("feature/*"));
        }
    }

    private static String startsAPipeline() {
        final String path = StubServerFixtures.API_ROOT + PIPELINES;
        HTTP.stub(POST, path, json("{\"uuid\":\"{p-1}\"}"));
        return path;
    }

    private static String pullRequestBody(final String pattern) {
        return "{\"target\":{\"type\":\"pipeline_pullrequest_target\",\"source\":\"feature/login\","
                + "\"destination\":\"main\",\"destination_commit\":{\"type\":\"commit\",\"hash\":\"2222222\"},"
                + "\"commit\":{\"type\":\"commit\",\"hash\":\"1111111\"},\"pullrequest\":{\"id\":3},"
                + "\"selector\":{\"type\":\"pull-requests\",\"pattern\":\"" + pattern + "\"}}}";
    }

    private static Commit commitOf(final BitbucketSdk sdk) {
        return new Commit(repository(sdk), commit(HASH));
    }

    private static PullRequest pullRequestOf(final BitbucketSdk sdk) {
        return new PullRequest(
                repository(sdk),
                BitbucketPullRequestBuilder.builder()
                        .id(3L)
                        .title("Login")
                        .source(endpoint("feature/login", "1111111", "other/fork"))
                        .destination(endpoint("main", "2222222", "my-workspace/my-repo"))
                        .build());
    }

    private static BitbucketPullRequestEndpoint endpoint(
            final String branch, final String hash, final String repository) {
        return BitbucketPullRequestEndpointBuilder.builder()
                .branch(BitbucketPullRequestEndpointBranchBuilder.builder()
                        .name(branch)
                        .build())
                .commit(new BitbucketPullRequestEndpointCommit(hash))
                .repository(BitbucketRepositoryBuilder.builder()
                        .fullName(repository)
                        .build())
                .build();
    }

    private static Pipeline pipelineOf(final BitbucketSdk sdk) {
        return new Pipeline(repository(sdk), pipeline("{p-1}"));
    }

    private static PipelineStep stepOf(final BitbucketSdk sdk) {
        return new PipelineStep(pipelineOf(sdk), step("{s-1}"));
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
