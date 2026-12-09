---
phase: 211-arrow-ctor-01-nonpublic-constructor
verified: 2026-12-09
status: partial
verdict: PARTIAL
score: 2/3 PASS (criterion 1 documentation weak), criterion 3 proven on fixtures only, not on real NonEmptyList/NonEmptySet
requirements: [ARROW-07]
---

# Phase 211 (ARROW-CTOR-01) Verification

Verified against `origin/main` bf01e61b7 in a detached worktree (removed afterwards). The work was delivered as plan 151-63 (PR #101, merge fff46e536, ancestor of origin/main); Phase 211 has no plans of its own.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | Decision (`internal` -> `private[pkg]`, 2026-11-15) recorded; approximation documented | PARTIAL | Decision recorded in `211-CONTEXT.md` ("DECIDED by the user 2026-11-15 ...") and the ROADMAP section. Docs: `docs/guide/unsupported-constructs.md:45` says "An `internal` constructor gives a `private[<package>]` `apply`" and `docs/guide/features.md:31` says "an `internal` value class constructor ships as `private[<package>]`". Neither states the approximation itself (package-scoped vs module-scoped, so a same-package caller in another module can construct the value). `grep -i "module-scoped\|module scope\|per module\|whole package"` on the page: no match. `docs/UNSUPPORTED_CONSTRUCTS.md` named by the criterion does not exist (151-63 SUMMARY already notes the path deviation). |
| 2 | `value-class-ctor` cause is 0 in consumer and source lanes | PASS | `~/gsd-dashboard/arrow-failures.json` (generated 2026-11-26, origin_main 0f343b6a2): string `value-class-ctor` occurs 0 times in the whole file; lanes `consumer-arrow-core` refused 0, `plugin-source` refused 1 (cause `reified` only). Caveat: the census is 13 days old and I did not re-run the real-library lanes; the fixture run below re-checks the mechanism. |
| 3 | Construction through the derived factory compiles and runs for NonEmptyList and NonEmptySet | PARTIAL | Proof is on stand-in fixtures, not the real Arrow classes. `./gradlew :kettle-compiler-plugin:test --no-daemon --tests '*PluginDeriveFixtureFactoryTest*'` (Scala 3.9.0 only, no -PscalaTestVersion): BUILD SUCCESSFUL, 978 tests, 1 skipped, 0 failures, 0 errors. Relevant fixtures all PASSED: `unsup151-63-internal-ctor-same-package`, `-sub-package` (each plus `-jar`), `-other-package-rejected` (plus `-jar`, scalac rejects as designed), `unsup151-63-control-private-ctor`, and `generic-vc-collection-smoke` (+`-jar`; `Nel`/`Nes` with `internal constructor`, mirroring NonEmptyList/NonEmptySet). The same-package fixture calls `UserId("u1")` and `Count(3)` from Scala and runs to `u1|4` under `-Werror`. The generic smoke only builds `Nel` through Kotlin `nelOf` and `toNonEmptyListOrNull`; no Scala consumer calls the generic `Nel(...)`/`Nes(...)` factory directly. No test in the repo constructs the real `arrow.core.NonEmptyList`/`NonEmptySet` from Scala through the derived `apply` (`ArrowConsumerProofTest` only mentions them in a comment). I did not run the Scala 3.3.9 / 3.10.1 legs. |

## Code check

`kettle-mapper/.../CompanionSynthesis.kt:306` sets `privateWithin = pkg.takeIf { decl.primaryConstructorVisibility == KVisibility.INTERNAL }` in `mapValueClassCompanion`; wired through the `privateWithin` carrier in `Scala3Tree.kt` and the pickler (151-63 SUMMARY). Private constructors and root-package classes stay refused (control fixture passes).

## Gaps

1. Docs do not state the package-vs-module approximation (criterion 1). Add one sentence to `docs/guide/unsupported-constructs.md` next to line 45.
2. No test builds a real-shaped generic NonEmptyList/NonEmptySet through the Scala-side derived `apply` (extend `generic-vc-collection-smoke` with `Nel(List(...))`/`Nes(Set(...))` in `Consumer.scala`, or add a real arrow-core proof call).
3. Census is dated 2026-11-26; a refresh would confirm `value-class-ctor` stays 0 at current main.
4. ROADMAP wording points at a nonexistent `docs/UNSUPPORTED_CONSTRUCTS.md`; fix the path.

## Requirements

ARROW-07: mechanism delivered and fixture-proven; not tickable until gaps 1 and 2 are closed (or the owner accepts the fixtures and the two doc lines as sufficient).
