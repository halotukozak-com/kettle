---
phase: 211-arrow-ctor-01-nonpublic-constructor
verified: 2026-12-11
status: passed
verdict: PASS
score: 3/3
requirements: [ARROW-07]
---

# Phase 211 (ARROW-CTOR-01) Verification

History: 2026-12-09 verified PARTIAL (proof on stand-in fixtures only, docs weak). Re-verified 2026-12-11 against `origin/main` a33728501 in a detached worktree (removed afterwards), against the current roadmap criteria.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | Decision (`internal` maps to `private[pkg]`, 2026-11-15) recorded; approximation documented | PASS | Decision in `211-CONTEXT.md` ("DECIDED by the user 2026-11-15"). `docs/guide/unsupported-constructs.md` (value class section) says an `internal` constructor gives a `private[<package>]` `apply` and states the module versus package approximation (the roadmap text still named the old `docs/UNSUPPORTED_CONSTRUCTS.md`; corrected). |
| 2 | The `value-class-ctor` cause is 0 | PASS for the arrow-core jar, NOT re-measured for the source lane | The consumer fixtures that derive the real arrow-core-jvm-2.2.3 jar log `skipped (0)` and `mapperUnsupported (0)` (`arrow-nonempty-list-members`, `arrow-nonempty-list-set-derived-factory`, fresh run 2026-12-11); the refusal text "primary constructor is not public" occurs 0 times in that run. The dashboard census of 2026-12-09 also holds 0 occurrences. The from-source `community/arrow-core` lane was not run. |
| 3 | Construction through the derived factory compiles and runs for NonEmptyList and NonEmptySet | PASS | `arrow-nonempty-list-set-derived-factory` PASSED on the real jar (both built through the `private[arrow.core]` factory under `-Werror`, read back). Plugin fixtures `unsup151-63-*` (7: same-package, sub-package, other-package rejected, private control, plus `-jar` twins) and `generic-vc-collection-smoke` (+`-jar`) PASSED. |

## Not shown

- The from-source `community/arrow-core` lane (needs scala-cli and a published Kettle).
- Scala 3.3.9 and 3.10.1 legs; the runs used the default Scala only.
