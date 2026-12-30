package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports.ReportFixtures.WORKSPACE;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketCreateOrUpdateReportPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketCreateOrUpdateReportPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportData;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportDataBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class ReportDraftTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Commit commit = commit(bitbucket);
    private final ReportDraft sut = commit.newReport("my scan", "Scan", "Two bugs", BitbucketReportType.BUG);

    @Test
    void send_shouldSendOnlyTheRequiredFields_whenNothingElseIsSet() throws IOException {
        when(bitbucket.reports().createOrUpdateReport(any(), any(), any(), any(), any()))
                .thenReturn(report("my scan", null));

        final Report result = sut.send();

        verify(bitbucket.reports())
                .createOrUpdateReport(
                        WORKSPACE, SLUG, HASH, "my scan", required().build());
        assertSoftly(softly -> {
            softly.assertThat(result.commit()).isSameAs(commit);
            softly.assertThat(result.id()).isEqualTo("my scan");
        });
    }

    @Test
    void send_shouldSendEveryFieldEachTime_whenAllAreSetAndItIsSentTwice() throws IOException {
        when(bitbucket.reports().createOrUpdateReport(any(), any(), any(), any(), any()))
                .thenReturn(report("my scan", "{r-1}"));
        final BitbucketReportData data =
                BitbucketReportDataBuilder.builder().title("Bugs").build();
        final List<BitbucketReportData> given = new ArrayList<>(List.of(data));
        sut.result(BitbucketReportResult.PASSED)
                .reporter("Sonar")
                .detailsUrl("https://ci.example.com/1")
                .logoUrl("https://ci.example.com/logo.png")
                .data(given);
        given.clear();

        sut.send();
        sut.send();

        final ArgumentCaptor<BitbucketCreateOrUpdateReportPayload> sent =
                ArgumentCaptor.forClass(BitbucketCreateOrUpdateReportPayload.class);
        verify(bitbucket.reports(), times(2)).createOrUpdateReport(any(), any(), any(), any(), sent.capture());
        final BitbucketCreateOrUpdateReportPayload expected = required()
                .result(BitbucketReportResult.PASSED)
                .reporter("Sonar")
                .link("https://ci.example.com/1")
                .logoUrl("https://ci.example.com/logo.png")
                .data(List.of(data))
                .build();
        assertThat(sent.getAllValues()).containsExactly(expected, expected);
    }

    @Test
    void newReport_shouldThrow_whenAnArgumentIsMissingOrBlank() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> commit.newReport(" ", "t", "d", BitbucketReportType.BUG)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> commit.newReport("i", " ", "d", BitbucketReportType.BUG)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> commit.newReport("i", "t", " ", BitbucketReportType.BUG)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> commit.newReport("i", "t", "d", null)))
                    .isInstanceOf(NullPointerException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a/b", "50%", "a\\b"})
    void newReport_shouldThrowIllegalArgumentException_whenBitbucketCouldNotFindTheId(final String id) {
        final Throwable thrown = catchThrowable(() -> commit.newReport(id, "t", "d", BitbucketReportType.BUG));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void setters_shouldThrow_whenAValueIsMissingOrBlank() {
        final List<BitbucketReportData> withNull = new ArrayList<>();
        withNull.add(null);

        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> sut.result(null))).isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> sut.reporter(" "))).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.detailsUrl(" "))).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.logoUrl(" "))).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.data(null))).isInstanceOf(NullPointerException.class);
            softly.assertThat(catchThrowable(() -> sut.data(withNull))).isInstanceOf(IllegalArgumentException.class);
        });
    }

    private static BitbucketCreateOrUpdateReportPayloadBuilder required() {
        return BitbucketCreateOrUpdateReportPayloadBuilder.builder()
                .title("Scan")
                .details("Two bugs")
                .reportType(BitbucketReportType.BUG);
    }
}
