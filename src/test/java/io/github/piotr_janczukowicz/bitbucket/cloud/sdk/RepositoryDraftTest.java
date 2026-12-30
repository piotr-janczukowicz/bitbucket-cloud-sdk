package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryForkPolicy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketCreateRepositoryPayload;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class RepositoryDraftTest {

    private static final String WORKSPACE = "my-workspace";
    private static final String SLUG = "my-repo";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = BitbucketSdk.of(bitbucket).workspace(WORKSPACE);

    @BeforeEach
    void answerWithTheObject() throws IOException {
        when(bitbucket
                        .repositories()
                        .createRepository(eq(WORKSPACE), eq(SLUG), any(BitbucketCreateRepositoryPayload.class)))
                .thenReturn(BitbucketRepositoryBuilder.builder().uuid("{r-1}").build());
    }

    @Test
    void send_shouldSendEveryField_whenAllAreSet() throws IOException {
        workspace
                .newRepository(SLUG)
                .name("My repo")
                .description("About")
                .isPrivate(true)
                .language("java")
                .forkPolicy(BitbucketRepositoryForkPolicy.NO_FORKS)
                .project("PRJ")
                .send();

        final BitbucketCreateRepositoryPayload payload = sent();
        assertSoftly(softly -> {
            softly.assertThat(payload.name()).isEqualTo("My repo");
            softly.assertThat(payload.description()).isEqualTo("About");
            softly.assertThat(payload.isPrivate()).isTrue();
            softly.assertThat(payload.language()).isEqualTo("java");
            softly.assertThat(payload.forkPolicy()).isEqualTo(BitbucketRepositoryForkPolicy.NO_FORKS);
            softly.assertThat(payload.project().key()).isEqualTo("PRJ");
        });
    }

    @Test
    void send_shouldReturnTheNewRepository_whenBitbucketCreatedIt() throws IOException {
        final BitbucketRepository created = mock(BitbucketRepository.class);
        when(created.fullName()).thenReturn(WORKSPACE + "/" + SLUG);
        when(bitbucket
                        .repositories()
                        .createRepository(eq(WORKSPACE), eq(SLUG), any(BitbucketCreateRepositoryPayload.class)))
                .thenReturn(created);

        final Repository result = workspace.newRepository(SLUG).isPrivate(false).send();

        assertSoftly(softly -> {
            softly.assertThat(result.response()).isSameAs(created);
            softly.assertThat(result.id()).isEqualTo(SLUG);
            softly.assertThat(result.workspace()).isSameAs(workspace);
        });
    }

    @Test
    void setters_shouldThrow_whenTheValueIsMissing() {
        final RepositoryDraft sut = workspace.newRepository(SLUG);

        final Throwable name = catchThrowable(() -> sut.name(" "));
        final Throwable description = catchThrowable(() -> sut.description(null));
        final Throwable language = catchThrowable(() -> sut.language(null));
        final Throwable forkPolicy = catchThrowable(() -> sut.forkPolicy(null));
        final Throwable project = catchThrowable(() -> sut.project(" "));

        assertSoftly(softly -> {
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
            softly.assertThat(description)
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("description");
            softly.assertThat(language).isInstanceOf(NullPointerException.class).hasMessageContaining("language");
            softly.assertThat(forkPolicy)
                    .isInstanceOf(NullPointerException.class)
                    .hasMessageContaining("forkPolicy");
            softly.assertThat(project)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("key");
        });
    }

    private BitbucketCreateRepositoryPayload sent() throws IOException {
        final ArgumentCaptor<BitbucketCreateRepositoryPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateRepositoryPayload.class);
        verify(bitbucket.repositories()).createRepository(eq(WORKSPACE), eq(SLUG), payload.capture());
        return payload.getValue();
    }
}
