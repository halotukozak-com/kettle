# Phase 204 Plan 03: explicit API mode (second narrowing pass)

PR: halotukozak-com/kettle#217 (branch `explicit-api-mode`), merged by the user 2026-11-19T09:43:48Z as f68dc6b30. Commits: d6e82a698 (explicit API mode), 76f0e4709 (narrowing pass).

## Pass 1
`explicitApi()` in the `publishableModules` block; visibility chosen by name usage. User approved the diff.

## Pass 2 (compiler-verified narrowing)
Rule: every `public` declaration in kettle-util, kettle-model, kettle-mapper, kettle-metadata-frontend and kettle-tasty-emitter was made `internal`, then the whole build (`compileKotlin compileTestKotlin`, all modules incl. testkit) was recompiled and every declaration the compiler reported as inaccessible or exposed was made public again, until zero errors. Evidence is the compiler's symbol resolution; same-name declarations are promoted together, so the result can leave a few declarations public that are not needed (conservative).

Public to internal (public modifier counts in src/main, before to after): util 91 to 84 (7), model 173 to 169 (4), mapper 10 to 6 (4), metadata-frontend 62 to 32 (30), tasty-emitter 90 to 61 (29), gradle-plugin 25 to 21 (4 classes).

Gradle plugin: the four plugin, task and transform classes are internal; Gradle reaches them through the plugin descriptor and reflection and an internal Kotlin class is still public in bytecode. Abstract input properties stay public (internal members get mangled names that break Gradle's property decoration).

Registrar: `KettlePluginRegistrar` and `KettleCommandLineProcessor` are public classes with public no-arg constructors in bytecode (javap), proven by a new service loader test in PluginRegistrarTest (8 tests, 0 failures). `TastyAttributionMain.main` kept public (launched by name via `java -cp`).

Stays public: model and util value types and helpers used across modules, emitter API consumed by consumer and compiler plugin, interface members (not allowed to be internal), operators required public by collection literals (`NonEmptyList.of`), `ZipFile` constructor.

## Verified locally
Whole-build main and test compile, ktlintCheck, detektMain/Test/TestFixtures/RedPathCheck, ratchet script (baseline of kettle-metadata-frontend regenerated), sbt and Mill plugin compile, feature-showcase Kotlin library, PluginRegistrarTest.

## CI outcome at merge
Status rollup of the PR head: 15 SUCCESS, 1 SKIPPED, 1 without a conclusion at merge time (the report-collection job); no failing job. Test suites other than PluginRegistrarTest ran only in CI.

## Not verified here
No `API-DIFF.md` was regenerated for the second narrowing pass; the counts above come from the compiler-driven pass itself. Plan 204-02 (guard and closure) depends on this plan and is now unblocked.
