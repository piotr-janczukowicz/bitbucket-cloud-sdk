# Conventions

All objects of the SDK behave the same way. This guide states the rules; [what is covered](coverage.md) lists the objects
and their methods.

## Objects

Objects are immutable. An operation returns a new object when Bitbucket answers with one, and the old one keeps the data
of the moment it was loaded. Other operations return nothing, such as `approve()`, `unapprove()`, `requestChanges()`,
`withdrawChangeRequest()`, `delete()`, `MergeQueueEntry.remove()`, `remove()` of a permission, `updateSettingsInheritance`,
`watch()` and `unwatch()` of a snippet, and `CommitDraft.send()`; look up a new commit with `repository.commitsOf(branch)`.
`refresh()`, where an object has it, returns the object as Bitbucket holds it now, and throws `IllegalStateException`
when it is gone. A commit never changes, so `Commit` and `SnippetCommit` have no
`refresh()`.

`response()` gives the complete record of `bitbucket-cloud-rest-client`, for every field the accessors do not cover. For
an entry of `SourceFile.history()` it holds only the type, the path and the commit.

Every request is made by a method call. The Javadoc of each method that sends one names it.

## Handles

`Workspace`, `Project`, `Repository`, `User`, `Commit` and `Environment` can be a handle: an object that holds what
names it and nothing else. `find()` loads it and returns a new object in an `Optional`.

- `BitbucketSdk.workspace`, `BitbucketSdk.repository`, `Workspace.project` and `Workspace.repository` return a handle and
  send no request.
- What a response only names is a handle too, such as `pullRequest.author()`, `pullRequest.sourceRepository()`,
  `commit.parents()`, `branch.commit()`, `deployment.environment()` and `repository.project()`. So is each entry of
  `BitbucketSdk.workspaces()` and of the user lists, such as `repository.watchers()`.
- A handle holds its identity, so its listings and actions work at once. A `User` handle also holds the display name and
  the nickname when Bitbucket sent them.
- Every other accessor of a handle, and `response()`, throws `IllegalStateException` with a message such as
  `Repository my-workspace/my-repo is not loaded; call find()`.

## How an object is addressed

