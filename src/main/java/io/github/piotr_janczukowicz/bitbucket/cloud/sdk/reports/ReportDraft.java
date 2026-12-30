package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketCreateOrUpdateReportPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportData;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.util.ListUtils;
import java.io.IOException;
import java.util.List;

/**
 * Collects the fields of a report on a {@link Commit} and saves it in one request. Only the fields that were set are
 * sent besides the title, the details and the type, and nothing is sent until {@link #send()}. A report the commit
 * already has under the id is replaced as a whole, so an optional field that is not set is gone afterwards.
 */
public final class ReportDraft {

    static {
        Internals.registerReportDraftFactory(ReportDraft::new);
    }

    private final Commit commit;
    private final String id;
    private final BitbucketCreateOrUpdateReportPayloadBuilder payload =
            BitbucketCreateOrUpdateReportPayloadBuilder.builder();

    ReportDraft(
            final Commit commit,
            final String reportId,
            final String title,
            final String details,
            final BitbucketReportType type) {
        this.commit = requireNonNull(commit, "commit");
        this.id = Report.requireFindable(reportId, "reportId");
        payload.title(requireNotBlank(title, "title"))
                .details(requireNotBlank(details, "details"))
                .reportType(requireNonNull(type, "type"));
    }

    /**
     * Sets the outcome of the report.
     *
     * @param result the outcome
     * @return this draft
     * @throws NullPointerException if {@code result} is {@code null}
     */
    public ReportDraft result(final BitbucketReportResult result) {
        payload.result(requireNonNull(result, "result"));
        return this;
    }

    /**
     * Sets the name of the system that made the report.
     *
     * @param reporter the name
     * @return this draft
     * @throws NullPointerException if {@code reporter} is {@code null}
     * @throws IllegalArgumentException if {@code reporter} is blank
     */
    public ReportDraft reporter(final String reporter) {
        payload.reporter(requireNotBlank(reporter, "reporter"));
        return this;
    }

    /**
     * Sets the address of the report's page in the system that made it.
     *
     * @param detailsUrl the address
     * @return this draft
     * @throws NullPointerException if {@code detailsUrl} is {@code null}
     * @throws IllegalArgumentException if {@code detailsUrl} is blank
     */
    public ReportDraft detailsUrl(final String detailsUrl) {
        payload.link(requireNotBlank(detailsUrl, "detailsUrl"));
        return this;
    }

    /**
     * Sets the address of the logo of the system that made the report.
     *
     * @param logoUrl the address
     * @return this draft
     * @throws NullPointerException if {@code logoUrl} is {@code null}
     * @throws IllegalArgumentException if {@code logoUrl} is blank
     */
    public ReportDraft logoUrl(final String logoUrl) {
        payload.logoUrl(requireNotBlank(logoUrl, "logoUrl"));
        return this;
    }

    /**
     * Sets the figures of the report, in place of those set before. The list is copied.
     *
     * @param data the figures
     * @return this draft
     * @throws NullPointerException if {@code data} is {@code null}
     * @throws IllegalArgumentException if {@code data} holds {@code null}
     */
    public ReportDraft data(final List<BitbucketReportData> data) {
        payload.data(ListUtils.copyOf(requireNonNull(data, "data"), "data"));
        return this;
    }

    /**
     * Saves the report ({@code PUT /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}}).
     * Bitbucket creates it, or replaces the report the commit already has under the id.
     *
     * @return the saved report
     * @throws IOException if the transport fails
     */
    public Report send() throws IOException {
        final Repository repository = commit.repository();
        return new Report(
                commit,
                Internals.bitbucket(repository)
                        .reports()
                        .createOrUpdateReport(
                                repository.workspace().slug(), repository.id(), commit.sha(), id, payload.build()));
    }
}
