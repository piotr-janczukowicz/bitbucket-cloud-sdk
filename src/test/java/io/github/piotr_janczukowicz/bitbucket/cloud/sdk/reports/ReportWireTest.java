package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.post;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.http.HttpMethod.POST;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportData;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportDataBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportDataType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportDataValue;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportDataValueLink;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class ReportWireTest {

    private static final String REPORTS = WireTarget.REPO + "/commit/abc1234/reports";
    private static final String REPORT = REPORTS + "/my%20scan+1";
    private static final String ANNOTATIONS = REPORT + "/annotations";
    private static final String ANNOTATION = ANNOTATIONS + "/a%20b%23c";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("commit.reports", REPORTS, sdk -> commit(sdk).reports()),
                get("commit.report", REPORT, sdk -> commit(sdk).report("my scan+1")),
                get(
                        "commit.report.slash",
                        REPORTS + "/a%2Fb",
                        sdk -> commit(sdk).report("a/b")),
                put("reportDraft.send", REPORT, sdk -> draft(sdk).send()),
                delete("report.delete", REPORT, sdk -> reportOf(sdk).delete()),
                get("report.refresh", REPORT, sdk -> reportOf(sdk).refresh()),
                get("report.annotations", ANNOTATIONS, sdk -> reportOf(sdk).annotations()),
                get("report.annotation", ANNOTATION, sdk -> reportOf(sdk).annotation("a b#c")),
                post("report.saveAnnotations", ANNOTATIONS, sdk -> {
                    final Report report = reportOf(sdk);
                    report.saveAnnotations(List.of(annotationDraft(report)));
                }),
                put(
                        "reportAnnotationDraft.send",
                        ANNOTATION,
                        sdk -> annotationDraft(reportOf(sdk)).send()),
                delete(
                        "reportAnnotation.delete",
                        ANNOTATION,
                        sdk -> annotationOf(sdk).delete()),
                get(
                        "reportAnnotation.refresh",
                        ANNOTATION,
                        sdk -> annotationOf(sdk).refresh()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void send_shouldSendNumbersAndText_whenDataIsSet() throws IOException {
        final String path = StubServerFixtures.API_ROOT + REPORT;
        HTTP.stub(PUT, path, json("{\"external_id\":\"my scan+1\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            draft(BitbucketSdk.of(client))
                    .data(List.of(
                            data(BitbucketReportDataType.NUMBER, BitbucketReportDataValue.of(BigDecimal.valueOf(14))),
                            data(BitbucketReportDataType.TEXT, BitbucketReportDataValue.of("ok")),
                            data(BitbucketReportDataType.BOOLEAN, BitbucketReportDataValue.of(false)),
                            data(BitbucketReportDataType.LINK, new BitbucketReportDataValueLink("t", "h"))))
                    .send();

            HTTP.verifyBody(
                    PUT,
                    path,
                    "{\"title\":\"Scan\",\"details\":\"Two bugs\",\"report_type\":\"BUG\",\"data\":["
                            + "{\"type\":\"NUMBER\",\"title\":\"d\",\"value\":14},"
                            + "{\"type\":\"TEXT\",\"title\":\"d\",\"value\":\"ok\"},"
                            + "{\"type\":\"BOOLEAN\",\"title\":\"d\",\"value\":false},"
                            + "{\"type\":\"LINK\",\"title\":\"d\",\"value\":{\"text\":\"t\",\"href\":\"h\"}}]}");
        }
    }

    @Test
    void saveAnnotations_shouldSendAJsonArrayWithTheIds_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + ANNOTATIONS;
        HTTP.stub(POST, path, json("[{\"external_id\":\"a b#c\",\"line\":0}]"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Report report = reportOf(BitbucketSdk.of(client));
            report.saveAnnotations(List.of(
                    annotationDraft(report).line(0),
                    report.newAnnotation("d", BitbucketReportAnnotationType.CODE_SMELL, "Long")));

            HTTP.verifyBody(
                    POST,
                    path,
                    "[{\"external_id\":\"a b#c\",\"annotation_type\":\"BUG\",\"line\":0,\"summary\":\"Leak\"},"
                            + "{\"external_id\":\"d\",\"annotation_type\":\"CODE_SMELL\",\"summary\":\"Long\"}]");
        }
    }

    @Test
    void send_shouldSendTheAnnotationsFields_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + ANNOTATION;
        HTTP.stub(PUT, path, json("{\"external_id\":\"a b#c\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            annotationDraft(reportOf(BitbucketSdk.of(client))).send();

            HTTP.verifyBody(PUT, path, "{\"annotation_type\":\"BUG\",\"summary\":\"Leak\"}");
        }
    }

    private static Commit commit(final BitbucketSdk sdk) {
        return Internals.commitHandle(WireTarget.repository(sdk), "abc1234");
    }

    private static ReportDraft draft(final BitbucketSdk sdk) {
        return commit(sdk).newReport("my scan+1", "Scan", "Two bugs", BitbucketReportType.BUG);
    }

    private static Report reportOf(final BitbucketSdk sdk) {
        return new Report(commit(sdk), ReportFixtures.report("my scan+1", null));
    }

    private static ReportAnnotationDraft annotationDraft(final Report report) {
        return report.newAnnotation("a b#c", BitbucketReportAnnotationType.BUG, "Leak");
    }

    private static ReportAnnotation annotationOf(final BitbucketSdk sdk) {
        return new ReportAnnotation(reportOf(sdk), ReportFixtures.annotation("a b#c", null));
    }

    private static BitbucketReportData data(final BitbucketReportDataType type, final BitbucketReportDataValue value) {
        return BitbucketReportDataBuilder.builder()
                .type(type)
                .title("d")
                .value(value)
                .build();
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }
}
