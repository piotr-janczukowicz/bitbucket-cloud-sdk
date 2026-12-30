package io.github.piotr_janczukowicz.bitbucket.cloud.sdk.members;

import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.delete;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.get;
import static io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall.put;
import static io.github.piotr_janczukowicz.http.HttpMethod.GET;
import static io.github.piotr_janczukowicz.http.HttpMethod.PUT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.SoftAssertions.assertSoftly;

import io.github.piotr_janczukowicz.bitbucket.client.BitbucketClient;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketAccountBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketGroupBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.common.BitbucketUserBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectGroupPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketProjectUserPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.projects.BitbucketUpdateExplicitGroupPermissionForProjectPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryGroupPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryInheritanceState;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketRepositoryUserPermissionBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateExplicitGroupPermissionForRepositoryPermission;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.repositories.BitbucketUpdateRepositorySettingsInheritancePayloadBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.api.workspaces.BitbucketWorkspaceMembershipBuilder;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.BitbucketSdk;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Project;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Repository;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.Workspace;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.StubServerFixtures;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireCall;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireSweep;
import io.github.piotr_janczukowicz.bitbucket.cloud.sdk.wire.WireTarget;
import io.github.piotr_janczukowicz.test.http.StubHttpServer;
import io.github.piotr_janczukowicz.testsupport.IntegrationTest;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@IntegrationTest
class MemberWireTest {

    private static final String WORKSPACE = "/workspaces/" + WireTarget.WORKSPACE;
    private static final String CALLER = "/user/workspaces/" + WireTarget.WORKSPACE;
    private static final String MEMBERS = WORKSPACE + "/members/%7Bu-1%7D";
    private static final String PERMISSIONS = WORKSPACE + "/permissions";
    private static final String USERS = WireTarget.REPO + "/permissions-config/users";
    private static final String USER = USERS + "/%7Bu-1%7D";
    private static final String GROUPS = WireTarget.REPO + "/permissions-config/groups";
    private static final String GROUP = GROUPS + "/devs";
    private static final String PROJECT_USERS = WORKSPACE + "/projects/KEY/permissions-config/users";
    private static final String PROJECT_USER = PROJECT_USERS + "/%7Bu-1%7D";
    private static final String PROJECT_GROUPS = WORKSPACE + "/projects/KEY/permissions-config/groups";
    private static final String PROJECT_GROUP = PROJECT_GROUPS + "/devs";
    private static final String INHERITANCE = WireTarget.REPO + "/override-settings";

    @RegisterExtension
    static final StubHttpServer HTTP = new StubHttpServer();

