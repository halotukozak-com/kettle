# Phase 43 Gate Evidence — Feature Parity Tables (Grounded Audit)

**Measured:** 2026-09-18 (plans 43-01 through 43-04, same continuous track) · **Requirements:** DOCS-04,
DOCS-05.

This is Phase 43's designated closing-plan gate (43-04), backing all four of `ROADMAP.md`'s "### Phase 43"
success criteria. Every quoted line below comes from a committed file under
`.planning/phases/43-feature-parity-tables-grounded-audit/evidence/`, or from a real, reproducible command run
against `docs/FEATURE_PARITY.md`'s own committed state — never a paraphrase presented as measurement.

---

## SC1 — every Supported row cites a real, existing evidence file

**ROADMAP criterion (verbatim):** "Every row in the new 'Supported' table cites a real, existing
`GATE-EVIDENCE.md` file or a locatable module source file (path + symbol), never just a requirement ID with no
grounding artifact named."

Citations live inline in each row's own Mechanism-or-Reason cell under the user's 2026-09-18 mid-execution
two-column format decision (`43-CONTEXT.md`) — a trailing parenthetical, not a separate Evidence column. The
CITECHECK loop reads them there without modification (it extracts every backticked path string on a line
regardless of which column it sits in).

### Counts

The Supported section spans six subsections, 57 rows total:

```
Core shapes:                          10 rows
Real-world validation (Arrow):         6 rows
Extended fidelity:                    17 rows
Context parameters and Mirror support: 5 rows
Consumer-side derivation:              4 rows
Engine fidelity and interop fixes:    15 rows
TOTAL:                                57 rows
```

(`awk` range counts over the committed `docs/FEATURE_PARITY.md`, one count per `###` subsection under
`## Supported Kotlin constructs`.)

### Citation check

Quoted verbatim from `evidence/43-citation-check.txt` (106 distinct backticked `.md`/`.kt` path citations with
a `/` in them, checked across the WHOLE file, not just the Supported section):

```
## Unresolved
MISSING: .planning/milestones/vX.Y-REQUIREMENTS.md
```

The single remaining entry is the intro-prose pattern placeholder in this document's own opening paragraph
("or an archived `.planning/milestones/vX.Y-REQUIREMENTS.md`") — it names a NAMING PATTERN across archived
milestone requirement files, not a literal file, and was never claimed as a real path. It is not a row
citation: `grep -n "vX.Y-REQUIREMENTS" docs/FEATURE_PARITY.md` shows it appears exactly once, in the file's own
intro sentence at line 11, outside every table.

Every one of the 105 remaining citations resolves — including the four stale `.planning/phases/2[5678]-*`
paths this plan's own Task 1 repaired to their real `.planning/milestones/v1.3-phases/2[5678]-*` archived
locations (see `## SC4` below for the before/after).

## Verdict: PASS

---

## SC2 — every Unsupported row cites a real located reason

**ROADMAP criterion (verbatim):** "Every row in the new 'Unsupported/Deferred/Out-of-Scope' table cites a
real, located reason (a diagnostic message, a PROJECT.md v2-deferral entry, or a named open engine finding),
not a paraphrase of planning prose."

### Counts

The Unsupported section spans two sub-buckets, 38 rows total:

```
Out-of-scope (permanent): 13 rows
Deferred (v2):            25 rows
TOTAL:                     38 rows
```

### Bare-requirement-ID check

Per plan 43-03's own acceptance-criteria command, re-run here against the finished file — a row's citation
parenthetical must contain `.planning/PROJECT.md`, `.planning/FEATURE-PARITY.md`, `UnsupportedFeature.kt`,
`26-SPIKE-VERDICT.md`, or a `src/` path; a bare requirement ID with no such string is a failure:

```
$ awk '/^### Out-of-scope \(permanent\)$/,/^### Deferred \(v2\)$|^## Deferred \(explicit/' docs/FEATURE_PARITY.md | grep '^| ' | grep -vc 'planning/\|src/'
1

$ awk '/^### Deferred \(v2\)$/,/^## Deferred \(explicit/' docs/FEATURE_PARITY.md | grep '^| ' | grep -vc 'planning/\|src/'
1
```

