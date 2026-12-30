package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.annotation;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.report;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketCreateOrUpdateAnnotationPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketCreateOrUpdateAnnotationPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationSeverity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationType;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class ReportAnnotationDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Report report = new Report(commit(bitbucket), report("sonar", null));
    private final ReportAnnotationDraft sut =
            report.newAnnotation("a 1", BitbucketReportAnnotationType.VULNERABILITY, "Leak");

    @Test
    void send_shouldSendOnlyTheRequiredFields_whenNothingElseIsSet() throws IOException {
        when(bitbucket.reports().createOrUpdateAnnotation(any(), any(), any(), any(), any(), any()))
                .thenReturn(annotation("a 1", null));

        final ReportAnnotation result = sut.send();

        verify(bitbucket.reports())
                .createOrUpdateAnnotation(
                        WORKSPACE, SLUG, HASH, "sonar", "a 1", required().build());
        assertSoftly(softly -> {
            softly.assertThat(result.report()).isSameAs(report);
            softly.assertThat(result.id()).isEqualTo("a 1");
        });
    }

    @Test
    void send_shouldSendEveryFieldEachTime_whenAllAreSetAndItIsSentTwice() throws IOException {
        when(bitbucket.reports().createOrUpdateAnnotation(any(), any(), any(), any(), any(), any()))
                .thenReturn(annotation("a 1", "{a-1}"));
        sut.path("a.txt")
                .line(3)
                .details("")
                .result(BitbucketReportAnnotationResult.SKIPPED)
                .severity(BitbucketReportAnnotationSeverity.LOW)
                .detailsUrl("https://ci.example.com/1");

        sut.send();
        sut.send();

        final ArgumentCaptor<BitbucketCreateOrUpdateAnnotationPayload> sent =
                ArgumentCaptor.forClass(BitbucketCreateOrUpdateAnnotationPayload.class);
        verify(bitbucket.reports(), times(2))
                .createOrUpdateAnnotation(any(), any(), any(), any(), any(), sent.capture());
        final BitbucketCreateOrUpdateAnnotationPayload expected = required()
                .path("a.txt")
                .line(3)
                .details("")
                .result(BitbucketReportAnnotationResult.SKIPPED)
                .severity(BitbucketReportAnnotationSeverity.LOW)
                .link("https://ci.example.com/1")
                .build();
        assertThat(sent.getAllValues()).containsExactly(expected, expected);
    }

    @Test
    void line_shouldThrowIllegalArgumentException_whenItIsNegative() {
        final Throwable thrown = catchThrowable(() -> sut.line(-1));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void newAnnotation_shouldThrow_whenAnArgumentIsMissingOrBlank() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> report.newAnnotation(" ", BitbucketReportAnnotationType.BUG, "s")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> report.newAnnotation("a", null, "s")))
                    .isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> report.newAnnotation("a", BitbucketReportAnnotationType.BUG, " ")))
                    .isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a/b", "50%", "a\\b"})
    void newAnnotation_shouldThrowIllegalArgumentException_whenBitbucketCouldNotFindTheId(final String id) {
        final Throwable thrown = catchThrowable(() -> report.newAnnotation(id, BitbucketReportAnnotationType.BUG, "s"));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void setters_shouldThrow_whenAValueIsMissingOrBlank() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> sut.path(" "))).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.details(null))).isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> sut.result(null))).isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> sut.severity(null))).isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> sut.detailsUrl(" "))).isInstanceOf(IllegalArgumentException.class);
        });
    }

    private static BitbucketCreateOrUpdateAnnotationPayloadBuilder required() {
        return BitbucketCreateOrUpdateAnnotationPayloadBuilder.builder()
                .annotationType(BitbucketReportAnnotationType.VULNERABILITY)
                .summary("Leak");
    }
}
