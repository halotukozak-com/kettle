---
phase: 103-generic-receiver-default-bridge-erasure-fix
verified: 2026-10-27T09:25:00Z
status: passed
score: 4/4 must-haves verified
---

# Phase 103: kotlinx-html — Generic-Receiver Default-Bridge Erasure Fix Verification Report

**Phase Goal:** `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar`'s `$default` bridges resolve instead of being
skipped, by threading the generic receiver's own `TagConsumer` bound through the `$default` descriptor
computation instead of erasing it to `Object`.
**Verified:** 2026-10-27
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
| --- | --- | --- | --- |
| 1 | A RED-first regression fixture (bounded generic receiver / bounded dropped-param+return / unbounded control) demonstrates the `$default` skip before the fix and resolves correctly after it | ✓ VERIFIED | Fresh rerun of `:kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --rerun`: `tests="87" failures="0" errors="0"`, including all 3 named fixtures (`a $default forwarder erases a bounded generic receiver to its bound, not Object`, `...on a dropped parameter and the return to its bound`, `...keeps an unbounded generic receiver erased to Object`), no `<failure>` entries. Source read confirms `buildDefaultForwarder` (`RuntimeBackingSpec.kt:1661-1735`) threads one `typeParamBounds` map through all 5 `JvmDescriptors` call sites. |
| 2 | A fresh, cache-cleared derivation of the real `kotlinx-html-jvm:0.12.0` jar shows `skipped=0` `$default` entries for `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar` | ✓ VERIFIED | `rm -rf ~/.kettle/consumer-cache` + fresh `:kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*" --rerun`: `BUILD SUCCESSFUL`, `TEST-....xml` `tests="2" failures="0" errors="0"`; `grep -oE "kettle: expected [^<]*\$default\([^<]*?; skipped" ...xml` returns 0 matches. Source confirms the gate's `gapped`/`KOTLINX-HTML-GATE-GAP` pin is gone, replaced by a `noSkip` list covering all 13 names plus a repo-wide `kotlinx/html/...\$default(` sweep assertion and 6 positive `hasMethod` assertions for the measured omitted-default descriptors. |
| 3 | A real Scala 3 caller omits a defaulted trailing parameter on a generic-receiver tag builder, compiles under `-Werror`, runs on a real JVM with an asserted measured value | ✓ VERIFIED | Fixture `kotlinx-html-generic-receiver-omitted-trailing-block/` exists (`setup.properties` `expect=success`, `.scala` with `div("note")`/`p()`, `expected.check` = `true|true`, not `PLACEHOLDER`). Fresh, cache-cleared `:kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" --rerun` run twice independently: the fixture's dynamic test (`kotlinx-html-generic-receiver-omitted-trailing-block -- omitting the defaulted trailing parameters...`) printed `PASSED` both times. |
| 4 | A fresh run of the existing kotlinx-html/kotlinx-datetime/Arrow/http4k default-forwarder-dependent suites shows zero new regressions | ✓ VERIFIED | `103-GATE-EVIDENCE.md`'s own fresh 7-module gate (2515 tests, 0 failures/errors, 1 pre-existing standing skip) is consistent with this session's independent spot-checks: the full `ConsumerFixtureFactoryTest` run (102+ dynamic fixtures across http4k/koin-core/kotlin-logging/kotlinx-collections-immutable/kotlinx-datetime/kotlinx-html/kotlinx-serialization/ktor-client-core/moshi/okhttp/exposed-core, etc.) printed `PASSED` for every single dynamic test case in two separate fresh runs — zero printed `FAILED` testcases in either run. `git diff --stat d71ac0f1..ed8310f6 -- '*/src/main/*'` confirms only `RuntimeBackingSpec.kt` (8 insertions, 3 deletions) changed in production code across the whole phase. |

