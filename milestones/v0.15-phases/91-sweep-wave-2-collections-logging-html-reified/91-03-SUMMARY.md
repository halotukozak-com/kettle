---
phase: 91-sweep-wave-2-collections-logging-html-reified
plan: 03
subsystem: testing
tags: [kotlinx-html, scala3, consumer-proof, receiver-lambda, tasty-collision, default-argument]

# Dependency graph
requires:
  - phase: 89-foundation-candidate-lock-harness
    provides: "kotlinxHtmlProbe Configuration + kettle.kotlinxHtmlJvm.files system property, already wired in kettle-testkit/build.gradle.kts"
provides:
  - "Real, derived kotlinx-html-jvm-0.12.0 jar proven through a real Scala 3 consumer: createHTML's own Boolean defaults and TagConsumer's plain interface members pass; the library's own receiver-lambda tag-builder DSL is measured unreachable from Scala for three independent, precisely pinned reasons"
  - "A corrected, more robust declarationNameOf helper that actually parses this project's two real skip/mapperUnsupported message shapes (the copied precedent helper silently produced a false-clean gate on first write)"
affects: [91-05-closing-disclosure, docs/FEATURE_PARITY.md]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "When a receiver-lambda DSL's extension-function sugar is unreachable from Scala, drive the same underlying library machinery through the type's own plain, non-extension interface/class members instead, to still get a genuine value-asserted pass on the parts of the derivation that ARE sound"
    - "A gate test's own string-parsing helper must be verified against the REAL measured message shape for the library under test, not trusted on the strength of a sibling library's precedent -- the shape varies per skip-reason category (plain FQN prefix vs. 'expected <fqn>.<member>$default(...), but ...; skipped' vs. UnsupportedFeature.render()'s own differently-shaped text)"

key-files:
  created:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt
    - .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-html.md
  modified: []

key-decisions:
  - "Verdict PARTIAL, not FULL PASS or BLOCKED: 2 of 6 planned assertions pass as genuine value checks (createHTML's own Boolean defaults, TagConsumer's plain interface members), recovered by bypassing the broken receiver-lambda sugar entirely; the remaining 4 are isolated, named, pinned gap tripwires, never fixed, per the milestone's scope override."
  - "The plan's own must_haves.truths assumption -- that html, its classes default, and createHTML's defaults would 'all still genuinely, value-asserted reachable' with only body/div/p affected -- is corrected by direct measurement: html's own classes default is ALSO affected (same $default-skip mechanism, plus two of its own FIDELITY-01 mapperUnsupported entries), and html's full-arity, non-default call is unreachable too, for a third, independent reason (a hyphenated-source-file package-object name with no matching backing .class). Only createHTML and TagConsumer.finalize() are genuinely unaffected."
  - "Fixed the copied declarationNameOf helper mid-execution: its original logic (copied verbatim from AtomicfuRealLibraryConsumerProofTest's precedent) does not parse kotlinx-html's own 'kettle: expected <fqn>.<member>\$default(<descriptor>), but ...; skipped' shape at all, so the FIRST version of the gate test passed with a false-clean read (it silently checked the wrong substring). Rewrote the helper to handle both that shape and UnsupportedFeature.render()'s differently-shaped '<kind> <Container>.<name>: <description>' text, then re-ran the gate test, which correctly failed until rewritten as a measured-split assertion (clean vs. gapped) rather than a blanket 'none skipped' claim the real report already contradicted."

patterns-established:
  - "A gap-pinning test for a derivation-level skip can still gate the exact declaration name and count against the real report (not just the Scala-compile-time symptom), citing the project's own existing tracking category (FIDELITY-01) when the mapper's own mapperUnsupported narrative already names the mechanism."

requirements-completed: [COMMUNITY-09]

# Metrics
duration: ~2h (includes merging in missed upstream phase-89/90/91 planning commits via git merge --ff-only, then extensive empirical measurement of 3 distinct real engine gaps)
completed: 2026-10-20
---