Both commands return `1` — the header row only (`| Construct | Reason |`); the `|---|---|` separator line does
not start with `| ` and is not counted. Every one of the 38 data rows in both sub-buckets carries a citation
containing one of the five required strings; zero rows cite a bare requirement ID with nothing locatable
behind it.

## Verdict: PASS

---

## SC3 — zero constructs silently missing

**ROADMAP criterion (verbatim):** "Cross-referencing both new tables against `.planning/FEATURE-PARITY.md`'s
own v1.0-v1.5 per-construct history and PROJECT.md's Validated/Deferred/Out-of-Scope sections finds zero
constructs present in the internal tracker but silently missing from the new `docs/FEATURE_PARITY.md` tables
(or each omission is explicitly justified)."

The full cross-reference ran against all eight source lists this criterion's own wording names (`.planning/
FEATURE-PARITY.md` § Core Shapes / § Real-World Validation / § Build/Toolchain / § Extended Fidelity /
§ Context Parameters & Mirror Support / § Out of Scope / § Consumer-Side + its CPARITY-06 per-construct table,
and `.planning/PROJECT.md` § Validated / § Active / § Deferred to v2 / § Out of Scope) — 195 individually
enumerated source entries in total. Full per-entry transcript: `evidence/43-construct-crossref.txt`.

Quoted verbatim, the grand-totals block from that file:

```
Source 1 (Core Shapes):                 10 PRESENT,  0 OMITTED
Source 2 (Real-World Validation):        6 PRESENT,  1 OMITTED
Source 3 (Build/Toolchain):              0 PRESENT,  3 OMITTED
Source 4 (Extended Fidelity):           20 PRESENT,  0 OMITTED
Source 5 (Context Params & Mirror):      6 PRESENT,  0 OMITTED
Source 6 (Out of Scope, FEATURE-PARITY): 8 PRESENT,  1 OMITTED
Source 7 (Consumer-Side + CPARITY-06):   7 PRESENT, 25 OMITTED
Source 8 (PROJECT.md, all four sections):77 PRESENT, 31 OMITTED

TOTALS: 134 PRESENT, 61 OMITTED, 0 UNACCOUNTED
```

Every one of the 61 OMITTED entries carries a one-line reason at its own place in
`evidence/43-construct-crossref.txt`, falling into one of the five buckets `docs/FEATURE_PARITY.md`'s own
"### Audit notes" -> "Deliberately not given their own construct rows" list names (delivery mechanisms;
consumer-path re-validation of an already-tabled construct; the interop-pain-points restatement; build/
toolchain configurability; test-suite breadth commitments), plus a small number of milestone-process items
(go/no-go verdicts, example artifacts, internal extraction-pipeline plumbing) that are not Kotlin language
constructs at all and were never candidates for a construct row. `0 UNACCOUNTED` at every one of the eleven
per-source subtotals and at the grand total — no construct was found present in the internal tracker with no
disposition recorded.

## Verdict: PASS

---

## SC4 — at least one discrepancy caught and corrected

**ROADMAP criterion (verbatim):** "At least one grounding check catches and corrects a row that would have
been wrong if copied straight from planning prose (per `project_kettle_requirements_bug`'s tracked pattern) —
or the audit states explicitly that zero such discrepancies were found, not silently skipped."

Five discrepancies were caught and corrected, named in full in `docs/FEATURE_PARITY.md`'s own "### Audit
notes" subsection, plus four stale citation paths were repaired. All nine corrections are named explicitly
below with before/after text and command output — none folded in silently.

### D1 — the conflated out-of-scope line (load-bearing)

**Before** (`.planning/FEATURE-PARITY.md` § Out of Scope, unchanged on disk, still stale):
```
| Context receivers / `Raise` DSL (v1 only)                               | Deferred to Phase 10 (CTXREC-01), not permanently excluded |
```
Copied straight into a table, this would produce ONE wrong row claiming context parameters are still
unshipped/deferred.

**After** (`docs/FEATURE_PARITY.md`, three separate, correctly-placed rows):
- Supported > Context parameters and Mirror support: `Context parameters (context(name: Type))`
- Unsupported > Out-of-scope (permanent): `Unnamed context receivers (context(Foo))`
- Unsupported > Deferred (v2): `The Raise DSL surface`

```
$ grep -c "Context receivers / \`Raise\` DSL (v1 only)" docs/FEATURE_PARITY.md
0
```
The stale conflated line does not appear anywhere in the new file — it was never copied.

### D2 — the stale enum label (load-bearing)

**Before** (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt`, unchanged on
disk, still stale): the `ENCLOSING_CLASS_TYPE_PARAM_BOUND` entry is labelled a `"v1.5 candidate"` in a source
comment, which — copied straight into a table — would file this construct as Deferred.

