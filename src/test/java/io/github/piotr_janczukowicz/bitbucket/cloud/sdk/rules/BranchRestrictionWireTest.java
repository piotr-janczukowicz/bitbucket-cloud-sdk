package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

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
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.client.exception.BitbucketApiException;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketListBranchRestrictionsFilterBuilder;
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
class BranchRestrictionWireTest {

    private static final String RESTRICTIONS = WireTarget.REPO + "/branch-restrictions";
    private static final String RESTRICTION = RESTRICTIONS + "/7";
    private static final String ANSWER =
            "{\"id\":7,\"kind\":\"push\",\"branch_match_kind\":\"glob\",\"pattern\":\"main\","
                    + "\"users\":[{\"type\":\"user\",\"uuid\":\"{u-1}\",\"display_name\":\"Ann\","
                    + "\"links\":{\"self\":{\"href\":\"https://example.test/u\"}}}],"
                    + "\"groups\":[{\"type\":\"group\",\"slug\":\"developers\",\"name\":\"Developers\","
                    + "\"workspace\":{\"type\":\"workspace\",\"slug\":\"my-workspace\"}}]}";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get(
                        "repository.branchRestrictions",
                        RESTRICTIONS,
                        sdk -> repository(sdk).branchRestrictions()),
                get(
                        "repository.branchRestriction",
                        RESTRICTION,
                        sdk -> repository(sdk).branchRestriction(7L)),
                post(
                        "branchRestrictionDraft.send",
                        RESTRICTIONS,
                        sdk -> repository(sdk)
                                .newBranchRestriction(BitbucketBranchRestrictionKind.FORCE, "main")
                                .send()),
                get(
                        "branchRestriction.refresh",
                        RESTRICTION,
                        sdk -> restrictionOf(sdk).refresh()),
                put(
                        "branchRestrictionUpdate.send",
                        RESTRICTION,
                        sdk -> restrictionOf(sdk).update().value(1).send()),
                delete(
                        "branchRestriction.delete",
                        RESTRICTION,
                        sdk -> restrictionOf(sdk).delete()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void branchRestrictions_shouldSendKindAndPattern_whenFiltered() throws IOException {
        final String path = StubServerFixtures.API_ROOT + RESTRICTIONS;
        HTTP.stub(GET, path, json(200, "{\"values\":[" + ANSWER + "]}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final List<BranchRestriction> result = repository(BitbucketSdk.of(client))
                    .branchRestrictions(BitbucketListBranchRestrictionsFilterBuilder.builder()
                            .kind("push")
                            .pattern("main")
                            .build())
                    .toList();

            assertThat(result).extracting(BranchRestriction::id).containsExactly(7L);
            HTTP.verifyQueryParam(GET, path, "kind", "push");
            HTTP.verifyQueryParam(GET, path, "pattern", "main");
        }
    }

    @Test
    void send_shouldSendOnlyWhatTheUpdateNeeds_whenHeldUsersAndGroupsCarryMore() throws IOException {
        final String path = StubServerFixtures.API_ROOT + RESTRICTION;
        HTTP.stub(GET, path, json(200, ANSWER));
        HTTP.stub(PUT, path, json(200, ANSWER));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .branchRestriction(7L)
                    .orElseThrow()
                    .update()
                    .pattern("dev")
                    .send();

            HTTP.verifyBody(
                    PUT,
                    path,
                    "{\"type\":\"branchrestriction\",\"kind\":\"push\",\"branch_match_kind\":\"glob\","
                            + "\"pattern\":\"dev\",\"users\":[{\"type\":\"user\",\"uuid\":\"{u-1}\"}],"
                            + "\"groups\":[{\"slug\":\"developers\"}]}");
        }
    }

    @Test
    void send_shouldSendAnEmptyPattern_whenCreatedWithABranchType() throws IOException {
        final String path = StubServerFixtures.API_ROOT + RESTRICTIONS;
        HTTP.stub(POST, path, json(201, ANSWER));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newBranchRestriction(
                            BitbucketBranchRestrictionKind.PUSH, BitbucketBranchRestrictionBranchType.RELEASE)
                    .send();

            HTTP.verifyBody(
                    POST,
                    path,
                    "{\"type\":\"branchrestriction\",\"kind\":\"push\",\"branch_match_kind\":\"branching_model\","
                            + "\"branch_type\":\"release\",\"pattern\":\"\",\"users\":[],\"groups\":[]}");
        }
    }

    @Test
    void send_shouldPassTheRefusalThrough_whenBitbucketRefuses() throws IOException {
        final String path = StubServerFixtures.API_ROOT + RESTRICTIONS;
        HTTP.stub(POST, path, json(400, "{\"type\":\"error\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final BranchRestrictionDraft sut = repository(BitbucketSdk.of(client))
                    .newBranchRestriction(BitbucketBranchRestrictionKind.FORCE, "main");

            final Throwable thrown = catchThrowable(sut::send);

            assertSoftly(softly -> softly.assertThat(thrown).isInstanceOf(BitbucketApiException.class));
        }
    }

    private static BranchRestriction restrictionOf(final BitbucketSdk sdk) {
        return new BranchRestriction(
                repository(sdk), RulesFixtures.restriction(7L).build());
    }

    private static StubHttpServer.StubResponse json(final int status, final String body) {
        return StubHttpServer.status(status)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