# Phase 91 Plan 03: kotlinx-html real-library consumer proof Summary

**kotlinx-html's own receiver-lambda tag-builder DSL is measured unreachable from Scala for three independent reasons (a cross-package duplicate-toplevel-definition collision, html's own overload loss already tracked as FIDELITY-01, and a hyphenated-source-file package-object name with no backing class); 2/6 planned assertions recover a genuine pass by calling createHTML and TagConsumer's own plain members directly, verdict PARTIAL.**

## Performance

- **Duration:** ~2h (including an unplanned `git merge --ff-only master` to pick up phases 89-91's planning docs and Phase 90's deliverables, which were missing from this worktree's branch at dispatch time)
- **Completed:** 2026-10-20
- **Tasks:** 2/2 completed
- **Files modified:** 2 (both created)

## Accomplishments
- Derived the real, unmodified `kotlinx-html-jvm-0.12.0.jar` through the production `DerivedJarAssembler`
  (headline jar only, zero extra Kotlin-`@Metadata` siblings) and measured the full report (291
  frontEndDiagnostics, 275 skipped, 85 mapperUnsupported, 251 derived `.tasty` entries) before any assertion.
- Built a gate test that classifies all six smoke-test call sites (`createHTML`, `html`, `body`, `div`, `p`,
  `finalize`, plus `htmlObject`/`htmlVar`) against that real report EXACTLY, rather than asserting a blanket
  "none skipped" the report itself already contradicts.
- Value-asserted, on a real JVM, two genuine passes that bypass the library's broken extension-function sugar
  entirely: `createHTML()`'s own two Boolean defaults forward correctly (proven via `TagConsumer.finalize()`
  equality), and `TagConsumer`'s own plain interface members (`onTagContent`/`finalize()`) render real
  content.