**After** (`.planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md`, real,
already-committed evidence):
```
$ grep -n "^## SC1\|ACTUALLY SUPPORTED\|^## Verdict: PASS" .planning/milestones/v1.5-phases/37-lens-f-bound-erasure-fixes/37-GATE-EVIDENCE.md | head -3
```
renders `## SC1 — the enclosing-class-type-parameter-bound construct is ACTUALLY SUPPORTED end-to-end`
immediately followed by `## Verdict: PASS`. `docs/FEATURE_PARITY.md` places the construct in Supported >
Engine fidelity and interop fixes, "Method type-parameter bound referencing an enclosing class type parameter
| Supported end-to-end...", citing `37-GATE-EVIDENCE.md` directly, not the stale enum comment.

### D3 — the stale toolchain rows

**Before** (`.planning/FEATURE-PARITY.md` § Build/Toolchain, unchanged on disk, still stale):
```
| Configurable Scala 3 test-matrix version (vs. hardcoded 3.3.8/3.8.4) | 📋 Planned | Phase 9 (TBD IDs) | 9 |
| Configurable Kotlin compiler version (vs. hardcoded pin)             | 📋 Planned | Phase 9 (TBD IDs) | 9 |
| EXT-02's SIP-54 gap revisited once versions are configurable         | 📋 Planned | Phase 9 (TBD IDs) | 9 |
```

**After**, `docs/FEATURE_PARITY.md`'s own "### Audit notes":
```
$ grep -A2 "Configurable Scala 3 and Kotlin compiler versions ship" docs/FEATURE_PARITY.md | head -3
- **Configurable Scala 3 and Kotlin compiler versions ship.** The internal tracker's build/toolchain table
  still lists them, and the related cross-file same-name extension follow-up, as planned work. Both shipped;
  see [`version-configuration.md`](version-configuration.md).
```
`.planning/PROJECT.md` § Validated independently confirms: "Scala 3 and Kotlin compiler versions are
configurable Gradle properties, not hardcoded — v1.0 (Phase 9, VERSCFG-01..04)".

### D4 — the coarse-list classification conflict

**Before** (`.planning/PROJECT.md` § Out of Scope / § Deferred to v2, unchanged on disk, still coarse):
```
- Compiler contracts (`contracts { ... }`) — Deferred v2+, narrower than originally scoped (FUTURE-08)
- `@DslMarker` scope isolation, callable/property references (`::foo`) — Deferred v2+ (FUTURE-09/10)
- Reified generics (`inline fun <reified T>`) — ... Deferred v2+ (FUTURE-01)
```
This coarser project-level list groups reified type parameters, compiler contracts and `@DslMarker` with v2
candidates — copied straight in, they would land in the Deferred table.

**After**, `docs/FEATURE_PARITY.md` places all three in Unsupported > Out-of-scope (permanent), citing the
`.planning/FEATURE-PARITY.md` per-construct rows (FUTURE-01/08/09), each of which independently reads "⛔ Out
of scope" (reclassified 2026-08-29), not "Deferred":
```
$ grep -c "Reified type parameters\|Compiler contracts (\`contract { ... }\`)\|@DslMarker\` scope isolation" docs/FEATURE_PARITY.md
3
```
All three appear exactly once each in the Out-of-scope (permanent) table, not the Deferred (v2) table. The
same coarse list's blanket "callable/property references" entry predates the shipped function-value half
(`FUTURE-10`), which is why `docs/FEATURE_PARITY.md` splits it: the function-value half is Supported
("Callable/property references used as function values"), and only the reflective half is Deferred
("Reflective callable and property references").

