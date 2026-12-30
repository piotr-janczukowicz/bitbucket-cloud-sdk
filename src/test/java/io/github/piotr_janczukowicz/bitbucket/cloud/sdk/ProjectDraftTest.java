package io.github.piotr_janczukowicz.bitbucket.cloud.sdk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProject;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketProjectBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketCreateProjectPayload;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class ProjectDraftTest {

    private static final String SLUG = "my-workspace";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Workspace workspace = BitbucketSdk.of(bitbucket).workspace(SLUG);

    @BeforeEach
    void answerWithTheObject() throws IOException {
        when(bitbucket.projects().createProject(eq(SLUG), any()))
                .thenReturn(BitbucketProjectBuilder.builder().key("PRJ").build());
    }

    @Test
    void send_shouldSendTheKeyAndName_whenNothingElseWasSet() throws IOException {
        workspace.newProject("PRJ", "My project").send();

        final BitbucketCreateProjectPayload payload = sent();
        assertSoftly(softly -> {
            softly.assertThat(payload.key()).isEqualTo("PRJ");
            softly.assertThat(payload.name()).isEqualTo("My project");
            softly.assertThat(payload.description()).isNull();
            softly.assertThat(payload.isPrivate()).isNull();
        });
    }

    @Test
    void send_shouldSendTheOptionalFields_whenTheyAreSet() throws IOException {
        workspace
                .newProject("PRJ", "My project")
                .description("About")
                .isPrivate(true)
                .send();

        final BitbucketCreateProjectPayload payload = sent();
        assertSoftly(softly -> {
            softly.assertThat(payload.description()).isEqualTo("About");
            softly.assertThat(payload.isPrivate()).isTrue();
        });
    }

    @Test
    void send_shouldReturnTheCreatedProject_whenBitbucketAnswers() throws IOException {
        final BitbucketProject created = mock(BitbucketProject.class);
        when(created.key()).thenReturn("PRJ2");
        when(bitbucket.projects().createProject(eq(SLUG), any())).thenReturn(created);

        final Project project = workspace.newProject("PRJ", "My project").send();

        assertSoftly(softly -> {
            softly.assertThat(project.response()).isSameAs(created);
            softly.assertThat(project.key()).isEqualTo("PRJ2");
            softly.assertThat(project.workspace()).isSameAs(workspace);
        });
    }

    @Test
    void description_shouldThrowNullPointerException_whenTheDescriptionIsNull() {
        final ProjectDraft sut = workspace.newProject("PRJ", "My project");

        final Throwable thrown = catchThrowable(() -> sut.description(null));

        assertThat(thrown).isInstanceOf(NullPointerException.class).hasMessageContaining("description");
    }

    private BitbucketCreateProjectPayload sent() throws IOException {
        final ArgumentCaptor<BitbucketCreateProjectPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateProjectPayload.class);
        verify(bitbucket.projects()).createProject(eq(SLUG), payload.capture());
        return payload.getValue();
    }
}
