# Phase 141: COMMENT-02 — Comment-Citation Re-sweep - Research

**Researched:** 2026-11-07
**Domain:** Repo-wide comment/KDoc hygiene sweep (Kotlin + Scala sources)
**Confidence:** MEDIUM — the shape taxonomy and the major over-reach traps are HIGH confidence (verified by reading
real file contents), but the exact final site count is explicitly NOT fully hand-verified line-by-line (that would
mean manually reviewing ~130 individual hits, which this pass did a representative/statistical sweep of, not an
exhaustive one — see "Open Questions"). Treat the numbers below as a corrected, evidence-backed re-estimate, not a
final count. The planner/executor must re-grep at execution time per `kettle-measurement-first-planning`.

<user_constraints>
## User Constraints (from CONTEXT.md)

No CONTEXT.md exists for this phase (`find .planning/phases/141-comment-02-comment-citation-re-sweep -iname '*CONTEXT*'` returned nothing). The binding constraints are instead the ROADMAP.md Phase 141 section and REQUIREMENTS.md's COMMENT-02 entry, both quoted in full below and treated as locked.

### Locked (from ROADMAP.md Phase 141 + REQUIREMENTS.md COMMENT-02)
- Strip comment-citation residuals **outside** v0.20 COMMENT-01's 15 already-cited sites, per `kettle-code-comment-hygiene`.
- Real comments/KDoc get the citation stripped (keep only the non-obvious "why"); string literals (assertion messages, etc.) are left untouched — hygiene skill's rule 4 treats them as code, not comments.
- `ConsumerJarProofTest.kt`'s "former 3.3.8" block: only the real comment is edited; the two assertion-message string-literal lines are explicitly left alone (**this research corrects the cited line numbers — see below**).
- A fresh repo-wide re-grep for the residual shapes, outside the protected string-literal set and outside COMMENT-01's 15 sites, must return zero matches when the phase closes.
- A real before/after test re-run for every touched module must produce identical pass/fail/skip counts (comment-only edits).
- Depends on nothing; independent of every other v0.21 phase (Phases 131-140).