### D5 — the unsigned-arithmetic bucket conflict (load-bearing)

**Before**, `.planning/PROJECT.md` § Deferred to v2 (unchanged on disk, still frames it as open):
```
- Unsigned-arithmetic semantics (raw round-trip only ships in v1.1; unsigned-correct `+`/`-`/comparison
  semantics are a separate, unaddressed concern)
```

**Both sides**, `.planning/FEATURE-PARITY.md`, which states the same verdict three times, twice explicitly
bolded, Phase-18-confirmed:
```
$ grep -no "Unsigned-correct arithmetic semantics.*permanently out of scope\|unsigned-correct arithmetic.*permanently out of scope" .planning/FEATURE-PARITY.md
79:Unsigned-correct arithmetic semantics (overflow, unsigned comparison / division) are **permanently out of scope
104:Unsigned-correct arithmetic semantics (overflow, unsigned comparison/division) permanently out of scope
705:unsigned-correct arithmetic (overflow, unsigned comparison / division) is permanently out of scope
```
Line 79 (§ Extended Fidelity, FUTURE-06 row) and line 705 (a dated footer entry) are each wrapped in `**...**`
bold markers in the real file (the `-o` flag above trims each match to its plain-text span for a clean quote);
line 104 (the § JVM Interop Pain Points restatement of the same FUTURE-06 verdict) states it a third time,
unbolded. Not one of the three frames it as an open v2 concern.

Following the `.planning/PROJECT.md` § Deferred-to-v2 bullet straight into a table would have landed this
construct in the Deferred (v2) sub-bucket, citing a page that would send a reader looking for a future fix
that isn't coming — the opposite of the real verdict.

**After**, `docs/FEATURE_PARITY.md` places it in Unsupported > Out-of-scope (permanent), citing
`.planning/FEATURE-PARITY.md` twice (§ Extended Fidelity; § Out of Scope) and deliberately NOT citing
`.planning/PROJECT.md` § Deferred to v2:
```
$ grep -A1 "Unsigned-arithmetic semantics (overflow" docs/FEATURE_PARITY.md
| Unsigned-arithmetic semantics (overflow, unsigned comparison and division) | Only the raw round-trip value ships — a Scala consumer receives the raw bits kotlinc's own unsigned operation produced, nothing more (`.planning/FEATURE-PARITY.md` § Extended Fidelity; `.planning/FEATURE-PARITY.md` § Out of Scope) |
```
The evidence-backed per-construct verdict (confirmed on both Scala 3 matrix legs at Phase 18) supersedes the
older, coarser project-level bullet — exactly the class of discrepancy this phase's grounding audit exists to
catch. `evidence/43-construct-crossref.txt`'s own Source 8 entry for this construct records the correction
explicitly rather than silently following the PROJECT.md citation.

### Four repaired stale citation paths (Task 1, in addition to D1-D5)

