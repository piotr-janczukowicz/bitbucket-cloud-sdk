package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireAtLeast;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketCreateOrUpdateAnnotationPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketCreateOrUpdateAnnotationPayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotation;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationSeverity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;

/**
 * Collects the fields of an annotation of a {@link Report} and saves it with {@link #send()}, or with others through
 * {@link Report#saveAnnotations}. Only the fields that were set are sent besides the id, the type and the summary, and
 * nothing is sent before. An annotation the report already has under the id is replaced as a whole, so an optional
 * field that is not set is gone afterwards.
 */
public final class ReportAnnotationDraft {

    private final Report report;
    private final String id;
    private final BitbucketReportAnnotationBuilder fields = BitbucketReportAnnotationBuilder.builder();

    ReportAnnotationDraft(
            final Report report,
            final String annotationId,
            final BitbucketReportAnnotationType type,
            final String summary) {
        this.report = requireNonNull(report, "report");
        this.id = Report.requireFindable(annotationId, "annotationId");
        fields.externalId(id).annotationType(requireNonNull(type, "type")).summary(requireNotBlank(summary, "summary"));
    }

    /**
     * Sets the path of the file the finding is in.
     *
     * @param path the path, from the root of the repository
     * @return this draft
     * @throws NullPointerException if {@code path} is {@code null}
     * @throws IllegalArgumentException if {@code path} is blank
     */
    public ReportAnnotationDraft path(final String path) {
        fields.path(requireNotBlank(path, "path"));
        return this;
    }

    /**
     * Sets the line of the finding in the file. Bitbucket refuses a line without {@link #path}, so the annotation needs
     * both.
     *
     * @param line the line, 0 or more
     * @return this draft
     * @throws IllegalArgumentException if {@code line} is negative
     */
    public ReportAnnotationDraft line(final int line) {
        fields.line(requireAtLeast(line, 0, "line"));
        return this;
    }

    /**
     * Sets the description of the finding.
     *
     * @param details the description
     * @return this draft
     * @throws NullPointerException if {@code details} is {@code null}
     */
    public ReportAnnotationDraft details(final String details) {
        fields.details(requireNonNull(details, "details"));
        return this;
    }

    /**
     * Sets the outcome of the check behind the annotation.
     *
     * @param result the outcome
     * @return this draft
     * @throws NullPointerException if {@code result} is {@code null}
     */
    public ReportAnnotationDraft result(final BitbucketReportAnnotationResult result) {
        fields.result(requireNonNull(result, "result"));
        return this;
    }

    /**
     * Sets how severe the finding is.
     *
     * @param severity the severity
     * @return this draft
     * @throws NullPointerException if {@code severity} is {@code null}
     */
    public ReportAnnotationDraft severity(final BitbucketReportAnnotationSeverity severity) {
        fields.severity(requireNonNull(severity, "severity"));
        return this;
    }

    /**
     * Sets the address of the finding's page in the system that made the report.
     *
     * @param detailsUrl the address
     * @return this draft
     * @throws NullPointerException if {@code detailsUrl} is {@code null}
     * @throws IllegalArgumentException if {@code detailsUrl} is blank
     */
    public ReportAnnotationDraft detailsUrl(final String detailsUrl) {
        fields.link(requireNotBlank(detailsUrl, "detailsUrl"));
        return this;
    }

    /**
     * Saves the annotation ({@code PUT
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}/annotations/{annotationId}}). Bitbucket
     * creates it, or replaces the annotation the report already has under the id.
     *
     * @return the saved annotation
     * @throws IOException if the transport fails
     */
    public ReportAnnotation send() throws IOException {
        final Commit commit = report.commit();
        final Repository repository = commit.repository();
        return new ReportAnnotation(
                report,
                Internals.bitbucket(repository)
                        .reports()
                        .createOrUpdateAnnotation(
                                repository.workspace().slug(),
                                repository.id(),
                                commit.sha(),
                                report.id(),
                                id,
                                payload()));
    }

    Report report() {
        return report;
    }

    String id() {
        return id;
    }

    BitbucketReportAnnotation annotation() {
        return fields.build();
    }

    private BitbucketCreateOrUpdateAnnotationPayload payload() {
        final BitbucketReportAnnotation annotation = annotation();
        return BitbucketCreateOrUpdateAnnotationPayloadBuilder.builder()
                .annotationType(annotation.annotationType())
                .path(annotation.path())
                .line(annotation.line())
                .summary(annotation.summary())
                .details(annotation.details())
                .result(annotation.result())
                .severity(annotation.severity())
                .link(annotation.link())
                .build();
    }
}
