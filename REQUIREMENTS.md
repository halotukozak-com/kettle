# Requirements: Kettle — v2.12 Community Build Round 2 & v2.11 Residual Cleanup

**Defined:** 2026-11-06
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency — whether built with Kettle
(compiler-plugin path) or simply published as a plain jar (consumer-side path) — and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. v2.12 runs three
threads: (A) a second real-library community-build sweep, extending v2.6's "measure the broader Kotlin/JVM
ecosystem, disclose don't fix" bar to libraries v2.6 didn't cover; (B) closes out the small subset of
v2.11's disclosed tech-debt residuals that are genuinely actionable now (not blocked on a concurrent
session, not an intentional sanctioned decision); and (C) a user-initiated, mid-scoping addition — migrate
the 292 raw `ScalaOracle.compile(` test call sites (127 files) into the `ConsumerFixture`/`TastyDumpFixture`
folder pattern where they genuinely fit it, measured and batched rather than assumed.

Scope confirmed with the user 2026-11-06 across two exchanges: first "kontynuuj tę listę" (build the
milestone from the v2.11 residual list), then an unprompted follow-up asking whether to also run a second
community-build sweep — resolved via AskUserQuestion to combine both threads rather than choosing one.

## v1 Requirements

### Community Build Round 2 (COMMUNITY2)

A second sweep of real, published, popular Kotlin/JVM libraries through the same real derive → real-
`scalac`-compile → real-JVM-execution bar v2.6 established, honestly disclosing any new engine gap found
(per v2.6's own binding scope override: find and disclose this round, fix in a dedicated future milestone,
not inline). Already real-library-validated (NOT candidates): `arrow-core`, `http4k-core`,
`kotlinx-serialization-json`, `exposed-core`, `moshi-kotlin`, `kotlinx-collections-immutable`,
`kotlin-logging`, `kotlinx-html`, `koin-core`, `kotlinx-coroutines-core`, `kotlinx-datetime`.

- [ ] **COMMUNITY2-01**: A final candidate list of new, genuinely popular Kotlin/JVM libraries (distinct
  from the 11 above) is locked with confirmed, Maven-Central-resolvable coordinates, reusing v2.6's shared
  per-library acceptance template/harness rather than reinventing it. Tentative candidates to re-measure at
  kickoff (not trusted as final — per `kettle-measurement-first-planning`): Ktor (`ktor-server-core` and/or
  `ktor-client-core`; note `ktor-client-core` only had a narrow KMP `actual`-target touch in v2.1, never a
  full community sweep), Kotest, MockK, Okio, `jackson-module-kotlin`, SQLDelight, `arrow-fx-coroutines`,
  `kotlinx-io`.
- [ ] **COMMUNITY2-02**: Candidate library 1 measured end-to-end (real derive → real-scalac-compile →
  real-JVM smoke test on both Scala 3 matrix legs), landing a FULL PASS or an honestly disclosed
  PARTIAL/BLOCKED per the 4-way failure taxonomy v2.6 established.