```
$ git diff --numstat docs/FEATURE_PARITY.md | head -1
```
(Task 1's own commit, `770d6672`) touched exactly 4 lines with a deletion, each replacing one stale
`.planning/phases/2[5678]-*` path with its real archived `.planning/milestones/v1.3-phases/2[5678]-*`
location:

| Stale path (before) | Real path (after) |
|---|---|
| `.planning/phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` | `.planning/milestones/v1.3-phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` |
| `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` | `.planning/milestones/v1.3-phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` |
| `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` | `.planning/milestones/v1.3-phases/27-sbt-delivery/27-GATE-EVIDENCE.md` |
| `.planning/phases/28-mill-delivery/28-GATE-EVIDENCE.md` | `.planning/milestones/v1.3-phases/28-mill-delivery/28-GATE-EVIDENCE.md` |

Each real path confirmed present on disk (see `## SC1` above); before the repair, CITECHECK would have emitted
four additional `MISSING:` lines for these exact stale strings.

### Load-bearing summary

D1, D2 and D5 are the load-bearing corrections: D1 would have produced a wrong row claiming context parameters
are unshipped, D2 would have put a genuinely supported construct in the deferred table, and D5 would have hung
a `.planning/PROJECT.md` § Deferred-to-v2 citation on a permanently-out-of-scope row, sending any reader who
followed it to the opposite verdict from the real one. D3 and D4 are real but lower-stakes staleness/
classification corrections, and the four stale-path repairs are grounding-hygiene fixes distinct from a
bucket-placement error.

## Verdict: PASS

---

## Frozen boundary

Computed from commits, not from memory. Phase 43's own first commit (`43-CONTEXT.md`'s initial commit,
`f31cc737`) has parent:

```
$ git log --oneline -1 f31cc737^
43439f19 docs(44-03): complete real blanket gate run plan
```

```
$ git diff --name-only f31cc737^..HEAD -- '*.gradle.kts' 'gradle.properties' 'kettle-*/src'
(empty)

$ git diff --name-only f31cc737^..HEAD | grep -v '^\.planning/' | grep -v '^docs/'
(empty)

$ git diff --name-only f31cc737^..HEAD | grep '^docs/'
docs/FEATURE_PARITY.md
```

**Result: exactly one non-`.planning` file touched across the whole phase** — `docs/FEATURE_PARITY.md` — and
zero `build.gradle.kts`, `gradle.properties`, or `kettle-*/src` files touched anywhere. This matches the
phase's own scope contract (a `docs/*.md` and `.planning/`-only track, parallel to and non-conflicting with
the Test Suite Speed track's Phases 44-46).

---

## New findings

Nothing new beyond what `## SC4` already names explicitly. No engine gap, no new v2 candidate, and no
documentation defect was found during this audit that isn't already one of the five D1-D5 discrepancies or the
four stale-path repairs recorded above.

---

## Bookkeeping call

See `43-04-SUMMARY.md` for the DOCS-04/DOCS-05 bookkeeping call this gate document's own SC1-SC3 `PASS`
verdicts back.

---

## Addendum: 2026-09-18 — GSD-agnostic citation follow-up

