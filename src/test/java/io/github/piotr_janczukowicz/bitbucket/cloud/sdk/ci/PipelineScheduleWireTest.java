package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.ci.CiFixtures.schedule;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget.repository;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineSelectorType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
class PipelineScheduleWireTest {

    private static final String SCHEDULES = WireTarget.REPO + "/pipelines_config/schedules";
    private static final String SCHEDULE = SCHEDULES + "/%7Bc-1%7D";
    private static final String EXECUTIONS = SCHEDULE + "/executions";
    private static final String CRON = "0 0 12 * * ? *";
    private static final String CREATED_BY_DEFAULT =
            "{\"target\":{\"type\":\"pipeline_ref_target\",\"selector\":{\"type\":\"branches\",\"pattern\":\"main\"},"
                    + "\"ref_name\":\"main\",\"ref_type\":\"branch\"}";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get(
                        "repository.pipelineSchedules",
                        SCHEDULES,
                        sdk -> repository(sdk).pipelineSchedules()),
                get(
                        "repository.pipelineSchedule",
                        SCHEDULE,
                        sdk -> repository(sdk).pipelineSchedule("{c-1}")),
                post(
                        "repository.createPipelineSchedule",
                        SCHEDULES,
                        sdk -> repository(sdk).createPipelineSchedule("main", CRON)),
                post(
                        "pipelineScheduleDraft.send",
                        SCHEDULES,
                        sdk -> repository(sdk).newPipelineSchedule("main", CRON).send()),
                get("schedule.refresh", SCHEDULE, sdk -> scheduleOf(sdk).refresh()),
                get("schedule.executions", EXECUTIONS, sdk -> scheduleOf(sdk).executions()),
                put(
                        "pipelineScheduleUpdate.send",
                        SCHEDULE,
                        sdk -> scheduleOf(sdk).update().active(true).send()),
                delete("schedule.delete", SCHEDULE, sdk -> scheduleOf(sdk).delete()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void send_shouldRunTheBranchPipeline_whenNoSelectorIsSet() throws IOException {
        final String path = createsASchedule();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client)).createPipelineSchedule("main", CRON);

            HTTP.verifyBody(POST, path, CREATED_BY_DEFAULT + ",\"cron_pattern\":\"0 0 12 * * ? *\"}");
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void send_shouldSayWhetherTheScheduleIsOn_whenItIsSet(final boolean isActive) throws IOException {
        final String path = createsASchedule();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPipelineSchedule("main", CRON)
                    .active(isActive)
                    .send();

            HTTP.verifyBody(
                    POST,
                    path,
                    CREATED_BY_DEFAULT + ",\"enabled\":" + isActive + ",\"cron_pattern\":\"0 0 12 * * ? *\"}");
        }
    }

    @Test
    void send_shouldRunTheCustomPipeline_whenItIsNamed() throws IOException {
        final String path = createsASchedule();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPipelineSchedule("main", CRON)
                    .custom("nightly")
                    .send();

            HTTP.verifyBody(POST, path, createdWith("custom", "nightly"));
        }
    }

    @Test
    void send_shouldRunTheChosenDefinition_whenASelectorIsSet() throws IOException {
        final String path = createsASchedule();
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .newPipelineSchedule("main", CRON)
                    .custom("nightly")
                    .selector(BitbucketPipelineSelectorType.DEFAULT, "default")
                    .send();

            HTTP.verifyBody(POST, path, createdWith("default", "default"));
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void send_shouldSwitchTheSchedule_whenTheUpdateSaysSo(final boolean isActive) throws IOException {
        final String path = StubServerFixtures.API_ROOT + SCHEDULE;
        HTTP.stub(PUT, path, json("{\"uuid\":\"{c-1}\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            scheduleOf(BitbucketSdk.of(client)).update().active(isActive).send();

            HTTP.verifyBody(PUT, path, "{\"enabled\":" + isActive + "}");
        }
    }

    @Test
    void executions_shouldKeepEveryEntry_whenTheyAreOfAllKinds() throws IOException {
        HTTP.stub(GET, StubServerFixtures.API_ROOT + EXECUTIONS, json("""
            {"values":[
              {"type":"pipeline_schedule_execution_executed","pipeline":{"type":"pipeline","uuid":"{p-1}"}},
              {"type":"pipeline_schedule_execution_executed","pipeline":{"type":"pipeline"}},
              {"type":"pipeline_schedule_execution_errored",
               "error":{"type":"pipeline_error","key":"agent.internal","message":"No YAML file"}},
              {"type":"pipeline_schedule_execution_new"}]}
            """));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final List<PipelineScheduleExecution> found =
                    scheduleOf(BitbucketSdk.of(client)).executions().toList();

            assertSoftly(softly -> {
                softly.assertThat(found)
                        .extracting(execution -> execution.pipeline().map(Pipeline::id))
                        .containsExactly(Optional.of("{p-1}"), Optional.empty(), Optional.empty(), Optional.empty());
                softly.assertThat(found)
                        .extracting(PipelineScheduleExecution::isFailed)
                        .containsExactly(false, false, true, false);
                softly.assertThat(found)
                        .extracting(PipelineScheduleExecution::errorMessage)
                        .containsExactly(
                                Optional.empty(), Optional.empty(), Optional.of("No YAML file"), Optional.empty());
            });
        }
    }

    private static String createsASchedule() {
        final String path = StubServerFixtures.API_ROOT + SCHEDULES;
        HTTP.stub(POST, path, json("{\"uuid\":\"{c-1}\"}"));
        return path;
    }

    private static String createdWith(final String type, final String pattern) {
        return "{\"target\":{\"type\":\"pipeline_ref_target\",\"selector\":{\"type\":\"" + type + "\",\"pattern\":\""
                + pattern + "\"},"
                + "\"ref_name\":\"main\",\"ref_type\":\"branch\"},\"cron_pattern\":\"0 0 12 * * ? *\"}";
    }

    private static PipelineSchedule scheduleOf(final BitbucketSdk sdk) {
        return new PipelineSchedule(repository(sdk), schedule("{c-1}"));
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