**Score:** 4/4 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
| --- | --- | --- | --- |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` | `buildDefaultForwarder` threads a `typeParamBounds` map through every `JvmDescriptors` call | ✓ VERIFIED | Direct read confirms `val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }` plus all 5 call sites (`methodDescriptor`, `LOAD_LEADING_PARAM` `descriptorOf`, `fullParamDescriptors` walk, return-type `descriptorOf`, `droppedParamDescriptors`) pass `typeParamBounds`; none passes `kotlincHost`. |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingSpecTest.kt` | RED-first regression tests (bounded receiver / bounded param+return / unbounded control) | ✓ VERIFIED | All 3 named tests present verbatim with the exact descriptor literals the plan specified; fresh run passes, 0 failures. |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` | whole-jar gate asserting the `$default` skips are gone | ✓ VERIFIED | `noSkip`/`noUnsupported` lists (13 names incl. `htmlVar`), sweep assertion, 6+ positive `hasMethod(` descriptor assertions, `assertEquals(2, htmlDefaultCollisions.size)` all present; fresh run green. |
| `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-generic-receiver-omitted-trailing-block/` | real-Scala-caller omitted-default proof | ✓ VERIFIED | Folder exists with `setup.properties` (`expect=success`), `.scala` (`div("note")`, `p()`), `expected.check` (`true|true`, measured, not placeholder); fresh run passes twice. |
| `.planning/phases/103-.../103-GATE-EVIDENCE.md` | SC re-confirmation, module runs, failure attribution, cross-library check, scope decisions, verdict | ✓ VERIFIED | Contains all required sections, three Scope Decisions, `PHASE103-GATE: PASS` verdict line. |
| `.planning/REQUIREMENTS.md` | HTMLDSL-03 ticked | ✓ VERIFIED | `- [x] **HTMLDSL-03**:` and `| HTMLDSL-03 | Phase 103 | Complete |` both present. |

### Key Link Verification

| From | To | Via | Status | Details |
| --- | --- | --- | --- | --- |
| `RuntimeBackingSpec.buildDefaultForwarder` | `JvmDescriptors.descriptorOf`/`methodDescriptor` `typeParamBounds` parameter | `typeParamBounds` passed at all 5 call sites | ✓ WIRED | Confirmed by direct source read; grep for `descriptorOf(`/`methodDescriptor(` inside the function shows every call passing `typeParamBounds`. |
| `RuntimeBackingSpecTest` new tests | `RuntimeBackingSpec.of(unit).defaultForwarders` | public entry point | ✓ WIRED | All 3 new tests call `requireNotNull(RuntimeBackingSpec.of(unit))` and read `.defaultForwarders`, not a hand-built `DefaultForwarder`. |
| `GenericOmittedTrailingBlockProbe.scala`'s `div("note")`/`p()` calls | derived `Gen_consumer_tags$package$`'s real `div$default`/`p$default` | runtime backing built by `buildDefaultForwarder` | ✓ WIRED | Fresh consumer-fixture run executes this exact call shape on a real JVM against the real, unmodified jar and asserts the measured value `true|true`, passing. |
| `KotlinxHtmlRealLibraryConsumerProofTest` gate | `d.skipped` | `declarationNameOf`-scoped none-match + repo-wide sweep | ✓ WIRED | Fresh XML's `system-out` contains zero `$default(` occurrences under `kotlinx/html/`; gate's own assertions pass. |
| `REQUIREMENTS.md` HTMLDSL-03 tick | `103-GATE-EVIDENCE.md` verdict | tick conditioned on verdict | ✓ WIRED | `PHASE103-GATE: PASS` line present; HTMLDSL-03 ticked `[x]`/`Complete` consistently with ROADMAP.md (`3/3 | Complete`) and STATE.md. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
| --- | --- | --- | --- | --- |
| HTMLDSL-03 | 103-01, 103-02, 103-03 | kotlinx-html's generic-receiver default-argument bridges resolve correctly against the real jar instead of erasing to `Object` | ✓ SATISFIED | All three plans declare `requirements: [HTMLDSL-03]`; `REQUIREMENTS.md` ticks it `[x]`/Complete, conditioned correctly on the gate's `PHASE103-GATE: PASS`. No orphaned requirements found — `REQUIREMENTS.md`'s own traceability table maps only HTMLDSL-03 to Phase 103. |

No orphaned requirements: cross-referencing `.planning/REQUIREMENTS.md`'s `Phase 103` mentions against the three plans' `requirements:` frontmatter shows only HTMLDSL-03, matching exactly.

### Anti-Patterns Found

None. `grep -nE "TODO|FIXME|XXX|HACK|PLACEHOLDER"` over the fix, the new unit tests, the gate test, and the new fixture's `.scala` file returns no matches (the one `PLACEHOLDER` convention mentioned in prose is the "never hand-write `expected.check`" rule, already correctly followed — the shipped `expected.check` contains the measured `true|true`, not the placeholder). No stray GSD phase/requirement-ID citations found in source comments (`grep -nE "Phase 10[0-9]|HTMLDSL|103-0"` over the test file and the `docs/FEATURE_PARITY.md` bullet returns 0 matches).

### Human Verification Required

None. All four ROADMAP success criteria are mechanically verifiable and were independently re-measured fresh in this session (not merely trusted from the phase's own SUMMARY/GATE-EVIDENCE files).

### Gaps Summary

No gaps. Independent, fresh re-verification (not relying on cached/UP-TO-DATE Gradle results — every relevant test was re-run with `--rerun` and, for the real-jar suites, with `~/.kettle/consumer-cache` cleared first) confirms:

1. The production fix (`RuntimeBackingSpec.buildDefaultForwarder` threading `typeParamBounds` through all 5 `JvmDescriptors` call sites) is present in the current codebase exactly as described, and is the only `*/src/main/*` change across the phase's full commit range.
2. The three RED-first unit regression tests exist and pass fresh (87/87 in the class, 0 failures).
3. The real-jar whole-jar gate (`KotlinxHtmlRealLibraryConsumerProofTest`) is green fresh with a cache-cleared derivation, and a direct `$default(` sweep over the fresh XML's `system-out` confirms zero skips under `kotlinx/html/`.
4. The new real-Scala-caller consumer fixture (`kotlinx-html-generic-receiver-omitted-trailing-block`) passes fresh against the real, unmodified jar, confirmed on two independent reruns.
5. Bookkeeping is internally consistent: `HTMLDSL-03` is ticked `Complete` in `REQUIREMENTS.md`, `Phase 103` is ticked `Complete` (3/3 plans) in `ROADMAP.md`, `STATE.md` reflects the closure, and `docs/FEATURE_PARITY.md`'s kotlinx-html bullet states the measured fact ("Omitting the trailing defaults themselves now works...") without leaking phase/requirement IDs — all commits (`70856a5d`, `4ed4395a`, `b8bc770d`, `ed8b5309`, `6d870ae1`, `57642027`, plus the three `docs(103-0N)` summary commits) resolve on `master`.

One transparency note for the record (not a gap): three separate Gradle test-task runs during this verification session hit infrastructure-level failures unrelated to test outcomes — a transient `java.io.EOFException` and a `java.nio.file.NoSuchFileException` while writing JUnit XML/binary results after all printed testcases had already reported `PASSED`, and once a Gradle daemon killed by this verifier's own stray `pkill` while cleaning up an earlier malformed background invocation. In every case, every individual dynamic/unit testcase printed in the console log showed `PASSED` with zero printed `FAILED` testcases (including the target fixture, confirmed passing twice independently); re-running the affected task without the glitch produced a clean `BUILD SUCCESSFUL` with matching JUnit XML. These are environment/tooling flakiness, not product regressions, and do not affect the PASS verdict.

---

*Verified: 2026-10-27*
*Verifier: Claude (gsd-verifier)*