Post-close follow-up per the user's 2026-09-18 "GSD-agnostic citations" decision recorded in
`43-CONTEXT.md`: `docs/FEATURE_PARITY.md`'s two new tables (`## Supported Kotlin constructs`, `## Unsupported,
deferred, and out-of-scope constructs`) should not require a public reader to trust or understand Kettle's own
internal `.planning/` process directory to verify a product claim. This addendum documents that follow-up
work; it does not reopen or amend anything above this line.

**What changed.** Every row in the two tables that cited a `.planning/.../*-GATE-EVIDENCE.md`,
`.planning/.../*-SPIKE-VERDICT.md`, `.planning/PROJECT.md`, or `.planning/FEATURE-PARITY.md` path was checked
for a real product-level equivalent — a permanent test class, a mapper/emitter source file, or an
`UnsupportedConstruct` enum entry in `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
UnsupportedFeature.kt` — by reading the cited planning document (or, for enum-backed rows, grepping
`kettle-mapper`/`kettle-model` source for the matching refusal call site) to find what it actually measured or
referenced. Where one existed, the `.planning/` half of the citation was dropped or replaced; where none
existed, the row's original `.planning/` citation was left untouched and the construct was instead named in a
new `### Citations still pending a permanent product-level artifact` subsection, so the gap is visible rather
than silently kept or silently dropped.

**Exact counts.**

- 72 `.planning/`-citing rows/lines existed in `docs/FEATURE_PARITY.md` before this work (`grep -c
  '\.planning/' docs/FEATURE_PARITY.md`); of those, 60 lines (75 citation occurrences) were inside the two new
  tables added by this phase — the remaining 12 were in the pre-existing, out-of-scope "Delivery mechanisms —
  status table" and "Shipped and validated, in detail" sections (lines 1-72), which this follow-up did not
  touch, per the original phase's own locked scope boundary.
- Of the 60 in-scope citations: **28** were resolved by dropping a redundant `.planning/.../*-GATE-EVIDENCE.md`
  half from a row that already also cited a real product-level file alongside it (e.g. an
  `*AcceptanceTest.kt`, a `UnsupportedFeature.kt` enum entry) — no research needed, just removal of the
  now-redundant internal half.
- **16** were resolved by reading the cited `.planning/` document (a `GATE-EVIDENCE.md`, a `SPIKE-VERDICT.md`,
  or grepping the source tree for the matching `UnsupportedConstruct` usage) and substituting a newly
  identified real product-level file — a permanent test class in ~10 cases (e.g.
  `DifferentialEquivalenceTest.kt`, `ConsumerTransformAcceptanceTest.kt`, `FBoundAcceptanceTest.kt`,
  `InnerClassConsumerProofTest.kt`, `ShadowMavenRepoProbeTest.kt`, `SbtMajorVersionSplitProbeTest.kt`), a
  source-level diagnostic/enum entry in the remaining cases (e.g. `Scala3TypeMapping.kt`'s
  `HIGHER_KINDED_TYPE`, `UnsupportedFeature.kt`'s `CONTEXT_RECEIVER_OR_RAISE`, `AsmClassFacts.kt`), and one row
  (the Scala 3 LTS/latest matrix-legs claim) to the root `gradle.properties`'s `kettleScalaLtsVersion`/
  `kettleScalaLatestVersion` properties rather than to either milestone's `GATE-EVIDENCE.md`.
- **16** rows had no product-level equivalent to point to (the claim was only ever established through
  planning-process research, an informal aside inside a differently-scoped test, or a not-yet-built future
  feature) and were left citing their original `.planning/` path, with the construct additionally named in the
  new pending subsection: compiler contracts, `@DslMarker` scope isolation, Kotlin Multiplatform
  `expect`/`actual`, full Java-interop annotation semantics, unnamed context receivers, a consumer-side `dotc`
  plugin reading `@Metadata`, Scala 2 to TASTY generation, nested plain-class `val` accessor naming, the
  applied class-path mixin-parent case, function-literal-with-receiver DSL ergonomics, `suspend` function
  support as a future feature, `org.http4k.lens.Path` companion factory construction, JSON body auto-derivation
  through `http4k-format-jackson`'s non-inline path, Metals/BSP-visible derived symbols, a `doctor`/dry-run
  diagnostic subcommand, and `.klib` as an input.
- Every one of the 44 replacement file paths (28 + 16, some files reused across multiple rows so 36 distinct
  paths) was verified present with `test -f` before being written into the doc.
- Net result: `grep -c '\.planning/' docs/FEATURE_PARITY.md` went from 72 to 46 — the 12 pre-existing,
  out-of-scope citations (unchanged), plus 16 in-table citations left in place for rows with no product-level
  equivalent, plus 18 citations inside the new pending subsection itself (which necessarily repeats each
  pending row's `.planning/` fallback so a reader can see what's still being relied on). Zero leftover
  unintentional `.planning/` citations remain in the two tables outside of what the pending subsection
  explicitly flags.

**Requirements/traceability note.** DOCS-04 and DOCS-05 remain validly `Validated` in `REQUIREMENTS.md`. This
follow-up did not change what was grounded, how many rows exist, any construct's name, or any
Mechanism-or-Reason sentence's substance — it only changed which artifact TYPE each citation points to
(preferring a real product source/test file over an internal planning-process document wherever one exists),
plus made explicit, for the first time, exactly which rows still lack a permanent product-level artifact.
`.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`, and `.planning/STATE.md` were not touched by this
follow-up.

**Commits:** `704d3d0b` (Supported constructs table), `ecb6a8f5` (Unsupported/Deferred tables), `85f4a071`
(new pending-citations subsection).
