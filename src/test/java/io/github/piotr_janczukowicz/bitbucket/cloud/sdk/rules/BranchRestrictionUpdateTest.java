package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.group;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.restriction;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules.RulesFixtures.user;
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
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchMatchKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketUpdateBranchRestrictionRulePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroupBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.json.BitbucketJsonCodecs;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

@UnitTest
class BranchRestrictionUpdateTest {

    private static final String ANSWER =
            "{\"id\":7,\"kind\":\"push\",\"branch_match_kind\":\"glob\",\"pattern\":\"main\"}";
    private static final String HEAD = "\"type\":\"branchrestriction\",\"kind\":\"push\",";

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void send_shouldReturnTheRestriction_whenBitbucketAnswers() throws IOException {
        final String answer = "{\"id\":7,\"kind\":\"push\",\"branch_match_kind\":\"glob\",\"pattern\":\"dev\"}";
        answers(answer);

        final BranchRestriction result =
                sut(restriction(7L).build()).update().value(1).send();

        assertSoftly(softly -> {
            softly.assertThat(result.id()).isEqualTo(7L);
            softly.assertThat(result.pattern()).contains("dev");
        });
    }

    @Test
    void send_shouldSendTheHeldFieldsWithTheChange_whenOneFieldIsSet() throws IOException {
        answers(ANSWER);
        final BitbucketBranchRestriction held = restriction(7L)
                .value(1)
                .users(List.of(BitbucketAccountBuilder.builder()
                        .uuid("{u-1}")
                        .accountId("557058:1")
                        .displayName("Ann")
                        .build()))
                .groups(List.of(BitbucketGroupBuilder.builder()
                        .slug("developers")
                        .name("Developers")
                        .fullSlug("my-workspace:developers")
                        .build()))
                .pipelinesSourceBranches(List.of("release/*"))
                .build();

        sut(held).update().pattern("release").send();
        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"glob\",\"pattern\":\"release\",\"value\":1,"
                        + "\"users\":[{\"type\":\"user\",\"uuid\":\"{u-1}\"}],"
                        + "\"groups\":[{\"slug\":\"developers\"}],"
                        + "\"pipelines_source_branches\":[\"release/*\"]}"));
    }

    @Test
    void send_shouldSendWhatWasSet_whenEveryFieldIsReplaced() throws IOException {
        answers(ANSWER);
        final BitbucketBranchRestriction held = restriction(7L)
                .value(1)
                .users(List.of(user(null)))
                .groups(List.of(group(null)))
                .pipelinesSourceBranches(List.of("release/*"))
                .build();

        sut(held)
                .update()
                .value(3)
                .users(List.of("{u-2}"))
                .groups(List.of("admins"))
                .sourceBranches(List.of())
                .send();

        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"glob\",\"pattern\":\"main\",\"value\":3,"
                        + "\"users\":[{\"type\":\"user\",\"uuid\":\"{u-2}\"}],"
                        + "\"groups\":[{\"slug\":\"admins\"}],\"pipelines_source_branches\":[]}"));
    }

    @Test
    void send_shouldSendEmptyLists_whenAHeldPushRestrictionHasNone() throws IOException {
        answers(ANSWER);

        sut(restriction(7L).build()).update().value(1).send();

        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"glob\",\"pattern\":\"main\",\"value\":1,"
                        + "\"users\":[],\"groups\":[]}"));
    }

    @Test
    void send_shouldLeaveOutTheLists_whenTheHeldKindTakesNoneAndTheyAreEmpty() throws IOException {
        answers(ANSWER);
        final BitbucketBranchRestriction held = restriction(7L)
                .kind(BitbucketBranchRestrictionKind.FORCE)
                .users(List.of())
                .groups(List.of())
                .pipelinesSourceBranches(List.of())
                .build();

        sut(held).update().pattern("release").send();

        assertThat(sentBody())
                .isEqualTo(json("{\"type\":\"branchrestriction\",\"kind\":\"force\","
                        + "\"branch_match_kind\":\"glob\",\"pattern\":\"release\"}"));
    }

    @Test
    void send_shouldSendAnEmptyList_whenItIsSetForAKindThatTakesNone() throws IOException {
        answers(ANSWER);
        final BitbucketBranchRestriction held = restriction(7L)
                .kind(BitbucketBranchRestrictionKind.REQUIRE_REVIEW_GROUP_APPROVALS_TO_MERGE)
                .build();

        sut(held).update().groups(List.of()).send();

        assertThat(sentBody())
                .isEqualTo(json("{\"type\":\"branchrestriction\","
                        + "\"kind\":\"require_review_group_approvals_to_merge\","
                        + "\"branch_match_kind\":\"glob\",\"pattern\":\"main\",\"groups\":[]}"));
    }

    @Test
    void send_shouldLeaveOutTheLists_whenTheHeldKindTakesNoneAndTheAnswerCarriedNone() throws IOException {
        answers(ANSWER);
        final BitbucketBranchRestriction held = restriction(7L)
                .kind(BitbucketBranchRestrictionKind.FORCE)
                .users(null)
                .groups(null)
                .build();

        sut(held).update().pattern("release").send();

        assertThat(sentBody())
                .isEqualTo(json("{\"type\":\"branchrestriction\",\"kind\":\"force\","
                        + "\"branch_match_kind\":\"glob\",\"pattern\":\"release\"}"));
    }

    @ParameterizedTest
    @EnumSource(
            value = BitbucketBranchRestrictionKind.class,
            names = {"PUSH", "RESTRICT_MERGES"})
    void send_shouldThrowIllegalStateException_whenAListThatSaysWhoMayActIsNotCarried(
            final BitbucketBranchRestrictionKind kind) {
        final BranchRestrictionUpdate noUsers =
                sut(restriction(7L).kind(kind).users(null).build()).update().value(1);
        final BranchRestrictionUpdate noGroups =
                sut(restriction(7L).kind(kind).groups(null).build()).update().value(1);

        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(noUsers::send))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("users(...)");
            softly.assertThat(catchThrowable(noGroups::send))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("groups(...)");
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldSendWhatWasSet_whenTheAnswerCarriedNoLists() throws IOException {
        answers(ANSWER);

        sut(restriction(7L).users(null).groups(null).build())
                .update()
                .users(List.of("{u-1}"))
                .groups(List.of())
                .send();

        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"glob\",\"pattern\":\"main\","
                        + "\"users\":[{\"type\":\"user\",\"uuid\":\"{u-1}\"}],\"groups\":[]}"));
    }

    @Test
    void send_shouldKeepTheTypeOfAHeldUser_whenItHasOne() throws IOException {
        answers(ANSWER);
        final BitbucketBranchRestriction held = restriction(7L)
                .users(List.of(BitbucketAccountBuilder.builder()
                        .type("team")
                        .uuid("{t-1}")
                        .build()))
                .build();

        sut(held).update().value(1).send();

        assertThat(sentBody().get("users")).isEqualTo(json("[{\"type\":\"team\",\"uuid\":\"{t-1}\"}]"));
    }

    @Test
    void branchType_shouldSwitchTheMatch_whenThePatternWasUsed() throws IOException {
        answers(ANSWER);

        sut(restriction(7L).build())
                .update()
                .branchType(BitbucketBranchRestrictionBranchType.HOTFIX)
                .send();

        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"branching_model\","
                        + "\"branch_type\":\"hotfix\",\"pattern\":\"\",\"users\":[],\"groups\":[]}"));
    }

    @Test
    void pattern_shouldSwitchTheMatch_whenABranchTypeWasUsed() throws IOException {
        answers(ANSWER);

        sut(byType(BitbucketBranchRestrictionBranchType.RELEASE))
                .update()
                .pattern("main")
                .send();

        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"glob\",\"pattern\":\"main\","
                        + "\"users\":[],\"groups\":[]}"));
    }

    @Test
    void send_shouldKeepTheHeldBranchType_whenAnotherFieldIsSet() throws IOException {
        answers(ANSWER);

        sut(byType(BitbucketBranchRestrictionBranchType.RELEASE))
                .update()
                .value(1)
                .send();

        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"branching_model\","
                        + "\"branch_type\":\"release\",\"pattern\":\"\",\"value\":1,\"users\":[],\"groups\":[]}"));
    }

    @Test
    void pattern_shouldReplaceTheBranchType_whenBothAreSet() throws IOException {
        answers(ANSWER);

        sut(restriction(7L).build())
                .update()
                .branchType(BitbucketBranchRestrictionBranchType.RELEASE)
                .pattern("dev")
                .send();

        assertThat(sentBody())
                .isEqualTo(json("{" + HEAD + "\"branch_match_kind\":\"glob\",\"pattern\":\"dev\","
                        + "\"users\":[],\"groups\":[]}"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" ", "557058:1", "{}", "{ }"})
    void send_shouldThrowIllegalStateException_whenAHeldUserHasNoUuid(final String uuid) {
        final BranchRestrictionUpdate sut =
                sut(restriction(7L).users(List.of(user(uuid))).build()).update().value(1);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("users(...)");
        verifyNoInteractions(bitbucket);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", " "})
    void send_shouldThrowIllegalStateException_whenAHeldGroupHasNoSlug(final String slug) {
        final BranchRestrictionUpdate sut = sut(restriction(7L)
                        .groups(List.of(group(slug)))
                        .build())
                .update()
                .value(1);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessageContaining("groups(...)");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenTheHeldKindIsUnrecognized() {
        final BranchRestrictionUpdate sut = sut(restriction(7L)
                        .kind(BitbucketBranchRestrictionKind.UNRECOGNIZED)
                        .build())
                .update()
                .value(1);

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenTheHeldMatchCannotBeSent() {
        final BranchRestrictionUpdate unknownMatch = sut(restriction(7L)
                        .branchMatchKind(BitbucketBranchRestrictionBranchMatchKind.UNRECOGNIZED)
                        .build())
                .update()
                .value(1);
        final BranchRestrictionUpdate noType = sut(byType(null)).update().value(1);
        final BranchRestrictionUpdate unknownType = sut(byType(BitbucketBranchRestrictionBranchType.UNRECOGNIZED))
                .update()
                .value(1);

        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(unknownMatch::send)).isInstanceOf(IllegalStateException.class);
            softly.assertThat(catchThrowable(noType::send)).isInstanceOf(IllegalStateException.class);
            softly.assertThat(catchThrowable(unknownType::send)).isInstanceOf(IllegalStateException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void send_shouldThrowIllegalStateException_whenNothingIsSet() {
        final BranchRestrictionUpdate sut = sut(restriction(7L).build()).update();

        final Throwable thrown = catchThrowable(sut::send);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("There is nothing to update");
        verifyNoInteractions(bitbucket);
    }

    @Test
    void arguments_shouldBeRefused_whenNotValid() {
        final BranchRestrictionUpdate sut = sut(restriction(7L).build()).update();

        assertSoftly(softly -> {
            softly.assertThat(catchThrowable(() -> sut.pattern(" "))).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.branchType(BitbucketBranchRestrictionBranchType.UNRECOGNIZED)))
                    .isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(catchThrowable(() -> sut.users(List.of("557058:1"))))
                    .isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    private BranchRestriction sut(final BitbucketBranchRestriction held) {
        return new BranchRestriction(repository, held);
    }

    private static BitbucketBranchRestriction byType(final BitbucketBranchRestrictionBranchType type) {
        return restriction(7L)
                .branchMatchKind(BitbucketBranchRestrictionBranchMatchKind.BRANCHING_MODEL)
                .branchType(type)
                .pattern("")
                .build();
    }

    private void answers(final String body) throws IOException {
        final BitbucketBranchRestriction answer =
                BitbucketJsonCodecs.cloud().decode(body.getBytes(UTF_8), BitbucketBranchRestriction.class);
        when(bitbucket.branchRestrictions().updateBranchRestrictionRule(any(), any(), any(), any()))
                .thenReturn(answer);
    }

    private BitbucketUpdateBranchRestrictionRulePayload sent() throws IOException {
        final ArgumentCaptor<BitbucketUpdateBranchRestrictionRulePayload> payload =
                ArgumentCaptor.forClass(BitbucketUpdateBranchRestrictionRulePayload.class);
        verify(bitbucket.branchRestrictions())
                .updateBranchRestrictionRule(eq("my-workspace"), eq("my-repo"), eq("7"), payload.capture());
        return payload.getValue();
    }

    private JsonNode sentBody() throws IOException {
        return json(new String(BitbucketJsonCodecs.cloud().encode(sent()), UTF_8));
    }

    private static JsonNode json(final String text) throws JsonProcessingException {
        return new ObjectMapper().readTree(text);
    }
}
