# Documentation

The pages are in two parts: a user guide for people who want to use Kettle in a build, and a contributor part for
people who work on Kettle itself. [`COMPATIBILITY.md`](COMPATIBILITY.md) belongs to both parts.

## User guide

- [`guide/supported.md`](guide/supported.md) — what Kettle supports, at a glance.
- [`guide/overview.md`](guide/overview.md) — how Kettle turns a Kotlin JVM library into TASTy a Scala 3 compiler
  reads natively: the problem, the modules and the generation paths.
- [`guide/usage.md`](guide/usage.md) — a practical adoption guide, one subsection per build tool that has a working
  delivery path.
- [`guide/configuration.md`](guide/configuration.md) — the settings an adopter can change: cache root and tool
  repository.
- [`guide/troubleshooting.md`](guide/troubleshooting.md) — what a refusal looks like, the `kettleDoctor` task and the
  known rough edges.
- [`guide/feature-parity.md`](guide/feature-parity.md) — what Kettle supports today, what is deferred and what is a
  permanent boundary.
- [`guide/unsupported-constructs.md`](guide/unsupported-constructs.md) — what Kettle refuses to translate, why, and
  what it would take to lift each refusal.
- [`COMPATIBILITY.md`](COMPATIBILITY.md) — which Kotlin and Scala 3 versions are tested.

## Contributor part

- [`contributing/architecture.md`](contributing/architecture.md) — the shared pipeline stage by stage, caching,
  classpath substitution per build tool, scope locks and the version matrix.
- [`contributing/modules.md`](contributing/modules.md) — every module in the repository, its responsibility and its
  dependency rules.
- [`contributing/publishing.md`](contributing/publishing.md) — the Maven coordinates of every artifact and plugin, what is
  not published, and how to check them locally.
- [`contributing/ci.md`](contributing/ci.md) — what `.github/workflows/ci.yml` runs and when.
- [`contributing/test-pins.md`](contributing/test-pins.md) — tests that lock behaviour which is not the target, and
  the marker that lists them.
- [`contributing/performance.md`](contributing/performance.md) — the rules that keep growth with input size in
  check, each with its measured evidence and the test that guards it.
- [`contributing/tasty-version-target.md`](contributing/tasty-version-target.md) — the TASTy version Kettle emits.
- [`contributing/version-configuration.md`](contributing/version-configuration.md) — the Kotlin and Scala 3 versions
  the repository builds and tests against, and the properties that set them.
- [`COMPATIBILITY.md`](COMPATIBILITY.md) — which Kotlin and Scala 3 versions are tested.
