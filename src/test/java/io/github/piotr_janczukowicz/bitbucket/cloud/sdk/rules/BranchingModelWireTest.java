package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettingsBranchTypeKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketProjectBranchingModelBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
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
class BranchingModelWireTest {

    private static final String MODEL = WireTarget.REPO + "/branching-model";
    private static final String SETTINGS = MODEL + "/settings";
    private static final String EFFECTIVE = WireTarget.REPO + "/effective-branching-model";
    private static final String PROJECT_MODEL = "/workspaces/" + WireTarget.WORKSPACE + "/projects/PRJ/branching-model";
    private static final String PROJECT_SETTINGS = PROJECT_MODEL + "/settings";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("repository.branchingModel", MODEL, sdk -> repository(sdk).branchingModel()),
                get(
                        "repository.effectiveBranchingModel",
                        EFFECTIVE,
                        sdk -> repository(sdk).effectiveBranchingModel()),
                get(
                        "repository.branchingModelSettings",
                        SETTINGS,
                        sdk -> repository(sdk).branchingModelSettings()),
                get("branchingModel.refresh", MODEL, sdk -> modelOf(sdk).refresh()),
                put(
                        "branchingModelUpdate.send",
                        SETTINGS,
                        sdk -> modelOf(sdk).update().disableProduction().send()),
                get(
                        "project.branchingModel",
                        PROJECT_MODEL,
                        sdk -> projectOf(sdk).branchingModel()),
                get(
                        "project.branchingModelSettings",
                        PROJECT_SETTINGS,
                        sdk -> projectOf(sdk).branchingModelSettings()),
                get(
                        "projectBranchingModel.refresh",
                        PROJECT_MODEL,
                        sdk -> projectModelOf(sdk).refresh()),
                put(
                        "projectBranchingModelUpdate.send",
                        PROJECT_SETTINGS,
                        sdk -> projectModelOf(sdk).update().disableProduction().send()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void send_shouldReadTheModelAfterTheChange_whenCalled() throws IOException {
        stubAnswers(SETTINGS, MODEL);
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final BranchingModel result = modelOf(BitbucketSdk.of(client))
                    .update()
                    .developmentBranch("develop")
                    .send();

            assertThat(result.response().type()).isEqualTo("branching_model");
            HTTP.verifyRequested(GET, StubServerFixtures.API_ROOT + MODEL);
        }
    }

    @Test
    void send_shouldSendOnlyTheChangedParts_whenOneIsSet() throws IOException {
        stubAnswers(SETTINGS, MODEL);
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            modelOf(BitbucketSdk.of(client))
                    .update()
                    .developmentBranch("develop")
                    .send();

            verifySent(SETTINGS, "{\"development\":{\"name\":\"develop\",\"use_mainbranch\":false}}");
        }
    }

    @Test
    void send_shouldSendANullName_whenTheMainBranchIsUsed() throws IOException {
        stubAnswers(SETTINGS, MODEL);
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            modelOf(BitbucketSdk.of(client))
                    .update()
                    .useMainBranchForDevelopment()
                    .useMainBranchForProduction()
                    .send();

            verifySent(
                    SETTINGS,
                    "{\"development\":{\"name\":null,\"use_mainbranch\":true},"
                            + "\"production\":{\"name\":null,\"use_mainbranch\":true,\"enabled\":true}}");
        }
    }

    @Test
    void send_shouldSendTheProductionBranchAndTheTypes_whenSet() throws IOException {
        stubAnswers(SETTINGS, MODEL);
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            modelOf(BitbucketSdk.of(client))
                    .update()
                    .productionBranch("main")
                    .branchType(BitbucketBranchingModelSettingsBranchTypeKind.FEATURE, "feature/")
                    .disableBranchType(BitbucketBranchingModelSettingsBranchTypeKind.HOTFIX)
                    .send();

            verifySent(
                    SETTINGS,
                    "{\"branch_types\":[{\"enabled\":true,\"kind\":\"feature\",\"prefix\":\"feature/\"},"
                            + "{\"enabled\":false,\"kind\":\"hotfix\"}],"
                            + "\"production\":{\"name\":\"main\",\"use_mainbranch\":false,\"enabled\":true}}");
        }
    }

    @Test
    void send_shouldSendEnabledFalseToTheProject_whenProductionIsDisabled() throws IOException {
        stubAnswers(PROJECT_SETTINGS, PROJECT_MODEL);
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            projectModelOf(BitbucketSdk.of(client)).update().disableProduction().send();

            verifySent(PROJECT_SETTINGS, "{\"production\":{\"enabled\":false}}");
        }
    }

    private static void stubAnswers(final String settings, final String model) {
        HTTP.stub(PUT, StubServerFixtures.API_ROOT + settings, json("{}"));
        HTTP.stub(GET, StubServerFixtures.API_ROOT + model, json("{\"type\":\"branching_model\"}"));
    }

    private static void verifySent(final String path, final String body) {
        HTTP.verifyBody(PUT, StubServerFixtures.API_ROOT + path, body);
    }

    private static BranchingModel modelOf(final BitbucketSdk sdk) {
        return new BranchingModel(
                repository(sdk), BitbucketBranchingModelBuilder.builder().build());
    }

    private static Project projectOf(final BitbucketSdk sdk) {
        return sdk.workspace(WireTarget.WORKSPACE).project("PRJ");
    }

    private static ProjectBranchingModel projectModelOf(final BitbucketSdk sdk) {
        return new ProjectBranchingModel(
                projectOf(sdk), BitbucketProjectBranchingModelBuilder.builder().build());
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
