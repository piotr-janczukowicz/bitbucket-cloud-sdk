package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.account;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.gpg.BitbucketGpgAccountKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.ssh.BitbucketSshAccountKeyBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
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
class AccountWireTest {

    private static final String ACCOUNT = "/user";
    private static final String SSH_KEYS = "/users/%7Bu-1%7D/ssh-keys";
    private static final String SSH_KEY = SSH_KEYS + "/%7Bk-1%7D";
    private static final String GPG_KEYS = "/users/%7Bu-1%7D/gpg-keys";
    private static final String GPG_KEY = GPG_KEYS + "/ABC123";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(sshCalls(), gpgCalls()).flatMap(calls -> calls);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        stubAccount();

        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void sshKeys_shouldLoadTheAccountFirst_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SSH_KEYS;
        stubAccount();
        HTTP.stub(GET, path, json("{\"values\":[]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            BitbucketSdk.of(client).me().sshKeys();

            HTTP.verifyRequested(GET, StubServerFixtures.API_ROOT + ACCOUNT);
            HTTP.verifyRequested(GET, path);
        }
    }

    @Test
    void addSshKey_shouldLeaveOutTheExpiry_whenNoneIsGiven() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SSH_KEYS;
        stubAccount();
        HTTP.stub(POST, path, json("{\"uuid\":\"{k-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            BitbucketSdk.of(client).me().addSshKey("Work key", "ssh-ed25519 AAAA");

            HTTP.verifyBody(POST, path, "{\"key\":\"ssh-ed25519 AAAA\",\"label\":\"Work key\"}");
        }
    }

    @Test
    void addSshKey_shouldSendTheExpiry_whenOneIsGiven() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SSH_KEYS;
        stubAccount();
        HTTP.stub(POST, path, json("{\"uuid\":\"{k-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            BitbucketSdk.of(client)
                    .me()
                    .addSshKey("Work key", "ssh-ed25519 AAAA", Instant.parse("2027-01-01T10:00:00Z"));

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"key\":\"ssh-ed25519 AAAA\",\"label\":\"Work key\",\"expires_on\":\"2027-01-01T10:00:00Z\"}");
        }
    }

    @Test
    void send_shouldSendOnlyTheTitle_whenItChanged() throws IOException {
        final String path = StubServerFixtures.API_ROOT + SSH_KEY;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{k-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            sshKeyOf(BitbucketSdk.of(client)).update().title("Work key").send();

            HTTP.verifyBody(PUT, path, "{\"label\":\"Work key\"}");
        }
    }

    @Test
    void addGpgKey_shouldSendNameAndKey_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + GPG_KEYS;
        stubAccount();
        HTTP.stub(POST, path, json("{\"fingerprint\":\"ABC123\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            BitbucketSdk.of(client).me().addGpgKey("laptop", "armored");

            HTTP.verifyBody(POST, path, "{\"key\":\"armored\",\"name\":\"laptop\"}");
        }
    }

    private static Stream<WireCall> sshCalls() {
        return Stream.of(
                get("me.sshKeys", SSH_KEYS, sdk -> sdk.me().sshKeys()),
                get("me.sshKey", SSH_KEY, sdk -> sdk.me().sshKey("{k-1}")),
                post("me.addSshKey", SSH_KEYS, sdk -> sdk.me().addSshKey("Work key", "ssh-ed25519 AAAA")),
                get("sshKey.refresh", SSH_KEY, sdk -> sshKeyOf(sdk).refresh()),
                put(
                        "sshKeyUpdate.send",
                        SSH_KEY,
                        sdk -> sshKeyOf(sdk).update().title("Work key").send()),
                delete("sshKey.delete", SSH_KEY, sdk -> sshKeyOf(sdk).delete()));
    }

    private static Stream<WireCall> gpgCalls() {
        return Stream.of(
                get("me.gpgKeys", GPG_KEYS, sdk -> sdk.me().gpgKeys()),
                get("me.gpgKey", GPG_KEY, sdk -> sdk.me().gpgKey("ABC123")),
                post("me.addGpgKey", GPG_KEYS, sdk -> sdk.me().addGpgKey("armored")),
                get("gpgKey.refresh", GPG_KEY, sdk -> gpgKeyOf(sdk).refresh()),
                delete("gpgKey.delete", GPG_KEY, sdk -> gpgKeyOf(sdk).delete()));
    }

    private static void stubAccount() {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + ACCOUNT, json("{\"type\":\"user\",\"uuid\":\"{u-1}\"}"));
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }

    private static User userOf(final BitbucketSdk sdk) {
        return new User(sdk, BitbucketAccountBuilder.builder().uuid("{u-1}").build());
    }

    private static SshKey sshKeyOf(final BitbucketSdk sdk) {
        return new SshKey(
                userOf(sdk),
                BitbucketSshAccountKeyBuilder.builder().uuid("{k-1}").build());
    }

    private static GpgKey gpgKeyOf(final BitbucketSdk sdk) {
        return new GpgKey(
                userOf(sdk),
                BitbucketGpgAccountKeyBuilder.builder().fingerprint("ABC123").build());
    }
}
