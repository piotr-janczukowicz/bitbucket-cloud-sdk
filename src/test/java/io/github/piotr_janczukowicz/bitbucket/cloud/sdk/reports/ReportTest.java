package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.annotation;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.report;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.repository;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReport;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotation;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportData;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportDataBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@UnitTest
class ReportTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final Commit commit = commit(repository, HASH);
    private final Report sut = new Report(commit, report("sonar", "{r-1}"));

    @Test
    void id_shouldBeTheCreatorsId_whenBitbucketSendsBoth() {
        assertThat(sut.id()).isEqualTo("sonar");
    }

    @ParameterizedTest
    @CsvSource(
            value = {"NULL", "' '"},
            nullValues = "NULL")
    void id_shouldBeTheUuid_whenThereIsNoExternalId(final String externalId) {
        final Report result = new Report(commit, report(externalId, "{r-1}"));

        assertThat(result.id()).isEqualTo("{r-1}");
    }

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoId() {
        final Throwable thrown = catchThrowable(() -> new Report(commit, report(null, " ")));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessage("response has no id");
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2020-01-01T00:00:00Z");
        final Instant updated = Instant.parse("2020-01-02T00:00:00Z");
        final BitbucketReportData data =
                BitbucketReportDataBuilder.builder().title("Bugs").build();
        final BitbucketReport response = BitbucketReportBuilder.builder()
                .externalId("sonar")
                .title("Scan")
                .details("Two bugs")
                .reporter("Sonar")
                .link("https://ci.example.com/1")
                .logoUrl("https://ci.example.com/logo.png")
                .reportType(BitbucketReportType.BUG)
                .result(BitbucketReportResult.FAILED)
                .data(List.of(data))
                .createdOn(created)
                .updatedOn(updated)
                .build();

        final Report result = new Report(commit, response);

        assertSoftly(softly -> {
            softly.assertThat(result.commit()).isSameAs(commit);
            softly.assertThat(result.title()).contains("Scan");
            softly.assertThat(result.details()).contains("Two bugs");
            softly.assertThat(result.reporter()).contains("Sonar");
            softly.assertThat(result.detailsUrl()).contains("https://ci.example.com/1");
            softly.assertThat(result.logoUrl()).contains("https://ci.example.com/logo.png");
            softly.assertThat(result.type()).contains(BitbucketReportType.BUG);
            softly.assertThat(result.result()).contains(BitbucketReportResult.FAILED);
            softly.assertThat(result.data()).containsExactly(data);
            softly.assertThat(catchThrowable(() -> result.data().clear()))
                    .isInstanceOf(UnsupportedOperationException.class);
            softly.assertThat(result.createdAt()).contains(created);
            softly.assertThat(result.updatedAt()).contains(updated);
            softly.assertThat(result.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyIds() {
        assertSoftly(softly -> {
            softly.assertThat(sut.title()).isEmpty();
            softly.assertThat(sut.details()).isEmpty();
            softly.assertThat(sut.reporter()).isEmpty();
            softly.assertThat(sut.detailsUrl()).isEmpty();
            softly.assertThat(sut.logoUrl()).isEmpty();
            softly.assertThat(sut.type()).isEmpty();
            softly.assertThat(sut.result()).isEmpty();
            softly.assertThat(sut.data()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void annotations_shouldLeaveOutEntriesWithoutAnId_whenListed() throws IOException {
        when(bitbucket.reports().listAnnotationsForReport(WORKSPACE, SLUG, HASH, "sonar").stream())
                .thenReturn(Stream.of(annotation("a", "{a-1}"), annotation(null, null), annotation(null, "{a-2}")));

        final List<ReportAnnotation> result = sut.annotations().toList();

        assertThat(result).extracting(ReportAnnotation::id).containsExactly("a", "{a-2}");
    }

    @Test
    void annotation_shouldLoadItByTheId_whenItExists() throws IOException {
        final BitbucketReportAnnotation found = annotation("a", null);
        when(bitbucket.reports().getAnnotation(WORKSPACE, SLUG, HASH, "sonar", "a"))
                .thenReturn(Optional.of(found));

        final Optional<ReportAnnotation> result = sut.annotation("a");

        assertThat(result)
                .hasValueSatisfying(loaded -> assertSoftly(softly -> {
                    softly.assertThat(loaded.report()).isSameAs(sut);
                    softly.assertThat(loaded.id()).isEqualTo("a");
                    softly.assertThat(loaded.response()).isSameAs(found);
                }));
    }

    @Test
    void annotation_shouldBeEmpty_whenItDoesNotExist() throws IOException {
        when(bitbucket.reports().getAnnotation(WORKSPACE, SLUG, HASH, "sonar", "a"))
                .thenReturn(Optional.empty());

        final Optional<ReportAnnotation> result = sut.annotation("a");

        assertThat(result).isEmpty();
    }

    @Test
    void annotation_shouldThrowIllegalArgumentException_whenTheIdIsBlank() {
        final Throwable thrown = catchThrowable(() -> sut.annotation(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void newAnnotation_shouldSendNothing_whenNotSent() {
        sut.newAnnotation("a", BitbucketReportAnnotationType.BUG, "Leak");

        verifyNoInteractions(bitbucket);
    }

    @Test
    void saveAnnotations_shouldSendAllInOneRequest_whenCalled() throws IOException {
        when(bitbucket.reports().bulkCreateOrUpdateAnnotations(any(), any(), any(), any(), any()))
                .thenReturn(List.of(annotation("a", null), annotation(null, null), annotation(null, "{a-2}")));
        final List<ReportAnnotationDraft> drafts = List.of(
                sut.newAnnotation("a", BitbucketReportAnnotationType.BUG, "Leak"),
                new Report(commit, report("sonar", null))
                        .newAnnotation("b", BitbucketReportAnnotationType.CODE_SMELL, "Long")
                        .line(0));

        final List<ReportAnnotation> result = sut.saveAnnotations(drafts);

        verify(bitbucket.reports())
                .bulkCreateOrUpdateAnnotations(
                        WORKSPACE,
                        SLUG,
                        HASH,
                        "sonar",
                        List.of(
                                BitbucketReportAnnotationBuilder.builder()
                                        .externalId("a")
                                        .annotationType(BitbucketReportAnnotationType.BUG)
                                        .summary("Leak")
                                        .build(),
                                BitbucketReportAnnotationBuilder.builder()
                                        .externalId("b")
                                        .annotationType(BitbucketReportAnnotationType.CODE_SMELL)
                                        .summary("Long")
                                        .line(0)
                                        .build()));
        assertSoftly(softly -> {
            softly.assertThat(result).extracting(ReportAnnotation::id).containsExactly("a", "{a-2}");
            softly.assertThat(result).extracting(ReportAnnotation::report).containsOnly(sut);
            softly.assertThat(catchThrowable(() -> result.clear())).isInstanceOf(UnsupportedOperationException.class);
        });
    }

    @Test
    void saveAnnotations_shouldThrowIllegalArgumentException_whenAnIdRepeats() {
        final ReportAnnotationDraft draft = sut.newAnnotation("a", BitbucketReportAnnotationType.BUG, "Leak");

        final Throwable thrown = catchThrowable(() -> sut.saveAnnotations(List.of(draft, draft)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void saveAnnotations_shouldThrowIllegalArgumentException_whenTheListIsEmpty() {
        final Throwable thrown = catchThrowable(() -> sut.saveAnnotations(List.of()));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @CsvSource({"other, abcdef1234567, my-repo", "sonar, fff, my-repo", "sonar, abcdef1234567, other-repo"})
    void saveAnnotations_shouldThrowIllegalArgumentException_whenADraftIsOfAnotherReport(
            final String reportId, final String hash, final String repoSlug) {
        final Repository otherRepository = repository.workspace().repository(repoSlug);
        final ReportAnnotationDraft draft = new Report(commit(otherRepository, hash), report(reportId, null))
                .newAnnotation("a", BitbucketReportAnnotationType.BUG, "Leak");

        final Throwable thrown = catchThrowable(() -> sut.saveAnnotations(List.of(draft)));

        assertThat(thrown)
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("repository, commit hash and report id");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void saveAnnotations_shouldThrow_whenTheListIsMissingOrHoldsNull() {
        final List<ReportAnnotationDraft> withNull = new ArrayList<>();
        withNull.add(null);

        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> sut.saveAnnotations(null))).isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> sut.saveAnnotations(withNull)))
                    .isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void delete_shouldDeleteTheReport_whenCalled() throws IOException {
        sut.delete();

        verify(bitbucket.reports()).deleteReport(WORKSPACE, SLUG, HASH, "sonar");
    }

    @Test
    void refresh_shouldUseTheExternalId_whenLookedUpByUuid() throws IOException {
        when(bitbucket.reports().getReport(WORKSPACE, SLUG, HASH, "{r-1}"))
                .thenReturn(Optional.of(report("sonar", "{r-1}")));
        when(bitbucket.reports().getReport(WORKSPACE, SLUG, HASH, "sonar"))
                .thenReturn(Optional.of(report("sonar", "{r-1}")));
        final Report found = commit.report("{r-1}").orElseThrow();

        final Report result = found.refresh();
        result.delete();

        assertThat(result.id()).isEqualTo("sonar");
        verify(bitbucket.reports()).deleteReport(WORKSPACE, SLUG, HASH, "sonar");
    }

    @Test
    void saveAnnotations_shouldAcceptADraftOfTheListedReport_whenThisOneWasLookedUpByUuid() throws IOException {
        when(bitbucket.reports().getReport(WORKSPACE, SLUG, HASH, "{r-1}"))
                .thenReturn(Optional.of(report("sonar", "{r-1}")));
        when(bitbucket.reports().listReportsForCommit(WORKSPACE, SLUG, HASH).stream())
                .thenReturn(Stream.of(report("sonar", "{r-1}")));
        when(bitbucket.reports().bulkCreateOrUpdateAnnotations(any(), any(), any(), any(), any()))
                .thenReturn(List.of(annotation("a", "{a-1}")));
        final Report found = commit.report("{r-1}").orElseThrow();
        final Report listed = commit.reports().toList().getFirst();

        final List<ReportAnnotation> result =
                found.saveAnnotations(List.of(listed.newAnnotation("a", BitbucketReportAnnotationType.BUG, "Leak")));

        assertThat(result).extracting(ReportAnnotation::report).containsExactly(found);
        verify(bitbucket.reports())
                .bulkCreateOrUpdateAnnotations(
                        WORKSPACE,
                        SLUG,
                        HASH,
                        "sonar",
                        List.of(BitbucketReportAnnotationBuilder.builder()
                                .externalId("a")
                                .annotationType(BitbucketReportAnnotationType.BUG)
                                .summary("Leak")
                                .build()));
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheReportIsGone() throws IOException {
        when(bitbucket.reports().getReport(WORKSPACE, SLUG, HASH, "sonar")).thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Report sonar is gone");
    }
}
