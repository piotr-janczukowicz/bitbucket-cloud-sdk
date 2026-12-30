package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.HASH;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.SLUG;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.WORKSPACE;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.account;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.author;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.commit;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.repository;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.code.CodeFixtures.tag;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketTag;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketTagBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketCreateTagPayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketListTagsFilter;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.refs.BitbucketListTagsFilterBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

@UnitTest
class TagTest {

    private final Bitbucket bitbucket = mock(Bitbucket.class, RETURNS_DEEP_STUBS);
    private final Repository repository = repository(bitbucket);

    @Test
    void constructor_shouldThrowIllegalArgumentException_whenTheResponseHasNoName() {
        final BitbucketTag nameless = tag(null);
        final BitbucketTag blank = tag(" ");

        final Throwable missing = catchThrowable(() -> new Tag(repository, nameless));
        final Throwable empty = catchThrowable(() -> new Tag(repository, blank));

        assertSoftly(softly -> {
            softly.assertThat(missing).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(empty).isInstanceOf(IllegalArgumentException.class);
        });
    }

    @Test
    void accessors_shouldReadTheResponse_whenItHasEveryField() {
        final Instant date = Instant.parse("2016-05-01T18:52:25Z");
        final BitbucketTag response = BitbucketTagBuilder.builder()
                .name("v1")
                .target(commit(HASH))
                .message("Release")
                .date(date)
                .tagger(author("Ada <ada@example.com>", account("{u-1}")))
                .build();

        final Tag sut = new Tag(repository, response);

        assertSoftly(softly -> {
            softly.assertThat(sut.name()).isEqualTo("v1");
            softly.assertThat(sut.repository()).isSameAs(repository);
            softly.assertThat(sut.response()).isSameAs(response);
            softly.assertThat(sut.commit().map(Commit::sha)).contains(HASH);
            softly.assertThat(sut.message()).contains("Release");
            softly.assertThat(sut.date()).contains(date);
            softly.assertThat(sut.tagger().map(User::id)).contains("{u-1}");
        });
    }

    @Test
    void accessors_shouldBeEmpty_whenTheResponseHasOnlyTheName() {
        final Tag sut = new Tag(repository, tag("v1"));

        assertSoftly(softly -> {
            softly.assertThat(sut.commit()).isEmpty();
            softly.assertThat(sut.message()).isEmpty();
            softly.assertThat(sut.date()).isEmpty();
            softly.assertThat(sut.tagger()).isEmpty();
        });
    }

    @Test
    void refresh_shouldLoadTheTagByName_whenCalled() throws IOException {
        final BitbucketTag fresh = tag("v1");
        when(bitbucket.refs().getTag(WORKSPACE, SLUG, "v1")).thenReturn(Optional.of(fresh));

        final Tag result = new Tag(repository, tag("v1")).refresh();

        assertThat(result.response()).isSameAs(fresh);
    }

    @Test
    void refresh_shouldThrowIllegalStateException_whenTheTagIsGone() throws IOException {
        when(bitbucket.refs().getTag(WORKSPACE, SLUG, "v1")).thenReturn(Optional.empty());
        final Tag sut = new Tag(repository, tag("v1"));

        final Throwable thrown = catchThrowable(sut::refresh);

        assertThat(thrown).isInstanceOf(IllegalStateException.class).hasMessage("Tag v1 is gone");
    }

    @Test
    void delete_shouldDeleteTheTagByName_whenCalled() throws IOException {
        final Tag sut = new Tag(repository, tag("v1"));

        sut.delete();

        verify(bitbucket.refs()).deleteTag(WORKSPACE, SLUG, "v1");
    }

    @Test
    void tags_shouldLeaveOutAnEntryWithoutAName_whenListed() throws IOException {
        when(bitbucket.refs().listTags(WORKSPACE, SLUG).stream()).thenReturn(Stream.of(tag(null), tag(" "), tag("v1")));

        final List<String> names = repository.tags().map(Tag::name).toList();

        assertThat(names).containsExactly("v1");
    }

    @Test
    void tags_shouldSendTheFilter_whenOneIsGiven() throws IOException {
        final BitbucketListTagsFilter filter =
                BitbucketListTagsFilterBuilder.builder().q("name ~ \"v\"").build();
        when(bitbucket.refs().listTags(WORKSPACE, SLUG, filter).stream()).thenReturn(Stream.of(tag("v1")));

        final List<String> names = repository.tags(filter).map(Tag::name).toList();

        assertThat(names).containsExactly("v1");
    }

    @Test
    void tag_shouldReturnTheTag_whenBitbucketHasIt() throws IOException {
        when(bitbucket.refs().getTag(WORKSPACE, SLUG, "v1")).thenReturn(Optional.of(tag("v1")));

        final Optional<Tag> result = repository.tag("v1");

        assertThat(result.map(Tag::name)).contains("v1");
    }

    @Test
    void createTag_shouldSendNoMessage_whenNoneIsGiven() throws IOException {
        final ArgumentCaptor<BitbucketCreateTagPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateTagPayload.class);
        final BitbucketTag created = tag("v1");
        when(bitbucket.refs().createTag(any(), any(), payload.capture())).thenReturn(created);

        final Tag result = repository.createTag("v1", HASH);

        assertSoftly(softly -> {
            softly.assertThat(result.response()).isSameAs(created);
            softly.assertThat(payload.getValue().name()).isEqualTo("v1");
            softly.assertThat(payload.getValue().target()).isEqualTo(commit(HASH));
            softly.assertThat(payload.getValue().message()).isNull();
        });
    }

    @Test
    void createTag_shouldSendTheMessage_whenOneIsGiven() throws IOException {
        final ArgumentCaptor<BitbucketCreateTagPayload> payload =
                ArgumentCaptor.forClass(BitbucketCreateTagPayload.class);
        when(bitbucket.refs().createTag(any(), any(), payload.capture())).thenReturn(tag("v1"));

        repository.createTag("v1", HASH, "Release");

        assertThat(payload.getValue().message()).isEqualTo("Release");
    }

    @Test
    void createTag_shouldThrowIllegalArgumentException_whenTheTargetIsNoCommitHash() {
        final Throwable branch = catchThrowable(() -> repository.createTag("v1", "main"));
        final Throwable tooShort = catchThrowable(() -> repository.createTag("v1", "abc123"));

        assertSoftly(softly -> {
            softly.assertThat(branch).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(tooShort).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket);
    }

    @Test
    void createTag_shouldThrowBeforeAnyRequest_whenAnArgumentIsMissing() {
        final Throwable name = catchThrowable(() -> repository.createTag(" ", HASH));
        final Throwable target = catchThrowable(() -> repository.createTag("v1", " "));
        final Throwable message = catchThrowable(() -> repository.createTag("v1", HASH, null));
        final Throwable lookup = catchThrowable(() -> repository.tag(" "));

        assertSoftly(softly -> {
            softly.assertThat(name).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(target).isInstanceOf(IllegalArgumentException.class);
            softly.assertThat(message).isInstanceOf(NullPointerException.class);
            softly.assertThat(lookup).isInstanceOf(IllegalArgumentException.class);
        });
        verifyNoInteractions(bitbucket.refs());
    }
}
