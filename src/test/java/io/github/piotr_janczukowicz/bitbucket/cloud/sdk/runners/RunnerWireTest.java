package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.created;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.runners.RunnersFixtures.runner;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class RunnerWireTest {

    private static final String RUNNERS = WireTarget.REPO + "/pipelines-config/runners";
    private static final String RUNNER = RUNNERS + "/%7Br-1%7D";
    private static final String SHARED = "/workspaces/my-workspace/pipelines-config/runners";
    private static final String SHARED_RUNNER = SHARED + "/%7Br-1%7D";
    private static final String CREATED_BODY = "{\"name\":\"linux-1\",\"labels\":[\"self.hosted\",\"linux\"]}";
    private static final String UPDATED_BODY = "{\"name\":\"linux-1\",\"labels\":[\"arm\"]}";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(repositoryCalls(), workspaceCalls()).flatMap(calls -> calls);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void createRunner_shouldSendNameAndLabels_whenCalledOnARepository() throws IOException {
        final String path = StubServerFixtures.API_ROOT + RUNNERS;
        HTTP.stub(POST, path, json("{\"uuid\":\"{r-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client)).createRunner("linux-1", List.of("self.hosted", "linux"));

            HTTP.verifyBody(POST, path, CREATED_BODY);
        }
    }

    @Test
    void createRunner_shouldSendNameAndLabels_whenCalledOnAWorkspace() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SHARED;
        HTTP.stub(POST, path, json("{\"uuid\":\"{r-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            workspaceOf(BitbucketSdk.of(client)).createRunner("linux-1", List.of("self.hosted", "linux"));

            HTTP.verifyBody(POST, path, CREATED_BODY);
        }
    }

    @Test
    void send_shouldSendOnlyNameAndLabels_whenTheRunnerOfARepositoryHoldsASecret() throws IOException {
        final String path = StubServerFixtures.API_ROOT + RUNNER;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{r-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            new Runner(repository(BitbucketSdk.of(client)), created("{r-1}"))
                    .update()
                    .labels(List.of("arm"))
                    .send();

            HTTP.verifyBody(PUT, path, UPDATED_BODY);
        }
    }

    @Test
    void send_shouldSendOnlyNameAndLabels_whenTheRunnerOfAWorkspaceHoldsASecret() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SHARED_RUNNER;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{r-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            new WorkspaceRunner(workspaceOf(BitbucketSdk.of(client)), created("{r-1}"))
                    .update()
                    .labels(List.of("arm"))
                    .send();

            HTTP.verifyBody(PUT, path, UPDATED_BODY);
        }
    }

    private static Stream<WireCall> repositoryCalls() {
        return Stream.of(
                get("repository.runners", RUNNERS, sdk -> repository(sdk).runners()),
                get("repository.runner", RUNNER, sdk -> repository(sdk).runner("{r-1}")),
                post("repository.createRunner", RUNNERS, sdk -> repository(sdk).createRunner("linux-1", List.of())),
                get("runner.refresh", RUNNER, sdk -> runnerOf(sdk).refresh()),
                put(
                        "runnerUpdate.send",
                        RUNNER,
                        sdk -> runnerOf(sdk).update().name("linux-2").send()),
                delete("runner.delete", RUNNER, sdk -> runnerOf(sdk).delete()));
    }

    private static Stream<WireCall> workspaceCalls() {
        return Stream.of(
                get("workspace.runners", SHARED, sdk -> workspaceOf(sdk).runners()),
                get("workspace.runner", SHARED_RUNNER, sdk -> workspaceOf(sdk).runner("{r-1}")),
                post("workspace.createRunner", SHARED, sdk -> workspaceOf(sdk).createRunner("linux-1", List.of())),
                get(
                        "workspaceRunner.refresh",
                        SHARED_RUNNER,
                        sdk -> sharedRunnerOf(sdk).refresh()),
                put(
                        "workspaceRunnerUpdate.send",
                        SHARED_RUNNER,
                        sdk -> sharedRunnerOf(sdk).update().name("linux-2").send()),
                delete(
                        "workspaceRunner.delete",
                        SHARED_RUNNER,
                        sdk -> sharedRunnerOf(sdk).delete()));
    }

    private static Workspace workspaceOf(final BitbucketSdk sdk) {
        return sdk.workspace("my-workspace");
    }

    private static Runner runnerOf(final BitbucketSdk sdk) {
        return new Runner(repository(sdk), runner("{r-1}"));
    }

    private static WorkspaceRunner sharedRunnerOf(final BitbucketSdk sdk) {
        return new WorkspaceRunner(workspaceOf(sdk), runner("{r-1}"));
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