| Object | Addressed by |
|---|---|
| `Workspace` | its slug |
| `Project` | its workspace and key |
| `Repository` | its workspace, and its slug or UUID |
| `User` | its UUID or account id; Bitbucket has no public usernames |
| `PullRequest` | its number within the repository |
| `PullRequestComment`, `PullRequestTask` | its number within the pull request |
| `CommitComment` | its number within the commit |
| `Commit` | its hash |
| `Branch`, `Tag` | its name |
| `CommitStatus` | the key its creator chose, within the commit |
| `Report` | the id its creator chose, or else its UUID, within the commit |
| `ReportAnnotation` | the id its creator chose, or else its UUID, within the report; the UUID also when that id holds `/`, `%` or `\` |
| `SourceFile` | its path, at the commit the entry names or else the ref it was listed at |
| `CommitRange` | the two refs it compares |
| `Pipeline`, `PipelineSchedule`, `PipelineCache`, `KnownHost` | its UUID within the repository |
| `PipelineStep` | its UUID within the pipeline |
| `PipelineSettings` | its repository |
| `Variable`, `WorkspaceVariable` | its UUID within the repository or the workspace |
| `DeploymentVariable` | its UUID within the environment |
| `Runner`, `WorkspaceRunner` | its UUID within the repository or the workspace |
| `BranchRestriction` | its number within the repository |
| `BranchingModel`, `ProjectBranchingModel` | its repository or project |
| `MergeQueue` | its UUID within the repository |
| `Webhook`, `WorkspaceWebhook` | its UUID within the repository or the workspace |
| `Snippet` | its id within the workspace it was asked in |
| `SnippetComment` | its number within the snippet |
| `SnippetCommit` | its hash within the snippet |
| `MergeQueueEntry` | the number of its pull request within the queue |
| `Environment`, `Deployment` | its UUID within the repository |
| `DeployKey`, `ProjectDeployKey` | its number within the repository or the project |
| `Member` | its workspace and user |
| `RepositoryUserPermission`, `ProjectUserPermission` | the user, within the repository or the project |
| `RepositoryGroupPermission`, `ProjectGroupPermission` | the slug or UUID it was asked for by, or else the slug of the group, within the repository or the project |
| `SshKey` | its UUID within the account |
| `GpgKey` | its fingerprint within the account |

- `id()` of an object that is addressed by a UUID returns it with its curly braces, and a lookup takes it that
  way. A lookup of a webhook also takes it without the braces.
- A `User` uses the UUID when Bitbucket sends it, and the account id otherwise. The default reviewer methods take the
  UUID, with its curly braces.
- A repository that Bitbucket returned is addressed by its UUID, so a rename does not break the object. A handle keeps
  what you passed.
- An entry of `Repository.pullRequests`, `Commit.pullRequests` or `PullRequest.commits` belongs to the repository its
  record names, which can be another one than the listing repository, such as a fork. It belongs to the listing repository
  when the record names none. `Workspace.pullRequestsOf` leaves out an entry that names none.
- A commit from `Repository.commits` or `Repository.commitsOf` always belongs to the listing repository.
- `Pipeline.commit()` and `Deployment.commit()` belong to the repository Bitbucket names for the commit, such as a fork,
  and to the repository of the pipeline or the deployment when it names none.
- The pipeline of a `PipelineScheduleExecution` holds what Bitbucket put in the execution; `refresh()` loads it.

## Lookups and lists

A lookup such as `repository.pullRequest(1)` or `sdk.user(id)` returns an `Optional`, empty when Bitbucket answers
HTTP 404. The lookups of a snippet, of its revisions, commits and comments are also empty for HTTP 410. Any other
refusal is a `BitbucketApiException`.

- A comment or a task lookup is also empty when the pull request is missing.
- Bitbucket lists a new variable only a moment after it was created, so `variable(key)` can be empty right after
  `createVariable`. Use the object that `createVariable` returns.
- `Repository.defaultReviewer` is empty for a user who is no default reviewer. `Project.defaultReviewer` throws for such
  a user, because Bitbucket answers HTTP 400; `Project.defaultReviewers()` lists who is one.
- `variable(key)` of a repository, a workspace or an environment reads the list of variables until it finds the key,
  because Bitbucket has no lookup by key. The key is compared with its case. The call throws when Bitbucket refuses the
  list.
- `Member.permission()` is carried by `Workspace.members()` and `Workspace.myMembership()`, and not by
  `Workspace.member(userId)` or `Member.refresh()`.
- Some workspaces take only the UUID of a group, with its curly braces, where a group slug is asked for, and answer
  HTTP 400 to anything else. That is a `BitbucketApiException`, not an empty result. A group permission keeps using what
  it was asked for by, so ask with the UUID there; a listed one uses the slug Bitbucket gives.
- `commit.report(id)` and `report.annotation(id)` take the id the creator chose or the UUID. A listed entry uses the
  former, and the UUID when there is none; one without either is left out.
- `userPermissions()` and `groupPermissions()` list what was granted directly; `Repository.effectivePermissions()` and
  `Workspace.repositoryPermissions()` list what users have through any way.
- `PipelineSettings.isEnabled()` asks Bitbucket at every call, and is `false` also when Bitbucket answers HTTP 404.
- `PullRequest.mergeabilityChecks()` throws `IllegalStateException` for a pull request that is gone, instead of returning
  an empty list.

A list returns a lazy `Stream` that can be used once. Pages are fetched as the stream is read, so `limit(...)` stops
further requests. A transport failure during iteration is an `UncheckedIOException`.

`Workspace.searchCode` sends nothing until its stream is read, so a refusal of the search, such as of an unknown filter
attribute, is thrown from the stream too. An empty result does not prove that there is no match: Bitbucket answers
without files for code it has not indexed or cannot search.

`PullRequest.statuses()` throws `IllegalStateException` when it reaches a status that names no commit, so that no status
goes unnoticed.

## Extra requests

- The methods of `Me` for SSH keys and GPG keys load the account first (`GET /user`), because Bitbucket names the keys
  by the account's id. The key objects they return keep the account, so their own methods send one request.
- Bitbucket's lists of pull requests leave out the reviewers and the participants. `Repository.pullRequests`,
  `Workspace.pullRequestsOf` and `Commit.pullRequests` therefore load every listed pull request with one more request as
  the stream reaches it. Bound the stream with `limit(...)`. Some entries are left out, such as one that is gone before it
  is loaded; the Javadoc of each method says which.
- `Commit.pullRequests()` throws `BitbucketApiException` when Bitbucket has never indexed the pull requests of the
  repository, and its list is not complete while the indexing runs.
- `resolve()` and `reopen()` of a pull request comment send two requests, the change and a reload of the comment. When only
  the reload fails, the thread has changed already.
- `send()` of a branching model update sends two requests, the change and a load of the model. When only the load fails,
  the settings have changed already.
- `Pipeline.cancel()` sends two requests, the stop and a reload of the pipeline. When only the reload fails, Bitbucket has
  already been asked to stop the run; `refresh()` loads the pipeline.
- `DeploymentVariable.refresh()` reads the list of the variables of the environment, page by page until it finds the
  UUID, because Bitbucket has no operation that loads one of them.
- Bitbucket finds no file at a branch or tag whose name has a slash, such as `feature/x`. For such a name `files` and
  `downloadFile` of a repository first send one request that finds its commit.
- `PullRequest.diffStat()` and `PullRequest.conflicts()` take two requests for the first page, because Bitbucket
  redirects to a comparison of the repository.

## Changes

- `update()...send()` changes several fields in one request. A draft, such as `newPullRequest(...)` or
  `newRepository(...)`, creates the same way.
- An update sends the fields you set. Some updates also send what the object holds, for what you do not set, which
  replaces newer values that another client has set:

  | Update of | Also sends |
  |---|---|
  | `PullRequest` | the reviewers |
  | `CommitStatus` | the key and the state |
  | `Variable`, `WorkspaceVariable`, `DeploymentVariable` | the key, the secured flag and, unless secured, the value |
  | `KnownHost` | the hostname and the public key, the key only with both its type and its text |
  | `Runner`, `WorkspaceRunner` | the name and the labels, never the state |
  | `BranchRestriction` | the kind, the pattern or the branch type, the value, the users, the groups and the source branches |
  | `Webhook`, `WorkspaceWebhook` | the URL, the description, the active flag, the events and whether the certificate of the URL is checked |

  What Bitbucket did not send for the object is not sent along. A webhook that holds no URL, no active flag, no events
  or an event the client does not know is updated only when these are set, since Bitbucket needs them in every change.
- `update(...)` of a `PullRequestComment`, a `CommitComment` or a `PullRequestTask` sends the new text at once.
- `newStatus(...)...send()` replaces a status with the same key on the commit, and `uploadDownload` replaces a download of
  the same name.
- `grantUserPermission` and `grantGroupPermission`, and `updatePermission` of what they return, replace what was granted
  directly before. Bitbucket documents that some kinds of login cannot change or remove permissions; the Javadoc of each
  method says which.
- `updateSettingsInheritance` with a flag set to `true` makes the project's setting apply in place of the repository's
  own. A flag that is left out keeps its value, and Bitbucket refuses a call without any flag. A change of the
  repository's branching model ends the inheritance of the branching model.
- An update with nothing set, a `CommitDraft` with no written or deleted file and a `SnippetDraft` without a file throw
  `IllegalStateException`. The other drafts can be sent with only the values they were started with.
- `update(...)` of a `SnippetComment` sends the new text at once.
- A file name can be given once to a `SnippetDraft` or a `SnippetUpdate`, whether the file is written or deleted; a
  second time throws `IllegalArgumentException`. Neither writes a name with a double quote or a `/`; `deleteFile` and
  `downloadFile` take a file in folders, as one pushed with Git can be.
- A snippet from `snippet.revision(sha)` reads files and refreshes at that revision. Its update, its deletion, its
  comments and watching act on the snippet itself, and only files have revisions.
- `expectedRevision(sha)` of a `SnippetUpdate` makes Bitbucket refuse the change when the snippet has a newer revision.
- Updating a project or a repository uses a request that also creates. `project(key).update()...send()` for a key that
  does not exist creates the project when a name is set, and a repository update creates the repository when there is
  none. Call `find()` first to change only an existing one.
- After a change of a project key, or a rename through a repository handle, go on with the returned object.
- `resolve()` and `reopen()` of a pull request comment work on the comment that starts a thread, not on a reply.
- `CommitDraft.writeFile` refuses a path with a double quote; such a file can be deleted but not written.
- `repository.compare(destination, source)` shows what the source adds to the destination, like `compare(base, head)`.
  The order is that of `git diff destination...source`.

## Reports

- Bitbucket cannot find an id with `/`, `%` or `\`, so `newReport` and `newAnnotation` refuse one. Another tool can save
  such an annotation with `saveAnnotations` of the client; its `refresh()` and `delete()` use the UUID.
- `commit.reports()` and `report.annotations()` can miss what was saved just before for a few seconds; a lookup by id
  finds it.
- `send()` of a report or an annotation draft replaces what is saved under the id as a whole: an optional field that is
  not set is gone afterwards.
- `delete()` of a report or an annotation does not fail when it is already gone. Deleting a report deletes its
  annotations.
- `saveAnnotations` sends one request. Bitbucket takes up to 100 annotations in it and 1000 in a report; the SDK does
  not split the list.

## Branch restrictions

- The users of a restriction are named by UUID, with its curly braces. Bitbucket drops an account id without an error,
  so `users(...)` refuses one.
- For the kinds `PUSH` and `RESTRICT_MERGES`, no users and no groups means that nobody may push or merge.
- An update sends what the object holds for what you do not set, because Bitbucket empties the users of an update that
  leaves them out. It throws `IllegalStateException` when a held user has no UUID, when a held group has no slug, or,
  for `PUSH` and `RESTRICT_MERGES`, when Bitbucket's answer carried no users or groups; set them with `users(...)` or
  `groups(...)`.

## Branching models

- `Repository.branchingModel()` is the repository's own model, also while the repository inherits the project's.
  `Repository.effectiveBranchingModel()` is the one in use, and `refresh()` of a model loads the same one again.
- `update()` of either changes the repository's settings, which ends the inheritance. `send()` returns the repository's
  own model.
- An update sends only what you set. `disableProduction()` keeps the configured branch name in Bitbucket, and the model
  then has no production branch. A branch type can be set once in an update.
- `developmentBranch()` of a repository's model is empty when the configured branch was deleted. In a project's model it
  is also empty when the development branch follows the main branch.

## Merging

`merge()` and `newMerge()...send()` return a `Merge`. A merge can end later: when Bitbucket takes too long, when you ask
for it with `async(true)`, or when the destination branch has a merge queue, which the pull request then joins.

- `removeSourceBranchOnMerge(true)`, on a new pull request, an update or a merge, makes Bitbucket delete the source
  branch when it merges. The option of the merge replaces what the pull request says.
- `isPending()` is `true` until the merge is done, and `pullRequest()` is empty until then.
- `refresh()` asks Bitbucket once and returns a new `Merge`. The SDK does not poll; you decide when to call it. It sends a
  second request when the answer of a finished merge leaves the pull request out. When that one fails, call `refresh()`
  again.
- Bitbucket reports an unknown or expired merge task as pending, so a merge can stay pending for good. Set a limit, and
  then read the pull request with `PullRequest.refresh()`.
- `refresh()` throws `BitbucketApiException` with HTTP 400 when the merge failed or the pull request left the queue
  without being merged, but also for a merge task of another pull request, and with HTTP 409 when a branch changed during
  the merge. Another failure does not tell whether the merge failed. Read the pull request to see its state.
- `refresh()` throws `IllegalStateException` when the merge task is gone and when Bitbucket's answer about the merge cannot
  be read. Neither tells how far the merge is, so read the pull request then.
- After an `IOException` or an HTTP 5xx answer of a merge, the merge may still have happened. The same is true when
  `merge()` or `send()` throws `IllegalStateException` because Bitbucket accepted the merge but its answer names no merge
  task or cannot be read. Call `PullRequest.refresh()` before merging again.

## Pipelines

- `createPipeline`, `newPipeline(...)...send()` and `newCustomPipeline(...)...send()` start another pipeline each time
  they are called.
- A pipeline of a pull request belongs to the repository the pull request is merged into, also when its source is a fork,
  and runs the commits the `PullRequest` object holds.
- The SDK does not wait. A `Pipeline` or a `PipelineStep` keeps the state it was loaded with, and `refresh()` asks
  Bitbucket once. `isCompleted()` and `isSuccessful()` are `false` for a run that is not over and for a state the client
  does not know.
- `Pipeline.cancel()` asks Bitbucket to stop the run, so the pipeline it returns need not be completed yet. Bitbucket
  accepts the call for a run that waits at a paused step, but the run goes on waiting.
- `PipelineStep.start()` starts or resumes a step for which `isPaused()` is `true`. Bitbucket only accepts the request,
  so it returns nothing; `refresh()` the step to see it run. It throws when the step is not paused.

## Secrets

- The value of a secured variable cannot be read: `value()` is empty. An update of one sends a value only
  when you set it; Bitbucket does not document whether it keeps a value that is left out.
- Create a secret with `createVariable(key, value, true)`: the form with two arguments creates a variable whose value
  can be read.
- Treat the address that `PipelineCache.requestContentUri()` returns as a secret, since it may give access by itself.
- Bitbucket sends the secret of the OAuth client of a runner only in the answer that creates it. Store it from
  `oauthClient()` of the object that `createRunner` returns.
- The secret of a webhook cannot be read; `isSecretSet()` says whether there is one. An update keeps it unless it calls
  `secret(...)` or `clearSecret()`.
- The private key of the SSH key pair of the builds cannot be read; `PipelineSettings.sshPublicKey()` gives the public
  one.

## Types

- Something the SDK has a class for comes back as that class. Diff statistics, file conflicts, participants, activity
  entries, mergeability checks, webhook events, groups, branching model settings, inherited settings, the files of a
  snippet, the figures of a report, the OAuth client of a runner, the files a code search matched, the OpenID Connect
  configuration and its keys and the system GPG keys are the client's records, as are filters. States, merge strategies
  and fork policies are the client's enums; the state of a pipeline, of a step or of a deployment is a sealed type of
  the client.
- A field Bitbucket may leave out is an `Optional` (`OptionalInt` or `OptionalLong` for a number).
- A method such as `isPrivate()` or `removesSourceBranchOnMerge()` is `true` only when Bitbucket sends `true`.

## Errors and arguments

`IOException` and the client's `BitbucketApiException`, which is unchecked, pass through unchanged. Arguments are checked
before any request: `null` throws `NullPointerException`, and a blank name or id throws `IllegalArgumentException`.
