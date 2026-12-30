package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepository;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketRepositoryForkPolicy;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositoryPayload;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class RepositoryUpdateTest {

    private static final String WORKSPACE = "my-workspace";
    private static final String SLUG = "my-repo";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = BitbucketSdk.of(bitbucket).repository(WORKSPACE, SLUG);

    @BeforeEach
    void answerWithTheObject() throws IOException {
        when(bitbucket
                        .repositories()
                        .updateRepository(eq(WORKSPACE), eq(SLUG), any(BitbucketUpdateRepositoryPayload.class)))
                .thenReturn(BitbucketRepositoryBuilder.builder().uuid("{r-1}").build());
        clearInvocations(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingWasSet() {
        final RepositoryUpdate sut = repository.update();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("There is nothing to update");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendOnlyTheDefaultBranch_whenOnlyItIsSet() throws IOException {
        repository.update().defaultBranch("develop").send();

        final BitbucketUpdateRepositoryPayload payload = sent();
        assertSoftly(softly -> {
            softly.assertThat(payload.mainbranch().name()).isEqualTo("develop");
            softly.assertThat(payload.name()).isNull();
            softly.assertThat(payload.description()).isNull();
            softly.assertThat(payload.isPrivate()).isNull();
            softly.assertThat(payload.language()).isNull();
            softly.assertThat(payload.forkPolicy()).isNull();
            softly.assertThat(payload.project()).isNull();
        });
    }

    @Test
    void send_shouldSendTheProjectKey_whenTheProjectIsSet() throws IOException {
        repository.update().project("PRJ").send();

        assertThat(sent().project().key()).isEqualTo("PRJ");
    }

    @Test
    void send_shouldSendEveryField_whenAllAreSet() throws IOException {
        repository
                .update()
                .name("My repo")
                .description("")
                .isPrivate(false)
                .language("java")
                .forkPolicy(BitbucketRepositoryForkPolicy.ALLOW_FORKS)
                .send();

        final BitbucketUpdateRepositoryPayload payload = sent();
        assertSoftly(softly -> {
            softly.assertThat(payload.name()).isEqualTo("My repo");
            softly.assertThat(payload.description()).isEmpty();
            softly.assertThat(payload.isPrivate()).isFalse();
            softly.assertThat(payload.language()).isEqualTo("java");
            softly.assertThat(payload.forkPolicy()).isEqualTo(BitbucketRepositoryForkPolicy.ALLOW_FORKS);
            softly.assertThat(payload.mainbranch()).isNull();
        });
    }

    @Test
    void send_shouldReturnTheUpdatedRepository_whenBitbucketAnswers() throws IOException {
        final BitbucketRepository updated = mock(BitbucketRepository.class);
        when(updated.uuid()).thenReturn("{r-1}");
        when(bitbucket
                        .repositories()
                        .updateRepository(eq(WORKSPACE), eq(SLUG), any(BitbucketUpdateRepositoryPayload.class)))
                .thenReturn(updated);

        final Repository result = repository.update().name("New name").send();

        assertSoftly(softly -> {
            softly.assertThat(result.response()).isSameAs(updated);
            softly.assertThat(result.id()).isEqualTo("{r-1}");
            softly.assertThat(repository.id()).isEqualTo(SLUG);
        });
    }

    @Test
    void send_shouldReturnTheRepositoryTheAnswerNames_whenItHasAnotherFullName() throws IOException {
        final BitbucketRepository updated = mock(BitbucketRepository.class);
        when(updated.fullName()).thenReturn("other/new-name");
        when(bitbucket
                        .repositories()
                        .updateRepository(eq(WORKSPACE), eq(SLUG), any(BitbucketUpdateRepositoryPayload.class)))
                .thenReturn(updated);

        final Repository result = repository.update().name("New name").send();

        assertSoftly(softly -> {
            softly.assertThat(result.workspace().slug()).isEqualTo("other");
            softly.assertThat(result.id()).isEqualTo("new-name");
            softly.assertThat(repository.id()).isEqualTo(SLUG);
        });
    }

    @Test
    void setters_shouldThrow_whenTheValueIsMissing() {
        final RepositoryUpdate sut = repository.update();

        final Throwable name = catchThrowable(() -> sut.name(" "));
        final Throwable description = catchThrowable(() -> sut.description(null));
        final Throwable language = catchThrowable(() -> sut.language(null));
        final Throwable forkPolicy = catchThrowable(() -> sut.forkPolicy(null));
        final Throwable project = catchThrowable(() -> sut.project(" "));
        final Throwable defaultBranch = catchThrowable(() -> sut.defaultBranch(" "));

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
            softly.assertThat(defaultBranch)
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("defaultBranch");
        });
    }

    private BitbucketUpdateRepositoryPayload sent() throws IOException {
        final ArgumentCaptor<BitbucketUpdateRepositoryPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateRepositoryPayload.class);
        verify(bitbucket.repositories()).updateRepository(eq(WORKSPACE), eq(SLUG), payload.capture());
        return payload.getValue();
    }
}
