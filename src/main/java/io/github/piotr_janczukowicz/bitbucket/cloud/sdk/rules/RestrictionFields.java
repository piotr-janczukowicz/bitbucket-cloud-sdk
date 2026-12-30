package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.rules;

import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNonNull;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlank;
import static io.github.piotr_janczukowicz.util.ValidationUtils.requireNotBlankElements;

import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestriction;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchMatchKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionBranchType;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketBranchRestrictionKind;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketCreateBranchRestrictionRulePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketCreateBranchRestrictionRulePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketUpdateBranchRestrictionRulePayload;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchrestrictions.BitbucketUpdateBranchRestrictionRulePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccount;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroup;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroupBuilder;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The fields of a request that creates or changes a branch restriction. A restriction of a branch type is sent with an
 * empty pattern, as Bitbucket answers it.
 */
final class RestrictionFields {

    private static final String TYPE = "branchrestriction";
    private static final String USER = "user";

    private @Nullable BitbucketBranchRestrictionKind kind;
    private @Nullable BitbucketBranchRestrictionBranchMatchKind match;
    private @Nullable BitbucketBranchRestrictionBranchType branchType;
    private @Nullable String pattern;
    private @Nullable Integer value;
    private @Nullable List<BitbucketAccount> users;
    private @Nullable List<BitbucketGroup> groups;
    private @Nullable List<String> sourceBranches;

    private RestrictionFields() {
        // Every field starts unset.
    }

    static RestrictionFields empty() {
        return new RestrictionFields();
    }

    void kind(final BitbucketBranchRestrictionKind kind) {
        if (requireNonNull(kind, "kind") == BitbucketBranchRestrictionKind.UNRECOGNIZED) {
            throw new IllegalArgumentException("kind must not be UNRECOGNIZED");
        }
        this.kind = kind;
    }

    void pattern(final String pattern) {
        this.pattern = requireNotBlank(pattern, "pattern");
        this.match = BitbucketBranchRestrictionBranchMatchKind.GLOB;
    }

    void branchType(final BitbucketBranchRestrictionBranchType branchType) {
        if (requireNonNull(branchType, "branchType") == BitbucketBranchRestrictionBranchType.UNRECOGNIZED) {
            throw new IllegalArgumentException("branchType must not be UNRECOGNIZED");
        }
        this.branchType = branchType;
        this.match = BitbucketBranchRestrictionBranchMatchKind.BRANCHING_MODEL;
        this.pattern = "";
    }

    void value(final int value) {
        this.value = value;
    }

    void users(final Collection<String> userIds) {
        final List<String> ids = List.copyOf(requireNotBlankElements(userIds, "userIds"));
        if (!ids.stream().allMatch(RestrictionFields::isUuid)) {
            throw new IllegalArgumentException("userIds must be UUIDs in curly braces, not account ids");
        }
        this.users = ids.stream().map(id -> user(USER, id)).toList();
    }

    void groups(final Collection<String> groupSlugs) {
        this.groups = requireNotBlankElements(groupSlugs, "groupSlugs").stream()
                .map(RestrictionFields::group)
                .toList();
    }

    void sourceBranches(final Collection<String> patterns) {
        this.sourceBranches = List.copyOf(requireNotBlankElements(patterns, "sourceBranches"));
    }

    /**
     * Returns these fields completed with what a restriction holds for every field that is not set here. These fields
     * are not changed.
     *
     * @param held the restriction as Bitbucket returned it
     * @return the complete fields
     * @throws IllegalStateException if a held value that has to be sent cannot be
     */
    RestrictionFields over(final BitbucketBranchRestriction held) {
        if (held.kind() == BitbucketBranchRestrictionKind.UNRECOGNIZED) {
            throw new IllegalStateException("The client does not know the kind of the restriction");
        }
        final RestrictionFields fields = empty();
        fields.kind = held.kind();
        if (match == null) {
            fields.match(held);
        } else {
            fields.match = match;
            fields.pattern = pattern;
            fields.branchType = branchType;
        }
        fields.value = value == null ? held.value() : value;
        fields.users = users == null ? fields.listed(fields.heldUsers(held.users())) : users;
        fields.groups = groups == null ? fields.listed(fields.heldGroups(held.groups())) : groups;
        final List<String> sources = held.pipelinesSourceBranches();
        fields.sourceBranches =
                sourceBranches == null && sources != null && !sources.isEmpty() ? sources : sourceBranches;
        return fields;
    }

