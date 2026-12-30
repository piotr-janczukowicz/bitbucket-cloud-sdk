package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.pulls.PullRequestsFixtures.response;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDiffStat;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketFileConflict;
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
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class PullRequestWireTest {

    private static final String LIST = WireTarget.REPO + "/pullrequests";
    private static final String PATH = LIST + "/7";
    private static final String SPEC = "/atlassian/aui:91ed1b591892%0Dee01c7f75cbd";
    private static final String QUERY = "?from_pullrequest_id=5679&topic=true&exclude_files=8d74170f-1";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    @RegisterExtension
    static final StubHttpServer OTHER = HTTP.secondOrigin();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("repository.pullRequests", LIST, sdk -> repository(sdk).pullRequests()),
                post(
                        "newPullRequest.send",
                        LIST,
                        sdk -> repository(sdk)
                                .newPullRequest("Title", "feature")
                                .send()),
                get(
                        "repository.pullRequestActivity",
                        LIST + "/activity",
                        sdk -> repository(sdk).pullRequestActivity()),
                get("repository.pullRequest", PATH, sdk -> repository(sdk).pullRequest(7L)),
                put(
                        "pullRequest.update.send",
                        PATH,
                        sdk -> pullRequest(sdk).update().title("Title").send()),
                post(
                        "pullRequest.decline",
                        PATH + "/decline",
                        sdk -> pullRequest(sdk).decline()),
                post(
                        "pullRequest.approve",
                        PATH + "/approve",
                        sdk -> pullRequest(sdk).approve()),
                delete(
                        "pullRequest.unapprove",
                        PATH + "/approve",
                        sdk -> pullRequest(sdk).unapprove()),
                post(
                        "pullRequest.requestChanges",
                        PATH + "/request-changes",
                        sdk -> pullRequest(sdk).requestChanges()),
                delete(
                        "pullRequest.withdrawChangeRequest",
                        PATH + "/request-changes",
                        sdk -> pullRequest(sdk).withdrawChangeRequest()),
                get(
                        "pullRequest.commits",
                        PATH + "/commits",
                        sdk -> pullRequest(sdk).commits()),
                get(
                        "pullRequest.statuses",
                        PATH + "/statuses",
                        sdk -> pullRequest(sdk).statuses()),
                get(
                        "pullRequest.activity",
                        PATH + "/activity",
                        sdk -> pullRequest(sdk).activity()),
                get("pullRequest.diff", PATH + "/diff", sdk -> pullRequest(sdk).diff(new ByteArrayOutputStream())),
                get(
                        "pullRequest.patch",
                        PATH + "/patch",
                        sdk -> pullRequest(sdk).patch(new ByteArrayOutputStream())),
                get(
                        "pullRequest.diffStat",
                        PATH + "/diffstat",
                        sdk -> pullRequest(sdk).diffStat()),
                get(
                        "pullRequest.conflicts",
                        PATH + "/conflicts",
                        sdk -> pullRequest(sdk).conflicts()),
                get(
                        "pullRequest.mergeabilityChecks",
                        PATH + "/mergeability/checks",
                        sdk -> pullRequest(sdk).mergeabilityChecks()),
                get(
                        "pullRequest.comments",
                        PATH + "/comments",
                        sdk -> pullRequest(sdk).comments()),
                post(
                        "pullRequest.comment.send",
                        PATH + "/comments",
                        sdk -> pullRequest(sdk).comment("Text")),
                get(
                        "pullRequest.comment",
                        PATH + "/comments/5",
                        sdk -> pullRequest(sdk).comment(5L)),
                get(
                        "pullRequest.tasks",
                        PATH + "/tasks",
                        sdk -> pullRequest(sdk).tasks()),
                post(
                        "pullRequest.addTask",
                        PATH + "/tasks",
                        sdk -> pullRequest(sdk).addTask("Text")),
                get(
                        "pullRequest.task",
                        PATH + "/tasks/9",
                        sdk -> pullRequest(sdk).task(9L)),
                put("comment.update", PATH + "/comments/5", sdk -> comment(sdk).update("Text")),
                delete(
                        "comment.delete",
                        PATH + "/comments/5",
                        sdk -> comment(sdk).delete()),
                post(
                        "comment.resolve",
                        PATH + "/comments/5/resolve",
                        sdk -> comment(sdk).resolve()),
                delete(
                        "comment.reopen",
                        PATH + "/comments/5/resolve",
                        sdk -> comment(sdk).reopen()),
                get("comment.refresh", PATH + "/comments/5", sdk -> comment(sdk).refresh()),
                post("comment.reply", PATH + "/comments", sdk -> comment(sdk).reply("Text")),
                post("comment.addTask", PATH + "/tasks", sdk -> comment(sdk).addTask("Text")),
                put("task.update", PATH + "/tasks/9", sdk -> task(sdk).update("Text")),
                put("task.resolve", PATH + "/tasks/9", sdk -> task(sdk).resolve()),
                put("task.reopen", PATH + "/tasks/9", sdk -> task(sdk).reopen()),
                delete("task.delete", PATH + "/tasks/9", sdk -> task(sdk).delete()),
                get("task.refresh", PATH + "/tasks/9", sdk -> task(sdk).refresh()),
                get(
                        "commit.pullRequests",
                        WireTarget.REPO + "/commit/abc123/pullrequests",
                        sdk -> Internals.commitHandle(repository(sdk), "abc123").pullRequests()),
                get(
                        "workspace.pullRequestsOf",
                        "/workspaces/my-workspace/pullrequests/u",
                        sdk -> sdk.workspace(WireTarget.WORKSPACE).pullRequestsOf("u")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void diffStat_shouldFollowTheRedirect_whenBitbucketAnswers302() throws IOException {
        final String target = StubServerFixtures.API_ROOT + "/repositories/atlassian/aui/diffstat" + SPEC;
        redirect("/diffstat", HTTP.uri(target) + QUERY);
        HTTP.stub(
                GET,
                target,
                json("{\"values\":[{\"type\":\"diffstat\",\"status\":\"added\","
                        + "\"lines_added\":1,\"lines_removed\":0}]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final List<BitbucketDiffStat> result =
                    pullRequest(BitbucketSdk.of(client)).diffStat().toList();

            assertThat(result).extracting(BitbucketDiffStat::linesAdded).containsExactly(1);
            HTTP.verifyQueryParam(GET, target, "exclude_files", "8d74170f-1");
        }
    }

    @Test
    void diffStat_shouldFollowTheNextLink_whenTheRedirectedListHasTwoPages() throws IOException {
        final String target = StubServerFixtures.API_ROOT + "/repositories/atlassian/aui/diffstat" + SPEC;
        final String next = StubServerFixtures.API_ROOT + "/repositories/atlassian/aui/diffstat/next";
        redirect("/diffstat", HTTP.uri(target) + QUERY);
        HTTP.stub(
                GET,
                target,
                json("{\"values\":[{\"type\":\"diffstat\",\"status\":\"added\",\"lines_added\":1}],\"next\":\""
                        + HTTP.uri(next) + "?page=2\"}"));
        HTTP.stub(GET, next, json("{\"values\":[{\"type\":\"diffstat\",\"status\":\"added\",\"lines_added\":2}]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final List<BitbucketDiffStat> result =
                    pullRequest(BitbucketSdk.of(client)).diffStat().toList();

            assertSoftly(softly -> {
                softly.assertThat(result)
                        .extracting(BitbucketDiffStat::linesAdded)
                        .containsExactly(1, 2);
                softly.assertThat(HTTP.requests()).hasSize(3);
                softly.assertThat(HTTP.requests().getLast().path()).isEqualTo(next);
                softly.assertThat(HTTP.requests().getLast().rawQuery()).isEqualTo("page=2");
            });
        }
    }

    @Test
    void conflicts_shouldLeaveOutTheCredentials_whenTheRedirectNamesAnotherHost() throws IOException {
        final String target = StubServerFixtures.API_ROOT + "/repositories/atlassian/aui/file-conflicts" + SPEC;
        redirect("/conflicts", OTHER.uri(target) + QUERY);
        OTHER.stub(GET, target, json("{\"values\":[{}]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final List<BitbucketFileConflict> result =
                    pullRequest(BitbucketSdk.of(client)).conflicts().toList();

            assertSoftly(softly -> {
                softly.assertThat(result).hasSize(1);
                softly.assertThat(HTTP.requests()).hasSize(1);
                softly.assertThat(OTHER.requests().getLast().header("Authorization"))
                        .isEmpty();
                softly.assertThat(OTHER.requests().getLast().rawQuery())
                        .isEqualTo("from_pullrequest_id=5679&topic=true&exclude_files=8d74170f-1");
            });
        }
    }

    @ParameterizedTest
    @CsvSource({"/2.0/elsewhere, true", "/elsewhere, false"})
    void diffStat_shouldSendTheCredentialsOnlyBelowTheApi_whenTheRedirectLeavesTheRepositories(
            final String target, final boolean isAuthorized) throws IOException {
        redirect("/diffstat", HTTP.uri(target).toString());
        HTTP.stub(GET, target, json("{\"values\":[]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final List<BitbucketDiffStat> result =
                    pullRequest(BitbucketSdk.of(client)).diffStat().toList();

            assertSoftly(softly -> {
                softly.assertThat(result).isEmpty();
                softly.assertThat(HTTP.requests().getLast().path()).isEqualTo(target);
                softly.assertThat(HTTP.requests()
                                .getLast()
                                .header("Authorization")
                                .isPresent())
                        .isEqualTo(isAuthorized);
            });
        }
    }

    @Test
    void newPullRequest_shouldSendTheDocumentedBody_whenEveryFieldIsSet() throws IOException {
        final String path = StubServerFixtures.API_ROOT + LIST;
        HTTP.stub(POST, path, json("{\"type\":\"pullrequest\",\"id\":7}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPullRequest("Title", "feature")
                    .description("About")
                    .sourceRepository("other/fork")
                    .destination("main")
                    .reviewers(List.of("{u}", "557058:1"))
                    .removeSourceBranchOnMerge(true)
                    .draft(true)
                    .send();

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"title\":\"Title\",\"source\":{\"repository\":{\"full_name\":\"other/fork\"},"
                            + "\"branch\":{\"name\":\"feature\"}},\"destination\":{\"branch\":{\"name\":\"main\"}},"
                            + "\"close_source_branch\":true,"
                            + "\"reviewers\":[{\"uuid\":\"{u}\"},{\"account_id\":\"557058:1\"}],"
                            + "\"draft\":true,\"description\":\"About\"}");
        }
    }

    @Test
    void update_shouldSendAnEmptyList_whenTheReviewersAreEmpty() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PATH;
        HTTP.stub(PUT, path, json("{\"type\":\"pullrequest\",\"id\":7}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            pullRequest(BitbucketSdk.of(client)).update().reviewers(List.of()).send();

            HTTP.verifyBody(PUT, path, "{\"reviewers\":[]}");
        }
    }

    @Test
    void reply_shouldSendTheParentsId_whenSerialized() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PATH + "/comments";
        HTTP.stub(POST, path, json("{\"type\":\"pullrequest_comment\",\"id\":6}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            comment(BitbucketSdk.of(client)).reply("Thanks");

            HTTP.verifyBody(POST, path, "{\"content\":{\"raw\":\"Thanks\"},\"parent\":{\"id\":5}}");
        }
    }

    @Test
    void addTask_shouldSendTheCommentsId_whenSerialized() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PATH + "/tasks";
        HTTP.stub(
                POST,
                path,
                json("{\"id\":9,\"created_on\":\"2020-01-01T00:00:00Z\",\"updated_on\":\"2020-01-01T00:00:00Z\","
                        + "\"state\":\"UNRESOLVED\",\"content\":{\"raw\":\"Fix\"},\"creator\":null}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            comment(BitbucketSdk.of(client)).addTask("Fix");

            HTTP.verifyBody(POST, path, "{\"content\":{\"raw\":\"Fix\"},\"comment\":{\"id\":5}}");
        }
    }

    private static void redirect(final String endpoint, final String location) {
        HTTP.stubRedirect(StubServerFixtures.API_ROOT + PATH + endpoint, location, 302);
    }

    private static PullRequest pullRequest(final BitbucketSdk sdk) {
        return new PullRequest(repository(sdk), response());
    }

    private static PullRequestComment comment(final BitbucketSdk sdk) {
        return new PullRequestComment(pullRequest(sdk), PullRequestsFixtures.comment(5L));
    }

    private static PullRequestTask task(final BitbucketSdk sdk) {
        return new PullRequestTask(pullRequest(sdk), PullRequestsFixtures.task(9L));
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
