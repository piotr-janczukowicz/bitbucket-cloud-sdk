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
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatus;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketCommitStatusState;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

@UnitTest
class CommitStatusTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);
    private final Commit commit = new Commit(repository, commit(HASH));
    private final CommitStatus sut = new CommitStatus(commit, status("build"));

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant created = Instant.parse("2020-01-01T00:00:00Z");
        final Instant updated = Instant.parse("2020-01-02T00:00:00Z");
        final BitbucketCommitStatus response = BitbucketCommitStatusBuilder.builder()
                .key("build")
                .state(BitbucketCommitStatusState.FAILED)
                .name("Build")
                .description("Broken")
                .url("https://ci.example.com/1")
                .refname("main")
                .createdOn(created)
                .updatedOn(updated)
                .build();

        final CommitStatus loaded = new CommitStatus(commit, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.commit()).isSameAs(commit);
            softly.assertThat(loaded.key()).isEqualTo("build");
            softly.assertThat(loaded.state()).isEqualTo(BitbucketCommitStatusState.FAILED);
            softly.assertThat(loaded.name()).contains("Build");
            softly.assertThat(loaded.description()).contains("Broken");
            softly.assertThat(loaded.targetUrl()).contains("https://ci.example.com/1");
            softly.assertThat(loaded.refname()).contains("main");
            softly.assertThat(loaded.createdAt()).contains(created);
            softly.assertThat(loaded.updatedAt()).contains(updated);
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyKeyAndState() {
        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEmpty();
            softly.assertThat(sut.description()).isEmpty();
            softly.assertThat(sut.targetUrl()).isEmpty();
            softly.assertThat(sut.refname()).isEmpty();
            softly.assertThat(sut.createdAt()).isEmpty();
            softly.assertThat(sut.updatedAt()).isEmpty();
        });
    }

    @Test
    void refresh_shouldLoadTheStatusByKey_whenCalled() throws IOException {
        final BitbucketCommitStatus fresh = status("build");
        when(bitbucket.commitStatuses().getBuildStatusForCommit(WORKSPACE, SLUG, HASH, "build"))
                .thenReturn(Optional.of(fresh));

        final CommitStatus result = sut.refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheStatusIsGone() throws IOException {
        when(bitbucket.commitStatuses().getBuildStatusForCommit(WORKSPACE, SLUG, HASH, "build"))
                .thenReturn(Optional.empty());

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Commit status build is gone");
    }
}