    static Stream<WireCall> calls() {
        return Stream.of(
                get("workspace.members", PERMISSIONS, sdk -> workspace(sdk).members()),
                get("workspace.member", MEMBERS, sdk -> workspace(sdk).member("{u-1}")),
                get(
                        "workspace.myMembership",
                        CALLER + "/permission",
                        sdk -> workspace(sdk).myMembership()),
                get(
                        "workspace.repositoryPermissions",
                        PERMISSIONS + "/repositories",
                        sdk -> workspace(sdk).repositoryPermissions()),
                get(
                        "workspace.myRepositoryPermissions",
                        CALLER + "/permissions/repositories",
                        sdk -> workspace(sdk).myRepositoryPermissions()),
                get(
                        "repository.effectivePermissions",
                        PERMISSIONS + "/repositories/" + WireTarget.NAME,
                        sdk -> repository(sdk).effectivePermissions()),
                get(
                        "member.refresh",
                        MEMBERS,
                        sdk -> new Member(
                                        workspace(sdk),
                                        BitbucketWorkspaceMembershipBuilder.builder()
                                                .user(BitbucketAccountBuilder.builder()
                                                        .uuid("{u-1}")
                                                        .build())
                                                .build())
                                .refresh()),
                get("repository.userPermissions", USERS, sdk -> repository(sdk).userPermissions()),
                get("repository.userPermission", USER, sdk -> repository(sdk).userPermission("{u-1}")),
                put(
                        "repository.grantUserPermission",
                        USER,
                        sdk -> repository(sdk)
                                .grantUserPermission(
                                        "{u-1}", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE)),
                put(
                        "repositoryUserPermission.updatePermission",
                        USER,
                        sdk -> repositoryUser(sdk)
                                .updatePermission(BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ)),
                delete(
                        "repositoryUserPermission.remove",
                        USER,
                        sdk -> repositoryUser(sdk).remove()),
                get(
                        "repositoryUserPermission.refresh",
                        USER,
                        sdk -> repositoryUser(sdk).refresh()),
                get(
                        "repository.groupPermissions",
                        GROUPS,
                        sdk -> repository(sdk).groupPermissions()),
                get("repository.groupPermission", GROUP, sdk -> repository(sdk).groupPermission("devs")),
                put(
                        "repository.grantGroupPermission",
                        GROUP,
                        sdk -> repository(sdk)
                                .grantGroupPermission(
                                        "devs", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE)),
                put(
                        "repositoryGroupPermission.updatePermission",
                        GROUP,
                        sdk -> repositoryGroup(sdk)
                                .updatePermission(BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.READ)),
                delete(
                        "repositoryGroupPermission.remove",
                        GROUP,
                        sdk -> repositoryGroup(sdk).remove()),
                get(
                        "repositoryGroupPermission.refresh",
                        GROUP,
                        sdk -> repositoryGroup(sdk).refresh()),
                get(
                        "project.userPermissions",
                        PROJECT_USERS,
                        sdk -> project(sdk).userPermissions()),
                get("project.userPermission", PROJECT_USER, sdk -> project(sdk).userPermission("{u-1}")),
                put(
                        "project.grantUserPermission",
                        PROJECT_USER,
                        sdk -> project(sdk)
                                .grantUserPermission(
                                        "{u-1}",
                                        BitbucketUpdateExplicitGroupPermissionForProjectPermission.CREATE_REPO)),
                put(
                        "projectUserPermission.updatePermission",
                        PROJECT_USER,
                        sdk -> projectUser(sdk)
                                .updatePermission(BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ)),
                delete(
                        "projectUserPermission.remove",
                        PROJECT_USER,
                        sdk -> projectUser(sdk).remove()),
                get(
                        "projectUserPermission.refresh",
                        PROJECT_USER,
                        sdk -> projectUser(sdk).refresh()),
                get(
                        "project.groupPermissions",
                        PROJECT_GROUPS,
                        sdk -> project(sdk).groupPermissions()),
                get(
                        "project.groupPermission",
                        PROJECT_GROUP,
                        sdk -> project(sdk).groupPermission("devs")),
                put(
                        "project.grantGroupPermission",
                        PROJECT_GROUP,
                        sdk -> project(sdk)
                                .grantGroupPermission(
                                        "devs", BitbucketUpdateExplicitGroupPermissionForProjectPermission.WRITE)),
                put(
                        "projectGroupPermission.updatePermission",
                        PROJECT_GROUP,
                        sdk -> projectGroup(sdk)
                                .updatePermission(BitbucketUpdateExplicitGroupPermissionForProjectPermission.READ)),
                delete(
                        "projectGroupPermission.remove",
                        PROJECT_GROUP,
                        sdk -> projectGroup(sdk).remove()),
                get(
                        "projectGroupPermission.refresh",
                        PROJECT_GROUP,
                        sdk -> projectGroup(sdk).refresh()),
                get(
                        "repository.settingsInheritance",
                        INHERITANCE,
                        sdk -> repository(sdk).settingsInheritance()),
                put(
                        "repository.updateSettingsInheritance",
                        INHERITANCE,
                        sdk -> repository(sdk)
                                .updateSettingsInheritance(
                                        BitbucketUpdateRepositorySettingsInheritancePayloadBuilder.builder()
                                                .branchingModel(true)
                                                .build())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("calls")
    void call_shouldSendItsRequest_whenInvoked(final WireCall call) {
        assertThatCode(() -> WireSweep.run(HTTP, call)).doesNotThrowAnyException();
    }

    @Test
    void grantUserPermission_shouldSendThePermission_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + USER;
        HTTP.stub(
                PUT,
                path,
                json(
                        "{\"type\":\"repository_user_permission\",\"permission\":\"write\",\"user\":{\"type\":\"user\",\"uuid\":\"{u-1}\"}}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .grantUserPermission("{u-1}", BitbucketUpdateExplicitGroupPermissionForRepositoryPermission.WRITE);

            HTTP.verifyBody(PUT, path, "{\"permission\":\"write\"}");
        }
    }

    @Test
    void grantGroupPermission_shouldSendThePermission_whenCalledOnAProject() throws IOException {
        final String path = StubServerFixtures.API_ROOT + PROJECT_GROUP;
        HTTP.stub(PUT, path, json("{\"type\":\"project_group_permission\"}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            project(BitbucketSdk.of(client))
                    .grantGroupPermission(
                            "devs", BitbucketUpdateExplicitGroupPermissionForProjectPermission.CREATE_REPO);

            HTTP.verifyBody(PUT, path, "{\"permission\":\"create-repo\"}");
        }
    }

    @Test
    void updateSettingsInheritance_shouldSendTheFlags_whenCalled() throws IOException {
        final String path = StubServerFixtures.API_ROOT + INHERITANCE;
        HTTP.stub(PUT, path, json("{}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            repository(BitbucketSdk.of(client))
                    .updateSettingsInheritance(BitbucketUpdateRepositorySettingsInheritancePayloadBuilder.builder()
                            .branchingModel(true)
                            .build());

            HTTP.verifyBody(PUT, path, "{\"branching_model\":true}");
        }
    }

    @Test
    void settingsInheritance_shouldReadTheFlags_whenAnswered() throws IOException {
        HTTP.stub(
                GET,
                StubServerFixtures.API_ROOT + INHERITANCE,
                json("{\"default_merge_strategy\":true,\"branching_model\":false}"));
        try (BitbucketClient client = StubServerFixtures.client(HTTP)) {
            final Optional<BitbucketRepositoryInheritanceState> result =
                    repository(BitbucketSdk.of(client)).settingsInheritance();

            assertSoftly(softly -> {
                softly.assertThat(result)
                        .map(BitbucketRepositoryInheritanceState::defaultMergeStrategy)
                        .contains(true);
                softly.assertThat(result)
                        .map(BitbucketRepositoryInheritanceState::branchingModel)
                        .contains(false);
            });
        }
    }

    private static StubHttpServer.StubResponse json(final String body) {
        return StubHttpServer.status(200)
                .header("Content-Type", "application/json")
                .body(body.getBytes(UTF_8));
    }

    private static Workspace workspace(final BitbucketSdk sdk) {
        return sdk.workspace(WireTarget.WORKSPACE);
    }

    private static Repository repository(final BitbucketSdk sdk) {
        return WireTarget.repository(sdk);
    }

    private static Project project(final BitbucketSdk sdk) {
        return workspace(sdk).project("KEY");
    }

    private static RepositoryUserPermission repositoryUser(final BitbucketSdk sdk) {
        return new RepositoryUserPermission(
                repository(sdk),
                BitbucketRepositoryUserPermissionBuilder.builder()
                        .type("repository_user_permission")
                        .user(BitbucketUserBuilder.builder().uuid("{u-1}").build())
                        .build());
    }

    private static RepositoryGroupPermission repositoryGroup(final BitbucketSdk sdk) {
        return new RepositoryGroupPermission(
                repository(sdk),
                BitbucketRepositoryGroupPermissionBuilder.builder()
                        .type("repository_group_permission")
                        .group(BitbucketGroupBuilder.builder().slug("devs").build())
                        .build());
    }

    private static ProjectUserPermission projectUser(final BitbucketSdk sdk) {
        return new ProjectUserPermission(
                project(sdk),
                BitbucketProjectUserPermissionBuilder.builder()
                        .type("project_user_permission")
                        .user(BitbucketUserBuilder.builder().uuid("{u-1}").build())
                        .build());
    }

    private static ProjectGroupPermission projectGroup(final BitbucketSdk sdk) {
        return new ProjectGroupPermission(
                project(sdk),
                BitbucketProjectGroupPermissionBuilder.builder()
                        .type("project_group_permission")
                        .group(BitbucketGroupBuilder.builder().slug("devs").build())
                        .build());
    }
}
