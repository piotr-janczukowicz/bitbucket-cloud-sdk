package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.cache;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.knownHost;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpMethod.DELETE;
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
class PipelineSettingsWireTest {

    private static final String CONFIG = WireTarget.REPO + "/pipelines_config";
    private static final String BUILD_NUMBER = CONFIG + "/build_number";
    private static final String KEY_PAIR = CONFIG + "/ssh/key_pair";
    private static final String HOSTS = CONFIG + "/ssh/known_hosts";
    private static final String HOST = HOSTS + "/%7Bh-1%7D";
    private static final String CACHES = WireTarget.REPO + "/pipelines-config/caches";
    private static final String CACHE = CACHES + "/%7Bk-1%7D";
    private static final String CONTENT = CACHE + "/content-uri";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(settingsCalls(), hostAndCacheCalls()).flatMap(calls -> calls);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void isEnabled_shouldBeFalse_whenBitbucketAnswers404() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + CONFIG, notFound());
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final boolean result = settingsOf(BitbucketSdk.of(client)).isEnabled();

            assertThat(result).isFalse();
        }
    }

    @Test
    void enable_shouldSendOnlyTheFlag_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + CONFIG;
        HTTP.stub(PUT, path, json("{\"enabled\":true}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            settingsOf(BitbucketSdk.of(client)).enable();

            HTTP.verifyBody(PUT, path, "{\"enabled\":true}");
        }
    }

    @Test
    void disable_shouldSendOnlyTheFlag_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + CONFIG;
        HTTP.stub(PUT, path, json("{\"enabled\":false}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            settingsOf(BitbucketSdk.of(client)).disable();

            HTTP.verifyBody(PUT, path, "{\"enabled\":false}");
        }
    }

    @Test
    void updateSshKeyPair_shouldSendBothKeys_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + KEY_PAIR;
        HTTP.stub(PUT, path, json("{\"public_key\":\"public\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            settingsOf(BitbucketSdk.of(client)).updateSshKeyPair("private", "public");

            HTTP.verifyBody(PUT, path, "{\"private_key\":\"private\",\"public_key\":\"public\"}");
        }
    }

    @Test
    void updateSshKeyPair_shouldNotNameTheKey_whenBitbucketRefuses() throws IOException {
        HTTP.stub(
                PUT,
                StubServerFixtures.API_ROOT + KEY_PAIR,
                StubHttpServer.status(400)
                        .header("Content-Type", "application/json")
                        .body("{\"type\":\"error\",\"error\":{\"message\":\"Bad request\"}}".getBytes(UTF_8)));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final PipelineSettings settings = settingsOf(BitbucketSdk.of(client));

            final Throwable thrown = catchThrowable(() -> settings.updateSshKeyPair("hidden-text", "public"));

            assertSoftly(softly -> {
                softly.assertThat(thrown).isInstanceOf(BitbucketApiException.class);
                softly.assertThat(thrown).hasMessageNotContaining("hidden-text");
                softly.assertThat(thrown.toString()).doesNotContain("hidden-text");
            });
        }
    }

    @Test
    void sshPublicKey_shouldBeEmpty_whenThereIsNoKeyPair() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + KEY_PAIR, notFound());
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final var result = settingsOf(BitbucketSdk.of(client)).sshPublicKey();

            assertThat(result).isEmpty();
        }
    }

    @Test
    void createKnownHost_shouldSendTypeAndKey_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + HOSTS;
        HTTP.stub(POST, path, json("{\"uuid\":\"{h-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            settingsOf(BitbucketSdk.of(client)).createKnownHost("example.com", "ssh-ed25519", "AAAA");

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"hostname\":\"example.com\",\"public_key\":{\"key_type\":\"ssh-ed25519\",\"key\":\"AAAA\"}}");
        }
    }

    @Test
    void send_shouldSendTheHeldKeyWithoutFingerprints_whenOnlyTheHostnameChanged() throws IOException {
        final String path = StubServerFixtures.API_ROOT + HOST;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{h-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            new KnownHost(repository(BitbucketSdk.of(client)), knownHost("ssh-ed25519", "AAAA"))
                    .update()
                    .hostname("other.com")
                    .send();

            HTTP.verifyBody(
                    PUT,
                    path,
                    "{\"hostname\":\"other.com\",\"public_key\":{\"key_type\":\"ssh-ed25519\",\"key\":\"AAAA\"}}");
        }
    }

    @Test
    void deleteCaches_shouldSendTheNameAsAQuery_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + CACHES;
        HTTP.stub(DELETE, path, StubHttpServer.status(204));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            settingsOf(BitbucketSdk.of(client)).deleteCaches("maven");

            HTTP.verifyQueryParam(DELETE, path, "name", "maven");
        }
    }

    @Test
    void requestContentUri_shouldBeEmpty_whenTheCacheIsGone() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + CONTENT, notFound());
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final var result = cacheOf(BitbucketSdk.of(client)).requestContentUri();

            assertThat(result).isEmpty();
        }
    }

    private static Stream<WireCall> settingsCalls() {
        return Stream.of(
                get("settings.isEnabled", CONFIG, sdk -> settingsOf(sdk).isEnabled()),
                put("settings.enable", CONFIG, sdk -> settingsOf(sdk).enable()),
                put("settings.disable", CONFIG, sdk -> settingsOf(sdk).disable()),
                put(
                        "settings.updateNextBuildNumber",
                        BUILD_NUMBER,
                        sdk -> settingsOf(sdk).updateNextBuildNumber(42)),
                get("settings.sshPublicKey", KEY_PAIR, sdk -> settingsOf(sdk).sshPublicKey()),
                put(
                        "settings.updateSshKeyPair",
                        KEY_PAIR,
                        sdk -> settingsOf(sdk).updateSshKeyPair("private", "public")),
                delete(
                        "settings.deleteSshKeyPair",
                        KEY_PAIR,
                        sdk -> settingsOf(sdk).deleteSshKeyPair()));
    }

    private static Stream<WireCall> hostAndCacheCalls() {
        return Stream.of(
                get("settings.knownHosts", HOSTS, sdk -> settingsOf(sdk).knownHosts()),
                get("settings.knownHost", HOST, sdk -> settingsOf(sdk).knownHost("{h-1}")),
                post(
                        "settings.createKnownHost",
                        HOSTS,
                        sdk -> settingsOf(sdk).createKnownHost("example.com", "ssh-ed25519", "AAAA")),
                get("knownHost.refresh", HOST, sdk -> hostOf(sdk).refresh()),
                put(
                        "knownHostUpdate.send",
                        HOST,
                        sdk -> hostOf(sdk).update().hostname("other.com").send()),
                delete("knownHost.delete", HOST, sdk -> hostOf(sdk).delete()),
                get("settings.caches", CACHES, sdk -> settingsOf(sdk).caches()),
                delete("settings.deleteCaches", CACHES, sdk -> settingsOf(sdk).deleteCaches("maven")),
                get("cache.requestContentUri", CONTENT, sdk -> cacheOf(sdk).requestContentUri()),
                delete("cache.delete", CACHE, sdk -> cacheOf(sdk).delete()));
    }

    private static PipelineSettings settingsOf(final BitbucketSdk sdk) {
        return repository(sdk).pipelineSettings();
    }

    private static KnownHost hostOf(final BitbucketSdk sdk) {
        return new KnownHost(repository(sdk), knownHost("{h-1}"));
    }

    private static PipelineCache cacheOf(final BitbucketSdk sdk) {
        return new PipelineCache(repository(sdk), cache("{k-1}"));
    }

    private static StubHttpServer.StubResponse notFound() {
        return StubHttpServer.status(404)
                .header("Content-Type", "application/json")
                .body("{\"type\":\"error\",\"error\":{\"message\":\"Not found\"}}".getBytes(UTF_8));
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
