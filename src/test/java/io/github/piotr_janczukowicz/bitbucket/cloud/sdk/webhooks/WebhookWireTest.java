package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.webhooks;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketWebhookSubscriptionEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.webhooks.BitbucketListHookEventsForResourceSubjectType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class WebhookWireTest {

    private static final String HOOKS = WireTarget.REPO + "/hooks";
    private static final String HOOK = HOOKS + "/%7Bw-1%7D";
    private static final String WORKSPACE_HOOKS = "/workspaces/" + WireTarget.WORKSPACE + "/hooks";
    private static final String WORKSPACE_HOOK = WORKSPACE_HOOKS + "/%7Bw-1%7D";
    private static final String SECRET = "s3cret-of-the-hook";
    private static final String HELD = "{\"uuid\":\"{w-1}\",\"url\":\"https://example.com/hook\","
            + "\"description\":\"\",\"active\":true,\"secret_set\":true,\"events\":[\"repo:push\"],"
            + "\"skip_cert_verification\":false}";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get(
                        "repository.webhooks",
                        HOOKS,
                        sdk -> WireTarget.repository(sdk).webhooks()),
                get(
                        "repository.webhook",
                        HOOK,
                        sdk -> WireTarget.repository(sdk).webhook("{w-1}")),
                post("webhookDraft.send", HOOKS, sdk -> draft(sdk).send()),
                put(
                        "webhookUpdate.send",
                        HOOK,
                        sdk -> webhook(sdk).update().active(false).send()),
                delete("webhook.delete", HOOK, sdk -> webhook(sdk).delete()),
                get("webhook.refresh", HOOK, sdk -> webhook(sdk).refresh()),
                get(
                        "workspace.webhooks",
                        WORKSPACE_HOOKS,
                        sdk -> sdk.workspace(WireTarget.WORKSPACE).webhooks()),
                get(
                        "workspace.webhook",
                        WORKSPACE_HOOK,
                        sdk -> sdk.workspace(WireTarget.WORKSPACE).webhook("{w-1}")),
                post(
                        "workspaceWebhookDraft.send",
                        WORKSPACE_HOOKS,
                        sdk -> workspaceDraft(sdk).send()),
                put(
                        "workspaceWebhookUpdate.send",
                        WORKSPACE_HOOK,
                        sdk -> workspaceWebhook(sdk).update().active(false).send()),
                delete(
                        "workspaceWebhook.delete",
                        WORKSPACE_HOOK,
                        sdk -> workspaceWebhook(sdk).delete()),
                get(
                        "workspaceWebhook.refresh",
                        WORKSPACE_HOOK,
                        sdk -> workspaceWebhook(sdk).refresh()),
                get(
                        "sdk.hookEvents",
                        "/hook_events/repository",
                        sdk -> sdk.hookEvents(BitbucketListHookEventsForResourceSubjectType.REPOSITORY)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void send_shouldSendTheDraftAndTheHeldFields_whenARepositoryWebhookIsChanged() throws IOException {
        final String created = StubServerFixtures.API_ROOT + HOOKS;
        final String changed = StubServerFixtures.API_ROOT + HOOK;
        HTTP.stub(POST, created, json(HELD));
        HTTP.stub(PUT, changed, json(HELD));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            draft(BitbucketSdk.of(client)).send().update().clearSecret().send();

            HTTP.verifyBody(
                    POST, created, "{\"url\":\"https://example.com/hook\",\"active\":true,\"events\":[\"repo:push\"]}");
            HTTP.verifyBody(
                    PUT,
                    changed,
                    "{\"url\":\"https://example.com/hook\",\"description\":\"\",\"active\":true,"
                            + "\"events\":[\"repo:push\"],\"secret\":\"\",\"skip_cert_verification\":false}");
        }
    }

    @Test
    void send_shouldSendTheDraftAndTheHeldFields_whenAWorkspaceWebhookIsChanged() throws IOException {
        final String created = StubServerFixtures.API_ROOT + WORKSPACE_HOOKS;
        final String changed = StubServerFixtures.API_ROOT + WORKSPACE_HOOK;
        HTTP.stub(POST, created, json(HELD));
        HTTP.stub(PUT, changed, json(HELD));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            workspaceDraft(BitbucketSdk.of(client))
                    .send()
                    .update()
                    .description("CI")
                    .send();

            HTTP.verifyBody(
                    POST, created, "{\"url\":\"https://example.com/hook\",\"active\":true,\"events\":[\"repo:push\"]}");
            HTTP.verifyBody(
                    PUT,
                    changed,
                    "{\"url\":\"https://example.com/hook\",\"description\":\"CI\",\"active\":true,"
                            + "\"events\":[\"repo:push\"],\"skip_cert_verification\":false}");
        }
    }

    static Stream<WireCall> refusedSends() {
        return Stream.of(
                post("webhookDraft", HOOKS, sdk -> draft(sdk).secret(SECRET).send()),
                put(
                        "webhookUpdate",
                        HOOK,
                        sdk -> webhook(sdk).update().secret(SECRET).send()),
                post(
                        "workspaceWebhookDraft",
                        WORKSPACE_HOOKS,
                        sdk -> workspaceDraft(sdk).secret(SECRET).send()),
                put(
                        "workspaceWebhookUpdate",
                        WORKSPACE_HOOK,
                        sdk -> workspaceWebhook(sdk).update().secret(SECRET).send()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedSends")
    void send_shouldNotNameTheSecret_whenBitbucketRefuses(final WireCall call) {
        HTTP.stub(
                call.method(),
                StubServerFixtures.API_ROOT + call.path(),
                StubHttpServer.status(400)
                        .header("Content-Type", "application/json")
                        .body("{\"type\":\"error\",\"error\":{\"message\":\"Bad request\"}}".getBytes(UTF_8)));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Throwable thrown = catchThrowable(() -> call.action().run(BitbucketSdk.of(client)));

            final List<String> texts = Stream.iterate(thrown, Objects::nonNull, Throwable::getCause)
                    .flatMap(cause -> Stream.of(cause.toString(), String.valueOf(cause.getMessage())))
                    .toList();
            assertSoftly(softly -> {
                softly.assertThat(thrown).isNotNull().hasStackTraceContaining("Bad request");
                softly.assertThat(texts).noneMatch(text -> text.contains(SECRET));
            });
        }
    }

    @Test
    void webhook_shouldGiveEveryUnknownEvent_whenThereAreSeveral() throws IOException {
        HTTP.stub(
                GET,
                StubServerFixtures.API_ROOT + HOOK,
                json("{\"uuid\":\"{w-1}\",\"events\":[\"a:new\",\"repo:push\",\"b:new\"]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Optional<Webhook> found =
                    WireTarget.repository(BitbucketSdk.of(client)).webhook("{w-1}");

            assertThat(found)
                    .get()
                    .extracting(Webhook::events, InstanceOfAssertFactories.LIST)
                    .containsExactly(
                            BitbucketWebhookSubscriptionEvent.UNRECOGNIZED,
                            BitbucketWebhookSubscriptionEvent.REPO_PUSH,
                            BitbucketWebhookSubscriptionEvent.UNRECOGNIZED);
        }
    }

    private static WebhookDraft draft(final BitbucketSdk sdk) {
        return WireTarget.repository(sdk)
                .newWebhook("https://example.com/hook", List.of(BitbucketWebhookSubscriptionEvent.REPO_PUSH));
    }

    private static WorkspaceWebhookDraft workspaceDraft(final BitbucketSdk sdk) {
        return sdk.workspace(WireTarget.WORKSPACE)
                .newWebhook("https://example.com/hook", List.of(BitbucketWebhookSubscriptionEvent.REPO_PUSH));
    }

    private static Webhook webhook(final BitbucketSdk sdk) {
        return new Webhook(WireTarget.repository(sdk), WebhooksFixtures.held().build());
    }

    private static WorkspaceWebhook workspaceWebhook(final BitbucketSdk sdk) {
        return new WorkspaceWebhook(
                sdk.workspace(WireTarget.WORKSPACE), WebhooksFixtures.held().build());
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
