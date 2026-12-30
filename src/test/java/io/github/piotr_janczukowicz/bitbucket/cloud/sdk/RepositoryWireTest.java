package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpHeaderNames.CONTENT_TYPE;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketNotFoundException;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class RepositoryWireTest {

    private static final String PATH = WireTarget.REPO;
    private static final String LIST_PATH = "/repositories/" + WireTarget.WORKSPACE;
    private static final String FORKS_PATH = PATH + "/forks";
    private static final String REVIEWERS_PATH = PATH + "/default-reviewers";
    private static final String REVIEWER_PATH = REVIEWERS_PATH + "/u";
    private static final String DOWNLOADS_PATH = PATH + "/downloads";
    private static final String DOWNLOAD_PATH = DOWNLOADS_PATH + "/a.zip";
    private static final String REPOSITORY_BODY =
            "{\"type\":\"repository\",\"full_name\":\"my-workspace/my-repo\"," + "\"uuid\":\"{r-1}\"}";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    @RegisterExtension
    static final StubHttpServer FILES = HTTP.secondOrigin();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("repository.find", PATH, sdk -> repository(sdk).find()),
                post(
                        "newRepository.send",
                        PATH,
                        sdk -> sdk.workspace(WireTarget.WORKSPACE)
                                .newRepository(WireTarget.NAME)
                                .isPrivate(true)
                                .send()),
                put(
                        "repository.update.send",
                        PATH,
                        sdk -> repository(sdk).update().description("About").send()),
                delete("repository.delete", PATH, sdk -> repository(sdk).delete()),
                get(
                        "workspace.repositories",
                        LIST_PATH,
                        sdk -> sdk.workspace(WireTarget.WORKSPACE).repositories()),
                get("repository.forks", FORKS_PATH, sdk -> repository(sdk).forks()),
                post("repository.fork", FORKS_PATH, sdk -> repository(sdk).fork("my-fork")),
                get(
                        "repository.watchers",
                        PATH + "/watchers",
                        sdk -> repository(sdk).watchers()),
                get(
                        "repository.defaultReviewers",
                        REVIEWERS_PATH,
                        sdk -> repository(sdk).defaultReviewers()),
                get(
                        "repository.defaultReviewer",
                        REVIEWER_PATH,
                        sdk -> repository(sdk).defaultReviewer("u")),
                put(
                        "repository.addDefaultReviewer",
                        REVIEWER_PATH,
                        sdk -> repository(sdk).addDefaultReviewer("u")),
                delete(
                        "repository.removeDefaultReviewer",
                        REVIEWER_PATH,
                        sdk -> repository(sdk).removeDefaultReviewer("u")),
                get(
                        "repository.effectiveDefaultReviewers",
                        PATH + "/effective-default-reviewers",
                        sdk -> repository(sdk).effectiveDefaultReviewers()),
                post(
                        "repository.uploadDownload",
                        DOWNLOADS_PATH,
                        sdk -> repository(sdk).uploadDownload("a.zip", new byte[] {1})),
                get(
                        "repository.download",
                        DOWNLOAD_PATH,
                        sdk -> repository(sdk).download("a.zip", new ByteArrayOutputStream())),
                delete(
                        "repository.deleteDownload",
                        DOWNLOAD_PATH,
                        sdk -> repository(sdk).deleteDownload("a.zip")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void refresh_shouldAddressTheRepositoryByUuid_whenBitbucketReturnedIt() throws IOException {
        final String byUuid = StubServerFixtures.API_ROOT + LIST_PATH + "/%7Br-1%7D";
        HTTP.stub(GET, StubServerFixtures.API_ROOT + PATH, repositoryResponse(200));
        HTTP.stub(GET, byUuid, repositoryResponse(200));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Repository returned = repository(BitbucketSdk.of(client)).refresh();

            returned.refresh();

            HTTP.verifyRequested(GET, byUuid);
        }
    }

    @Test
    void newRepository_shouldPostAnEmptyRepositoryToTheSlug_whenNothingElseIsSet() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PATH;
        HTTP.stub(POST, path, repositoryResponse(200));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            BitbucketSdk.of(client)
                    .workspace(WireTarget.WORKSPACE)
                    .newRepository(WireTarget.NAME)
                    .send();

            HTTP.verifyRequested(POST, path);
            HTTP.verifyBody(POST, path, "{}");
        }
    }

    @Test
    void update_shouldSendTheProjectAndTheBranchByName_whenTheyAreSet() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PATH;
        HTTP.stub(PUT, path, repositoryResponse(200));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .update()
                    .project("PRJ")
                    .defaultBranch("develop")
                    .send();

            assertThat(HTTP.requests().getFirst().bodyText())
                    .contains("\"key\":\"PRJ\"")
                    .contains("\"name\":\"develop\"");
        }
    }

    @Test
    void fork_shouldSendTheWorkspaceSlug_whenAnotherWorkspaceIsGiven() throws IOException {
        HTTP.stub(POST, StubServerFixtures.API_ROOT + FORKS_PATH, repositoryResponse(201));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client)).fork("other", "my-fork");

            assertThat(HTTP.requests().getFirst().bodyText())
                    .contains("\"workspace\":{\"slug\":\"other\"}")
                    .contains("\"name\":\"my-fork\"");
        }
    }

    @Test
    void uploadDownload_shouldSendTheFileInTheFilesField_whenCalled() throws IOException {
        HTTP.stub(POST, StubServerFixtures.API_ROOT + DOWNLOADS_PATH, 201);
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client)).uploadDownload("a.zip", "content".getBytes(UTF_8));

            assertThat(HTTP.requests().getFirst().bodyText())
                    .contains("name=\"files\"; filename=\"a.zip\"")
                    .contains("Content-Type: application/octet-stream")
                    .contains("content");
        }
    }

    @Test
    void download_shouldWriteTheFile_whenBitbucketRedirectsToAnotherHost() throws IOException {
        final byte[] content = "content".getBytes(UTF_8);
        HTTP.stubRedirect(
                StubServerFixtures.API_ROOT + DOWNLOAD_PATH,
                FILES.uri("/files/a.zip").toString(),
                302);
        FILES.stub(GET, "/files/a.zip", StubHttpServer.status(200).body(content));
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final long written = repository(BitbucketSdk.of(client)).download("a.zip", out);

            assertSoftly(softly -> {
                softly.assertThat(written).isEqualTo(content.length);
                softly.assertThat(out.toByteArray()).isEqualTo(content);
            });
        }
    }

    @Test
    void download_shouldThrowTheClientException_whenTheDownloadDoesNotExist() {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + DOWNLOAD_PATH, StubHttpServer.status(404));
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Repository sut = repository(BitbucketSdk.of(client));

            final Throwable thrown = catchThrowable(() -> sut.download("a.zip", out));

            assertSoftly(softly -> {
                softly.assertThat(thrown).isInstanceOf(BitbucketNotFoundException.class);
                softly.assertThat(out.size()).isZero();
            });
        }
    }

    private static StubHttpServer.StubResponse repositoryResponse(final int status) {
        return StubHttpServer.status(status)
                .header(CONTENT_TYPE, "application/json")
                .body(REPOSITORY_BODY.getBytes(UTF_8));
    }
}
