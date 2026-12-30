package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.repository;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestriction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketCreateBranchRestrictionRulePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.json.BitbucketJsonCodecs;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class BranchRestrictionDraftTest {

    private static final String ANSWER =
            "{\"id\":7,\"kind\":\"push\",\"branch_match_kind\":\"glob\",\"pattern\":\"main\"}";
    private static final String GLOB =
            "\"type\":\"branchrestriction\",\"branch_match_kind\":\"glob\",\"pattern\":\"main\"";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void send_shouldMatchByPattern_whenCreatedWithOne() throws IOException {
        answers(ANSWER);

        final BranchRestriction result = repository
                .newBranchRestriction(BitbucketBranchRestrictionKind.FORCE, "main")
                .send();

        assertSoftly(softly -> softly.assertThat(result.id()).isEqualTo(7L));
    }

    @Test
    void send_shouldSendKindAndPattern_whenNothingElseIsSet() throws IOException {
        answers(ANSWER);

        repository
                .newBranchRestriction(BitbucketBranchRestrictionKind.FORCE, "main")
                .send();

        assertThat(sentBody()).isEqualTo(json("{\"kind\":\"force\"," + GLOB + "}"));
    }

    @Test
    void send_shouldMatchByType_whenCreatedWithABranchType() throws IOException {
        answers("{\"id\":7,\"kind\":\"force\",\"branch_match_kind\":\"branching_model\","
                + "\"branch_type\":\"release\",\"pattern\":\"\"}");

        final BranchRestriction result = repository
                .newBranchRestriction(
                        BitbucketBranchRestrictionKind.FORCE, BitbucketBranchRestrictionBranchType.RELEASE)
                .send();

        assertSoftly(softly -> {
            softly.assertThat(result.pattern()).isEmpty();
            softly.assertThat(result.branchType()).contains(BitbucketBranchRestrictionBranchType.RELEASE);
        });
        assertThat(sentBody())
                .isEqualTo(json("{\"type\":\"branchrestriction\",\"kind\":\"force\","
                        + "\"branch_match_kind\":\"branching_model\",\"branch_type\":\"release\",\"pattern\":\"\"}"));
    }

    @ParameterizedTest
    @EnumSource(
            value = BitbucketBranchRestrictionKind.class,
            names = {"PUSH", "RESTRICT_MERGES"})
    void send_shouldSendEmptyLists_whenTheKindNeedsThem(final BitbucketBranchRestrictionKind kind) throws IOException {
        answers(ANSWER);

        repository.newBranchRestriction(kind, "main").send();

        assertThat(sentBody())
                .isEqualTo(json("{\"kind\":\"" + kind.value() + "\"," + GLOB + ",\"users\":[],\"groups\":[]}"));
    }

    @Test
    void send_shouldLeaveOutTheLists_whenTheKindTakesNone() throws IOException {
        answers(ANSWER);

        repository
                .newBranchRestriction(BitbucketBranchRestrictionKind.REQUIRE_APPROVALS_TO_MERGE, "main")
                .value(2)
                .users(List.of())
                .groups(List.of())
                .send();

        assertThat(sentBody()).isEqualTo(json("{\"kind\":\"require_approvals_to_merge\"," + GLOB + ",\"value\":2}"));
    }

    @Test
    void users_shouldBeSentByUuid_whenSet() throws IOException {
        answers(ANSWER);

        repository
                .newBranchRestriction(BitbucketBranchRestrictionKind.PUSH, "main")
                .users(List.of("{u-1}"))
                .groups(List.of("developers"))
                .sourceBranches(List.of("release/*"))
                .send();

        assertThat(sentBody())
                .isEqualTo(json("{\"kind\":\"push\"," + GLOB
                        + ",\"users\":[{\"type\":\"user\",\"uuid\":\"{u-1}\"}],"
                        + "\"groups\":[{\"slug\":\"developers\"}],"
                        + "\"pipelines_source_branches\":[\"release/*\"]}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"557058:1", "{u-1", "u-1}", "{}", "{ }"})
    void users_shouldThrowIllegalArgumentException_whenAnIdIsNoUuid(final String id) {
        final BranchRestrictionDraft sut = repository.newBranchRestriction(BitbucketBranchRestrictionKind.PUSH, "main");

        final Throwable thrown = catchThrowable(() -> sut.users(List.of(id)));

        assertThat(thrown).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void lists_shouldThrowIllegalArgumentException_whenAnElementIsBlank() {
        final BranchRestrictionDraft sut = repository.newBranchRestriction(BitbucketBranchRestrictionKind.PUSH, "main");

        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> sut.groups(List.of(" "))))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.sourceBranches(List.of(""))))
                    .isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void newBranchRestriction_shouldThrowIllegalArgumentException_whenTheKindIsUnrecognized() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(
                            () -> repository.newBranchRestriction(BitbucketBranchRestrictionKind.UNRECOGNIZED, "main")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> repository.newBranchRestriction(
                            BitbucketBranchRestrictionKind.UNRECOGNIZED, BitbucketBranchRestrictionBranchType.RELEASE)))
                    .isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void newBranchRestriction_shouldThrowIllegalArgumentException_whenTheMatchIsNotValid() {
        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(
                            () -> repository.newBranchRestriction(BitbucketBranchRestrictionKind.PUSH, " ")))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> repository.newBranchRestriction(
                            BitbucketBranchRestrictionKind.PUSH, BitbucketBranchRestrictionBranchType.UNRECOGNIZED)))
                    .isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    private void answers(final String body) throws IOException {
        final BitbucketBranchRestriction answer =
                BitbucketJsonCodecs.cloud().decode(body.getBytes(UTF_8), BitbucketBranchRestriction.class);
        when(bitbucket.branchRestrictions().createBranchRestrictionRule(any(), any(), any()))
                .thenReturn(answer);
    }

    private BitbucketCreateBranchRestrictionRulePayload sent() throws IOException {
        final ArgumentCaptor<BitbucketCreateBranchRestrictionRulePayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateBranchRestrictionRulePayload.class);
        verify(bitbucket.branchRestrictions())
                .createBranchRestrictionRule(eq("my-workspace"), eq("my-repo"), payload.capture());
        return payload.getValue();
    }

    private JsonNode sentBody() throws IOException {
        return json(new String(BitbucketJsonCodecs.cloud().encode(sent()), UTF_8));
    }

    private static JsonNode json(final String text) throws JsonProcessingException {
        return new ObjectMapper().readTree(text);
    }
}
