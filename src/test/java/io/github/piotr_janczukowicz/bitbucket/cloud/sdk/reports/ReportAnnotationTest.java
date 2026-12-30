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
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotation;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationSeverity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationType;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@UnitTest
class ReportAnnotationTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Report report = new Report(commit(bitbucket), report("sonar", null));
    private final ReportAnnotation sut = new ReportAnnotation(report, annotation("leak", "{a-1}"));

    @Test
    void id_shouldBeTheCreatorsId_whenBitbucketSendsBoth() {
        assertThat(sut.id()).isEqualTo("leak");
    }

    @ParameterizedTest
    @CsvSource(
            value = {"NULL", "' '"},
            nullValues = "NULL")
    void id_shouldBeTheUuid_whenThereIsNoExternalId(final String externalId) {
        final ReportAnnotation result = new ReportAnnotation(report, annotation(externalId, "{a-1}"));

        assertThat(result.id()).isEqualTo("{a-1}");
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final Throwable thrown = catchThrowable(() -> new ReportAnnotation(report, annotation(null, null)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no id");
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2020-01-01T00:00:00Z");
        final Instant updated = Instant.parse("2020-01-02T00:00:00Z");
        final BitbucketReportAnnotation response = BitbucketReportAnnotationBuilder.builder()
                .externalId("leak")
                .annotationType(BitbucketReportAnnotationType.BUG)
                .summary("Leak")
                .path("a.txt")
                .line(0)
                .details("A stream stays open")
                .result(BitbucketReportAnnotationResult.FAILED)
                .severity(BitbucketReportAnnotationSeverity.HIGH)
                .link("https://ci.example.com/1")
                .createdOn(created)
                .updatedOn(updated)
                .build();

        final ReportAnnotation result = new ReportAnnotation(report, response);

        assertSoftly(softly -> {
            softly.assertThat(result.report()).isSameAs(report);
            softly.assertThat(result.type()).contains(BitbucketReportAnnotationType.BUG);
            softly.assertThat(result.summary()).contains("Leak");
            softly.assertThat(result.path()).contains("a.txt");
            softly.assertThat(result.line()).hasValue(0);
            softly.assertThat(result.details()).contains("A stream stays open");
            softly.assertThat(result.result()).contains(BitbucketReportAnnotationResult.FAILED);
            softly.assertThat(result.severity()).contains(BitbucketReportAnnotationSeverity.HIGH);
            softly.assertThat(result.detailsUrl()).contains("https://ci.example.com/1");
            softly.assertThat(result.createdAt()).contains(created);
            softly.assertThat(result.updatedAt()).contains(updated);
            softly.assertThat(result.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyIds() {
        assertSoftly(softly -> {
            softly.assertThat(sut.type()).isEmpty();
            softly.assertThat(sut.summary()).isEmpty();
            softly.assertThat(sut.path()).isEmpty();
            softly.assertThat(sut.line()).isEmpty();
            softly.assertThat(sut.details()).isEmpty();
            softly.assertThat(sut.result()).isEmpty();
            softly.assertThat(sut.severity()).isEmpty();
            softly.assertThat(sut.detailsUrl()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void delete_shouldDeleteTheAnnotation_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.reports()).deleteAnnotation(WORKSPACE, SLUG, HASH, "sonar", "leak");
    }

    @Test
    void refresh_shouldUseTheExternalId_whenLookedUpByUuid() throws IOException {
        when(bitbucket.reports().getAnnotation(WORKSPACE, SLUG, HASH, "sonar", "{a-1}"))
                .thenReturn(Optional.of(annotation("leak", "{a-1}")));
        when(bitbucket.reports().getAnnotation(WORKSPACE, SLUG, HASH, "sonar", "leak"))
                .thenReturn(Optional.of(annotation("leak", "{a-1}")));
        final ReportAnnotation found = report.annotation("{a-1}").orElseThrow();

        final ReportAnnotation result = found.refresh();
        result.delete();

        assertThat(result.id()).isEqualTo("leak");
        verify(bitbucket.reports()).deleteAnnotation(WORKSPACE, SLUG, HASH, "sonar", "leak");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a/b", "50%", "a\\b"})
    void refresh_shouldUseTheUuid_whenBitbucketCannotFindTheExternalId(final String externalId) throws IOException {
        when(bitbucket.reports().getAnnotation(WORKSPACE, SLUG, HASH, "sonar", "{a-1}"))
                .thenReturn(Optional.of(annotation(externalId, "{a-1}")));
        final ReportAnnotation listed = new ReportAnnotation(report, annotation(externalId, "{a-1}"));

        final ReportAnnotation result = listed.refresh();
        result.delete();

        assertThat(result.id()).isEqualTo(externalId);
        verify(bitbucket.reports()).deleteAnnotation(WORKSPACE, SLUG, HASH, "sonar", "{a-1}");
    }

    @ParameterizedTest
    @CsvSource(
            value = {"NULL", "' '"},
            nullValues = "NULL")
    void delete_shouldUseTheExternalId_whenAnUnfindableOneComesWithoutAUuid(final String uuid) throws IOException {
        final ReportAnnotation found = new ReportAnnotation(report, annotation("a/b", uuid));

        found.delete();

        verify(bitbucket.reports()).deleteAnnotation(WORKSPACE, SLUG, HASH, "sonar", "a/b");
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheAnnotationIsGone() throws IOException {
        when(bitbucket.reports().getAnnotation(WORKSPACE, SLUG, HASH, "sonar", "leak"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Report annotation leak is gone");
    }
}
