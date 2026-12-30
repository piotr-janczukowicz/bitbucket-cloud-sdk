package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.architecture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.SoftAssertions.assertSoftly;
import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.Bitbucket;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.branchingmodel.BitbucketBranchingModelSettings;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketDiffStat;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketFileConflict;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroup;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketParticipant;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketPipelineState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketSnippetFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUser;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.deployments.BitbucketDeploymentState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcConfigurationResponse;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketGetOidcKeysResponseKey;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineRunnerOauthClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pipelines.BitbucketPipelineStepState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestActivity;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.pullrequests.BitbucketPullRequestMergeabilityCheck;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.reports.BitbucketReportData;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryInheritanceState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.webhooks.BitbucketHookEvent;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketSearchCodeResponseMatchedFile;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceBase;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.User;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.internal.Internals;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.WildcardType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@UnitTest
class HandleArchitectureTest {

    private static final String SDK = "io.github.piotr_janczukowicz.bitbucket.cloud.sdk";
    private static final String CLIENT = "io.github.piotr_janczukowicz.bitbucket.cloud.api";
    private static final String RESPONSE = "response";
    private static final String INDEX = "/architecture/instance-operations.json";
    private static final String COVERAGE_START = "<!-- unmodelled:start -->";
    private static final String COVERAGE_END = "<!-- unmodelled:end -->";
    private static final Pattern COVERAGE_RECORD = Pattern.compile("^\\|[^|]*\\| `(\\w+)` \\|");
    private static final Map<Class<?>, Class<?>> SUMMARIES =
            Map.of(BitbucketUser.class, User.class, BitbucketWorkspaceBase.class, Workspace.class);

    private static final Map<String, String> VALUES = Map.ofEntries(
            Map.entry(
                    BitbucketBranchingModelSettings.class.getName(),
                    "value: settings of a branching model; no instance path"),
            Map.entry(BitbucketDeploymentState.class.getName(), "value: state of a deployment; no instance path"),
            Map.entry(BitbucketDiffStat.class.getName(), "value: one line of a comparison; no instance path"),
            Map.entry(BitbucketFileConflict.class.getName(), "value: one line of a comparison; no instance path"),
            Map.entry(BitbucketGroup.class.getName(), "value: group a restriction names; no instance path"),
            Map.entry(
                    BitbucketPipelineRunnerOauthClient.class.getName(),
                    "value: credentials of a runner; no instance path"),
            Map.entry(BitbucketPipelineState.class.getName(), "value: state of a run; no instance path"),
            Map.entry(BitbucketPipelineStepState.class.getName(), "value: state of a run; no instance path"),
            Map.entry(BitbucketPullRequestActivity.class.getName(), "value: feed entry; no instance path"),
            Map.entry(
                    BitbucketPullRequestMergeabilityCheck.class.getName(),
                    "value: result of a check; no instance path"),
            Map.entry(BitbucketReportData.class.getName(), "value: one figure of a report; no instance path"),
            Map.entry(BitbucketSnippetFile.class.getName(), "value: file of a snippet; no instance path"),
            Map.entry(
                    BitbucketRepositoryInheritanceState.class.getName(),
                    "value: settings a repository inherits; no instance path"),
            Map.entry(
                    BitbucketSearchCodeResponseMatchedFile.class.getName(),
                    "value: file a code search matched; no instance path"),
            Map.entry(
                    BitbucketGetOidcConfigurationResponse.class.getName(),
                    "value: OpenID Connect configuration; no instance path"),
            Map.entry(
                    BitbucketGetOidcKeysResponseKey.class.getName(),
                    "value: public key of the OpenID Connect tokens; no instance path"),
            Map.entry(
                    BitbucketGetWorkspaceSystemGpgPublicKeyResponseValue.class.getName(),
                    "value: public GPG key of Bitbucket; no instance path"),
            Map.entry(BitbucketHookEvent.class.getName(), "value: event a webhook can name; no instance path"),
            Map.entry(
                    BitbucketParticipant.class.getName(),
                    "relation: a user's part in a pull request; the pull request carries it"));

    private static final Map<String, Unmodelled> UNMODELLED = Map.of();

    private static final Map<String, String> EXCEPTIONS = Map.of();

    private static final Pattern KIND = Pattern.compile("(value|lookup only|relation|singleton|deprecated): .+");

    private static List<Class<?>> sdkClasses;
    private static Map<Class<?>, Class<?>> entities;
    private static Map<String, Set<String>> indexOperations;
    private static Map<String, Set<String>> nonGetOperations;

