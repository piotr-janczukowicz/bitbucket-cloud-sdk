package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.ID;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.SHA;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.account;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.snippets.SnippetsFixtures.sdkSnippet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAuthorBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommit;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetCommitBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

@UnitTest
class SnippetCommitTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Snippet snippet = sdkSnippet(bitbucket);
    private final SnippetCommit sut = new SnippetCommit(snippet, commit(SHA));

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoHash() {
        final Throwable thrown = catchThrowable(() -> new SnippetCommit(snippet, commit(null)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant date = Instant.parse("2020-01-01T00:00:00Z");
        final BitbucketSnippetCommit response = BitbucketSnippetCommitBuilder.builder()
                .hash(SHA)
                .message("Change")
                .date(date)
                .author(BitbucketAuthorBuilder.builder()
                        .raw("Ada <ada@example.com>")
                        .user(account("{u-1}"))
                        .build())
                .build();

        final SnippetCommit loaded = new SnippetCommit(snippet, response);

        assertSoftly(softly -> {
            softly.assertThat(loaded.snippet()).isSameAs(snippet);
            softly.assertThat(loaded.sha()).isEqualTo(SHA);
            softly.assertThat(loaded.message()).contains("Change");
            softly.assertThat(loaded.date()).contains(date);
            softly.assertThat(loaded.author().map(User::id)).contains("{u-1}");
            softly.assertThat(loaded.authorRaw()).contains("Ada <ada@example.com>");
            softly.assertThat(loaded.response()).isSameAs(response);
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheHash() {
        assertSoftly(softly -> {
            softly.assertThat(sut.message()).isEmpty();
            softly.assertThat(sut.date()).isEmpty();
            softly.assertThat(sut.author()).isEmpty();
            softly.assertThat(sut.authorRaw()).isEmpty();
        });
    }

    @Test
    void changes_shouldBeThoseOfTheCommit_whenAsked() throws IOException {
        when(bitbucket.snippets().getSnippetChangesBetweenVersions(WORKSPACE, ID, SHA))
                .thenReturn("diff");
        when(bitbucket.snippets().getSnippetPatchBetweenVersions(WORKSPACE, ID, SHA))
                .thenReturn("patch");

        final String diff = sut.diff();
        final String patch = sut.patch();

        assertSoftly(softly -> {
            softly.assertThat(diff).isEqualTo("diff");
            softly.assertThat(patch).isEqualTo("patch");
        });
    }
}