    BitbucketCreateBranchRestrictionRulePayload createPayload() {
        return BitbucketCreateBranchRestrictionRulePayloadBuilder.builder()
                .type(TYPE)
                .kind(kind)
                .branchMatchKind(match)
                .branchType(sentBranchType())
                .pattern(pattern)
                .pipelinesSourceBranches(sourceBranches)
                .value(value)
                .users(listed(users))
                .groups(listed(groups))
                .build();
    }

    BitbucketUpdateBranchRestrictionRulePayload updatePayload() {
        return BitbucketUpdateBranchRestrictionRulePayloadBuilder.builder()
                .type(TYPE)
                .kind(kind)
                .branchMatchKind(match)
                .branchType(sentBranchType())
                .pattern(pattern)
                .pipelinesSourceBranches(sourceBranches)
                .value(value)
                .users(users)
                .groups(groups)
                .build();
    }

    // A branch type left over from before a pattern was set is not sent.
    private @Nullable BitbucketBranchRestrictionBranchType sentBranchType() {
        return match == BitbucketBranchRestrictionBranchMatchKind.BRANCHING_MODEL ? branchType : null;
    }

    private boolean restrictsWhoActs() {
        return kind == BitbucketBranchRestrictionKind.PUSH || kind == BitbucketBranchRestrictionKind.RESTRICT_MERGES;
    }

    // For the kinds that restrict who may act, an empty list means nobody, so it is sent. The other kinds take no list.
    private <T> @Nullable List<T> listed(final @Nullable List<T> entries) {
        if (restrictsWhoActs()) {
            return entries == null ? List.of() : entries;
        }
        return entries == null || entries.isEmpty() ? null : entries;
    }

    private void match(final BitbucketBranchRestriction held) {
        switch (held.branchMatchKind()) {
            case GLOB -> {
                match = BitbucketBranchRestrictionBranchMatchKind.GLOB;
                pattern = held.pattern();
            }
            case BRANCHING_MODEL -> branchType(heldBranchType(held.branchType()));
            default ->
                throw new IllegalStateException(
                        "The client does not know how the restriction matches branches; set pattern(...) or "
                                + "branchType(...)");
        }
    }

    private static BitbucketBranchRestrictionBranchType heldBranchType(
            final @Nullable BitbucketBranchRestrictionBranchType type) {
        if (type == null || type == BitbucketBranchRestrictionBranchType.UNRECOGNIZED) {
            throw new IllegalStateException(
                    "The restriction has no branch type the client knows; set pattern(...) or branchType(...)");
        }
        return type;
    }

    // A list that the answer did not carry is unknown, and sending it as empty would take away who may act.
    private void requireUnrestricted(final String setter) {
        if (restrictsWhoActs()) {
            throw new IllegalStateException(
                    "The restriction does not say who may act; set them with " + setter + "(...)");
        }
    }

    private List<BitbucketAccount> heldUsers(final @Nullable List<BitbucketAccount> held) {
        if (held == null) {
            requireUnrestricted("users");
            return List.of();
        }
        return held.stream()
                .map(entry -> {
                    final String uuid = entry.uuid();
                    if (uuid == null || !isUuid(uuid)) {
                        throw new IllegalStateException(
                                "A user of the restriction has no UUID; set the users with users(...)");
                    }
                    final String type = entry.type();
                    return user(type == null || type.isBlank() ? USER : type, uuid);
                })
                .toList();
    }

    private List<BitbucketGroup> heldGroups(final @Nullable List<BitbucketGroup> held) {
        if (held == null) {
            requireUnrestricted("groups");
            return List.of();
        }
        return held.stream()
                .map(entry -> {
                    final String slug = entry.slug();
                    if (slug == null || slug.isBlank()) {
                        throw new IllegalStateException(
                                "A group of the restriction has no slug; set the groups with groups(...)");
                    }
                    return group(slug);
                })
                .toList();
    }

    private static boolean isUuid(final String id) {
        return id.startsWith("{")
                && id.endsWith("}")
                && !id.substring(1, id.length() - 1).isBlank();
    }

    private static BitbucketAccount user(final String type, final String uuid) {
        return BitbucketAccountBuilder.builder().type(type).uuid(uuid).build();
    }

    private static BitbucketGroup group(final String slug) {
        return BitbucketGroupBuilder.builder().slug(slug).build();
    }
}