### Claude's Discretion (not pinned by ROADMAP/REQUIREMENTS)
- Exact wave/plan split (by module vs. by shape vs. one sweep + one closing re-grep).
- How literally to apply hygiene rule 1 ("Remove GSD IDs ... from comments") to a comment that cites a requirement ID while describing a genuinely still-open external gap (e.g. `VARARG-01` inside `Http4kConsumerProofTest.kt`'s KDoc) — see "Open Questions".

### Deferred Ideas (OUT OF SCOPE for this phase)
- Renaming backtick test-method-name identifiers that embed a requirement ID or phase number (e.g. `` fun `...SUSPEND-02`() ``). Confirmed by v0.20 Phase 128's own `deferred-items.md` (item (a), "History-flavored test method names") as a larger, unscoped sweep — COMMENT-02's own REQUIREMENTS.md text never names this shape either.
- Renaming/editing evidence-file **basename string-literal arguments** passed to `recordEvidence`/`MultiFileEvidence.record`/etc. (e.g. `"26-04-mill-1x-attempt-failed.txt"`). Phase 128 `deferred-items.md` item (a) says explicitly: "Renaming any of these would orphan the committed archived evidence under `.planning/milestones/`". These are code (function-call arguments), not comments.
- The `[TAG-NN]` println/log-tag prefixes (`[CSPIKE-01]`, `[CPARITY-01]`) — Phase 128 `deferred-items.md` item (a) already classified these as "diagnostic prefixes on real `println` output, not comments."
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| COMMENT-02 | Comment-citation residuals outside v0.20 COMMENT-01's 15 cited sites — evidence-file basenames, `[TAG-NN]` log tags, requirement IDs inside KDoc/assertion messages, evidence-path pointers, and `ConsumerJarProofTest.kt`'s 3 "former 3.3.8" strings — stripped per `kettle-code-comment-hygiene`. | See "Summary", "Scope Correction #1 (the REQUIREMENTS.md shape list is itself over-broad)", "Real, Freshly-Measured Count", and "Code Examples" below. The research found that two of the five shapes literally named in COMMENT-02's own REQUIREMENTS.md text (evidence-file basenames, `[TAG-NN]` tags) are **not** comments at all under `kettle-code-comment-hygiene` rule 4, and must stay out of scope — this is the single most important correction for the plan to encode. |
</phase_requirements>

## Summary

The original research estimate ("~103 genuine comment/KDoc requirement-ID citations across 67 files") is the right
*order of magnitude* but is not reliable at the file/line level, and this phase's own REQUIREMENTS.md description
over-states scope in two specific, verifiable ways. A fresh repo-wide regex sweep for requirement-ID-shaped tokens
(`[A-Z][A-Z0-9]+-[0-9]{2}`) across every `*.kt`/`*.scala` file outside `build/` and `.planning/` found 307 raw hits
in 2,996 source files. After classifying each hit by its syntactic context (real `//`/`/** */` comment vs. string
literal vs. backtick test-method identifier), the breakdown is:

- **116 lines are real comments/KDoc** (candidate in-scope), across **70 distinct files**.
- **145 lines are string literals** (assertion messages, `println` diagnostic prefixes, and — critically — real
  program-behavior diagnostic-tracking-ID constants such as `UnsupportedFeature.kt`'s own
  `INNER_CLASS("inner class", "INNER-01")` enum field, whose string value flows into the derivation engine's own
  skip-diagnostic text at runtime). **All out of scope** per hygiene rule 4; several of these would be **behavior
  changes**, not comment-only edits, if touched.
- **46 lines are backtick test-method-name identifiers** (e.g. `` fun `...DEFARG-03, inverted by 14-04`() ``).
  **Out of scope** — not named by COMMENT-02's own REQUIREMENTS.md text, and explicitly deferred as its own
  unscoped sweep by v0.20 Phase 128's `deferred-items.md`.

On top of the 116 comment lines, a separate grep for `evidence/<file>.txt` path pointers *embedded in KDoc prose*
(a different shape than the basename-argument shape) found **8 more genuine comment lines across 3 files not
already in the 70** (`TastyDump.kt`, `KmpLibraryMetadataSkewTest.kt`, `KettleDoctorCrossToolTest.kt`), bringing the
file total to **73** and the comment-line total to **124** before the false-positive correction below.

**Scope Correction #1 (REQUIREMENTS.md's own shape list is over-broad):** COMMENT-02's REQUIREMENTS.md text lists
"evidence-file basenames" and "`[TAG-NN]` log tags" as things to strip "per `kettle-code-comment-hygiene`." Both
are **wrong to strip**: a repo-wide grep (below) found 49 evidence-file-basename occurrences, every one of them a
string-literal **function-call argument** (e.g. `.recordEvidence("26-04-mill-1x-attempt-failed.txt")`), and all 7
`[TAG-NN]` occurrences are string-literal `println(...)` prefixes. Hygiene rule 4 explicitly protects both ("A
`require()` or error-message string literal is code, not a comment"), and v0.20 Phase 128's own
`deferred-items.md` already reached this exact conclusion for the same two shapes when it first found them. The
REQUIREMENTS.md wording appears to have copied Phase 128's residual-census item *names* without copying its
*verdict* (deferred, not actionable). **The plan must not re-open these two shapes as strip targets.**

**Scope Correction #2 (the regex over-matches real external identifiers):** Manual review of the 116 comment-shaped
hits found two confirmed false positives that match the GSD-ID regex shape by coincidence but are not GSD
citations at all: **`SIP-54`** (Scala Improvement Process proposal 54 — the real Scala-language extension-method
overload-resolution rule, referenced correctly and repeatedly as the technical reason an assertion exists) and
**`JVM-17`** (JDK 17, the JVM version that made `sealed` class loading throw `IncompatibleClassChangeError` — a
real technical fact, not a citation). `SIP-54` alone accounts for 16 of the 116 comment lines; removing it drops
two files (`ExtensionShapeAcceptanceTest.kt`, `ArrowExtensionFunctionAcceptanceTest.kt`) to **zero** real citations
once their other hits are independently confirmed to be string literals / test names (verified by direct re-read,
below). This is exactly the trap `kettle-code-comment-hygiene` itself names: "a real identifier or version number
is not a citation." **No other `SIP-`/`JEP-`/`JSR-`/`RFC-`-style external-identifier shape was found elsewhere in
the repo** (confirmed by a separate targeted grep).

**Net corrected estimate:** roughly **100-110 genuine in-scope comment/KDoc citation lines across ~70 files**
(124 raw comment-shaped lines, minus at least 17 confirmed false positives, minus at least 2 files that drop to
zero). This is close to the original ~103/67 estimate in aggregate, but the *set of files and lines it actually
corresponds to* is measurably different once false positives are removed — the planner must not treat the original
estimate's file list (if one exists) as authoritative; re-derive it from the grep commands below.

**Primary recommendation:** Split the sweep by module (`kettle-compiler-plugin` carries the large majority: 37 of
70 files), review every hit by hand against the four exclusion categories named above before editing, and close
with one repo-wide re-grep plus the two-worktree JUnit-XML-diff procedure already established by
`kettle-gradle-build-hygiene` for "before/after identical test counts" proofs.

## Real, Freshly-Measured Count

All commands run from the repo root on 2026-11-07, against the live tree (`git status --short` showed only the two
unrelated untracked `.planning/notes/*.md` files noted in this session's git status — no dirty source files).

### Shape 1 — requirement-ID-style citations (`[A-Z][A-Z0-9]+-[0-9]{2}`, e.g. `COMMENT-01`, `DEDUP-09`, `FIDELITY-07`)

```bash
grep -rnoE '\b[A-Z][A-Z0-9]{1,15}-[0-9]{2}\b' --include="*.kt" --include="*.scala" . \
  | grep -v "/build/" | grep -v "/.planning/"
```
**307 raw hits, 307 unique `file:line:token` tuples, 306 distinct `file:line` lines** (one line had 2 tokens).

Classified by context (real comment line vs. string literal vs. backtick test name), using:
```bash
awk -F: '{
  content=$0; sub(/^[^:]*:[^:]*:/, "", content);
  trimmed=content; sub(/^[ \t]+/, "", trimmed);
  if (trimmed ~ /^fun `/) print "TEST_METHOD_NAME";
  else if (trimmed ~ /^\/\//) print "COMMENT_LINE";
  else if (trimmed ~ /^\*[^\/]/ || trimmed ~ /^\*$/) print "COMMENT_KDOC_CONT";
  else if (trimmed ~ /^\/\*\*/) print "COMMENT_KDOC_START";
  else if (content ~ /`[^`]*-[0-9][0-9][^`]*`\(\)/) print "TEST_METHOD_NAME";
  else if (content ~ /"[^"]*[A-Z][A-Z0-9]+-[0-9][0-9][^"]*"/) print "STRING_LITERAL";
  else print "OTHER (manually re-check -- found 15, all turned out to be TEST_METHOD_NAME on inspection)";
}' <lines-file> | sort | uniq -c
```

| Class | Count | In scope? |
|---|---|---|
| `COMMENT_LINE` (`//...`) | 30 | Candidate yes |
| `COMMENT_KDOC_CONT` (`* ...`) | 84 | Candidate yes |
| `COMMENT_KDOC_START` (`/** ...`) | 2 | Candidate yes |
| `STRING_LITERAL` | 145 | **No** — code, rule 4 |
| `TEST_METHOD_NAME` (incl. 15 initially mis-bucketed, all confirmed `fun \`...\`(` on inspection) | 46 | **No** — not named by COMMENT-02, deferred by Phase 128 precedent |

**116 comment-shaped lines, across 70 distinct files.**

Per-module breakdown of the 70 files / 116 lines:

| Module | Files | Comment lines |
|---|---|---|
| `kettle-compiler-plugin` | 37 | 68 |
| `kettle-tasty-emitter` | 14 | 23 |
| `kettle-testkit` | 9 | 11 |
| `kettle-gradle-plugin` | 5 | 8 |
| `kettle-mapper` | 3 | 3 |
| `kettle-sbt-plugin` | 1 | 2 |
| `kettle-mill-plugin` | 1 | 1 |

### Shape 2 — evidence-path pointers embedded in KDoc prose (`evidence/<name>.txt`)

```bash
grep -rnoE 'evidence/[A-Za-z0-9._-]+\.(txt|check)' --include="*.kt" --include="*.scala" . \
  | grep -v "/build/" | grep -v "/.planning/"
```
**8 hits**, all inside real `*`-prefixed KDoc lines (confirmed by reading context):
- `kettle-tasty-emitter/.../support/TastyDump.kt:47` → `evidence/35-01-tasty-core-decision.txt`
- `kettle-metadata-frontend/.../KmpLibraryMetadataSkewTest.kt:223` → `evidence/70-02-metadata-skew-preflight.txt`
- `kettle-testkit/.../Http4kConsumerProofTest.kt:292,307,370,536` → `evidence/37-04-lens-rung3-scala-3.8.4.txt` (4×)
- `kettle-testkit/.../Http4kConsumerProofTest.kt:654` → `evidence/34.1-05-routing-dsl-classdef-probe.txt`
- `kettle-gradle-plugin/.../spike/KettleDoctorCrossToolTest.kt:258` → `evidence/58-06-doctor-cross-tool.txt`

3 of these files (`TastyDump.kt`, `KmpLibraryMetadataSkewTest.kt`, `KettleDoctorCrossToolTest.kt`) are **not** among
the 70 Shape-1 files — add them. `Http4kConsumerProofTest.kt` is already counted (it has the `VARARG-01` KDoc hit
from Shape 1, line 637; these 5 evidence-path lines are additional, separate sites in the same file).

**Running total: 73 distinct files, 124 comment-shaped lines (116 + 8), before false-positive correction.**

### Shape 3 — `[TAG-NN]` println/log tags — OUT OF SCOPE (confirmed code, not comments)

```bash
grep -rnoE '\[[A-Z][A-Z0-9]+-[0-9]{2}\]' --include="*.kt" --include="*.scala" . \
  | grep -v "/build/" | grep -v "/.planning/"
```
7 hits, all `println("[CSPIKE-01] ...")` / `println("[CPARITY-01] ...")` string-literal prefixes in
`ConsumerJarProofTest.kt` (6) and `CoreSurfaceProofTest.kt` (1). Zero of these are comments. **Do not touch** —
matches Phase 128's own prior finding verbatim.

### Shape 4 — evidence-file basename string-literal arguments — OUT OF SCOPE (confirmed code, not comments)

```bash
grep -rnoE '"[0-9]{1,3}(\.[0-9]+)?-[0-9]{2}-[A-Za-z0-9_-]+\.(txt|check|tasty)"' --include="*.kt" --include="*.scala" . \
  | grep -v "/build/" | grep -v "/.planning/"
```
**49 hits**, every one a string-literal argument to `recordEvidence`/similar in `kettle-gradle-plugin`'s
`src/test/.../spike/*.kt` files (`MillClasspathOverrideProbeTest.kt`, `ShadowMavenRepoProbeTest.kt`,
`MillPluginArrowValidationTest.kt`, `MillPluginCacheNoOpTest.kt`, `MillPluginHostileNeighborTest.kt`,
`MillPluginPurityTest.kt`, `MillPluginSubstitutionTest.kt`, `SbtBspExportProbeTest.kt`,
`SbtHostileNeighborProbeTest.kt`, `SbtMajorVersionSplitProbeTest.kt`, `SbtPluginArrowValidationTest.kt`,
`SbtPluginCacheNoOpTest.kt`, `SbtPluginHostileNeighborTest.kt`, `SbtPluginPurityTest.kt`,
`SbtPluginSubstitutionTest.kt`, `SbtToolClasspathIsolationProbeTest.kt`, `SbtZincRecompileSetProbeTest.kt`,
`ScalaCliExportMillTest.kt`, `ScalaCliExportSbtTest.kt`, `SpikeHarnessSmokeTest.kt`, `MillBspExportProbeTest.kt`).
Zero of these are comments. **Do not touch** — renaming orphans archived evidence under `.planning/milestones/`,
per Phase 128's own `deferred-items.md`.

### Shape 5 — bare `Phase NN` mentions outside `.planning/` — all confirmed TEST_METHOD_NAME, out of scope

```bash
grep -rnoE '\bPhase [0-9]+(\.[0-9]+)?\b' --include="*.kt" --include="*.scala" . \
  | grep -v "/build/" | grep -v "/.planning/"
```
10 hits (excluding one evidence spike file archived under `.planning/milestones/`). All 10, verified by reading
each one's context, are inside backtick test-method names (`` fun `...Phase 4...`() ``, `` fun `...Phase 37)`() ``,
etc.) — zero are comments. **Out of scope**, same reasoning as Shape-1's `TEST_METHOD_NAME` bucket.

### Scope Correction #2, in detail — confirmed false positives inside the 116 comment-shaped lines

```bash
grep -rnoE '\b(SIP|JEP|JSR|RFC)-[0-9]+\b' --include="*.kt" --include="*.scala" . \
  | grep -v "/build/" | grep -v "/.planning/" | awk -F: '{print $NF}' | sort | uniq -c
```
`30 SIP-54` (repo-wide, across all three shapes combined — comments, test names, and one string literal). Within
just the 116 comment-shaped lines, **16 are `SIP-54`** and **1 is `JVM-17`** (both confirmed real, non-GSD external
identifiers by reading context — see "Code Examples"). After removing these and re-checking the two files whose
*only* comment hits were `SIP-54`:

- `kettle-tasty-emitter/.../ExtensionShapeAcceptanceTest.kt`: re-grepped directly for every `[A-Z]+-[0-9]{2}` hit —
  **100% are `SIP-54`**. Zero real citations remain. **Drop from scope entirely.**
- `kettle-compiler-plugin/.../ArrowExtensionFunctionAcceptanceTest.kt`: re-grepped directly — hits are `EXT-02`
  (inside a backtick test name, line 172), `SIP-54` ×3 (comments, lines 196/203/205), `FIDELITY-07` (inside an
  assertion-message string literal, line 237). Zero real comment citations remain. **Drop from scope entirely.**

Both other files carrying `SIP-54` (`ExtensionGroundTruthTest.kt`, `ExtensionAmbiguityAcceptanceTest.kt`) retain
**other, confirmed-real** citations in comments (`EXT-02` at `ExtensionGroundTruthTest.kt:145`; `EXT-02` and
`VERSCFG-04` in `ExtensionAmbiguityAcceptanceTest.kt`'s comments) — these two files stay in scope, just with fewer
total lines than the raw grep suggested.

**This correction was not exhaustively re-applied to the remaining ~68 files / ~91 lines** in the time budget of
this research pass — see "Open Questions" for the explicit instruction to the planner/executor on how to finish
this check (it is mechanical: re-read each hit's surrounding 2 lines, same as the two worked examples above).

## Confirmed: `ConsumerJarProofTest.kt`'s "former 3.3.8" lines — the cited line numbers have drifted

File: `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt` (confirmed the only file
with this basename in the repo via `find . -name "ConsumerJarProofTest.kt" -not -path "*/build/*"`).

```bash
grep -n "3.3.8\|former" kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt
```

Real current line numbers (re-read directly, 2026-11-07) — **the REQUIREMENTS.md/ROADMAP.md citation of
"lines 259/287/316" has drifted by 1-5 lines since it was first measured**:

| Cited (stale) | Real (current) | Content | In scope? |
|---|---|---|---|
| 259 | **260** | `assertTrue(fieldResult.success, "MEASURED divergence from the former 3.3.8 leg, ...")` — assertion-message string literal (lines 258-263) | **No** — string literal, rule 4 |
| 287 | **288-292** (a real 5-line `//` comment block, not a single line) — `// The Java-interop shape (getX(), real on the unpatched .class): on the former 3.3.8 leg it compiled and executed, since 3.3.8 ignored the bare .tasty entirely and parsed the class as plain Java. ...` | real comment | **Yes** — the one real comment, strip the historical "former 3.3.8"/"on the former X leg" phrasing per hygiene rule 1 ("change-history phrases"), keep the technical "why" (what 3.9.0 does differently and why) |
| 316 | **317** | `assertFalse(javaShapeResult.success, "MEASURED divergence from the former 3.3.8 leg, ...")` — assertion-message string literal (lines 315-321) | **No** — string literal, rule 4 |

This confirms ROADMAP SC2's framing is directionally right (exactly 1 of 3 sites is in scope) but the plan must cite
the **current** line range (288-292), not 287, and must re-read the file again immediately before editing (per
`kettle-measurement-first-planning`: "Re-measure a cited line range after any earlier phase... has touched the same
function" — even though no phase has touched this file since, the drift already happened once between the original
census and this research pass, so it can happen again before execution).

## Classification taxonomy (the phase's main over-reach risk)

| Shape | Example | In scope? | Why |
|---|---|---|---|
| Real `//` or `/** */` comment/KDoc naming a GSD requirement ID, plan number, or phase number | `// EXT-02 ground truth` | **Yes** | Matches hygiene rule 1 exactly |
| Real comment citing a GSD ID while describing a currently-still-open external engine gap | `* carries its OWN distinct, VARARG-01-owned blocker instead` (`Http4kConsumerProofTest.kt:637`) | **Yes, but see Open Questions** | Still a literal GSD-ID citation inside a comment; hygiene rule 1 has no carve-out for "but it's about a real external gap" — strip the ID token, keep the technical description |
| Assertion-message / `check()` / `require()` string literal containing a GSD ID or history phrase | `"MEASURED divergence from the former 3.3.8 leg..."` | **No** | Hygiene rule 4: string literals are code |
| `println` diagnostic-prefix string literal (`[TAG-NN]`) | `println("[CSPIKE-01] bare .tasty ...")` | **No** | Same as above; also Phase 128 precedent |
| Evidence-file basename passed as a function argument | `.recordEvidence("26-04-mill-1x-attempt-failed.txt")` | **No** | Code (an argument), and renaming orphans archived evidence (Phase 128 precedent) |
| Backtick test-method-name identifier containing a GSD ID or phase number | `` fun `...SUSPEND-02`() `` | **No** | Identifier, not a comment; not named by COMMENT-02's own REQUIREMENTS.md text; explicitly deferred as a separate, larger sweep by Phase 128 |
| Enum-constructor / data-class string-literal field that is itself a real runtime diagnostic-tracking value | `UnsupportedFeature.kt:45` `INNER_CLASS("inner class", "INNER-01")` | **No — and touching it is a BEHAVIOR CHANGE** | This string is read at runtime and appears in real skip-diagnostic output other tests assert against verbatim (e.g. `ConstructorDefaultMappingTest.kt:218`'s `"[default argument; tracked as FIDELITY-01]"` assertion). It looks exactly like a stale citation but is load-bearing production code. |
| A GSD-ID-shaped token that is actually a real external identifier | `SIP-54` (Scala Improvement Process 54), `JVM-17` (JDK 17) | **No** | False positive in the regex; hygiene skill's own warning: "a real identifier or version number is not a citation" |

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| Finding every citation shape | A single hand-written regex trusted blindly | The 5 separate greps above, each followed by a manual per-hit context read | A single over-broad regex (`[A-Z][A-Z0-9]+-[0-9]{2}`) silently matches real external identifiers (`SIP-54`) and real runtime diagnostic strings (`INNER-01` as an enum field value); each hit needs eyes on it, exactly as `kettle-code-comment-hygiene` itself instructs |
| Proving a comment-only diff | Trusting `git diff --stat` line counts alone | `git diff -U0 <base> HEAD -- <files>` filtered to `+`/`-` lines, confirming every changed line is a comment/KDoc/blank line (hygiene rule: "Verify a comment-only edit") | A line-count-only diff can hide an accidental string-literal edit on a line adjacent to a comment edit |
| Proving identical test behavior before/after | Comparing only aggregate `N tests completed` console counts | The two-worktree + per-`<testcase>` JUnit-XML diff procedure already established in `kettle-gradle-build-hygiene` ("For a phase-wide before/after proof...") | Aggregate counts can mask one test flipping PASS→FAIL while another unrelated one flips the other way; this repo's own skill already names this exact failure mode |

## Common Pitfalls

### Pitfall 1: Treating REQUIREMENTS.md's own shape list as ground truth
**What goes wrong:** Planning strip-edits for `[TAG-NN]` tags or evidence-file basenames because COMMENT-02's own
REQUIREMENTS.md text names them.
**Why it happens:** The requirement text was written from Phase 128's residual-census item *names*, without
carrying forward that census's own verdict (deferred, not strippable).
**How to avoid:** Apply hygiene rule 4 (string literals are code) to every candidate site regardless of what the
requirement text calls it; cross-check against Phase 128's `deferred-items.md` before editing any site that
resembles one it already classified.
**Warning signs:** An edit that changes a `println(...)` argument or a `recordEvidence(...)` argument string.

### Pitfall 2: Treating every `[A-Z]+-[0-9]{2}` regex hit inside a `//`/`*` line as a real citation
**What goes wrong:** Stripping `SIP-54` or `JVM-17` out of a comment, which deletes real technical content (a
Scala-language proposal number or a JDK version fact the comment depends on for its meaning).
**Why it happens:** The regex shape is identical to a GSD requirement ID; nothing distinguishes them syntactically.
**How to avoid:** Read the sentence. If the ID is followed by "multi-source extension resolution", "the Scala 3
extension-method...", or similar language about the Scala/JVM *language/runtime* rather than about *this engine's
own history*, it's an external identifier — leave it.
**Warning signs:** The two already-confirmed cases, `SIP-54` and `JVM-17`; watch for the same pattern with any
other `XX-NN` token that isn't in `REQUIREMENTS.md`'s historical requirement-ID vocabulary (grep
`.planning/REQUIREMENTS.md` for the exact token before deciding).

### Pitfall 3: Editing a diagnostic-tracking string constant because its value looks like a citation
**What goes wrong:** Editing `UnsupportedFeature.kt`'s `"INNER-01"`/`"FIDELITY-01"`/etc. enum-constructor string
arguments (or any of the other ~20 `UnsupportedFeature` entries carrying the same shape), which changes the real
skip-diagnostic text the derivation engine emits and that other tests assert against verbatim.
**Why it happens:** These strings are string-literal GSD-ID tokens, same shape as a stale comment citation.
**How to avoid:** Hygiene rule 4 already covers this ("A `require()` or error-message string literal is code, not a
comment") — but it is easy to forget this also covers enum/data-class constructor arguments, not just
`assertTrue`/`require` messages. Grep `UnsupportedFeature.kt` and any sibling data class with a similar
`(humanName, trackingId)` shape before starting, and exclude every hit inside `src/main` entirely from this sweep
(the sweep's job is comments, and this file's main-source citations are not comments).
**Warning signs:** Any edit under `*/src/main/*` at all — per `kettle-test-authoring`'s own RED-first discipline
check, a pure comment-hygiene phase should produce `git diff --stat <pre-phase-base>..HEAD -- '*/src/main/*'`
showing **zero** changes, unless a genuine main-source *comment* (not a string literal) is found. Spot-check: this
research's Shape-1 sweep found comment-shaped hits in exactly one `src/main` file,
`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — but every one of its hits is
inside KDoc *above* an enum entry (e.g. `/** ... */` then `INNER_CLASS("inner class", "INNER-01"),`), not the
string literal itself; the KDoc prose above each entry is a legitimate in-scope comment-hygiene target, the enum
constructor argument on the next line is not. Treat them as two separate edits in the same file.

### Pitfall 4: Line-citing a stale line number
**What goes wrong:** Editing the wrong line in `ConsumerJarProofTest.kt` because the plan carries forward
"line 287" from REQUIREMENTS.md/ROADMAP.md instead of the measured current "lines 288-292".
**Why it happens:** Line numbers drift as unrelated phases touch the file (or, in this case, drifted between the
original census and this research pass with no identified intervening phase — the census method itself may have
undercounted by a line or two).
**How to avoid:** Re-run `grep -n "3.3.8\|former"` on the live file immediately before editing, per
`kettle-measurement-first-planning`.

## Code Examples

### The one real comment citation in `ConsumerJarProofTest.kt` (lines 288-292, current)
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ConsumerJarProofTest.kt:288-292 (read 2026-11-07)
// The Java-interop shape (getX(), real on the unpatched .class): on the former 3.3.8 leg it
// compiled and executed, since 3.3.8 ignored the bare .tasty entirely and parsed the class as
// plain Java. On 3.8.4/3.9.0, once the .tasty resolves, it eclipses the class's real Java-interop
// shape entirely at compile time -- `getX` is no longer visible either, because ToyKModule's own
// TASTY never declared it.
```
A compliant rewrite keeps the current-rule statement, drops the "on the former 3.3.8 leg" change-history framing
(hygiene rule 1):
```kotlin
// The Java-interop shape (getX(), real on the unpatched .class): once the .tasty resolves on
// 3.8.4/3.9.0, it eclipses the class's real Java-interop shape entirely at compile time --
// `getX` is no longer visible either, because ToyKModule's own TASTY never declared it.
```

### A real external identifier that must NOT be touched (`ExtensionGroundTruthTest.kt:10-14`)
```kotlin
// Source: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ExtensionGroundTruthTest.kt:10-14 (read 2026-11-07)
/**
 * The Scala 3 extension-method TASTY shapes Kettle's pickler must reproduce, plus a
 * ground-truth proof that SIP-54 multi-source extension resolution is genuinely LIVE (not just compiled) on
 * both matrix legs, and that a real name+receiver collision is still correctly diagnosed.
 */
```
`SIP-54` here names the real Scala-language proposal the test is about, not a Kettle requirement ID — leave it. If
the same KDoc block also happens to carry a real stale GSD citation elsewhere (this file's line 145, `EXT-02`),
only that token is stripped.

### A diagnostic-tracking string constant that looks like a citation but is behavior (do not touch)
```kotlin
// Source: kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:43-45 (read 2026-11-07)
    /**
     * ...
     */
    INNER_CLASS("inner class", "INNER-01"),
```
The KDoc above is a comment-hygiene candidate. The `"INNER-01"` argument on the `INNER_CLASS(...)` line is NOT —
it is read at runtime by the skip-diagnostic renderer and asserted against verbatim elsewhere (for example
`kettle-mapper/.../ConstructorDefaultMappingTest.kt:218`:
`assertTrue(rendered.contains("[default argument; tracked as FIDELITY-01]"), ...)`). Editing it changes program
output, which `kettle-test-authoring`'s before/after identical-count gate would catch as a real regression, not a
comment-only change.

## Module / File Breakdown (for wave planning)

The 73 candidate files (70 requirement-ID-shaped + 3 evidence-path-only, minus the 2 confirmed-zero files from
Scope Correction #2, net 71) split by module as follows. This is the natural wave-split axis: each module compiles
and tests independently, matching `kettle-gradle-build-hygiene`'s own "compile per step, test once at the end"
discipline for a pure refactor sweep.

| Module | Candidate files | Notes |
|---|---|---|
| `kettle-compiler-plugin` | 36 (37 minus `ArrowExtensionFunctionAcceptanceTest.kt`, confirmed zero) | Largest cluster by far; almost entirely `src/test/kotlin/dev/kettle/plugin/*AcceptanceTest.kt`/`*GroundTruthTest.kt`/`*RoundTripTest.kt` |
| `kettle-tasty-emitter` | 14 (incl. `support/TastyDump.kt`), minus `ExtensionShapeAcceptanceTest.kt` (confirmed zero) = 14 net (13 +1 new) | `src/test/kotlin/dev/kettle/emitter/*` plus one `support/` file |
| `kettle-testkit` | 9 + 1 new (`KmpLibraryMetadataSkewTest.kt` lives in `kettle-metadata-frontend`, not `kettle-testkit` — correct module placement) | `src/test/kotlin/dev/kettle/testkit/consumer/*ConsumerProofTest.kt` family |
| `kettle-metadata-frontend` | 1 new (`KmpLibraryMetadataSkewTest.kt`) | Not previously counted in the ~67-file estimate |
| `kettle-gradle-plugin` | 5 + 1 new (`KettleDoctorCrossToolTest.kt`) = 6 | `support/KettleSampleProject.kt`, `support/KettleConsumerSampleProject.kt`, `spike/BspProbeSupport.kt`, `spike/KettleDoctorCrossToolTest.kt`, `ScalaConsumerDependencyTest.kt`, `ArrowTransformAcceptanceTest.kt` |
| `kettle-mapper` | 3 | `DataClassMappingTest.kt`, `KotlinToScala3MapperTest.kt`, `SuspendMappingTest.kt` |
| `kettle-sbt-plugin` | 1 | `src/main/scala/dev/kettle/sbt/KettlePlugin.scala` — **this is a `src/main` Scala file**, not a test; confirm it is a comment (not a string), it's a small plugin source |
| `kettle-mill-plugin` | 1 | `src/dev/kettle/mill/KettleModule.scala` — also `src/main`-equivalent (Mill's non-standard source layout) |

Note the two `src/main`/plugin-source files (`KettlePlugin.scala`, `KettleModule.scala`) deserve their own small
plan slice: editing comments in production Gradle/sbt/Mill-plugin source still needs the module to compile
afterward, same as any other production file — don't bundle them into a "test-only, no compile needed" assumption.

**Recommended split:** one plan (or wave) per module cluster above, sized roughly:
1. `kettle-compiler-plugin` (36 files) — large enough to be its own plan/wave, possibly split further into 2 batches of ~18 by subpackage/filename range if the executor's turn budget is a concern (see `repo-wide-pattern-sweep`'s own fan-out-sizing warning).
2. `kettle-tasty-emitter` (14 files) + `kettle-mapper` (3 files) — small enough to combine.
3. `kettle-testkit` (10 files, incl. the `ConsumerJarProofTest.kt`/`Http4kConsumerProofTest.kt` special-cased sites) + `kettle-metadata-frontend` (1 file).
4. `kettle-gradle-plugin` (6 files) + `kettle-sbt-plugin` (1) + `kettle-mill-plugin` (1).
5. Closing plan: repo-wide re-grep (all 5 shapes above) returns zero unexplained matches, plus the before/after
   test re-run across every touched module.

## No File Overlap Found With Phase 131's or Phase 136's Production-Code Work

Checked explicitly (per the task's instruction), even though ROADMAP.md states Phase 141 has no formal dependency
on either:

- **Phase 136** (DEDUP-09/10 + TESTUTIL-01) touches: `ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`,
  `ClassFileEditorTest.kt` (DEDUP-09, withdrawn/deferred per `136-01-PLAN.md`'s own withdrawal), plus 5
  `kettle-testkit` files + 1 `kettle-consumer` file for `classNodeOf`/`metadataAnnotation`/
  `reconstructMetadataAnnotation` dedup (DEDUP-10), plus a new `kettle-util` test-fixtures source set
  (TESTUTIL-01). **None of these appear in the 71-file COMMENT-02 candidate list.**
  `ModuleFacadeRuntimeBackingTest.kt` specifically DOES carry 6 requirement-ID-shaped hits (`FIDELITY-13` ×2,
  `VALCLASS-01` ×4) but every one is inside a backtick test-method name, confirmed out of scope for COMMENT-02 —
  so even though the file is untouched by COMMENT-02, there is no risk either way.
- **Phase 131** (COMMUNITY2-01 foundation) touches `buildSrc/src/main/kotlin/KettleGradleHelpers.kt` and sets up
  net-new library acceptance tests under `kettle-testkit` for 8 new libraries (ktor, kotest, mockk, okio,
  sqldelight, arrow-fx-coroutines, kotlinx-io, clikt) that do not exist yet. **Zero overlap** — those test files
  don't exist in the current tree for COMMENT-02 to have found citations in.

**Conclusion:** safe to run COMMENT-02 fully in parallel with Phases 131-140, as ROADMAP.md already states.

## Before/After Test Re-run Mechanism (this repo's existing convention)

This repo already has a named, repeatable procedure for "prove behavior is unchanged" — `kettle-gradle-build-hygiene`'s "For a phase-wide before/after proof" section. Reuse it verbatim rather than inventing a new one:

1. Run the same module set in **two detached worktrees**: one at the phase's pre-change base commit, one at HEAD
   (after all comment edits land): `git worktree add --detach wt-base <PHASE_BASE_SHA>` and
   `git worktree add --detach wt-head HEAD`.
2. In each worktree, run `./gradlew :MODULE:test --rerun --continue` **one module at a time** (not combined — a
   combined multi-module `--rerun --tests` invocation can silently report `UP-TO-DATE` for one module).
3. Extract `classname`, `name`, and PASS/FAIL/SKIP for every `<testcase>` from each
   `build/test-results/test/TEST-*.xml` on both sides; sort; `diff`.
4. Pass criterion: **identical output** between base and HEAD (this phase adds no new tests, so there should be
   zero diff at all — stricter than the general "apart from tests the phase added" rule for other phases).
5. Confirm every module's `BUILD` line agrees on both trees, and that XML timestamps are fresh (confirms `--rerun`
   actually re-executed, not cached).
6. Remove both worktrees (`git worktree remove wt-base wt-head`) and confirm with `git worktree list`.

Quick per-plan-commit gate (not the full phase gate): `./gradlew :MODULE:compileTestKotlin --rerun` immediately
after each file's edit (comment-only edits can still break compilation if a `/**/` block comment is left
unterminated or a line continuation is mis-joined — see `repo-wide-pattern-sweep`'s warning about sweeps leaving
continuation lines at column 0). Full `:MODULE:test --rerun` once per module at the end of that module's batch, not
per file.

Verify comment-only-ness of the diff itself before committing, per hygiene's own rule:
```bash
git diff -U0 <phase-base> HEAD -- <changed files> | grep -E '^[+-]' | grep -v '^[+-][+-][+-]'
```
Every remaining line should be a comment (`//`, `*`, `/**`), KDoc, or blank — if any line starts with real code
syntax, stop and investigate before committing.

## Validation Architecture

### Test Framework
| Property | Value |
|---|---|
| Framework | JUnit 5 (Jupiter), via Gradle's built-in `test` task, confirmed by every file in the candidate list being a `@Test fun` JUnit5 class |
| Config file | Per-module `build.gradle.kts`; no root-level JUnit config file found |
| Quick run command | `./gradlew :MODULE:compileTestKotlin --rerun` (per-file compile check after each edit) |
| Full suite command | `./gradlew :MODULE:test --rerun --continue` (per module, in the two-worktree before/after procedure above) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| COMMENT-02 | Every comment/KDoc edit is comment-only (no behavior change) | diff-based structural check | `git diff -U0 <base> HEAD -- <file> \| grep -E '^[+-]' \| grep -v '^[+-][+-][+-]'` then manual read | ✅ (uses existing `git`, no new file needed) |
| COMMENT-02 | Every touched module's test suite is behaviorally identical before/after | integration (full module suite, two-worktree diff) | `./gradlew :MODULE:test --rerun --continue` on `wt-base` and `wt-head`, then diff JUnit XML | ✅ (existing modules/tests; no new fixture needed — this phase adds zero new tests by design) |
| COMMENT-02 | The final repo-wide re-grep for all 5 shapes (minus the 2 excluded) returns zero unexplained matches | smoke / repo-grep | The 5 `grep` commands in "Real, Freshly-Measured Count" above, re-run at close | ✅ |

### Sampling Rate
- **Per file edit:** read the hit in context, classify against the taxonomy table, edit only if real comment/KDoc.
- **Per module batch:** `./gradlew :MODULE:compileTestKotlin --rerun` (or `:compileKotlin`/`:compileScala` for the
  two `src/main` plugin files), commit with an explicit pathspec per hygiene's own convention.
- **Per wave/plan close:** `./gradlew :MODULE:test --rerun --continue` on that wave's modules.
- **Phase gate:** full two-worktree JUnit-XML diff across every touched module, plus the closing repo-wide re-grep.

### Wave 0 Gaps
None — existing test infrastructure (JUnit5 + Gradle) covers all phase requirements; this phase adds zero new
tests by design (comment-only edits must not change test counts).

## Open Questions

1. **Does hygiene rule 1 ("Remove GSD IDs... from comments") have an implicit carve-out for a citation that names a
   still-open external gap, rather than this code's own history?**
   - What we know: `Http4kConsumerProofTest.kt:637`'s KDoc says "...carries its OWN distinct, VARARG-01-owned
     blocker instead..." — `VARARG-01` is a real, currently-Pending requirement ID naming a real unfixed gap this
     test's negative control is about, not a change-history narration about this code.
   - What's unclear: the hygiene skill's rule 1 is written as an unconditional "remove GSD IDs" rule with no
     exception named for this case; v0.20 Phase 128 flagged the exact same site and explicitly left it to a later
     sweep without resolving the judgment call.
   - Recommendation: strip the bare `VARARG-01` token from the prose (replace "VARARG-01-owned" with "a known"),
     keep every word of the substantive technical description intact — this satisfies rule 1's letter while losing
     zero information, mirroring rule 2's "keep a bare pointer... e.g. `(proof: <TestName>)`" pattern for the
     closest analogous case the skill does carve out an exception for. Treat this as the template for any other
     "cites an open gap's requirement ID" site the sweep finds.

2. **Was Scope Correction #2's false-positive check (SIP-54/JVM-17) exhaustive?**
   - What we know: confirmed by direct re-read for 4 files (`ExtensionShapeAcceptanceTest.kt`,
     `ExtensionGroundTruthTest.kt`, `ExtensionAmbiguityAcceptanceTest.kt`, `ArrowExtensionFunctionAcceptanceTest.kt`)
     and one `JVM-17` instance (`SealedObjectJvm17AcceptanceTest.kt`). Confirmed no other `SIP-`/`JEP-`/`JSR-`/`RFC-`
     shaped false positive exists repo-wide.
   - What's unclear: whether any of the remaining ~68 files' ~91 comment-shaped hits contain a *different*,
     not-yet-recognized false-positive pattern (a real version number, a real external spec number not matching
     the 4 prefixes checked, a real class/package name that happens to fit the shape).
   - Recommendation: the executor/planner must re-read every hit's surrounding 2 lines before editing (this is
     cheap — one `sed -n` per hit) and apply the same test used here: "is this identifier in `REQUIREMENTS.md`'s
     historical vocabulary, or does the surrounding sentence describe Kettle's own development history (in scope)
     versus a real external fact about Scala/JVM/a third-party library (out of scope)?" Do not skip this step by
     trusting this research's 70/116 raw count as pre-verified for every file.

3. **Exact final in-scope count.**
   - What we know: raw comment-shaped lines = 124 (116 + 8); confirmed false positives/zero-files found so far
     remove at least 17 lines and 2 files, giving a provisional ~107 lines / ~71 files.
   - What's unclear: the true final number, pending the per-hit review named in Open Question 2.
   - Recommendation: the plan should NOT hard-code "103" or "107" or "116" as a target count anywhere in its
     acceptance criteria. State the acceptance criterion as "the closing re-grep returns zero unexplained matches"
     (already ROADMAP SC3's own framing) rather than any specific number — the number is a planning input for
     sizing waves, not a correctness target.

## Sources

### Primary (HIGH confidence — direct repo reads, 2026-11-07)
- `.planning/REQUIREMENTS.md` (COMMENT-02 entry, lines ~106-118)
- `.planning/ROADMAP.md` (Phase 141 section, lines ~888-926; "Split out 2026-11-07" context, lines ~608-610)
- `.planning/STATE.md` (tail, confirming no newer session has touched Phase 141)
- `.planning/phases/128-build-hygiene-semantic-helper-comment-cleanup/deferred-items.md` (the full residual census item (a), the precedent for excluding `[TAG-NN]`/evidence-basenames/test-method-names)
- `.claude/skills/kettle-code-comment-hygiene/SKILL.md` (full text, all 8 bullet rules)
- `~/.claude/skills/repo-wide-pattern-sweep/SKILL.md` (full text — this is a user-global skill, not a project skill; confirmed present via `find ~/.claude/skills`)
- `.claude/skills/kettle-measurement-first-planning/SKILL.md` (full text)
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md` (full text — before/after two-worktree JUnit-XML-diff procedure, "Citation cleanup" section)
- `.claude/skills/kettle-test-authoring/SKILL.md` (full text — "Comments state the why, not the phase or the change history" section, RED-first `src/main` diff-empty check)
- Direct reads of: `kettle-testkit/.../ConsumerJarProofTest.kt` (lines 245-335), `kettle-testkit/.../Http4kConsumerProofTest.kt` (lines 620-645), `kettle-testkit/.../CoreSurfaceProofTest.kt` (lines 95-110), `kettle-model/.../UnsupportedFeature.kt` (lines 40-55), `kettle-tasty-emitter/.../ExtensionGroundTruthTest.kt` (lines 10-16), `kettle-compiler-plugin/.../SealedObjectJvm17AcceptanceTest.kt` (lines 90-97), `kettle-compiler-plugin/.../ArrowExtensionFunctionAcceptanceTest.kt` (full grep + context), `kettle-mapper/.../ConstructorDefaultMappingTest.kt` (lines 216-218), plus ~15 other spot-checked files (`KettleSampleProject.kt`, `Main.scala`, `ArrowOptionAcceptanceTest.kt`, `KotlinToScala3MapperTest.kt`, `EnumShapeAcceptanceTest.kt`, 10 `Phase NN` test-method-name hits).
- Live `grep`/`awk` output from this session (all commands reproduced verbatim in "Real, Freshly-Measured Count" above), run against the actual working tree.

### Secondary (MEDIUM confidence)
- None — no WebSearch or Context7 lookups were needed; this is a pure internal-repo grep/read task, not a library/API question.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Shape taxonomy (what counts as a comment vs. string literal vs. identifier): HIGH — directly verified by reading real file contents for every category and sub-case named above.
- Exact final site/file count: MEDIUM — the raw regex counts are exact and reproducible, but the manual false-positive review was representative (covering the two confirmed-false-positive identifier families and ~5 files in depth), not exhaustive across all ~71 files. Flagged explicitly in "Open Questions."
- Module/wave split: HIGH — derived directly from the measured file list and this repo's own module-compile-independence convention.
- Before/after verification mechanism: HIGH — reused verbatim from this repo's own existing, previously-proven `kettle-gradle-build-hygiene` skill, not invented.
- No-overlap-with-131/136 finding: HIGH — checked against each named file list explicitly.

**Research date:** 2026-11-07
**Valid until:** Short — re-grep immediately before planning if any other v0.21 phase (131-140) lands a commit on the same tree first, since those phases' sweeps (especially Phase 132/133's library acceptance tests) could themselves introduce new comment citations that the planner should fold into the same closing re-grep. 7-14 days outer bound for a stable repo state.
