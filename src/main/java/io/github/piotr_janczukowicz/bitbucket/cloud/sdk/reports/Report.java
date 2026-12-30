package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.reports;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Resources.requirePresent;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNoNullElements;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReport;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotation;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportAnnotationType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportData;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportResult;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportsApi;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.Commit;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Handles;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.util.ListUtils;
import java.io.IOException;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A report on a {@link Commit}, such as the result of a scan, addressed by the id its creator chose, or else by its
 * UUID. The object is immutable, and {@link #response()} gives Bitbucket's complete response for every field the
 * accessors here do not cover.
 */
public final class Report {

    private final Commit commit;
    private final String id;
    private final BitbucketReport response;

    /**
     * Wraps a response. Applications normally get this object from the object that owns it; call the constructor only
     * to wrap a response that was loaded some other way.
     *
     * @param commit the commit the report is on
     * @param response the response record the object is built from
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if the response has neither an external id nor a UUID
     */
    public Report(final Commit commit, final BitbucketReport response) {
        this.id = idOf(requireNonNull(response, "response"));
        this.commit = requireNonNull(commit, "commit");
        this.response = response;
    }

    /**
     * Returns the commit the report is on.
     *
     * @return the commit
     */
    public Commit commit() {
        return commit;
    }

    /**
     * Returns the id the creator of the report chose. When Bitbucket gives none, this is the UUID of the report.
     * {@link #refresh()}, {@link #delete()} and the annotation methods address the report by this id.
     *
     * @return the id
     */
    public String id() {
        return id;
    }

    /**
     * Returns the title.
     *
     * @return the title, or empty when Bitbucket gives none
     */
    public Optional<String> title() {
        return Optional.ofNullable(response.title());
    }

    /**
     * Returns the description of what the report found.
     *
     * @return the description, or empty when Bitbucket gives none
     */
    public Optional<String> details() {
        return Optional.ofNullable(response.details());
    }

    /**
     * Returns the name of the system that made the report.
     *
     * @return the name, or empty when Bitbucket gives none
     */
    public Optional<String> reporter() {
        return Optional.ofNullable(response.reporter());
    }

    /**
     * Returns the address of the report's page in the system that made it.
     *
     * @return the address, or empty when Bitbucket gives none
     */
    public Optional<String> detailsUrl() {
        return Optional.ofNullable(response.link());
    }

    /**
     * Returns the address of the logo of the system that made the report.
     *
     * @return the address, or empty when Bitbucket gives none
     */
    public Optional<String> logoUrl() {
        return Optional.ofNullable(response.logoUrl());
    }

    /**
     * Returns what the report is about.
     *
     * @return the type, or empty when Bitbucket gives none
     */
    public Optional<BitbucketReportType> type() {
        return Optional.ofNullable(response.reportType());
    }

    /**
     * Returns the outcome of the report.
     *
     * @return the outcome, or empty when Bitbucket gives none
     */
    public Optional<BitbucketReportResult> result() {
        return Optional.ofNullable(response.result());
    }

    /**
     * Returns the figures of the report.
     *
     * @return an unmodifiable list of the figures, empty when Bitbucket gives none
     */
    public List<BitbucketReportData> data() {
        return ListUtils.orEmpty(response.data());
    }

    /**
     * Returns the time the report was created.
     *
     * @return the creation time, or empty when Bitbucket gives none
     */
    public Optional<Instant> createdAt() {
        return Optional.ofNullable(response.createdOn());
    }

    /**
     * Returns the time the report was last changed.
     *
     * @return the time of the last change, or empty when Bitbucket gives none
     */
    public Optional<Instant> updatedAt() {
        return Optional.ofNullable(response.updatedOn());
    }

    /**
     * Lists the annotations of the report ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}/annotations}). An entry without an
     * external id and a UUID is left out. An annotation saved just before can be missing for a few seconds;
     * {@link #annotation} finds it. The stream is lazy and can be used once.
     *
     * @return the annotations
     * @throws IOException if the first page cannot be loaded
     */
    public Stream<ReportAnnotation> annotations() throws IOException {
        return reports().listAnnotationsForReport(workspace(), repositoryId(), commit.sha(), id).stream()
                .filter(ReportAnnotation::hasId)
                .map(listed -> new ReportAnnotation(this, listed));
    }

    /**
     * Loads one annotation ({@code GET
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}/annotations/{annotationId}}).
     *
     * @param annotationId the id its creator chose, or its UUID
     * @return the annotation, or empty when Bitbucket answers HTTP 404
     * @throws NullPointerException if {@code annotationId} is {@code null}
     * @throws IllegalArgumentException if {@code annotationId} is blank
     * @throws IOException if the transport fails
     */
    public Optional<ReportAnnotation> annotation(final String annotationId) throws IOException {
        return reports()
                .getAnnotation(
                        workspace(), repositoryId(), commit.sha(), id, requireNotBlank(annotationId, "annotationId"))
                .map(found -> new ReportAnnotation(this, found));
    }

    /**
     * Starts an annotation of the report. Nothing is sent until {@link ReportAnnotationDraft#send()} or
     * {@link #saveAnnotations}. An annotation the report already has under the id is updated: it is replaced as a
     * whole, so an optional field that is not set is gone afterwards.
     *
     * @param annotationId the id of the annotation, unique within the report, without {@code /}, {@code %} and
     *     {@code \}
     * @param type what kind of finding it is
     * @param summary the finding in a few words
     * @return the draft
     * @throws NullPointerException if an argument is {@code null}
     * @throws IllegalArgumentException if {@code annotationId} or {@code summary} is blank, or {@code annotationId}
     *     holds {@code /}, {@code %} or {@code \}, because Bitbucket could not find the annotation
     */
    public ReportAnnotationDraft newAnnotation(
            final String annotationId, final BitbucketReportAnnotationType type, final String summary) {
        return new ReportAnnotationDraft(this, annotationId, type, summary);
    }

    /**
     * Creates or updates several annotations in one request ({@code POST
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}/annotations}). An annotation the report
     * already has under an id is replaced as a whole, and the other annotations of the report stay. Bitbucket takes up
     * to 100 annotations in one request and 1000 in a report; the SDK does not split the list.
     *
     * @param annotations drafts made with {@link #newAnnotation} of this report. A report is the same when its
     *     repository, commit hash and report id are the same, compared as text: an abbreviated hash, or the slug of the
     *     repository in place of its UUID, makes another one
     * @return an unmodifiable list of the annotations Bitbucket answers, in no promised order. It can be shorter than
     *     {@code annotations}; an entry without an external id and a UUID is left out
     * @throws NullPointerException if {@code annotations} is {@code null}
     * @throws IllegalArgumentException if {@code annotations} is empty, holds {@code null}, holds an id twice or holds
     *     a draft of another report
     * @throws IOException if the transport fails
     */
    public List<ReportAnnotation> saveAnnotations(final List<ReportAnnotationDraft> annotations) throws IOException {
        requireNoNullElements(requireNonNull(annotations, "annotations"), "annotations");
        if (annotations.isEmpty()) {
            throw new IllegalArgumentException("annotations must not be empty");
        }
        final Set<String> ids = new HashSet<>();
        for (final ReportAnnotationDraft draft : annotations) {
            if (!draft.report().address().equals(address())) {
                throw new IllegalArgumentException(
                        "annotations holds a draft of another report: repository, commit hash and report id must"
                                + " match");
            }
            if (!ids.add(draft.id())) {
                throw new IllegalArgumentException("annotations holds an id twice");
            }
        }
        final List<BitbucketReportAnnotation> body =
                annotations.stream().map(ReportAnnotationDraft::annotation).toList();
        return reports().bulkCreateOrUpdateAnnotations(workspace(), repositoryId(), commit.sha(), id, body).stream()
                .filter(ReportAnnotation::hasId)
                .map(saved -> new ReportAnnotation(this, saved))
                .toList();
    }

    /**
     * Deletes the report and its annotations ({@code DELETE
     * /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}}). Bitbucket accepts the call for a
     * report that is already gone.
     *
     * @throws IOException if the transport fails
     */
    public void delete() throws IOException {
        reports().deleteReport(workspace(), repositoryId(), commit.sha(), id);
    }

    /**
     * Loads the report again ({@code GET /repositories/{workspace}/{repo_slug}/commit/{commit}/reports/{reportId}}).
     * This object is not changed.
     *
     * @return the report as Bitbucket holds it now
     * @throws IllegalStateException if the report is gone
     * @throws IOException if the transport fails
     */
    public Report refresh() throws IOException {
        return requirePresent(commit.report(id), "Report " + id);
    }

    /**
     * Returns the complete response.
     *
     * @return the response record
     */
    public BitbucketReport response() {
        return response;
    }

    static String requireFindable(final String id, final String name) {
        requireNotBlank(id, name);
        if (id.indexOf('/') >= 0 || id.indexOf('%') >= 0 || id.indexOf('\\') >= 0) {
            throw new IllegalArgumentException(name + " must not hold /, % or \\");
        }
        return id;
    }

    private List<String> address() {
        return List.of(workspace(), repositoryId(), commit.sha(), id);
    }

    private String workspace() {
        return commit.repository().workspace().slug();
    }

    private String repositoryId() {
        return commit.repository().id();
    }

    private BitbucketReportsApi reports() {
        final Repository repository = commit.repository();
        return Internals.bitbucket(repository).reports();
    }

    private static String idOf(final BitbucketReport response) {
        return Handles.externalIdOrUuid(response.externalId(), response.uuid())
                .orElseThrow(() -> new IllegalArgumentException("response has no id"));
    }
}
