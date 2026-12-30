package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.branch;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.comment;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.status;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.tag;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.treeEntry;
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
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class CodeWireTest {

    private static final String PATH = WireTarget.REPO;
    private static final String BRANCHES = PATH + "/refs/branches";
    private static final String BRANCH = BRANCHES + "/feature%2Flogin";
    private static final String TAGS = PATH + "/refs/tags";
    private static final String TAG = TAGS + "/v1";
    private static final String COMMIT = PATH + "/commit/abc123";
    private static final String COMMENTS = COMMIT + "/comments";
    private static final String COMMENT = COMMENTS + "/5";
    private static final String STATUSES = COMMIT + "/statuses";
    private static final String KEYED_STATUS = STATUSES + "/build/KEY";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(refCalls(), commitCalls(), fileCalls(), rangeCalls()).flatMap(Function.identity());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void createTag_shouldSendOnlyTheNameAndTheTargetHash_whenNoMessageIsGiven() throws IOException {
        final String path = StubServerFixtures.API_ROOT + TAGS;
        HTTP.stub(POST, path, json("{\"type\":\"tag\",\"name\":\"v1\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client)).createTag("v1", HASH);

            HTTP.verifyBody(POST, path, "{\"name\":\"v1\",\"target\":{\"hash\":\"abcdef1234567\"}}");
        }
    }

    @Test
    void reply_shouldSendTheTextAndTheParentsId_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + COMMENTS;
        HTTP.stub(POST, path, json("{\"id\":6}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            commentOf(BitbucketSdk.of(client)).reply("Thanks");

            HTTP.verifyBody(POST, path, "{\"content\":{\"raw\":\"Thanks\"},\"parent\":{\"id\":5}}");
        }
    }

    @Test
    void comment_shouldSendThePathAndTheNewLine_whenTheyAreGiven() throws IOException {
        final String path = StubServerFixtures.API_ROOT + COMMENTS;
        HTTP.stub(POST, path, json("{\"id\":6}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            commit(BitbucketSdk.of(client)).comment("Nice", "a.txt", 3);

            HTTP.verifyBody(POST, path, "{\"content\":{\"raw\":\"Nice\"},\"inline\":{\"to\":3,\"path\":\"a.txt\"}}");
        }
    }

    @Test
    void statusUpdate_shouldSendKeyStateAndTheSetField_whenOnlyTheDescriptionIsSet() throws IOException {
        final String path = StubServerFixtures.API_ROOT + KEYED_STATUS;
        HTTP.stub(PUT, path, json("{\"key\":\"KEY\",\"state\":\"INPROGRESS\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            statusOf(BitbucketSdk.of(client)).update().description("Running").send();

            HTTP.verifyBody(PUT, path, "{\"key\":\"KEY\",\"state\":\"INPROGRESS\",\"description\":\"Running\"}");
        }
    }

    @Test
    void branch_shouldReadTheTarget_whenBitbucketReturnsOne() throws IOException {
        HTTP.stub(
                GET,
                StubServerFixtures.API_ROOT + BRANCH,
                json("{\"type\":\"branch\",\"name\":\"feature/login\","
                        + "\"target\":{\"type\":\"commit\",\"hash\":\"abcdef1234567\"}}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Branch branch =
                    repository(BitbucketSdk.of(client)).branch("feature/login").orElseThrow();

            assertThat(branch.commit().map(Commit::sha)).contains(HASH);
        }
    }

    @Test
    void send_shouldKeepFilesApartFromTheMetadata_whenTheyShareItsNames() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PATH + "/src";
        HTTP.stub(POST, path, StubHttpServer.status(201));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newCommit("main", "Change")
                    .author("Ada <ada@example.com>")
                    .writeFile("message", "1")
                    .writeFile("author", "2")
                    .writeFile("branch", "3")
                    .send();

            final var request = HTTP.requests().getLast();
            assertSoftly(softly -> {
                softly.assertThat(request.header("Content-Type").orElseThrow()).startsWith("multipart/form-data");
                softly.assertThat(request.bodyText())
                        .contains("name=\"message\"\r\n\r\nChange\r\n")
                        .contains("name=\"author\"\r\n\r\nAda <ada@example.com>\r\n")
                        .contains("name=\"branch\"\r\n\r\nmain\r\n")
                        .contains("name=\"/message\"; filename=\"message\"")
                        .contains("name=\"/author\"; filename=\"author\"")
                        .contains("name=\"/branch\"; filename=\"branch\"");
            });
        }
    }

    private static Stream<WireCall> refCalls() {
        return Stream.of(
                get("repository.branches", BRANCHES, sdk -> repository(sdk).branches()),
                post("repository.createBranch", BRANCHES, sdk -> repository(sdk).createBranch("next", HASH)),
                get("repository.branch", BRANCH, sdk -> repository(sdk).branch("feature/login")),
                delete("branch.delete", BRANCH, sdk -> new Branch(repository(sdk), branch("feature/login")).delete()),
                get("repository.tags", TAGS, sdk -> repository(sdk).tags()),
                post("repository.createTag", TAGS, sdk -> repository(sdk).createTag("v1", HASH)),
                get("repository.tag", TAG, sdk -> repository(sdk).tag("v1")),
                delete("tag.delete", TAG, sdk -> new Tag(repository(sdk), tag("v1")).delete()),
                get(
                        "repository.commits",
                        PATH + "/commits",
                        sdk -> repository(sdk).commits()),
                get(
                        "repository.commitsOf",
                        PATH + "/commits/feature%2Flogin",
                        sdk -> repository(sdk).commitsOf("feature/login")),
                get("repository.commit", COMMIT, sdk -> repository(sdk).commit("abc123")));
    }

    private static Stream<WireCall> commitCalls() {
        return Stream.of(
                post("commit.approve", COMMIT + "/approve", sdk -> commit(sdk).approve()),
                delete(
                        "commit.unapprove",
                        COMMIT + "/approve",
                        sdk -> commit(sdk).unapprove()),
                get("commit.comments", COMMENTS, sdk -> commit(sdk).comments()),
                post("commit.comment.send", COMMENTS, sdk -> commit(sdk).comment("Nice")),
                get("commit.comment", COMMENT, sdk -> commit(sdk).comment(5)),
                put("commitComment.update", COMMENT, sdk -> commentOf(sdk).update("Better")),
                delete("commitComment.delete", COMMENT, sdk -> commentOf(sdk).delete()),
                get("commit.statuses", STATUSES, sdk -> commit(sdk).statuses()),
                post(
                        "commit.newStatus.send",
                        STATUSES + "/build",
                        sdk -> commit(sdk)
                                .newStatus("KEY", BitbucketCommitStatusState.SUCCESSFUL, "https://ci.example.com")
                                .send()),
                get("commit.status", KEYED_STATUS, sdk -> commit(sdk).status("KEY")),
                put(
                        "commitStatus.update.send",
                        KEYED_STATUS,
                        sdk -> statusOf(sdk).update().name("Build").send()),
                get("commit.diff", PATH + "/diff/abc123", sdk -> commit(sdk).diff()),
                get("commit.patch", PATH + "/patch/abc123", sdk -> commit(sdk).patch()));
    }

    private static Stream<WireCall> fileCalls() {
        return Stream.of(
                get("repository.files", PATH + "/src", sdk -> repository(sdk).files()),
                get(
                        "repository.filesAt",
                        PATH + "/src/main/",
                        sdk -> repository(sdk).files("main")),
                get(
                        "repository.filesIn",
                        PATH + "/src/main/docs",
                        sdk -> repository(sdk).files("docs", "main")),
                get(
                        "repository.filesIn.slashes",
                        PATH + "/src/v1/docs/guide",
                        sdk -> repository(sdk).files("docs/guide", "v1")),
                get(
                        "repository.downloadFile",
                        PATH + "/src/main/README.md",
                        sdk -> repository(sdk).downloadFile("README.md", "main", new ByteArrayOutputStream())),
                get(
                        "repository.downloadFile.slashes",
                        PATH + "/src/v1/docs/a%20b.md",
                        sdk -> repository(sdk).downloadFile("docs/a b.md", "v1", new ByteArrayOutputStream())),
                get(
                        "sourceFile.history",
                        PATH + "/filehistory/abc123/README.md",
                        sdk -> new SourceFile(repository(sdk), "abc123", treeEntry("commit_file", "README.md", null))
                                .history()),
                post(
                        "commitDraft.send",
                        PATH + "/src",
                        sdk -> repository(sdk)
                                .newCommit("main", "Change")
                                .deleteFile("a")
                                .send()));
    }

    private static Stream<WireCall> rangeCalls() {
        return Stream.of(
                get(
                        "commitRange.diff",
                        PATH + "/diff/feature..main",
                        sdk -> range(sdk).diff()),
                get(
                        "commitRange.patch",
                        PATH + "/patch/feature..main",
                        sdk -> range(sdk).patch()),
                get(
                        "commitRange.diffStat",
                        PATH + "/diffstat/feature..main",
                        sdk -> range(sdk).diffStat()),
                get(
                        "commitRange.conflicts",
                        PATH + "/file-conflicts/feature..main",
                        sdk -> range(sdk).conflicts()),
                get(
                        "commitRange.mergeBase",
                        PATH + "/merge-base/feature..main",
                        sdk -> range(sdk).mergeBase()),
                get(
                        "commitRange.diff.slashes",
                        PATH + "/diff/feature%2Flogin..main",
                        sdk -> repository(sdk).compare("main", "feature/login").diff()));
    }

    private static CommitRange range(final BitbucketSdk sdk) {
        return repository(sdk).compare("main", "feature");
    }

    private static Commit commit(final BitbucketSdk sdk) {
        return Internals.commitHandle(repository(sdk), "abc123");
    }

    private static CommitComment commentOf(final BitbucketSdk sdk) {
        return new CommitComment(commit(sdk), comment(5L));
    }

    private static CommitStatus statusOf(final BitbucketSdk sdk) {
        return new CommitStatus(commit(sdk), status("KEY"));
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
