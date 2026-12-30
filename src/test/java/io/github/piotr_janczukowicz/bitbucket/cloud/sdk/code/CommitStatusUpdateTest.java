package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.status;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commitstatuses.BitbucketUpdateBuildStatusForCommitPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class CommitStatusUpdateTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final Commit commit = new Commit(repository, commit(HASH));
    private final CommitStatus status = new CommitStatus(commit, status("build"));

    @Test
    void send_shouldKeepKeyAndState_whenOnlyTheDescriptionIsSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateBuildStatusForCommitPayload> payload = updated();

        final CommitStatus result = status.update().description("Running").send();

        assertSoftly(softly -> {
            softly.assertThat(result.commit()).isSameAs(commit);
            softly.assertThat(payload.getValue().key()).isEqualTo("build");
            softly.assertThat(payload.getValue().state()).isEqualTo(BitbucketCommitStatusState.INPROGRESS);
            softly.assertThat(payload.getValue().description()).isEqualTo("Running");
            softly.assertThat(payload.getValue().url()).isNull();
            softly.assertThat(payload.getValue().name()).isNull();
            softly.assertThat(payload.getValue().refname()).isNull();
        });
    }

    @Test
    void send_shouldSendEveryField_whenAllAreSet() throws IOException {
        final ArgumentCaptor<BitbucketUpdateBuildStatusForCommitPayload> payload = updated();

        status.update()
                .state(BitbucketCommitStatusState.STOPPED)
                .targetUrl("https://ci.example.com/2")
                .name("Build")
                .refname("main")
                .send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().state()).isEqualTo(BitbucketCommitStatusState.STOPPED);
            softly.assertThat(payload.getValue().url()).isEqualTo("https://ci.example.com/2");
            softly.assertThat(payload.getValue().name()).isEqualTo("Build");
            softly.assertThat(payload.getValue().refname()).isEqualTo("main");
        });
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingWasSet() {
        final CommitStatusUpdate sut = status.update();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenTheHeldStateIsUnknown() {
        final CommitStatusUpdate update = unknown().description("Running");

        final Throwable thrown = catchThrowable(update::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("state");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendTheSetState_whenTheHeldStateIsUnknown() throws IOException {
        final ArgumentCaptor<BitbucketUpdateBuildStatusForCommitPayload> payload = updated();

        unknown().state(BitbucketCommitStatusState.FAILED).send();

        assertThat(payload.getValue().state()).isEqualTo(BitbucketCommitStatusState.FAILED);
    }

    @Test
    void setters_shouldRefuseAMissingValue_whenCalled() {
        final CommitStatusUpdate sut = status.update();

        final Throwable state = catchThrowable(() -> sut.state(null));
        final Throwable url = catchThrowable(() -> sut.targetUrl(" "));
        final Throwable name = catchThrowable(() -> sut.name(" "));
        final Throwable description = catchThrowable(() -> sut.description(null));
        final Throwable refname = catchThrowable(() -> sut.refname(" "));

        assertSoftly(softly -> {
            softly.assertThat(state).isInstanceOf(NullPointerException.class);
            softly.assertThat(url).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(description).isInstanceOf(NullPointerException.class);
            softly.assertThat(refname).isInstanceOf(IllegalArgumentException.class);
        });
    }

    private CommitStatusUpdate unknown() {
        return new CommitStatus(
                        commit,
                        BitbucketCommitStatusBuilder.builder()
                                .key("build")
                                .state(BitbucketCommitStatusState.UNRECOGNIZED)
                                .build())
                .update();
    }

    private ArgumentCaptor<BitbucketUpdateBuildStatusForCommitPayload> updated() throws IOException {
        final ArgumentCaptor<BitbucketUpdateBuildStatusForCommitPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateBuildStatusForCommitPayload.class);
        when(bitbucket
                        .commitStatuses()
                        .updateBuildStatusForCommit(eq(WORKSPACE), eq(SLUG), eq(HASH), eq("build"), payload.capture()))
                .thenReturn(status("build"));
        return payload;
    }
}
