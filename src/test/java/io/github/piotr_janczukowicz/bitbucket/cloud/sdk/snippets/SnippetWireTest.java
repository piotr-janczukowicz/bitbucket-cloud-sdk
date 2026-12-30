package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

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
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketForbiddenException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippet;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class SnippetWireTest {

    private static final String LIST = "/snippets/my-workspace";
    private static final String SNIPPET = LIST + "/kypj";
    private static final String COMMENTS = SNIPPET + "/comments";
    private static final String COMMENT = COMMENTS + "/5";
    private static final String COMMITS = SNIPPET + "/commits";
    private static final String WATCH = SNIPPET + "/watch";
    private static final String REVISION = SNIPPET + "/abc1234";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get(
                        "workspace.snippets",
                        LIST,
                        sdk -> sdk.workspace("my-workspace").snippets()),
                get(
                        "workspace.snippet",
                        SNIPPET,
                        sdk -> sdk.workspace("my-workspace").snippet("kypj")),
                post(
                        "snippetDraft.send",
                        LIST,
                        sdk -> sdk.workspace("my-workspace")
                                .newSnippet("Notes")
                                .writeFile("a", "x")
                                .send()),
                put(
                        "snippetUpdate.send",
                        SNIPPET,
                        sdk -> snippet(sdk).update().title("New").send()),
                put(
                        "snippetUpdate.send.expectedRevision",
                        REVISION,
                        sdk -> snippet(sdk)
                                .update()
                                .title("New")
                                .expectedRevision("abc1234")
                                .send()),
                delete("snippet.delete", SNIPPET, sdk -> snippet(sdk).delete()),
                get("snippet.refresh", SNIPPET, sdk -> snippet(sdk).refresh()),
                get(
                        "snippet.downloadFile",
                        SNIPPET + "/files/x",
                        sdk -> snippet(sdk).downloadFile("x", new ByteArrayOutputStream())),
                get(
                        "snippet.downloadFile.folder",
                        SNIPPET + "/files/docs/a%20b.txt",
                        sdk -> snippet(sdk).downloadFile("docs/a b.txt", new ByteArrayOutputStream())),
                get(
                        "snippet.downloadFile.ref",
                        REVISION + "/files/x",
                        sdk -> snippet(sdk).downloadFile("x", "abc1234", new ByteArrayOutputStream())),
                get("snippet.commits", COMMITS, sdk -> snippet(sdk).commits()),
                get("snippet.commit", COMMITS + "/abc1234", sdk -> snippet(sdk).commit("abc1234")),
                get("snippet.revision", REVISION, sdk -> snippet(sdk).revision("abc1234")),
                put("snippet.watch", WATCH, sdk -> snippet(sdk).watch()),
                delete("snippet.unwatch", WATCH, sdk -> snippet(sdk).unwatch()),
                get("snippet.isWatched", WATCH, sdk -> snippet(sdk).isWatched()),
                get("snippet.comments", COMMENTS, sdk -> snippet(sdk).comments()),
                get("snippet.comment", COMMENT, sdk -> snippet(sdk).comment(5)),
                post("snippet.comment.send", COMMENTS, sdk -> snippet(sdk).comment("Nice")),
                put("snippetComment.update", COMMENT, sdk -> comment(sdk).update("Better")),
                delete("snippetComment.delete", COMMENT, sdk -> comment(sdk).delete()),
                get("snippetCommit.diff", REVISION + "/diff", sdk -> commit(sdk).diff()),
                get(
                        "snippetCommit.patch",
                        REVISION + "/patch",
                        sdk -> commit(sdk).patch()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 410})
    void snippet_shouldBeEmpty_whenBitbucketAnswers(final int status) throws IOException {
        HTTP.stub(GET, path(SNIPPET), StubHttpServer.status(status));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Optional<Snippet> found =
                    BitbucketSdk.of(client).workspace("my-workspace").snippet("kypj");

            assertThat(found).isEmpty();
        }
    }

    @Test
    void snippet_shouldThrow_whenBitbucketAnswers403() {
        HTTP.stub(GET, path(SNIPPET), StubHttpServer.status(403));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Throwable thrown = catchThrowable(
                    () -> BitbucketSdk.of(client).workspace("my-workspace").snippet("kypj"));

            assertThat(thrown).isInstanceOf(BitbucketForbiddenException.class);
        }
    }

    @Test
    void isWatched_shouldBeFalse_whenBitbucketAnswers404() throws IOException {
        HTTP.stub(GET, path(WATCH), StubHttpServer.status(404));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            assertThat(snippet(BitbucketSdk.of(client)).isWatched()).isFalse();
        }
    }

    @Test
    void downloadFile_shouldFollowTheRedirect_whenTheNewestFileIsRead() throws IOException {
        HTTP.stub(
                GET,
                path(SNIPPET + "/files/x"),
                StubHttpServer.status(302)
                        .header(
                                "Location",
                                HTTP.uri(path(REVISION + "/files/x")).toString()));
        HTTP.stub(GET, path(REVISION + "/files/x"), StubHttpServer.status(200).body("abc".getBytes(UTF_8)));
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final long written = snippet(BitbucketSdk.of(client)).downloadFile("x", out);

            assertSoftly(softly -> {
                softly.assertThat(written).isEqualTo(3L);
                softly.assertThat(out.toString(UTF_8)).isEqualTo("abc");
            });
        }
    }

    @Test
    void send_shouldSendAForm_whenAFileIsWritten() throws IOException {
        HTTP.stub(POST, path(LIST), json("{\"id\":\"kypj\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            BitbucketSdk.of(client)
                    .workspace("my-workspace")
                    .newSnippet("Notes")
                    .isPrivate(true)
                    .writeFile("a b.txt", "x")
                    .send();

            final String body = HTTP.requests().getFirst().bodyText();
            assertThat(body)
                    .contains("name=\"title\"")
                    .contains("name=\"is_private\"")
                    .contains("name=\"file\"; filename=\"a b.txt\"");
        }
    }

    @Test
    void send_shouldSendJsonAndReply_whenNoFileIsChanged() throws IOException {
        HTTP.stub(PUT, path(SNIPPET), json("{\"id\":\"kypj\"}"));
        HTTP.stub(POST, path(COMMENTS), json("{\"id\":6}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final BitbucketSdk sdk = BitbucketSdk.of(client);

            snippet(sdk).update().title("New").send();
            comment(sdk).reply("ok");

            HTTP.verifyBody(PUT, path(SNIPPET), "{\"title\":\"New\"}");
            HTTP.verifyBody(POST, path(COMMENTS), "{\"content\":{\"raw\":\"ok\"},\"parent\":{\"id\":5}}");
        }
    }

    @Test
    void comments_shouldSendTheBody_whenWrittenOrChanged() throws IOException {
        HTTP.stub(POST, path(COMMENTS), json("{\"id\":6}"));
        HTTP.stub(PUT, path(COMMENT), json("{\"id\":5}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final BitbucketSdk sdk = BitbucketSdk.of(client);

            snippet(sdk).comment("Nice");
            comment(sdk).update("Better");

            HTTP.verifyBody(POST, path(COMMENTS), "{\"content\":{\"raw\":\"Nice\"}}");
            HTTP.verifyBody(PUT, path(COMMENT), "{\"content\":{\"raw\":\"Better\"}}");
        }
    }

    @Test
    void send_shouldSendTheWrittenAndTheDeletedFile_whenBothAreChanged() throws IOException {
        HTTP.stub(PUT, path(SNIPPET), json("{\"id\":\"kypj\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            snippet(BitbucketSdk.of(client))
                    .update()
                    .writeFile("new.txt", "content")
                    .deleteFile("old.txt")
                    .send();

            assertThat(HTTP.requests().getFirst().bodyText())
                    .contains("name=\"file\"; filename=\"new.txt\"")
                    .contains("\r\n\r\ncontent\r\n")
                    .contains("name=\"files\"\r\n\r\nold.txt\r\n");
        }
    }

    @Test
    void send_shouldSendTheChange_whenARevisionIsExpected() throws IOException {
        HTTP.stub(PUT, path(REVISION), json("{\"id\":\"kypj\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final BitbucketSdk sdk = BitbucketSdk.of(client);

            snippet(sdk).update().title("New").expectedRevision("abc1234").send();
            HTTP.verifyBody(PUT, path(REVISION), "{\"title\":\"New\"}");
            snippet(sdk)
                    .update()
                    .deleteFile("old.txt")
                    .expectedRevision("abc1234")
                    .send();

            assertThat(HTTP.requests().getLast().bodyText()).contains("name=\"files\"\r\n\r\nold.txt\r\n");
        }
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }

    private static String path(final String path) {
        return StubServerFixtures.API_ROOT + path;
    }

    private static Snippet snippet(final BitbucketSdk sdk) {
        final BitbucketSnippet response =
                BitbucketSnippetBuilder.builder().id("kypj").build();
        return new Snippet(sdk.workspace("my-workspace"), response);
    }

    private static SnippetComment comment(final BitbucketSdk sdk) {
        return new SnippetComment(snippet(sdk), SnippetsFixtures.comment(5L));
    }

    private static SnippetCommit commit(final BitbucketSdk sdk) {
        return new SnippetCommit(snippet(sdk), SnippetsFixtures.commit("abc1234"));
    }
}
