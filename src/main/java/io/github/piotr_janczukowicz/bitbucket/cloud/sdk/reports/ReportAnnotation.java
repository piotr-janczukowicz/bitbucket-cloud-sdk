package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotation;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationSeverity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationType;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;
import org.jspecify.annotations.Nullable;

/**
 * An annotation of a {@link Report}, one finding, addressed by the id its creator chose, or else by its UUID. The
 * object is immutable, and {@link #response()} gives Bitbucket's complete response for every field the accessors here
 * do not cover.
 */
public final class ReportAnnotation {

    private final Report report;
    private final String id;
    private final String pathId;
    private final BitbucketReportAnnotation response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param report the report the annotation belongs to
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has neither an external id nor a UUID
     */
    public ReportAnnotation(final Report report, final BitbucketReportAnnotation response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.report = requireNonNull(report, "report");
        this.pathId = pathId(id, response.uuid());
        this.response = response;
    }

    /**
     * Returns the report the annotation belongs to: the object it was asked through.
     *
     * @return the report
     */
    public Report report() {
        return report;
    }

    /**
     * Returns the id the creator of the annotation chose. When Bitbucket gives none, this is the UUID of the
     * annotation. {@link #refresh()} and {@link #delete()} address the annotation by this id, except for an id with
     * {@code /}, {@code %} or {@code \}, which another tool can save and Bitbucket cannot find: they use the UUID then.
     *
     * @return the id
     */
    public String id() {
        return id;
    }

    /**
     * Returns what kind of finding it is.
     *
     * @return the type, or empty when Bitbucket gives none
     */
    public Optional<BitbucketReportAnnotationType> type() {
        return Optional.ofNullable(response.annotationType());
    }

    /**
     * Returns the finding in a few words.
     *
     * @return the summary, or empty when Bitbucket gives none
     */
    public Optional<String> summary() {
        return Optional.ofNullable(response.summary());
    }

    /**
     * Returns the path of the file the finding is in.
     *
     * @return the path, or empty when Bitbucket gives none
     */
    public Optional<String> path() {
        return Optional.ofNullable(response.path());
    }

    /**
     * Returns the line of the finding in the file.
     *
     * @return the line, or empty when Bitbucket gives none
     */
    public OptionalInt line() {
        final Integer line = response.line();
        return line == null ? OptionalInt.empty() : OptionalInt.of(line);
    }

    /**
     * Returns the description of the finding.
     *
     * @return the description, or empty when Bitbucket gives none
     */
    public Optional<String> details() {
        return Optional.ofNullable(response.details());
    }

    /**
     * Returns the outcome of the check behind the annotation.
     *
     * @return the outcome, or empty when Bitbucket gives none
     */
    public Optional<BitbucketReportAnnotationResult> result() {
        return Optional.ofNullable(response.result());
    }

    /**
     * Returns how severe the finding is.
     *
     * @return the severity, or empty when Bitbucket gives none
     */
    public Optional<BitbucketReportAnnotationSeverity> severity() {
        return Optional.ofNullable(response.severity());
    }

    /**
     * Returns the address of the finding's page in the system that made the report.
     *
     * @return the address, or empty when Bitbucket gives none
     */
    public Optional<String> detailsUrl() {
        return Optional.ofNullable(response.link());
    }

    /**
     * Returns the time the annotation was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the annotation was last changed.
     *
     * @return the time of the last change, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Deletes the annotation ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}/annotations/{annotationId}}). Bitbucket
     * accepts the call for an annotation that is already gone.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        final Commit commit = report.commit();
        final Repository repository = commit.repository();
        Internals.bitbucket(repository)
                .reports()
                .deleteAnnotation(repository.workspace().slug(), repository.id(), commit.sha(), report.id(), pathId);
    }

    /**
     * Loads the annotation again ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}/annotations/{annotationId}}). This
     * object is not changed.
     *
     * @return the annotation as Bitbucket holds it now
     * @throws IllegalStateException if the annotation is gone
     * @throws IOException if the transport fails
     */
    public ReportAnnotation refresh() throws IOException {
        return requirePresent(report.annotation(pathId), "Report annotation " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketReportAnnotation response() {
        return response;
    }

    static boolean hasId(final BitbucketReportAnnotation response) {
        return Handles.externalIdOrUuid(response.externalId(), response.uuid()).isPresent();
    }

    private static String pathId(final String id, final @Nullable String uuid) {
        if (id.indexOf('/') < 0 && id.indexOf('%') < 0 && id.indexOf('\\') < 0) {
            return id;
        }
        return Optional.ofNullable(uuid).filter(present -> !present.isBlank()).orElse(id);
    }

    private static String idOf(final BitbucketReportAnnotation response) {
        return Handles.externalIdOrUuid(response.externalId(), response.uuid())
                .orElseThrow(() -> new IllegalArgumentException("response has no id"));
    }
}
