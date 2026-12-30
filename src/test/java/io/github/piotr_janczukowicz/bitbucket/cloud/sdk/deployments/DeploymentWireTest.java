package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deployments;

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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentEnvironmentBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentStateUnknown;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketDeploymentVariableBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.DeploymentVariable;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.variables.DeploymentVariableUpdate;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.time.Instant;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class DeploymentWireTest {

    private static final String ENVIRONMENTS = WireTarget.REPO + "/environments";
    private static final String ENVIRONMENT = ENVIRONMENTS + "/%7Be-1%7D";
    private static final String DEPLOYMENTS = WireTarget.REPO + "/deployments";
    private static final String DEPLOYMENT = DEPLOYMENTS + "/%7Bd-1%7D";
    private static final String VARIABLES = WireTarget.REPO + "/deployments_config/environments/%7Be-1%7D/variables";
    private static final String VARIABLE = VARIABLES + "/%7Bv-1%7D";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(environmentCalls(), variableCalls()).flatMap(calls -> calls);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void createEnvironment_shouldSendTheTypeByName_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + ENVIRONMENTS;
        HTTP.stub(POST, path, json("{\"uuid\":\"{e-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client)).createEnvironment("QA", "Test");

            HTTP.verifyBody(POST, path, "{\"name\":\"QA\",\"environment_type\":{\"name\":\"Test\"}}");
        }
    }

    @Test
    void deployment_shouldReadEveryField_whenBitbucketSendsACompletedOne() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + DEPLOYMENT, json("""
            {"type":"deployment","uuid":"{d-1}",
             "state":{"type":"deployment_state_completed","name":"COMPLETED",
               "status":{"type":"deployment_state_completed_status_successful","name":"SUCCESSFUL"},
               "deployer":{"type":"user","uuid":"{u-1}"},
               "start_date":"2026-01-01T10:00:00Z","completion_date":"2026-01-01T10:05:00Z"},
             "environment":{"type":"deployment_environment","uuid":"{e-1}"},
             "release":{"type":"deployment_release","name":"#7",
               "commit":{"type":"commit","hash":"abc1234"}}}\
            """));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Deployment found =
                    repository(BitbucketSdk.of(client)).deployment("{d-1}").orElseThrow();

            assertSoftly(softly -> {
                softly.assertThat(found.isSuccessful()).isTrue();
                softly.assertThat(found.environment()).map(Environment::id).contains("{e-1}");
                softly.assertThat(found.releaseName()).contains("#7");
                softly.assertThat(found.commit()).map(Commit::sha).contains("abc1234");
                softly.assertThat(found.deployer()).map(User::id).contains("{u-1}");
                softly.assertThat(found.startedAt()).contains(Instant.parse("2026-01-01T10:00:00Z"));
                softly.assertThat(found.completedAt()).contains(Instant.parse("2026-01-01T10:05:00Z"));
            });
        }
    }

    @Test
    void deployment_shouldKeepTheState_whenItsTypeIsUnknown() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + DEPLOYMENT, json("""
            {"type":"deployment","uuid":"{d-1}",
             "state":{"type":"deployment_state_queued","name":"QUEUED"}}\
            """));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Deployment found =
                    repository(BitbucketSdk.of(client)).deployment("{d-1}").orElseThrow();

            assertSoftly(softly -> {
                softly.assertThat(found.status()).containsInstanceOf(BitbucketDeploymentStateUnknown.class);
                softly.assertThat(found.isCompleted()).isFalse();
                softly.assertThat(found.isSuccessful()).isFalse();
                softly.assertThat(found.deployer()).isEmpty();
                softly.assertThat(found.startedAt()).isEmpty();
                softly.assertThat(found.completedAt()).isEmpty();
            });
        }
    }

    @Test
    void environment_shouldReadTheNamedFields_whenBitbucketSendsThem() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + ENVIRONMENT, json("""
            {"type":"deployment_environment","uuid":"{e-1}","name":"QA","slug":"qa",
             "environment_type":{"type":"deployment_environment_type","name":"Test","rank":0},
             "restrictions":{"type":"deployment_restrictions_configuration","admin_only":true}}\
            """));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Environment found =
                    repository(BitbucketSdk.of(client)).environment("{e-1}").orElseThrow();

            assertSoftly(softly -> {
                softly.assertThat(found.name()).contains("QA");
                softly.assertThat(found.type()).contains("Test");
                softly.assertThat(found.isAdminOnly()).isTrue();
            });
        }
    }

    @Test
    void refresh_shouldReadTheNextPage_whenTheFirstHasNoVariableWithTheUuid() throws IOException {
        final String first = StubServerFixtures.API_ROOT + VARIABLES;
        final String second = first + "/next";
        HTTP.stub(
                GET,
                first,
                json("{\"values\":[{\"uuid\":\"{v-2}\",\"key\":\"TOKEN\"}],\"next\":\"" + HTTP.uri(second) + "\"}"));
        HTTP.stub(GET, second, json("{\"values\":[{\"uuid\":\"{v-1}\",\"key\":\"RENAMED\"}]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final DeploymentVariable fresh = variableOf(BitbucketSdk.of(client)).refresh();

            assertThat(fresh.key()).isEqualTo("RENAMED");
        }
    }

    @Test
    void send_shouldKeepTheVariableSecured_whenOnlyTheValueChanged() throws IOException {
        final String path = StubServerFixtures.API_ROOT + VARIABLE;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{v-1}\",\"key\":\"TOKEN\",\"secured\":true}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            new DeploymentVariable(
                            environmentOf(BitbucketSdk.of(client)),
                            BitbucketDeploymentVariableBuilder.builder()
                                    .uuid("{v-1}")
                                    .key("TOKEN")
                                    .secured(true)
                                    .build())
                    .update()
                    .value("v")
                    .send();

            HTTP.verifyBody(PUT, path, "{\"key\":\"TOKEN\",\"value\":\"v\",\"secured\":true}");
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
            final DeploymentVariableUpdate update =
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

    private static Stream<WireCall> environmentCalls() {
        return Stream.of(
                get(
                        "repository.environments",
                        ENVIRONMENTS,
                        sdk -> repository(sdk).environments()),
                get(
                        "repository.environment",
                        ENVIRONMENT,
                        sdk -> repository(sdk).environment("{e-1}")),
                post(
                        "repository.createEnvironment",
                        ENVIRONMENTS,
                        sdk -> repository(sdk).createEnvironment("QA", "Test")),
                get("environment.find", ENVIRONMENT, sdk -> environmentOf(sdk).find()),
                get(
                        "environment.refresh",
                        ENVIRONMENT,
                        sdk -> environmentOf(sdk).refresh()),
                delete(
                        "environment.delete",
                        ENVIRONMENT,
                        sdk -> environmentOf(sdk).delete()),
                get(
                        "repository.deployments",
                        DEPLOYMENTS,
                        sdk -> repository(sdk).deployments()),
                get("repository.deployment", DEPLOYMENT, sdk -> repository(sdk).deployment("{d-1}")),
                get("deployment.refresh", DEPLOYMENT, sdk -> deploymentOf(sdk).refresh()));
    }

    private static Stream<WireCall> variableCalls() {
        return Stream.of(
                get(
                        "environment.variables",
                        VARIABLES,
                        sdk -> environmentOf(sdk).variables()),
                get("environment.variable", VARIABLES, sdk -> environmentOf(sdk).variable("TOKEN")),
                post(
                        "environment.createVariable",
                        VARIABLES,
                        sdk -> environmentOf(sdk).createVariable("TOKEN", "v")),
                get(
                        "deploymentVariable.refresh",
                        VARIABLES,
                        sdk -> variableOf(sdk).refresh()),
                put(
                        "deploymentVariableUpdate.send",
                        VARIABLE,
                        sdk -> variableOf(sdk).update().value("v").send()),
                delete(
                        "deploymentVariable.delete",
                        VARIABLE,
                        sdk -> variableOf(sdk).delete()));
    }

    private static Environment environmentOf(final BitbucketSdk sdk) {
        return new Environment(
                repository(sdk),
                BitbucketDeploymentEnvironmentBuilder.builder().uuid("{e-1}").build());
    }

    private static Deployment deploymentOf(final BitbucketSdk sdk) {
        return new Deployment(
                repository(sdk),
                BitbucketDeploymentBuilder.builder().uuid("{d-1}").build());
    }

    private static DeploymentVariable variableOf(final BitbucketSdk sdk) {
        return new DeploymentVariable(
                environmentOf(sdk),
                BitbucketDeploymentVariableBuilder.builder()
                        .uuid("{v-1}")
                        .key("TOKEN")
                        .build());
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
