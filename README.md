# bitbucket-cloud-sdk

Java 21 object layer over [bitbucket-cloud-rest-client](https://github.com/piotr-janczukowicz/bitbucket-cloud-rest-client):
objects that carry methods which call the Bitbucket Cloud REST API, such as `repository.newPullRequest(...)` and
`pullRequest.approve()`.

[![Maven Central](https://img.shields.io/maven-central/v/io.github.piotr-janczukowicz/bitbucket-cloud-sdk)](https://central.sonatype.com/artifact/io.github.piotr-janczukowicz/bitbucket-cloud-sdk)
![Java 21](https://img.shields.io/badge/Java-21-orange.svg)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![Build](https://github.com/piotr-janczukowicz/bitbucket-cloud-sdk/actions/workflows/main.yml/badge.svg)](https://github.com/piotr-janczukowicz/bitbucket-cloud-sdk/actions/workflows/main.yml)
[![Codacy Coverage](https://app.codacy.com/project/badge/Coverage/1bd661cba5b343c8936b92864cb7f582)](https://app.codacy.com/gh/piotr-janczukowicz/bitbucket-cloud-sdk/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_coverage)
[![Codacy Badge](https://app.codacy.com/project/badge/Grade/1bd661cba5b343c8936b92864cb7f582)](https://app.codacy.com/gh/piotr-janczukowicz/bitbucket-cloud-sdk/dashboard?utm_source=gh&utm_medium=referral&utm_content=&utm_campaign=Badge_grade)

## Why this library

- **Objects instead of coordinates.** A pull request knows its repository, so `pullRequest.comment("Thanks")` needs no
  workspace, slug or number.
- **What Bitbucket holds, not a copy.** An object is immutable, and an operation that returns an object builds it from
  Bitbucket's answer.
- **No hidden requests.** Every network call is a visible method call. What you only name, such as
  `sdk.repository("my-workspace", "my-repo")` or the author of a pull request, is a handle and costs nothing until you
  load it.
- **The client stays within reach.** `response()` gives the complete `bitbucket-cloud-rest-client` record of an object,
  and the `Bitbucket` client you passed in covers everything the objects do not.
- **Small on purpose.** Synchronous REST only, and Bitbucket Cloud only: no async API and no Bitbucket Data Center.

## Install

**Requirements:** Java 21. The library is a Java module, `io.github.piotr_janczukowicz.bitbucketcloudsdk`, and also works
on the class path. It depends on `bitbucket-cloud-rest-client`, which Maven brings in.

```xml
<dependency>
    <groupId>io.github.piotr-janczukowicz</groupId>
    <artifactId>bitbucket-cloud-sdk</artifactId>
    <version>LATEST_VERSION</version>
</dependency>
```

Replace `LATEST_VERSION` with the newest entry on the
[releases page](https://github.com/piotr-janczukowicz/bitbucket-cloud-sdk/releases). The versions follow
`bitbucket-cloud-rest-client`: SDK `2.0.N` pairs with `bitbucket-cloud-rest-client` `2.0.N`. The library is new and not
yet proven in production; see the [Disclaimer](#disclaimer).

## Quick start

`BitbucketSdk` wraps a `Bitbucket` client from `bitbucket-cloud-rest-client`, so authentication and limits are configured
on the client as usual. The SDK has no configuration of its own.

```java
try (BitbucketClient client = BitbucketClients.create(
        BitbucketAuthenticationProviders.accessToken(System.getenv("BITBUCKET_TOKEN")), "my-app/1.0")) {
    BitbucketSdk sdk = BitbucketSdk.of(client);

    Repository repository = sdk.repository("my-workspace", "my-repo");
    PullRequest pullRequest = repository.newPullRequest("Add login", "feature/login").send();
    pullRequest.comment("Ready for review");
    Merge merge = pullRequest.merge();                  // can still be pending, see the conventions guide

    repository.pullRequests().limit(10).forEach(listed -> System.out.println(listed.id() + " " + listed.title().orElse("")));
}
```

The `try` block only keeps the example short and closes the client at its end. In an application, create the client once
and close it once, when the application stops (see [Good practices](#good-practices)).

[What the SDK covers](docs/guide/coverage.md) lists every object and method, by area.

## Conventions

All objects behave the same way, so you learn them once ([in detail](docs/guide/conventions.md)).

**Objects**

- Objects are **immutable**. An operation returns a new object when Bitbucket answers with one; the old one keeps its old
  state, and `refresh()` reloads it (`IllegalStateException` when it is gone).
- **Several fields at once** go through `update()`: `pullRequest.update().title("New").description("Why").send()` sends
  one request; `send()` with nothing set throws `IllegalStateException`. Updating a project or a repository that does not
  exist can create it.
- **State changes** that are not fields are methods: `approve()`, `decline()`, `merge()`, `resolve()`, `cancel()`.
- A **repository** is addressed by its workspace and its slug or UUID, a pull request by its number, and a user by the
  UUID or account id; Bitbucket has no public usernames.

**Lookups and lists**

- A **lookup** (`repository.pullRequest(42)`, `sdk.user(id)`) returns an `Optional`, empty when Bitbucket answers 404.
- A **list** is a lazy, single-use `Stream`: pages are fetched as you consume it, so `limit(...)` stops further
  requests. A transport failure during iteration is an `UncheckedIOException`.
- Bitbucket's lists of pull requests leave out the reviewers and participants, so the SDK loads each listed pull request
  with one more request as the stream reaches it; the Javadoc says so.

**Types**

- Something the SDK has a class for comes back as that class. When Bitbucket only named it (`pullRequest.author()`,
  `branch.commit()`), it is a **handle**: its identity, listings and actions work at once, `find()` loads it, and its
  other accessors throw `IllegalStateException` until then.
- A field Bitbucket may leave out is an `Optional`; a missing flag reads as `false`. States, filters and plain value
  records are the client's types.
- Nothing **waits**: a pipeline or a pending merge is read again with `refresh()`.
- `IOException` and the client's `BitbucketApiException` pass through unchanged.

## Good practices

- **Create the client once and close it once.** One client per credential, with one `BitbucketSdk` on top, shared for the
  life of the application. The SDK never closes a client you passed in.
- **Load only when you need data.** A handle costs nothing; call `find()` only for the fields it does not hold.
- **Always bound a list you read from a large repository.** Add `limit(...)` or stop the stream early, and avoid
  `toList()` on a list that can grow, especially one that loads an item per request.
- **Prefer one request over many.** `update()` and `newCommit(branch, message)` collect changes and send them together.
- **Decide what an empty lookup means.** Handle the `Optional` instead of calling `orElseThrow()` by habit, and catch
  `BitbucketApiException` (forbidden, rate limit) where you can act on it.
- **Give the token what the call needs.** Choose only the scopes of the areas you use. A repository, project or workspace
  access token covers that repository, project or workspace only.
- **Keep secrets out of logs.** Tokens, variable values, the OAuth client of a new runner and the address of a pipeline
  cache can carry credentials; [the list](docs/guide/conventions.md#secrets) names each. Log what you need, not whole
  records.
- **Try an integration on a throwaway repository first.**

## Using the client directly

The SDK covers the common work, not every endpoint. The `Bitbucket` client behind it is yours: create it, hand it to
`BitbucketSdk.of(...)`, and keep it for the calls that have no SDK object. There is no second client, credential or
configuration, and a call made through an object behaves exactly like the same call on the client.

```java
BitbucketClientConfiguration configuration = BitbucketClientConfiguration.builder()
        .settings(s -> s.retry(RetryConfiguration.builder().maxRateLimitAttempts(5).build())
                .pagination(PaginationConfiguration.builder().perPage(100).maxPages(5).build()))
        .build();

try (BitbucketClient client = BitbucketClients.create(
        BitbucketAuthenticationProviders.accessToken(System.getenv("BITBUCKET_TOKEN")), "my-app/1.0", configuration)) {
    Bitbucket bitbucket = Bitbucket.of(client);
    BitbucketSdk sdk = BitbucketSdk.of(bitbucket);

    Repository repository = sdk.repository("my-workspace", "my-repo");
    repository.createBranch("feature/login", "main");                       // an SDK object

    // no SDK object for branches and tags in one list: use the client with the same coordinates
    BitbucketPage<BitbucketRef> refs = bitbucket.refs().listRefs(repository.workspace().slug(), repository.id());
}
```

The client names its resources as `bitbucket.<resource>()`, and the Javadoc of each method names the HTTP request it
sends. [What is left to the client](docs/guide/coverage.md#left-to-the-rest-client) names the call for each area. Every
SDK object's `response()` is a client record. Its options are described in the client documentation:

- [`bitbucket-cloud-rest-client`](https://github.com/piotr-janczukowicz/bitbucket-cloud-rest-client): resources and
  [paging](https://github.com/piotr-janczukowicz/bitbucket-cloud-rest-client/blob/main/docs/guide/paging.md)
- [`bitbucket-client`](https://github.com/piotr-janczukowicz/bitbucket-client):
  [configuration](https://github.com/piotr-janczukowicz/bitbucket-client/blob/main/docs/guide/configuration.md),
  [authentication](https://github.com/piotr-janczukowicz/bitbucket-client/blob/main/docs/guide/authentication.md),
  [rate limiting](https://github.com/piotr-janczukowicz/bitbucket-client/blob/main/docs/guide/rate-limiting.md) and
  [exception handling](https://github.com/piotr-janczukowicz/bitbucket-client/blob/main/docs/guide/exception-handling.md)

## Disclaimer

The SDK is a thin layer over `bitbucket-cloud-rest-client`, which is built on the OpenAPI description that Atlassian
publishes; the caveats of that project apply here too.

**This SDK is tested with unit tests and against a local stub server, and its main operations against Bitbucket Cloud
itself. It sends its requests through `bitbucket-cloud-rest-client`. Verify the behavior of any operation you depend on
before using it in production. This library is new and not yet proven in production.**

This is an independent project. It is not made, endorsed or sponsored by Atlassian; "Bitbucket" and "Atlassian" are
trademarks of Atlassian, used here only to say what the library talks to.

## License

[MIT](LICENSE)