    @BeforeAll
    static void importClasses() throws IOException {
        indexOperations = readIndex(false);
        nonGetOperations = readIndex(true);
        final JavaClasses production = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(SDK);
        sdkClasses = production.stream()
                .filter(type -> !type.getPackageName().startsWith(SDK + ".internal"))
                .map(JavaClass::reflect)
                .filter(type -> Modifier.isPublic(type.getModifiers()))
                .toList();
        entities = new HashMap<>(SUMMARIES);
        for (final Class<?> type : sdkClasses) {
            responseType(type).ifPresent(response -> {
                entities.putIfAbsent(response, type);
                if (response.isSealed()) {
                    Arrays.stream(response.getPermittedSubclasses())
                            .forEach(permitted -> entities.putIfAbsent(permitted, type));
                }
            });
        }
    }

    @Test
    void publicMethods_shouldNotReturnEntityRecords_whenNotAnException() {
        final List<String> leaks = new ArrayList<>();
        returnedRecords((method, recordType) -> {
            final Class<?> handle = entities.get(recordType);
            if (handle != null && !EXCEPTIONS.containsKey(key(method))) {
                leaks.add(key(method) + "() returns " + recordType.getSimpleName() + "; return "
                        + handle.getSimpleName());
            }
        });

        assertThat(leaks).isEmpty();
    }

    @Test
    void publicMethods_shouldReturnOnlyClassifiedRecords() {
        final Set<String> unclassified = new TreeSet<>();
        returnedRecords((method, recordType) -> {
            if (!entities.containsKey(recordType)
                    && !VALUES.containsKey(recordType.getName())
                    && !UNMODELLED.containsKey(recordType.getName())) {
                unclassified.add("classify " + recordType.getName() + " as an entity, a value or UNMODELLED");
            }
        });

        assertThat(unclassified).isEmpty();
    }

    @Test
    void exceptions_shouldListOnlyMethodsThatReturnEntities() {
        final Set<String> leaking = leakingMethods();

        assertThat(EXCEPTIONS.keySet()).allSatisfy(entry -> assertThat(leaking).contains(entry));
    }

    @Test
    void values_shouldListOnlyReturnedRecords() {
        final Set<String> returned = new TreeSet<>();
        returnedRecords((method, recordType) -> returned.add(recordType.getName()));

        assertThat(VALUES.keySet()).allSatisfy(value -> assertThat(returned).contains(value));
    }

    @Test
    void values_shouldBeInIndex() {
        final List<String> missing = VALUES.keySet().stream()
                .filter(value -> !indexOperations.containsKey(value))
                .sorted()
                .map(value -> value + " is not in the instance-operation index; run "
                        + "`python scripts/javagen_cli.py instance-index write` in bitbucket-cloud-api-internal")
                .toList();

        assertThat(missing).isEmpty();
    }

    @Test
    void values_shouldStateKind() {
        final List<String> unstated = VALUES.entrySet().stream()
                .filter(value -> !KIND.matcher(value.getValue()).matches())
                .map(Map.Entry::getKey)
                .sorted()
                .toList();

        assertThat(unstated).isEmpty();
    }

    @Test
    void values_shouldHaveOnlyOperationsTheirKindAllows() {
        final List<String> hidden = VALUES.entrySet().stream()
                .filter(value ->
                        !operationsBeyondKind(value.getKey(), value.getValue()).isEmpty())
                .map(value -> value.getKey() + " has operations "
                        + operationsBeyondKind(value.getKey(), value.getValue())
                        + "; move it to UNMODELLED or state its kind")
                .sorted()
                .toList();

        assertThat(hidden).isEmpty();
    }

    @Test
    void unmodelled_shouldBeInIndex() {
        final List<String> missing = UNMODELLED.keySet().stream()
                .filter(value -> !indexOperations.containsKey(value))
                .sorted()
                .map(value -> value + " is not in the instance-operation index; run "
                        + "`python scripts/javagen_cli.py instance-index write` in bitbucket-cloud-api-internal")
                .toList();

        assertThat(missing).isEmpty();
    }

    @Test
    void unmodelled_shouldMatchIndexOperations() {
        final List<String> mismatched = UNMODELLED.entrySet().stream()
                .filter(entry -> indexOperations.containsKey(entry.getKey()))
                .filter(entry -> !entry.getValue().operations().equals(indexOperations.get(entry.getKey())))
                .map(entry -> entry.getKey() + " lists "
                        + new TreeSet<>(entry.getValue().operations()) + " but the index has "
                        + indexOperations.get(entry.getKey()))
                .sorted()
                .toList();

        assertThat(mismatched).isEmpty();
    }

