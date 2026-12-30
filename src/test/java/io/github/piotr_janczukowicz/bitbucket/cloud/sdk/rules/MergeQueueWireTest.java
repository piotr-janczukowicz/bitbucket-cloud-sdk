package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpMethod.DELETE;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.mergequeues.BitbucketListMergeQueuesFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class MergeQueueWireTest {

    private static final String QUEUES = WireTarget.REPO + "/merge-queues";
    private static final String QUEUE = QUEUES + "/%7Bq-1%7D";
    private static final String ENTRIES = QUEUE + "/queue";
    private static final String ENTRY = ENTRIES + "/7";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("repository.mergeQueues", QUEUES, sdk -> repository(sdk).mergeQueues()),
                get("repository.mergeQueue", QUEUE, sdk -> repository(sdk).mergeQueue("{q-1}")),
                get("mergeQueue.refresh", QUEUE, sdk -> queueOf(sdk).refresh()),
                get("mergeQueue.entries", ENTRIES, sdk -> queueOf(sdk).entries()),
                get("mergeQueue.entry", ENTRY, sdk -> queueOf(sdk).entry(7L)),
                get("mergeQueueEntry.refresh", ENTRY, sdk -> entryOf(sdk).refresh()),
                get(
                        "mergeQueueEntry.requestPullRequest",
                        WireTarget.REPO + "/pullrequests/7",
                        sdk -> entryOf(sdk).requestPullRequest()),
                delete("mergeQueueEntry.remove", ENTRY, sdk -> entryOf(sdk).remove()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void mergeQueues_shouldSendTheTargetBranch_whenFiltered() throws IOException {
        final String path = StubServerFixtures.API_ROOT + QUEUES;
        HTTP.stub(
                GET,
                path,
                StubHttpServer.status(200)
                        .header("Content-Type", "application/json")
                        .body("{\"values\":[{\"uuid\":\"{q-1}\",\"name\":\"main\",\"state\":\"ACTIVE\"}]}"
                                .getBytes(UTF_8)));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final List<MergeQueue> result = repository(BitbucketSdk.of(client))
                    .mergeQueues(BitbucketListMergeQueuesFilterBuilder.builder()
                            .targetBranch("main")
                            .build())
                    .toList();

            assertThat(result).extracting(MergeQueue::id).containsExactly("{q-1}");
            HTTP.verifyQueryParam(GET, path, "target_branch", "main");
        }
    }

    @Test
    void remove_shouldReturnBeforeThePullRequestLeft_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + ENTRY;
        HTTP.stub(DELETE, path, StubHttpServer.status(202));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final MergeQueueEntry sut = entryOf(BitbucketSdk.of(client));

            assertThatCode(sut::remove).doesNotThrowAnyException();
            HTTP.verifyRequested(DELETE, path);
        }
    }

    private static MergeQueue queueOf(final BitbucketSdk sdk) {
        return new MergeQueue(repository(sdk), RulesFixtures.queue("{q-1}").build());
    }

    private static MergeQueueEntry entryOf(final BitbucketSdk sdk) {
        return new MergeQueueEntry(queueOf(sdk), RulesFixtures.queued(7L).build());
    }
}