- Found and precisely pinned three independent, real engine gaps (none fixed, per the milestone's scope
  override):
  1. Nearly every generated tag name declared BOTH generically (`Gen_consumer_tagsKt`, bound to any
     `TagConsumer`) AND specifically (a per-container/per-letter facade such as `Gen_tags_hKt.body` /
     `Gen_tag_groupsKt.div`) is unreachable from Scala: at derivation time each one's own `$default`
     reduced-arity bridge is `skipped`; at Scala-compile time dotty's own TASTY unpickler refuses to merge
     the two same-named top-level declarations from the two separate `$package` units the instant either
     name is referenced at all. Confirmed identically for `body` and `div`.
  2. `html` itself has no duplicate sibling, but has two overloads sharing the same leading defaulted
     `classes` parameter; a Scala call supplying a block -- with `classes` present, omitted, or the block
     entirely empty -- always resolves against the `(String,String)` sibling instead, under every tested
     call shape including full, non-default arity. The derivation report's own `mapperUnsupported` list
     already names this precisely, under the project's own already-tracked `FIDELITY-01` category.
  3. The ONE `html` overload Scala can still select compiles cleanly under `-Werror` but throws
     `NoClassDefFoundError` at real JVM execution: its derived package-object backing class is named from
     the Kotlin source file's own literal, un-sanitized, hyphenated name
     (`Gen$minusconsumer$minustags$package$`), which has no real backing `.class` entry in the derived jar;
     the real JVM facade class is `Gen_consumer_tagsKt` (Kotlin's own hyphen-to-underscore sanitization).

## Task Commits

Each task was committed atomically:

1. **Task 1+2 (combined -- see Deviations): derive, gate, value-assert, and pin the measured gaps** - `58040eaa` (test)
2. **Task 2 output: evidence file with the §10 row and the PARTIAL verdict** - `8112cf0f` (docs)

No separate plan-metadata commit beyond this SUMMARY, per the standing project override for this milestone:
this plan touches no STATE.md/ROADMAP.md/REQUIREMENTS.md and makes no `gsd-tools` state-mutating call.

## Files Created/Modified
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` -
  Flat consumer-proof class: derives the real headline jar, a gate test that classifies all six smoke-test
  call sites against the real report, two genuine value-asserted passes bypassing the broken DSL sugar
  (`DefaultsProbe`, `TagConsumerProbe`), and four isolated gap-pinning tripwire tests (`NestedProbe`,
  `DivProbe`, `HtmlBlockProbe`, `HtmlStringOverloadProbe`).
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-html.md` - Measured
  call shapes, the derivation report's header/counts plus every entry matching the six gated declarations,
  the call-site gate result, the 6-row smoke table, all three gaps found (quoted verbatim), the template §10
  evidence row, and the single verdict line `KOTLINX-HTML-VERDICT: PARTIAL`.

## Decisions Made
- Verdict is **PARTIAL**: 2 of 6 planned assertions pass (both by calling `createHTML`/`TagConsumer`'s own
  plain members directly, never the broken extension-function sugar), the other 4 are pinned, named gaps.
  Not FULL PASS (the library's own canonical receiver-lambda DSL -- the entire reason it was swept -- does
  not work at all from Scala). Not BLOCKED (derivation itself succeeds cleanly, and 2 genuine assertions ARE
  reachable).
- Corrected the plan's own `must_haves.truths` assumption with direct measurement: `html`'s own `classes`
  default is ALSO unreachable (not just `body`/`div`/`p` as the plan assumed going in), and `html`'s
  full-arity call is unreachable too, for a third, independent reason. Documented as a correction in the
  evidence file rather than silently narrowing scope.
- Fixed the copied `declarationNameOf` helper mid-execution (own test-authoring bug, not an engine gap): its
  original logic, copied from `AtomicfuRealLibraryConsumerProofTest`'s precedent, does not parse this
  library's own `"kettle: expected <fqn>.<member>$default(<descriptor>), but ...; skipped"` message shape,
  so the FIRST version of the gate test passed with a false-clean read. Rewrote it to handle both that shape
  and `UnsupportedFeature.render()`'s differently-shaped text, then rewrote the gate test itself from a
  blanket "none skipped" assertion into a measured-split assertion (clean vs. gapped) once the corrected
  parser proved the blanket claim false.

## Deviations from Plan

### Auto-fixed Issues (Rule 1/3 -- own test-authoring bugs, not Kettle engine gaps)

**1. [Rule 1 - Bug] `declarationNameOf` did not parse this library's own skip-message shape**
- **Found during:** Task 1, first gate-test run
- **Issue:** The helper, copied verbatim from an existing precedent, assumed every skip/mapperUnsupported
  message put the declaration name as the FIRST token after `"kettle: "`. kotlinx-html's own skip messages
  are shaped `"kettle: expected <fqn>.<member>$default(<descriptor>), but ...; skipped"` (declaration sits
  right before `$default(`), and `UnsupportedFeature.render()`'s shape is `"<kind> <Container>.<name>:
  <description>"` (no `"kettle: "` prefix at all; declaration sits right before `": "`). Neither matched the
  copied logic, so the gate test's forbidden-term check silently passed even though `html`/`body`/`div`/`p`
  were genuinely present in the real report.
- **Fix:** Rewrote `declarationNameOf` to detect and handle both real shapes via regex, verified against
  the actual measured message text for both `d.skipped` and `d.mapperUnsupported`.
- **Files modified:** the test file.
- **Commit:** `58040eaa`

**2. [Rule 3 - Blocking] Kotlin raw-string `$default` regex literal needed `${'$'}` interpolation-escaping, twice**
- **Found during:** Task 1, iterating on the regex fix
- **Issue:** A raw triple-quoted Kotlin string still treats a bare `$identifier` as template interpolation
  regardless of a preceding backslash; the first fix attempt (`${'$'}default`) compiled but produced an
  unescaped regex `$` (an end-of-input anchor), so the pattern silently matched nothing.
- **Fix:** `\${'$'}default` -- a literal backslash character followed by the interpolation-escaped dollar,
  producing the real two-character regex escape `\$` the pattern needs.
- **Files modified:** the test file.
- **Commit:** `58040eaa`

**3. [Rule 3 - Blocking] This worktree's branch was missing phases 89-91's planning docs and Phase 90's deliverables entirely**
- **Found during:** before Task 1, attempting to read the plan/research/template files named in
  `files_to_read`
- **Issue:** The worktree branch sat at commit `8268d0d8` (Phase 88's own last commit), while `master` had
  already advanced to `cc61b4c2` with Phases 89, 90, and 91's planning docs plus Phase 90's own delivered
  consumer-proof tests -- none of which existed in this worktree. This matches the project's own documented
  hazard (`kettle-gsd-phase-workflow`: "An isolated worktree branches from whatever commit it was created on
  ... before dispatching, confirm the plan commit is in each worktree's history").
- **Fix:** `git merge --ff-only master` (the branch had zero commits of its own, so this was a pure,
  zero-risk fast-forward -- confirmed `git status` clean before merging, and the merge resolution was a
  straight fast-forward, not a real merge).
- **Files modified:** none beyond the fast-forward itself (no conflicts).
- **Commit:** n/a (fast-forward, no new commit created).

---

**Total deviations:** 3 auto-fixed (2 Rule 1/3 own test-authoring bugs, 1 Rule 3 environment/dispatch gap).
None is a Kettle engine gap; all are documented here for traceability. Separately, THREE real engine gaps
were found and DISCLOSED (not fixed) per the milestone's scope override -- see "Gaps found" in the evidence
file.

## Issues Encountered
- The initial empirical measurement cycle was extensive: the first naive probe design (mirroring the exact
  shape `createHTML().html { body { p { +"Hello" } } } }` the plan itself specified) surfaced a confusing,
  seemingly-contradictory set of compile errors across multiple call shapes before the three distinct,
  independent root causes (cross-package collision, html's own overload loss, and the hyphenated
  package-object name) were each isolated and confirmed separately via targeted single-call probes.
- A false "it works" signal from the very first NestedProbe run (the outer `html { ... }` call appeared to
  compile cleanly) turned out to be a dotty error-cascade artifact: once the SAME call was re-tested with an
  error-free inner body, the outer call itself failed too. Confirmed by testing with an entirely empty lambda
  body, which still failed identically -- ruling out "the inner error suppressed an unrelated outer error" as
  a coincidence and confirming the outer `html{block}` call is unconditionally broken.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- 91-05 (closing disclosure) can cite all three gaps directly from `91-EVIDENCE-kotlinx-html.md`'s "Gaps
  found" section for its `docs/FEATURE_PARITY.md` rows: (1) a cross-package duplicate-toplevel-definition
  collision for any Kotlin top-level function name declared in two separate source files within the same
  package; (2) an overload-selection loss when two sibling functions share a leading defaulted parameter but
  differ in a later parameter's type (already tracked as `FIDELITY-01`, now confirmed against a second real
  library); (3) a derived package-object backing-class name that fails to sanitize a hyphenated Kotlin source
  file name the way Kotlin's own JVM compiler does, producing a real `NoClassDefFoundError` at runtime for
  any hyphenated-filename-derived facade.
- No blockers for 91-01, 91-02, or 91-04 (also wave 1): this plan's files are fully disjoint from theirs, and
  this plan touched no shared fixture, no `build.gradle.kts`, and no `*/src/main/*` file.

---
*Phase: 91-sweep-wave-2-collections-logging-html-reified*
*Completed: 2026-10-20*

## Self-Check: PASSED

- FOUND: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt
- FOUND: .planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-html.md
- FOUND commit: 58040eaa
- FOUND commit: 8112cf0f
- Fresh `--rerun` of `:kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*"` at HEAD: `BUILD SUCCESSFUL`, 7/7 PASSED, JUnit XML `tests="7" failures="0" errors="0"`.
- `git diff --stat cc61b4c2..HEAD -- '*/src/main/*' '*.gradle.kts' docs/`: empty.
