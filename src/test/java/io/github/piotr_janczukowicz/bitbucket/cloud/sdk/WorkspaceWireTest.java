package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseMatchedFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class WorkspaceWireTest {

    private static final String WORKSPACE_PATH = "/workspaces/" + WireTarget.WORKSPACE;
    private static final String SEARCH_PATH = WORKSPACE_PATH + "/codesearch";
    private static final String OIDC_PATH = WORKSPACE_PATH + "/pipelines-config/identity/oidc";
    private static final String PROJECTS_PATH = WORKSPACE_PATH + "/projects";
    private static final String PROJECT_PATH = PROJECTS_PATH + "/PRJ";
    private static final String REVIEWERS_PATH = PROJECT_PATH + "/default-reviewers";
    private static final String REVIEWER_PATH = REVIEWERS_PATH + "/%7Bu-1%7D";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("workspace.find", WORKSPACE_PATH, sdk -> workspace(sdk).find()),
                get("sdk.workspaces", "/user/workspaces", sdk -> sdk.workspaces()),
                post(
                        "workspace.searchCode",
                        SEARCH_PATH,
                        sdk -> workspace(sdk).searchCode("logr").toList()),
                get(
                        "workspace.oidcConfiguration",
                        OIDC_PATH + "/.well-known/openid-configuration",
                        sdk -> workspace(sdk).oidcConfiguration()),
                get(
                        "workspace.oidcKeys",
                        OIDC_PATH + "/keys.json",
                        sdk -> workspace(sdk).oidcKeys()),
                get(
                        "workspace.systemGpgKeys",
                        WORKSPACE_PATH + "/settings/gpg/public-key",
                        sdk -> workspace(sdk).systemGpgKeys()),
                get("workspace.projects", PROJECTS_PATH, sdk -> workspace(sdk).projects()),
                post(
                        "newProject.send",
                        PROJECTS_PATH,
                        sdk -> workspace(sdk).newProject("PRJ", "My project").send()),
                get("project.find", PROJECT_PATH, sdk -> project(sdk).find()),
                put(
                        "project.update.send",
                        PROJECT_PATH,
                        sdk -> project(sdk).update().description("About").send()),
                delete("project.delete", PROJECT_PATH, sdk -> project(sdk).delete()),
                get(
                        "project.defaultReviewers",
                        REVIEWERS_PATH,
                        sdk -> project(sdk).defaultReviewers()),
                get(
                        "project.defaultReviewer",
                        REVIEWER_PATH,
                        sdk -> project(sdk).defaultReviewer("{u-1}")),
                put(
                        "project.addDefaultReviewer",
                        REVIEWER_PATH,
                        sdk -> project(sdk).addDefaultReviewer("{u-1}")),
                delete(
                        "project.removeDefaultReviewer",
                        REVIEWER_PATH,
                        sdk -> project(sdk).removeDefaultReviewer("{u-1}")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void defaultReviewer_shouldThrowTheClientException_whenBitbucketAnswersBadRequest() {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + REVIEWER_PATH, StubHttpServer.status(400));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Project sut = project(BitbucketSdk.of(client));

            final Throwable thrown = catchThrowable(() -> sut.defaultReviewer("{u-1}"));

            assertThat(thrown).isInstanceOf(BitbucketApiException.class).hasMessageContaining("HTTP 400");
        }
    }

    @Test
    void searchCode_shouldSendTheSameQueryWithTheCursor_whenThereIsMore() {
        final String path = StubServerFixtures.API_ROOT + SEARCH_PATH;
        HTTP.stub(POST, path, json("""
                        {"id":"r-1","pagination":{"has_more":true,"next_cursor":"c-2"},
                         "matched_files":[{"path":"a","repositoryId":"{r}","is_default_branch":true}]}"""), json("{\"id\":\"r-2\",\"pagination\":{\"has_more\":false}}"));
        final Map<String, Object> filters = ordered(
                "and",
                List.of(
                        ordered(
                                "or",
                                List.of(
                                        ordered("attribute", "language", "eq", "go"),
                                        ordered("attribute", "path", "wildcard", "cmd/*/main.go"))),
                        ordered("not", ordered("attribute", "repository", "eq", "my-repo"))));
        final String query = "\"query\":{\"search_term\":\"logr\",\"filters\":{\"and\":["
                + "{\"or\":[{\"attribute\":\"language\",\"eq\":\"go\"},"
                + "{\"attribute\":\"path\",\"wildcard\":\"cmd/*/main.go\"}]},"
                + "{\"not\":{\"attribute\":\"repository\",\"eq\":\"my-repo\"}}]}}";
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Workspace sut = workspace(BitbucketSdk.of(client));

            final List<BitbucketSearchCodeResponseMatchedFile> files =
                    sut.searchCode("logr", filters).toList();

            assertSoftly(softly -> {
                softly.assertThat(files)
                        .extracting(
                                BitbucketSearchCodeResponseMatchedFile::path,
                                BitbucketSearchCodeResponseMatchedFile::repositoryId,
                                BitbucketSearchCodeResponseMatchedFile::isDefaultBranch)
                        .containsExactly(tuple("a", "{r}", true));
                softly.assertThat(HTTP.requests())
                        .extracting(StubHttpServer.RecordedRequest::bodyText)
                        .containsExactly(
                                "{" + query + "}",
                                "{" + query + ",\"request_id\":\"r-1\"," + "\"pagination\":{\"next_cursor\":\"c-2\"}}");
            });
        }
    }

    private static Map<String, Object> ordered(final String key, final Object value) {
        return new LinkedHashMap<>(Map.of(key, value));
    }

    private static Map<String, Object> ordered(
            final String key, final Object value, final String nextKey, final Object nextValue) {
        final Map<String, Object> map = ordered(key, value);
        map.put(nextKey, nextValue);
        return map;
    }

    private static Workspace workspace(final BitbucketSdk sdk) {
        return sdk.workspace(WireTarget.WORKSPACE);
    }

    private static Project project(final BitbucketSdk sdk) {
        return workspace(sdk).project("PRJ");
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(StandardCharsets.UTF_8));
    }
}
