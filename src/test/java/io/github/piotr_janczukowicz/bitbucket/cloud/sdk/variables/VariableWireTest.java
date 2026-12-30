package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.VariablesFixtures.variable;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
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
class VariableWireTest {

    private static final String VARIABLES = WireTarget.REPO + "/pipelines_config/variables";
    private static final String VARIABLE = VARIABLES + "/%7Bv-1%7D";
    private static final String SHARED = "/workspaces/my-workspace/pipelines-config/variables";
    private static final String SHARED_VARIABLE = SHARED + "/%7Bv-1%7D";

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
    void variable_shouldReadTheNextPage_whenTheFirstHasNoMatch() throws IOException {
        final String first = StubServerFixtures.API_ROOT + VARIABLES;
        final String second = first + "/next";
        HTTP.stub(GET, first, json(page("token", second)));
        HTTP.stub(GET, second, json("{\"values\":[{\"uuid\":\"{v-2}\",\"key\":\"TOKEN\"}]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final var found = repository(BitbucketSdk.of(client)).variable("TOKEN");

            assertThat(found).map(Variable::id).contains("{v-2}");
        }
    }

    @Test
    void variable_shouldSendNoFurtherRequest_whenTheFirstPageHasIt() throws IOException {
        final String first = StubServerFixtures.API_ROOT + VARIABLES;
        HTTP.stub(GET, first, json(page("TOKEN", first + "/next")));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final int before = HTTP.requests().size();

            final var found = repository(BitbucketSdk.of(client)).variable("TOKEN");

            assertSoftly(softly -> {
                softly.assertThat(found).isPresent();
                softly.assertThat(HTTP.requests()).hasSize(before + 1);
            });
        }
    }

    @Test
    void send_shouldSendOnlyTheKey_whenOnlyTheKeyChanged() throws IOException {
        final String path = StubServerFixtures.API_ROOT + VARIABLE;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{v-1}\",\"key\":\"NEW\",\"secured\":true}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            variableOf(BitbucketSdk.of(client)).update().key("NEW").send();

            HTTP.verifyBody(PUT, path, "{\"key\":\"NEW\"}");
        }
    }

    @Test
    void send_shouldSendTheKeyAndTheValue_whenOnlyTheValueChanged() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SHARED_VARIABLE;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{v-1}\",\"key\":\"TOKEN\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            new WorkspaceVariable(BitbucketSdk.of(client).workspace("my-workspace"), variable("{v-1}", "TOKEN"))
                    .update()
                    .value("v")
                    .send();

            HTTP.verifyBody(PUT, path, "{\"key\":\"TOKEN\",\"value\":\"v\"}");
        }
    }

    @Test
    void send_shouldKeepTheVariableSecured_whenOnlyTheValueChanged() throws IOException {
        final String path = StubServerFixtures.API_ROOT + VARIABLE;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{v-1}\",\"key\":\"TOKEN\",\"secured\":true}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            new Variable(repository(BitbucketSdk.of(client)), variable((String) null, true))
                    .update()
                    .value("v")
                    .send();

            HTTP.verifyBody(PUT, path, "{\"key\":\"TOKEN\",\"value\":\"v\",\"secured\":true}");
        }
    }

    @Test
    void createVariable_shouldSendAnEmptyValue_whenItIsGivenOne() throws IOException {
        final String path = StubServerFixtures.API_ROOT + VARIABLES;
        HTTP.stub(POST, path, json("{\"uuid\":\"{v-1}\",\"key\":\"TOKEN\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client)).createVariable("TOKEN", "");

            HTTP.verifyBody(POST, path, "{\"key\":\"TOKEN\",\"value\":\"\",\"secured\":false}");
        }
    }

    @Test
    void send_shouldNotNameTheValue_whenBitbucketRefuses() throws IOException {
        final String path = StubServerFixtures.API_ROOT + VARIABLE;
        HTTP.stub(
                PUT,
                path,
                StubHttpServer.status(400)
                        .header("Content-Type", "application/json")
                        .body("{\"type\":\"error\",\"error\":{\"message\":\"Bad request\"}}".getBytes(UTF_8)));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final VariableUpdate update =
                    variableOf(BitbucketSdk.of(client)).update().value("hidden-text");

            final Throwable thrown = catchThrowable(update::send);

            assertSoftly(softly -> {
                softly.assertThat(thrown).isInstanceOf(BitbucketApiException.class);
                softly.assertThat(thrown).hasMessageNotContaining("hidden-text");
                softly.assertThat(thrown.toString()).doesNotContain("hidden-text");
                softly.assertThat(update.toString()).doesNotContain("hidden-text");
            });
        }
    }

    private static Stream<WireCall> repositoryCalls() {
        return Stream.of(
                get("repository.variables", VARIABLES, sdk -> repository(sdk).variables()),
                get("repository.variable", VARIABLES, sdk -> repository(sdk).variable("TOKEN")),
                post(
                        "repository.createVariable",
                        VARIABLES,
                        sdk -> repository(sdk).createVariable("TOKEN", "v")),
                get("variable.refresh", VARIABLE, sdk -> variableOf(sdk).refresh()),
                put(
                        "variableUpdate.send",
                        VARIABLE,
                        sdk -> variableOf(sdk).update().value("v").send()),
                delete("variable.delete", VARIABLE, sdk -> variableOf(sdk).delete()));
    }

    private static Stream<WireCall> workspaceCalls() {
        return Stream.of(
                get("workspace.variables", SHARED, sdk -> workspaceOf(sdk).variables()),
                get("workspace.variable", SHARED, sdk -> workspaceOf(sdk).variable("TOKEN")),
                post("workspace.createVariable", SHARED, sdk -> workspaceOf(sdk).createVariable("TOKEN", "v")),
                get(
                        "workspaceVariable.refresh",
                        SHARED_VARIABLE,
                        sdk -> sharedVariableOf(sdk).refresh()),
                put(
                        "workspaceVariableUpdate.send",
                        SHARED_VARIABLE,
                        sdk -> sharedVariableOf(sdk).update().value("v").send()),
                delete(
                        "workspaceVariable.delete",
                        SHARED_VARIABLE,
                        sdk -> sharedVariableOf(sdk).delete()));
    }

    private static Workspace workspaceOf(final BitbucketSdk sdk) {
        return sdk.workspace("my-workspace");
    }

    private static Variable variableOf(final BitbucketSdk sdk) {
        return new Variable(repository(sdk), variable("{v-1}", "TOKEN"));
    }

    private static WorkspaceVariable sharedVariableOf(final BitbucketSdk sdk) {
        return new WorkspaceVariable(workspaceOf(sdk), variable("{v-1}", "TOKEN"));
    }

    private static String page(final String key, final String next) {
        return "{\"values\":[{\"uuid\":\"{v-1}\",\"key\":\"" + key + "\"}],\"next\":\"" + HTTP.uri(next) + "\"}";
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
