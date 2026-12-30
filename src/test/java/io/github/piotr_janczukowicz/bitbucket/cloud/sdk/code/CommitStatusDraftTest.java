package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.status;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.commitstatuses.BitbucketCreateBuildStatusForCommitPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class CommitStatusDraftTest {

    private static final String URL = "https://ci.example.com/1";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final Commit commit = new Commit(repository, commit(HASH));
    private final CommitStatusDraft sut = commit.newStatus("build", BitbucketCommitStatusState.SUCCESSFUL, URL);

    @Test
    void send_shouldSendKeyStateAndUrl_whenNothingElseIsSet() throws IOException {
        final ArgumentCaptor<BitbucketCreateBuildStatusForCommitPayload> payload = created(status("build"));

        final CommitStatus result = sut.send();

        assertSoftly(softly -> {
            softly.assertThat(result.commit()).isSameAs(commit);
            softly.assertThat(payload.getValue().key()).isEqualTo("build");
            softly.assertThat(payload.getValue().state()).isEqualTo(BitbucketCommitStatusState.SUCCESSFUL);
            softly.assertThat(payload.getValue().url()).isEqualTo(URL);
            softly.assertThat(payload.getValue().name()).isNull();
            softly.assertThat(payload.getValue().description()).isNull();
            softly.assertThat(payload.getValue().refname()).isNull();
        });
    }

    @Test
    void send_shouldSendTheOptionalFields_whenTheyAreSet() throws IOException {
        final ArgumentCaptor<BitbucketCreateBuildStatusForCommitPayload> payload = created(status("build"));

        sut.name("Build").description("").refname("main").send();

        assertSoftly(softly -> {
            softly.assertThat(payload.getValue().name()).isEqualTo("Build");
            softly.assertThat(payload.getValue().description()).isEmpty();
            softly.assertThat(payload.getValue().refname()).isEqualTo("main");
        });
    }

    @Test
    void newStatus_shouldThrowBeforeAnyRequest_whenAnArgumentIsMissing() {
        final Throwable key = catchThrowable(() -> commit.newStatus(" ", BitbucketCommitStatusState.SUCCESSFUL, URL));
        final Throwable state = catchThrowable(() -> commit.newStatus("build", null, URL));
        final Throwable url =
                catchThrowable(() -> commit.newStatus("build", BitbucketCommitStatusState.SUCCESSFUL, " "));

        assertSoftly(softly -> {
            softly.assertThat(key).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(state).isInstanceOf(NullPointerException.class);
            softly.assertThat(url).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void setters_shouldRefuseAMissingValue_whenCalled() {
        final Throwable name = catchThrowable(() -> sut.name(" "));
        final Throwable description = catchThrowable(() -> sut.description(null));
        final Throwable refname = catchThrowable(() -> sut.refname(" "));

        assertSoftly(softly -> {
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(description).isInstanceOf(NullPointerException.class);
            softly.assertThat(refname).isInstanceOf(IllegalArgumentException.class);
        });
    }

    private ArgumentCaptor<BitbucketCreateBuildStatusForCommitPayload> created(final BitbucketCommitStatus answer)
            throws IOException {
        final ArgumentCaptor<BitbucketCreateBuildStatusForCommitPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateBuildStatusForCommitPayload.class);
        when(bitbucket
                        .commitStatuses()
                        .createBuildStatusForCommit(eq(WORKSPACE), eq(SLUG), eq(HASH), payload.capture()))
                .thenReturn(answer);
        return payload;
    }
}
