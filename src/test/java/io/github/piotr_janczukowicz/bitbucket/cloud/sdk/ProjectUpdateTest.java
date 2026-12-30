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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProjectBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateProjectPayload;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class ProjectUpdateTest {

    private static final String SLUG = "my-workspace";
    private static final String KEY = "PRJ";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Project project = BitbucketSdk.of(bitbucket).workspace(SLUG).project(KEY);

    @BeforeEach
    void answerWithTheObject() throws IOException {
        when(bitbucket.projects().updateProject(eq(SLUG), eq(KEY), any()))
                .thenReturn(BitbucketProjectBuilder.builder().key(KEY).build());
        clearInvocations(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingWasSet() {
        final ProjectUpdate sut = project.update();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("There is nothing to update");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendOnlyTheFieldsSet_whenDescriptionIsSet() throws IOException {
        project.update().description("").send();

        final BitbucketUpdateProjectPayload payload = sent();
        assertSoftly(softly -> {
            softly.assertThat(payload.description()).isEmpty();
            softly.assertThat(payload.name()).isNull();
            softly.assertThat(payload.key()).isNull();
            softly.assertThat(payload.isPrivate()).isNull();
        });
    }

    @Test
    void send_shouldSendEveryField_whenAllAreSet() throws IOException {
        project.update()
                .name("New name")
                .key("NEW")
                .description("About")
                .isPrivate(false)
                .send();

        final BitbucketUpdateProjectPayload payload = sent();
        assertSoftly(softly -> {
            softly.assertThat(payload.name()).isEqualTo("New name");
            softly.assertThat(payload.key()).isEqualTo("NEW");
            softly.assertThat(payload.description()).isEqualTo("About");
            softly.assertThat(payload.isPrivate()).isFalse();
        });
    }

    @Test
    void send_shouldReturnTheProjectUnderItsNewKey_whenTheKeyChanged() throws IOException {
        final BitbucketProject updated = mock(BitbucketProject.class);
        when(updated.key()).thenReturn("NEW");
        when(bitbucket.projects().updateProject(eq(SLUG), eq(KEY), any())).thenReturn(updated);

        final Project result = project.update().key("NEW").send();

        assertSoftly(softly -> {
            softly.assertThat(result.key()).isEqualTo("NEW");
            softly.assertThat(result.response()).isSameAs(updated);
            softly.assertThat(project.key()).isEqualTo(KEY);
        });
    }

    @Test
    void name_shouldThrowIllegalArgumentException_whenTheNameIsBlank() {
        final ProjectUpdate sut = project.update();

        final Throwable thrown = catchThrowable(() -> sut.name(" "));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class).hasMessageContaining("name");
    }

    @Test
    void key_shouldThrowNullPointerException_whenTheKeyIsNull() {
        final ProjectUpdate sut = project.update();

        final Throwable thrown = catchThrowable(() -> sut.key(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("key");
    }

    @Test
    void description_shouldThrowNullPointerException_whenTheDescriptionIsNull() {
        final ProjectUpdate sut = project.update();

        final Throwable thrown = catchThrowable(() -> sut.description(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("description");
    }

    private BitbucketUpdateProjectPayload sent() throws IOException {
        final ArgumentCaptor<BitbucketUpdateProjectPayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateProjectPayload.class);
        verify(bitbucket.projects()).updateProject(eq(SLUG), eq(KEY), payload.capture());
        return payload.getValue();
    }
}