    @Test
    void unmodelled_shouldHaveOperations_whenNotSummary() {
        final List<String> empty = UNMODELLED.entrySet().stream()
                .filter(entry -> entry.getValue().summaryOf() == null)
                .filter(entry -> entry.getValue().operations().isEmpty())
                .map(Map.Entry::getKey)
                .sorted()
                .toList();

        assertThat(empty).isEmpty();
    }

    @Test
    void unmodelled_shouldNameSdkClasses_whenSummary() {
        final Set<String> names = sdkClasses.stream().map(Class::getSimpleName).collect(Collectors.toSet());

        final List<String> unknown = UNMODELLED.entrySet().stream()
                .filter(entry -> entry.getValue().summaryOf() != null)
                .filter(entry ->
                        !Arrays.stream(entry.getValue().summaryOf().split(", ")).allMatch(names::contains))
                .map(Map.Entry::getKey)
                .sorted()
                .toList();

        assertThat(unknown).isEmpty();
    }

    @Test
    void unmodelled_shouldNotBeEntities() {
        final Set<String> modelled =
                entities.keySet().stream().map(Class::getName).collect(Collectors.toSet());

        final List<String> stale = UNMODELLED.keySet().stream()
                .filter(modelled::contains)
                .sorted()
                .map(recordType -> "remove " + recordType + " from UNMODELLED")
                .toList();

        assertThat(stale).isEmpty();
    }

    @Test
    void unmodelled_shouldListOnlyReturnedRecords() {
        final Set<String> returned = new TreeSet<>();
        returnedRecords((method, recordType) -> returned.add(recordType.getName()));

        assertThat(UNMODELLED.keySet()).allSatisfy(value -> assertThat(returned).contains(value));
    }

    @Test
    void unmodelled_shouldNotOverlapValues() {
        final Set<String> overlap = new TreeSet<>(UNMODELLED.keySet());
        overlap.retainAll(VALUES.keySet());

        assertThat(overlap).isEmpty();
    }

    @Test
    void coverage_shouldListExactlyUnmodelledRecords() throws IOException {
        final String guide = Files.readString(Path.of("docs", "guide", "coverage.md"));
        final int start = guide.indexOf(COVERAGE_START);
        final int end = guide.indexOf(COVERAGE_END);
        assertThat(start).as("coverage marker %s", COVERAGE_START).isNotNegative();
        assertThat(end).as("coverage marker %s", COVERAGE_END).isNotNegative();
        final String listed = guide.substring(start + COVERAGE_START.length(), end);

        final List<String> records = listed.lines()
                .map(COVERAGE_RECORD::matcher)
                .filter(Matcher::find)
                .map(matcher -> matcher.group(1))
                .toList();

        final List<String> expected = UNMODELLED.keySet().stream()
                .map(name -> name.substring(name.lastIndexOf('.') + 1))
                .toList();
        assertThat(records).containsExactlyInAnyOrderElementsOf(expected);
    }

    @ParameterizedTest
    @MethodSource("handles")
    void handles_shouldThrowIllegalStateException_whenNotLoaded(final Object handle, final Set<String> identity) {
        final List<Method> accessors = loadedOnlyAccessors(handle.getClass(), identity);

        final List<String> notThrowing = accessors.stream()
                .filter(method -> !(invoke(method, handle) instanceof IllegalStateException))
                .map(Method::getName)
                .toList();

        assertSoftly(softly -> {
            softly.assertThat(accessors).isNotEmpty();
            softly.assertThat(Arrays.stream(handle.getClass().getMethods()).map(Method::getName))
                    .contains("find");
            softly.assertThat(notThrowing).isEmpty();
        });
    }

    static Stream<Arguments> handles() {
        final BitbucketSdk sdk = BitbucketSdk.of(mock(Bitbucket.class));
        return Stream.of(
                Arguments.of(
                        Internals.userHandle(sdk, "{user-uuid}", null, null), Set.of("id", "displayName", "nickname")),
                Arguments.of(sdk.workspace("my-workspace"), Set.of("slug")),
                Arguments.of(sdk.workspace("my-workspace").project("PRJ"), Set.of("key")),
                Arguments.of(sdk.repository("my-workspace", "my-repo"), Set.of("id")),
                Arguments.of(
                        Internals.commitHandle(sdk.repository("my-workspace", "my-repo"), "abc123"), Set.of("sha")),
                Arguments.of(
                        Internals.environmentHandle(sdk.repository("my-workspace", "my-repo"), "{e-1}"), Set.of("id")));
    }