- [ ] **COMMUNITY2-03**: Candidate library 2 measured end-to-end, same bar.
- [ ] **COMMUNITY2-04**: Candidate library 3 measured end-to-end, same bar.
- [ ] **COMMUNITY2-05**: Candidate library 4 measured end-to-end, same bar.
- [ ] **COMMUNITY2-06**: Candidate library 5 measured end-to-end, same bar.
- [ ] **COMMUNITY2-07**: Candidate library 6 measured end-to-end, same bar.
- [ ] **COMMUNITY2-08**: Candidate library 7 measured end-to-end, same bar.
- [ ] **COMMUNITY2-09**: Candidate library 8 measured end-to-end, same bar.
- [ ] **COMMUNITY2-10**: Every finding from COMMUNITY2-02..09 disclosed in `docs/FEATURE_PARITY.md`'s Known
  Gaps, a cross-library integration/collision check across all this round's derived jars confirms zero
  cross-library interference, and the milestone's own before/after blanket gate shows zero engine `src/main`
  changes (diagnostic-only round, matching v2.6's binding scope override).

### v2.11 Residual Cleanup (genuinely actionable items only)

- [ ] **INVARIANT-06**: `KTypeRef` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
  KotlinDecls.kt`) — which carries the same nullable-field tagged-union shape `Scala3TypeRef` had before
  INVARIANT-01 — gets the same sealed-hierarchy remodel, now that the pattern is validated on the larger
  type. Re-measure the exact field shape and call-site count fresh at kickoff; do not trust v2.11's
  description of `Scala3TypeRef`'s shape as necessarily identical.
- [ ] **DEDUP-09**: The 6 remaining `URLClassLoader(` construction sites across 3 test files
  (`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt`) — deferred
  from v2.11 Phase 123 because they sat in a then-concurrent `classfile`/`asm` migration zone — routed
  through kettle-util's `urlClassLoaderOf` factory, now that the migration has landed (confirm it has
  landed before starting; v2.11 Phase 129's own ROADMAP note says DECOMP-01 was unblocked when it did).
- [ ] **DEDUP-10**: The still-duplicated local `classNodeOf`/`metadataAnnotation()`-shaped helpers (observed
  outside v2.11 Phase 123's declared scope) consolidated into one shared helper reused by all call sites,
  matching the DEDUP-01/02 pattern. Re-measure the real site count fresh — do not trust the "observed"
  framing as a confirmed count.
- [ ] **COMMENT-02**: Comment-citation residuals outside v2.11 COMMENT-01's 15 cited sites — evidence-file
  basenames, `[TAG-NN]` log tags, requirement IDs inside KDoc/assertion messages, evidence-path pointers,
  and `ConsumerJarProofTest.kt`'s 3 "former 3.3.8" measurement-report strings — stripped per
  `kettle-code-comment-hygiene`. Re-sweep the whole repo for this shape per `repo-wide-pattern-sweep`, not
  just the sites named in v2.11 Phase 128's `deferred-items.md`.

### ConsumerFixture Folder Migration (FIXTURE)

Added 2026-11-07, user-initiated mid-scoping: a repo-wide grep found **292 raw `ScalaOracle.compile(`
call sites across 127 files** — far larger than any single v2.11 dedup item (DEDUP-04's 21 sites/15 files
was the milestone's largest). Not every site fits `kettle-test-authoring`'s folder-fixture pattern (some
are ad-hoc probes or negative-compile-error assertions with no natural folder shape); the real scope is
measured first, migrated in batches, per the skill's own migration discipline.

- [ ] **FIXTURE-01**: Every one of the 292 `ScalaOracle.compile(` call sites is triaged into: (a)
  string-embedded Scala source genuinely suited to a `ConsumerFixture`/`TastyDumpFixture` folder migration,
  (b) an ad-hoc probe or negative-compile-error assertion with no natural folder shape, kept as-is with a
  named reason, or (c) already folder-based and miscounted by the grep. Written as a triage document with
  per-file counts; zero sites left unclassified.
- [ ] **FIXTURE-02**: Every site classified (a) under FIXTURE-01 is migrated into a `ConsumerFixture` or
  `TastyDumpFixture` folder (`setup.properties` + real `.scala` sources + `expected.check`), in batches,
  each batch committed with its validation count (e.g. "49/49 passed") per `kettle-test-authoring`. The
  original `@Test` is deleted once its folder fixture is green; no original is deleted while red or
  unverified.
- [ ] **FIXTURE-03**: A final repo-wide re-grep for `ScalaOracle.compile(` shows zero matches outside the
  FIXTURE-01(b) ad-hoc-probe exception list, which is itself named explicitly (file + reason) rather than
  left as a silent residual, per `repo-wide-pattern-sweep`.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| `Scala3TypeRef`'s flat-shape companion `invoke()` factory (narrowing or removing it) | Confirmed by v2.11 Phase 125 and the v2.11 milestone audit as a deliberate, sanctioned call site for `RuntimeBackingSpecBuilders.kt` and several test suites — "by design, not an oversight," not a leftover to clean up. |
| `skeleton_diff.py`'s backtick-quoting bug | A GSD workflow tooling artifact (a reference script embedded in a `PLAN.md`), not Kettle product code. Already disclosed and worked around in v2.11 Phase 128's `deferred-items.md`; no product fix applies. |
| The gate-evidence step-ordering hazard (clean-before-extract destroying test XML) | Same as above — a GSD gate-authoring process note, not a Kettle defect. Already disclosed and recovered from in v2.11 Phase 128. |
| Fixing any COMMUNITY2 engine gap found this round | Matches v2.6's own binding scope override: find and disclose this round, fix in a dedicated future milestone. Mixing discovery and fixing in one round risks the same scope-creep v2.6 explicitly avoided. |
| `INVARIANT-06`'s structural siblings not yet named | If the `KTypeRef` remodel surfaces further similarly-shaped types beyond `KTypeRef` itself, name them as a new disclosed candidate for a future milestone rather than absorbing them here — matches this project's "narrow to the literal requirement" planning discipline. |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| COMMUNITY2-01 | TBD | Pending |
| COMMUNITY2-02 | TBD | Pending |
| COMMUNITY2-03 | TBD | Pending |
| COMMUNITY2-04 | TBD | Pending |
| COMMUNITY2-05 | TBD | Pending |
| COMMUNITY2-06 | TBD | Pending |
| COMMUNITY2-07 | TBD | Pending |
| COMMUNITY2-08 | TBD | Pending |
| COMMUNITY2-09 | TBD | Pending |
| COMMUNITY2-10 | TBD | Pending |
| INVARIANT-06 | TBD | Pending |
| DEDUP-09 | TBD | Pending |
| DEDUP-10 | TBD | Pending |
| COMMENT-02 | TBD | Pending |
| FIXTURE-01 | TBD | Pending |
| FIXTURE-02 | TBD | Pending |
| FIXTURE-03 | TBD | Pending |

**Coverage:**
- v1 requirements: 17 total
- Mapped to phases: 0 (roadmap creation pending)
- Unmapped: 17 ⚠️ (expected until the roadmapper runs)

---
*Requirements defined: 2026-11-06*
*Last updated: 2026-11-06 after initial definition*
