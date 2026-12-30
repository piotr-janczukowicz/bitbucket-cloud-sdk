package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.deploykeys;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeployKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketProjectDeployKeyBuilder;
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
class DeployKeyWireTest {

    private static final String KEYS = WireTarget.REPO + "/deploy-keys";
    private static final String KEY = KEYS + "/7";
    private static final String SHARED = "/workspaces/my-workspace/projects/KEY/deploy-keys";
    private static final String SHARED_KEY = SHARED + "/7";
    private static final String CREATED_BODY = "{\"key\":\"ssh-ed25519 AAAA\",\"label\":\"ci\"}";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get(
                        "repository.deployKeys",
                        KEYS,
                        sdk -> WireTarget.repository(sdk).deployKeys()),
                get(
                        "repository.deployKey",
                        KEY,
                        sdk -> WireTarget.repository(sdk).deployKey(7)),
                post(
                        "repository.addDeployKey",
                        KEYS,
                        sdk -> WireTarget.repository(sdk).addDeployKey("ci", "ssh-ed25519 AAAA")),
                get("deployKey.refresh", KEY, sdk -> keyOf(sdk).refresh()),
                delete("deployKey.delete", KEY, sdk -> keyOf(sdk).delete()),
                get("project.deployKeys", SHARED, sdk -> projectOf(sdk).deployKeys()),
                get("project.deployKey", SHARED_KEY, sdk -> projectOf(sdk).deployKey(7)),
                post("project.addDeployKey", SHARED, sdk -> projectOf(sdk).addDeployKey("ci", "ssh-ed25519 AAAA")),
                get(
                        "projectDeployKey.refresh",
                        SHARED_KEY,
                        sdk -> sharedKeyOf(sdk).refresh()),
                delete(
                        "projectDeployKey.delete",
                        SHARED_KEY,
                        sdk -> sharedKeyOf(sdk).delete()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void addDeployKey_shouldSendKeyAndTitle_whenCalledOnARepository() throws IOException {
        final String path = StubServerFixtures.API_ROOT + KEYS;
        HTTP.stub(POST, path, json("{\"id\":7}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            WireTarget.repository(BitbucketSdk.of(client)).addDeployKey("ci", "ssh-ed25519 AAAA");

            HTTP.verifyBody(POST, path, CREATED_BODY);
        }
    }

    @Test
    void addDeployKey_shouldSendKeyAndTitle_whenCalledOnAProject() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SHARED;
        HTTP.stub(POST, path, json("{\"id\":7}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            projectOf(BitbucketSdk.of(client)).addDeployKey("ci", "ssh-ed25519 AAAA");

            HTTP.verifyBody(POST, path, CREATED_BODY);
        }
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }

    private static Project projectOf(final BitbucketSdk sdk) {
        return sdk.workspace("my-workspace").project("KEY");
    }

    private static DeployKey keyOf(final BitbucketSdk sdk) {
        return new DeployKey(
                WireTarget.repository(sdk),
                BitbucketDeployKeyBuilder.builder().id(7L).build());
    }

    private static ProjectDeployKey sharedKeyOf(final BitbucketSdk sdk) {
        return new ProjectDeployKey(
                projectOf(sdk),
                BitbucketProjectDeployKeyBuilder.builder().id(7L).build());
    }
}