    private static Set<String> operationsBeyondKind(final String recordName, final String kind) {
        if (kind.startsWith("relation: ")) {
            return Set.of();
        }
        final Map<String, Set<String>> source = kind.startsWith("lookup only: ") ? nonGetOperations : indexOperations;
        return source.getOrDefault(recordName, Set.of());
    }

    private static Map<String, Set<String>> readIndex(final boolean nonGetOnly) throws IOException {
        final Map<String, Set<String>> operations = new HashMap<>();
        try (InputStream stream = HandleArchitectureTest.class.getResourceAsStream(INDEX)) {
            final JsonNode records = new ObjectMapper().readTree(stream).get("records");
            records.fields().forEachRemaining(entry -> {
                final Set<String> ids = new TreeSet<>();
                final JsonNode listed = entry.getValue().get("operations");
                listed.forEach(operation -> {
                    if (!nonGetOnly || !"GET".equals(operation.get("method").asText())) {
                        ids.add(operation.get("id").asText());
                    }
                });
                operations.put(entry.getKey(), ids);
            });
        }
        return operations;
    }

    private static void returnedRecords(final RecordVisitor visitor) {
        for (final Class<?> type : sdkClasses) {
            for (final Method method : type.getDeclaredMethods()) {
                if (isScanned(method)) {
                    clientRecords(method.getGenericReturnType())
                            .forEach(recordType -> visitor.visit(method, recordType));
                }
            }
        }
    }

    private static Set<String> leakingMethods() {
        final Set<String> leaking = new TreeSet<>();
        returnedRecords((method, recordType) -> {
            if (entities.containsKey(recordType)) {
                leaking.add(key(method));
            }
        });
        return leaking;
    }

    private static boolean isScanned(final Method method) {
        return Modifier.isPublic(method.getModifiers())
                && !method.isSynthetic()
                && !method.isBridge()
                && !(RESPONSE.equals(method.getName()) && method.getParameterCount() == 0);
    }

    private static Stream<Class<?>> clientRecords(final Type type) {
        return switch (type) {
            case final Class<?> plain when plain.isArray() -> clientRecords(plain.getComponentType());
            case final Class<?> plain -> isClientRecord(plain) ? Stream.of(plain) : Stream.empty();
            case final ParameterizedType generic ->
                Stream.concat(
                        clientRecords(generic.getRawType()),
                        Arrays.stream(generic.getActualTypeArguments()).flatMap(HandleArchitectureTest::clientRecords));
            case final GenericArrayType array -> clientRecords(array.getGenericComponentType());
            case final WildcardType wildcard ->
                Arrays.stream(wildcard.getUpperBounds()).flatMap(HandleArchitectureTest::clientRecords);
            default -> Stream.empty();
        };
    }

    private static boolean isClientRecord(final Class<?> type) {
        final String name = type.getSimpleName();
        return type.getPackageName().startsWith(CLIENT)
                && (type.isRecord() || type.isSealed())
                && !name.endsWith("Filter")
                && !name.endsWith("Payload");
    }

    private static Optional<Class<?>> responseType(final Class<?> type) {
        try {
            final Class<?> returned = type.getMethod(RESPONSE).getReturnType();
            return isClientRecord(returned) ? Optional.of(returned) : Optional.empty();
        } catch (final NoSuchMethodException e) {
            return Optional.empty();
        }
    }

    private static List<Method> loadedOnlyAccessors(final Class<?> type, final Set<String> identity) {
        return Arrays.stream(type.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()) && !Modifier.isStatic(method.getModifiers()))
                .filter(method -> method.getParameterCount() == 0)
                .filter(method -> !Arrays.asList(method.getExceptionTypes()).contains(IOException.class))
                .filter(method -> !identity.contains(method.getName()))
                .filter(method -> !method.getReturnType().getPackageName().startsWith(SDK))
                .toList();
    }

    private static Throwable invoke(final Method method, final Object target) {
        try {
            method.invoke(target);
            return new AssertionError(method.getName() + " returned");
        } catch (final InvocationTargetException e) {
            return e.getCause();
        } catch (final IllegalAccessException e) {
            return e;
        }
    }

    private static String key(final Method method) {
        return method.getDeclaringClass().getSimpleName() + "." + method.getName();
    }

    private record Unmodelled(Set<String> operations, String summaryOf) {}

    @FunctionalInterface
    private interface RecordVisitor {

        void visit(Method method, Class<?> recordType);
    }
}
