# What is covered

The objects of the SDK and their public methods, and what is called on
[bitbucket-cloud-rest-client](https://github.com/piotr-janczukowicz/bitbucket-cloud-rest-client) instead. How the objects
behave is in the [conventions guide](conventions.md). An overloaded method is named once, and public constructors are
left out.

## Entry point, workspaces, projects, repositories and users

| Object | Methods |
|---|---|
| `BitbucketSdk` | `of`, `me`, `workspace`, `repository`, `workspaces`, `user`, `hookEvents` |
| `Me` | `profile`, `sshKeys`, `sshKey`, `addSshKey`, `gpgKeys`, `gpgKey`, `addGpgKey` |
| `User` | `id`, `displayName`, `nickname`, `createdAt`, `find`, `refresh`, `response` |
| `Workspace` | `slug`, `name`, `uuid`, `isPrivate`, `createdAt`, `updatedAt`, `find`, `refresh`, `response`, `project`, `projects`, `newProject`, `repository`, `repositories`, `newRepository`, `pullRequestsOf`, `variables`, `variable`, `createVariable`, `runners`, `runner`, `createRunner`, `members`, `member`, `myMembership`, `repositoryPermissions`, `myRepositoryPermissions`, `webhooks`, `webhook`, `createWebhook`, `newWebhook`, `snippets`, `snippet`, `newSnippet`, `searchCode`, `oidcConfiguration`, `oidcKeys`, `systemGpgKeys` |
| `Project` | `workspace`, `key`, `name`, `description`, `isPrivate`, `createdAt`, `updatedAt`, `find`, `refresh`, `response`, `update`, `delete`, `defaultReviewers`, `defaultReviewer`, `addDefaultReviewer`, `removeDefaultReviewer`, `deployKeys`, `deployKey`, `addDeployKey`, `branchingModel`, `branchingModelSettings`, `userPermissions`, `userPermission`, `grantUserPermission`, `groupPermissions`, `groupPermission`, `grantGroupPermission` |
| `ProjectDraft` | `description`, `isPrivate`, `send` |
| `ProjectUpdate` | `name`, `key`, `description`, `isPrivate`, `send` |
| `Repository` | `workspace`, `id`, `fullName`, `name`, `description`, `language`, `isPrivate`, `size`, `forkPolicy`, `defaultBranch`, `project`, `parent`, `createdAt`, `updatedAt`, `find`, `refresh`, `response`, `update`, `delete`, `fork`, `forks`, `watchers`, `defaultReviewers`, `effectiveDefaultReviewers`, `defaultReviewer`, `addDefaultReviewer`, `removeDefaultReviewer`, `uploadDownload`, `download`, `deleteDownload`, `branches`, `branch`, `createBranch`, `tags`, `tag`, `createTag`, `commits`, `commitsOf`, `commit`, `files`, `downloadFile`, `newCommit`, `compare`, `pullRequest`, `pullRequests`, `newPullRequest`, `pullRequestActivity`, `variables`, `variable`, `createVariable`, `pipelines`, `pipeline`, `createPipeline`, `newPipeline`, `pipelineSchedules`, `pipelineSchedule`, `createPipelineSchedule`, `newPipelineSchedule`, `pipelineSettings`, `runners`, `runner`, `createRunner`, `environments`, `environment`, `createEnvironment`, `deployments`, `deployment`, `deployKeys`, `deployKey`, `addDeployKey`, `branchRestrictions`, `branchRestriction`, `newBranchRestriction`, `branchingModel`, `effectiveBranchingModel`, `branchingModelSettings`, `mergeQueues`, `mergeQueue`, `userPermissions`, `userPermission`, `grantUserPermission`, `groupPermissions`, `groupPermission`, `grantGroupPermission`, `effectivePermissions`, `settingsInheritance`, `updateSettingsInheritance`, `webhooks`, `webhook`, `createWebhook`, `newWebhook` |
| `RepositoryDraft` | `name`, `description`, `isPrivate`, `language`, `forkPolicy`, `project`, `send` |
| `RepositoryUpdate` | `name`, `description`, `isPrivate`, `language`, `forkPolicy`, `project`, `defaultBranch`, `send` |

## Code

| Object | Methods |
|---|---|
| `Branch` | `repository`, `name`, `commit`, `refresh`, `delete`, `response` |
| `Tag` | `repository`, `name`, `commit`, `message`, `date`, `tagger`, `refresh`, `delete`, `response` |
| `Commit` | `repository`, `sha`, `message`, `date`, `author`, `authorRaw`, `parents`, `find`, `response`, `approve`, `unapprove`, `comments`, `comment`, `statuses`, `status`, `newStatus`, `reports`, `report`, `newReport`, `pullRequests`, `newCustomPipeline`, `diff`, `patch` |
| `CommitComment` | `commit`, `id`, `body`, `author`, `path`, `line`, `isDeleted`, `createdAt`, `updatedAt`, `update`, `reply`, `delete`, `refresh`, `response` |
| `CommitStatus` | `commit`, `key`, `state`, `name`, `description`, `targetUrl`, `refname`, `createdAt`, `updatedAt`, `update`, `refresh`, `response` |
| `CommitStatusDraft` | `name`, `description`, `refname`, `send` |
| `CommitStatusUpdate` | `state`, `targetUrl`, `name`, `description`, `refname`, `send` |
| `CommitDraft` | `writeFile`, `deleteFile`, `author`, `parent`, `send` |
| `CommitRange` | `repository`, `source`, `destination`, `diff`, `patch`, `diffStat`, `conflicts`, `mergeBase` |
| `SourceFile` | `repository`, `path`, `isDirectory`, `commit`, `download`, `history`, `response` |

## Reports

| Object | Methods |
|---|---|
| `Report` | `commit`, `id`, `title`, `details`, `reporter`, `detailsUrl`, `logoUrl`, `type`, `result`, `data`, `createdAt`, `updatedAt`, `annotations`, `annotation`, `newAnnotation`, `saveAnnotations`, `delete`, `refresh`, `response` |
| `ReportDraft` | `result`, `reporter`, `detailsUrl`, `logoUrl`, `data`, `send` |
| `ReportAnnotation` | `report`, `id`, `type`, `summary`, `path`, `line`, `details`, `result`, `severity`, `detailsUrl`, `createdAt`, `updatedAt`, `delete`, `refresh`, `response` |
| `ReportAnnotationDraft` | `path`, `line`, `details`, `result`, `severity`, `detailsUrl`, `send` |

## Pull requests

| Object | Methods |
|---|---|
| `PullRequest` | `repository`, `id`, `title`, `description`, `state`, `author`, `isDraft`, `isQueued`, `sourceBranch`, `sourceRepository`, `destinationBranch`, `mergeCommit`, `closedBy`, `reviewers`, `participants`, `removesSourceBranchOnMerge`, `createdAt`, `updatedAt`, `closedAt`, `refresh`, `response`, `update`, `approve`, `unapprove`, `requestChanges`, `withdrawChangeRequest`, `decline`, `merge`, `newMerge`, `commits`, `statuses`, `activity`, `comments`, `comment`, `tasks`, `task`, `addTask`, `diff`, `patch`, `diffStat`, `conflicts`, `mergeabilityChecks`, `createPipeline`, `newPipeline` |
| `PullRequestDraft` | `description`, `destination`, `sourceRepository`, `reviewers`, `removeSourceBranchOnMerge`, `draft`, `send` |
| `PullRequestUpdate` | `title`, `description`, `destination`, `reviewers`, `removeSourceBranchOnMerge`, `draft`, `send` |
| `PullRequestComment` | `pullRequest`, `id`, `body`, `author`, `path`, `line`, `isDeleted`, `isResolved`, `resolvedBy`, `createdAt`, `updatedAt`, `update`, `reply`, `addTask`, `resolve`, `reopen`, `delete`, `refresh`, `response` |
| `PullRequestTask` | `pullRequest`, `id`, `text`, `isResolved`, `creator`, `resolvedBy`, `resolvedAt`, `createdAt`, `updatedAt`, `update`, `resolve`, `reopen`, `delete`, `refresh`, `response` |
| `MergeDraft` | `message`, `strategy`, `removeSourceBranchOnMerge`, `async`, `send` |
| `Merge` | `isPending`, `pullRequest`, `refresh` |

## Pipelines

| Object | Methods |
|---|---|
| `Pipeline` | `repository`, `id`, `buildNumber`, `status`, `isCompleted`, `isSuccessful`, `ref`, `commit`, `creator`, `createdAt`, `completedAt`, `steps`, `step`, `cancel`, `refresh`, `response` |
| `PipelineDraft` | `commit`, `custom`, `selector`, `variable`, `send` |
| `PipelineStep` | `pipeline`, `id`, `name`, `status`, `isCompleted`, `isSuccessful`, `isPaused`, `startedAt`, `completedAt`, `log`, `start`, `refresh`, `response` |
| `PipelineSchedule` | `repository`, `id`, `ref`, `cron`, `isActive`, `createdAt`, `updatedAt`, `executions`, `update`, `delete`, `refresh`, `response` |
| `PipelineScheduleDraft` | `custom`, `selector`, `active`, `send` |
| `PipelineScheduleUpdate` | `active`, `send` |
| `PipelineScheduleExecution` | `schedule`, `pipeline`, `isFailed`, `errorMessage`, `response` |
| `PipelineSettings` | `isEnabled`, `enable`, `disable`, `updateNextBuildNumber`, `sshPublicKey`, `updateSshKeyPair`, `deleteSshKeyPair`, `knownHosts`, `knownHost`, `createKnownHost`, `caches`, `deleteCaches` |
| `KnownHost` | `repository`, `id`, `hostname`, `keyType`, `key`, `sha256Fingerprint`, `update`, `delete`, `refresh`, `response` |
| `KnownHostUpdate` | `hostname`, `publicKey`, `send` |
| `PipelineCache` | `repository`, `id`, `name`, `path`, `size`, `createdAt`, `requestContentUri`, `delete`, `response` |

## Variables

| Object | Methods |
|---|---|
| `Variable` | `repository`, `id`, `key`, `value`, `isSecured`, `update`, `delete`, `refresh`, `response` |
| `VariableUpdate` | `key`, `value`, `secured`, `send` |
| `WorkspaceVariable` | `workspace`, `id`, `key`, `value`, `isSecured`, `update`, `delete`, `refresh`, `response` |
| `WorkspaceVariableUpdate` | `key`, `value`, `secured`, `send` |
| `DeploymentVariable` | `environment`, `id`, `key`, `value`, `isSecured`, `update`, `delete`, `refresh`, `response` |
| `DeploymentVariableUpdate` | `key`, `value`, `secured`, `send` |

## Branch restrictions

| Object | Methods |
|---|---|
| `BranchRestriction` | `repository`, `id`, `kind`, `pattern`, `branchType`, `value`, `users`, `groups`, `sourceBranches`, `update`, `delete`, `refresh`, `response` |
| `BranchRestrictionDraft` | `value`, `users`, `groups`, `sourceBranches`, `send` |
| `BranchRestrictionUpdate` | `pattern`, `branchType`, `value`, `users`, `groups`, `sourceBranches`, `send` |

## Branching models and merge queues

| Object | Methods |
|---|---|
| `BranchingModel` | `repository`, `developmentBranch`, `productionBranch`, `prefix`, `update`, `refresh`, `response` |
| `BranchingModelUpdate` | `developmentBranch`, `useMainBranchForDevelopment`, `productionBranch`, `useMainBranchForProduction`, `disableProduction`, `branchType`, `disableBranchType`, `send` |
| `ProjectBranchingModel` | `project`, `developmentBranch`, `productionBranch`, `prefix`, `update`, `refresh`, `response` |
| `ProjectBranchingModelUpdate` | `developmentBranch`, `useMainBranchForDevelopment`, `productionBranch`, `useMainBranchForProduction`, `disableProduction`, `branchType`, `disableBranchType`, `send` |
| `MergeQueue` | `repository`, `id`, `name`, `status`, `entries`, `entry`, `refresh`, `response` |
| `MergeQueueEntry` | `mergeQueue`, `pullRequestId`, `requestPullRequest`, `status`, `position`, `queuedAt`, `lastActivityAt`, `pipeline`, `remove`, `refresh`, `response` |

## Runners

| Object | Methods |
|---|---|
| `Runner` | `repository`, `id`, `name`, `labels`, `status`, `isOnline`, `oauthClient`, `createdAt`, `updatedAt`, `update`, `delete`, `refresh`, `response` |
| `RunnerUpdate` | `name`, `labels`, `send` |
| `WorkspaceRunner` | `workspace`, `id`, `name`, `labels`, `status`, `isOnline`, `oauthClient`, `createdAt`, `updatedAt`, `update`, `delete`, `refresh`, `response` |
| `WorkspaceRunnerUpdate` | `name`, `labels`, `send` |

## Deployments

| Object | Methods |
|---|---|
| `Environment` | `repository`, `id`, `name`, `slug`, `type`, `isAdminOnly`, `find`, `refresh`, `variables`, `variable`, `createVariable`, `delete`, `response` |
| `Deployment` | `repository`, `id`, `environment`, `status`, `isCompleted`, `isSuccessful`, `commit`, `deployer`, `releaseName`, `startedAt`, `completedAt`, `refresh`, `response` |

## Members and permissions

| Object | Methods |
|---|---|
| `Member` | `workspace`, `user`, `permission`, `refresh`, `response` |
| `RepositoryPermission` | `workspace`, `repository`, `user`, `permission`, `response` |
| `RepositoryUserPermission` | `repository`, `user`, `permission`, `updatePermission`, `remove`, `refresh`, `response` |
| `RepositoryGroupPermission` | `repository`, `groupSlug`, `groupName`, `permission`, `updatePermission`, `remove`, `refresh`, `response` |
| `ProjectUserPermission` | `project`, `user`, `permission`, `updatePermission`, `remove`, `refresh`, `response` |
| `ProjectGroupPermission` | `project`, `groupSlug`, `groupName`, `permission`, `updatePermission`, `remove`, `refresh`, `response` |

## Webhooks

| Object | Methods |
|---|---|
| `Webhook` | `repository`, `id`, `url`, `description`, `isActive`, `isSecretSet`, `events`, `createdAt`, `update`, `delete`, `refresh`, `response` |
| `WebhookDraft` | `description`, `secret`, `active`, `send` |
| `WebhookUpdate` | `url`, `description`, `secret`, `clearSecret`, `active`, `events`, `addEvents`, `removeEvents`, `send` |
| `WorkspaceWebhook` | `workspace`, `id`, `url`, `description`, `isActive`, `isSecretSet`, `events`, `createdAt`, `update`, `delete`, `refresh`, `response` |
| `WorkspaceWebhookDraft` | `description`, `secret`, `active`, `send` |
| `WorkspaceWebhookUpdate` | `url`, `description`, `secret`, `clearSecret`, `active`, `events`, `addEvents`, `removeEvents`, `send` |

## Snippets

| Object | Methods |
|---|---|
| `Snippet` | `workspace`, `id`, `title`, `isPrivate`, `author`, `createdAt`, `updatedAt`, `files`, `downloadFile`, `commits`, `commit`, `revision`, `watch`, `unwatch`, `isWatched`, `comments`, `comment`, `update`, `delete`, `refresh`, `response` |
| `SnippetDraft` | `writeFile`, `isPrivate`, `send` |
| `SnippetUpdate` | `title`, `isPrivate`, `writeFile`, `deleteFile`, `expectedRevision`, `send` |
| `SnippetComment` | `snippet`, `id`, `body`, `author`, `isDeleted`, `createdAt`, `updatedAt`, `update`, `reply`, `delete`, `refresh`, `response` |
| `SnippetCommit` | `snippet`, `sha`, `message`, `date`, `author`, `authorRaw`, `diff`, `patch`, `response` |

## Deploy keys and account keys

| Object | Methods |
|---|---|
| `DeployKey` | `repository`, `id`, `title`, `key`, `comment`, `createdAt`, `lastUsedAt`, `delete`, `refresh`, `response` |
| `ProjectDeployKey` | `project`, `id`, `title`, `key`, `comment`, `createdAt`, `lastUsedAt`, `delete`, `refresh`, `response` |
| `SshKey` | `user`, `id`, `title`, `key`, `comment`, `fingerprint`, `createdAt`, `expiresAt`, `lastUsedAt`, `update`, `delete`, `refresh`, `response` |
| `SshKeyUpdate` | `title`, `send` |
| `GpgKey` | `user`, `id`, `name`, `keyId`, `key`, `createdAt`, `expiresAt`, `lastUsedAt`, `delete`, `refresh`, `response` |

## Bitbucket allows, the SDK does not wrap

A record that the SDK returns, that Bitbucket lets you act on and that has no object is listed in this table. The table
has no entries.

<!-- unmodelled:start -->
| Returned by | Record | What Bitbucket allows |
|---|---|---|
<!-- unmodelled:end -->

## Left to the REST client

`bitbucket` below is the `Bitbucket` facade of the REST client, the one passed to `BitbucketSdk.of`, or
`Bitbucket.of(client)`.

### Single operations

| What | Call |
|---|---|
| The list of a repository's downloads, as text | `bitbucket.downloads().getDownloadArtifacts(workspace, repoSlug)` |
| Branches and tags in one list | `bitbucket.refs().listRefs(workspace, repoSlug)` |
| Commit lists with `include` and `exclude` in the request body; `Repository.commits(filter)` sends both as query parameters | `bitbucket.commits().listCommitsWithIncludeAndExclude(workspace, repoSlug, body)`, `bitbucket.commits().listCommitsForRevisionWithIncludeAndExclude(workspace, repoSlug, revision, body)` |
| The email addresses of the account, as text | `bitbucket.users().getEmailAddressesForCurrentUser()`, `bitbucket.users().getEmailAddressForCurrentUser(email)` |
| A pipeline from a YAML text in the request | `bitbucket.generic().send(request)`: a `BitbucketGenericRequest.post` to `/repositories/{workspace}/{repo_slug}/pipelines` with the YAML as its body, `Content-Type: application/yaml` and the target in query parameters, such as `target.type=pipeline_ref_target`, `target.ref_type=branch` and `target.ref_name=main`; `merge_defaults` and `target_branch_to_create` are query parameters too |
| The test reports of a step, its test cases and their reasons, as text | `bitbucket.pipelines().getPipelineTestReports(workspace, repoSlug, pipelineUuid, stepUuid)`, `bitbucket.pipelines().getPipelineTestReportTestCases(workspace, repoSlug, pipelineUuid, stepUuid)`, `bitbucket.pipelines().getPipelineTestReportTestCaseReasons(workspace, repoSlug, pipelineUuid, stepUuid, testCaseUuid)` |
| A runner's `state` in an update, which the objects never send | `bitbucket.pipelines().updateRepositoryRunner(workspace, repoSlug, runnerUuid, payload)`, `bitbucket.pipelines().updateWorkspaceRunner(workspace, runnerUuid, payload)` |
| A change of an environment; Bitbucket's description of the request names no body | `bitbucket.deployments().updateEnvironmentForRepository(workspace, repoSlug, environmentUuid)` |
| A change of a repository's deploy key, which Bitbucket refuses: delete the key and add it again | `bitbucket.deployments().updateRepositoryDeployKey(workspace, repoSlug, keyId, payload)` |
| The members of a workspace without their permission, also filtered by email address | `bitbucket.workspaces().listUsersInWorkspace(workspace, filter)` |
| Whether Bitbucket deletes source branches by default on a merge, a setting of the branching model without a typed field: `default_branch_deletion` in the `additionalProperties` of the payload and the answer | `bitbucket.branchingModel().updateBranchingModelConfigForRepository(workspace, repoSlug, payload)`, `bitbucket.branchingModel().updateBranchingModelConfigForProject(workspace, projectKey, payload)` |
| The kinds of resource that have webhooks, with a link to the events of each | `bitbucket.webhooks().listHookEvents()` |
| Whether a webhook checks the certificate of its URL, which the objects keep as it is | `bitbucket.repositories().updateRepositoryHook(workspace, repoSlug, uid, payload)`, `bitbucket.workspaces().updateWorkspaceHook(workspace, uid, payload)` |
| A snippet in the account's own workspace, without naming it; `Workspace.newSnippet` names the workspace | `bitbucket.snippets().createSnippet(form)` |
| Removing the title of a snippet, which is not verified | `bitbucket.snippets().updateSnippet(workspace, encodedId, form)` |
| Deleting a snippet only while it is at a revision | `bitbucket.snippets().deletePreviousRevisionOfSnippet(workspace, encodedId, nodeId)` |
| The page size of a code search, the repositories of its matches and the number of them, which `Workspace.searchCode` leaves out | `bitbucket.workspaces().searchCode(workspace, payload)` |
| The add-on endpoints | `bitbucket.addon().updateInstalledApp(payload)`, `bitbucket.addon().deleteInstalledApp()`, `bitbucket.addon().getConnectAddonClientKey(addonKey)` |
| Any other request | `bitbucket.generic().send(request)` |

### Filters

`Workspace.repositories`, `Workspace.pullRequestsOf`, `Repository.branches`, `Repository.tags`, `Repository.commits`,
`Repository.pullRequests`, `Repository.pipelines`, `Repository.branchRestrictions`, `Repository.mergeQueues`,
`PullRequest.comments`, `CommitRange.diff`, `CommitRange.diffStat`, `Workspace.members`,
`Workspace.repositoryPermissions`, `Workspace.myRepositoryPermissions`, `Repository.effectivePermissions` and
`Workspace.snippets` take the client's filter. The other filters go with a call of the REST client.

| What | Call |
|---|---|
| Query and sort order for the workspaces of the account, or only those it administers | `bitbucket.workspaces().listWorkspacesForCurrentUser(filter)` |
| Role, query and sort order for the forks of a repository | `bitbucket.repositories().listRepositoryForks(workspace, repoSlug, filter)` |
| The message about a new address when a repository is deleted (`redirect_to`) | `bitbucket.repositories().deleteRepository(workspace, repoSlug, filter)` |
| Commits of one ref with `include`, `exclude` and `path` | `bitbucket.commits().listCommitsForRevision(workspace, repoSlug, revision, filter)` |
| Query and sort order for the comments of a commit | `bitbucket.commits().listCommitComments(workspace, repoSlug, commit, filter)` |
| Ref name, query and sort order for the statuses of a commit | `bitbucket.commitStatuses().listCommitStatusesForCommit(workspace, repoSlug, commit, filter)` |
| Query, sort order and depth for the entries of a directory | `bitbucket.source().listDirectoryContents(workspace, repoSlug, commit, path, filter)` |
| Query, sort order and the choice to follow renames for the history of a file | `bitbucket.source().listFileHistory(workspace, repoSlug, commit, path, filter)` |
| Query and sort order for the statuses of a pull request | `bitbucket.pullRequests().listCommitStatusesForPullRequest(workspace, repoSlug, pullRequestId, filter)` |
| Query and sort order for the tasks of a pull request | `bitbucket.pullRequests().listPullRequestTasks(workspace, repoSlug, pullRequestId, filter)` |
| Query for the mergeability checks of a pull request | `bitbucket.pullRequests().listPullRequestMergeabilityChecks(workspace, repoSlug, pullRequestId, filter)` |
| Sort order for the comments of a snippet | `bitbucket.snippets().listSnippetComments(workspace, encodedId, filter)` |
| The changes of one file in a commit of a snippet | `bitbucket.snippets().getSnippetChangesBetweenVersions(workspace, encodedId, revision, filter)` |

### Deprecated operations

| What | Call |
|---|---|
| Pipeline variables of teams and users | `bitbucket.pipelines()`: the pipeline variable methods whose names end in `ForTeam` or `ForUser`, such as `listPipelineVariablesForTeam(username)` and `listPipelineVariablesForUser(selectedUser)` |
| Application properties of commits, repositories, pull requests and users | `bitbucket.properties()`, such as `getRepositoryHostedPropertyValue(workspace, repoSlug, appKey, propertyName)` |
| The users who watch a snippet | `bitbucket.snippets().listUsersWatchingSnippet(workspace, encodedId)` |
