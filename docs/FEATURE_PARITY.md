# Feature Parity

Delivery-mechanism and milestone-level status: what is shipped and validated, what is explicitly deferred,
and what is in progress or not started. This complements `.planning/FEATURE-PARITY.md`, which tracks
per-Kotlin-construct fidelity (data classes, sealed hierarchies, generics, etc.) in much finer detail — this
document is the higher-level "which delivery mechanisms exist and are proven" view, plus the known gaps and
limitations found along the way. See [`ARCHITECTURE.md`](ARCHITECTURE.md) for mechanism detail and
[`USAGE.md`](USAGE.md) for how to use what's shipped.

Every status below cites either a requirement ID (traceable in `.planning/REQUIREMENTS.md` or an archived
`.planning/milestones/vX.Y-REQUIREMENTS.md`) or a concrete evidence file. Where this document's read of
`.planning/`'s current state differs from what the checkboxes literally show, that discrepancy is called out
explicitly (see "A live bookkeeping note" below) rather than silently resolved one way or the other.

## A live bookkeeping note (as of this writing)

`.planning/REQUIREMENTS.md` shows `SBT-01`..`SBT-04` as `Pending` at the time this document was written. This
does **not** mean sbt delivery is unfinished — `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` (Phase
27's real closing-gate evidence, all four measured against a real sbt launcher and real published Arrow)
records all four as **PASS**, and `.planning/phases/27-sbt-delivery/27-05-PLAN.md` is the designated closing
plan that ticks them — it exists but its bookkeeping commit (updating `REQUIREMENTS.md`/`ROADMAP.md`/
`STATE.md`) had not landed as of this document's writing. Treat `27-GATE-EVIDENCE.md` as the authoritative
state for SBT-01..04, not the `REQUIREMENTS.md` checkboxes, until that commit lands (`git log --oneline -- .planning/REQUIREMENTS.md`
is the fastest way to check whether it has).

## Delivery mechanisms — status table

| Mechanism | Status | Requirement IDs | Evidence |
|---|---|---|---|
| Kotlin → TASTY, author-side compiler plugin | **Shipped, validated** (v1.0, deepened v1.1) | TYPE-01..05, DATA-01/02, SEALED-01..03, EXT-01/02, BODY-01/02, ARROW-01..03, CTXREC-01, MIRROR-01, VERSCFG-01..04, plus the full v1.1 fidelity set (FIDELITY-01..14, TYPEALIAS-01/02, DELEG-01, INNER-01, DEFARG-01..03, GENINFER-01/02, VALCLASS-01/02) | `.planning/milestones/v1.0-REQUIREMENTS.md`, `.planning/milestones/v1.1-REQUIREMENTS.md`; real Arrow validation (Phase 8), `examples/feature-showcase`, `examples/arrow-showcase` |
| Kotlin → TASTY, consumer-side (plain published jar) | **Shipped, validated** (v1.2) | CSPIKE-01, EXTRACT-01..06, CPARITY-01..06, DJAR-01..04, DELIVER-01..03, CVALID-01/02 | `.planning/milestones/v1.2-REQUIREMENTS.md`; real published `io.arrow-kt:arrow-core:2.2.3` (zero Kettle in Arrow's own build), both Scala 3 matrix legs, `-Ycheck:all` clean |
| Shared classifier/cache module (`kettle-consumer-support`) | **Shipped, validated** (v1.3 Phase 25) | SHARE-01, SHARE-02, SHARE-03 | `.planning/phases/25-shared-consumer-support-extraction/25-GATE-EVIDENCE.md` — 19 real-jar-fixture unit tests, zero regression in `kettle-gradle-plugin`'s 30-test suite after the refactor |
| sbt/Mill scope-lock spikes | **Shipped, validated** (v1.3 Phase 26) | TSPIKE-01, TSPIKE-02 | `.planning/phases/26-foundation-spikes-sbt-mill-scope-lock/26-SPIKE-VERDICT.md` — real sbt 1.10.7/2.0.4 + real Mill 0.12.5/1.0.6 measured |
| sbt consumer-side delivery (`kettle-sbt-plugin`) | **Measured PASS, bookkeeping pending** (v1.3 Phase 27) — see note above | SBT-01, SBT-02, SBT-03, SBT-04 | `.planning/phases/27-sbt-delivery/27-GATE-EVIDENCE.md` — real sbt 1.10.7, both Compile/Runtime scopes, 3-run cache no-op proof, hostile-neighbor + genuine-fork proof, real published `io.arrow-kt:arrow-core-jvm:2.2.3` executed on a real forked JVM |
| Mill consumer-side delivery (`kettle-mill-plugin`) | **Not started** (v1.3 Phase 28) | MILL-01, MILL-02, MILL-03 | `.planning/ROADMAP.md` Phase 28 — 0/? plans |
| scala-cli — honest documented answer | **Not started** (v1.3 Phase 29) | SCALACLI-01 | `.planning/ROADMAP.md` Phase 29 — 0/? plans; depends on Phase 27 (done) and Phase 28 (not done) |

## Shipped and validated, in detail

### Author-side path (v1.0/v1.1)

- Kotlin classes/interfaces/inheritance, generics with declaration-site variance, top-level functions/
  properties, objects/companions, data classes → Scala 3 case classes, enum classes → Scala 3 enums, sealed
  hierarchies → exhaustive `match`, extension functions → extension methods, context parameters → `using`
  clauses, `Mirror`-based `derives` — all validated against real published Arrow, both Scala 3 matrix legs
  (3.3.8 LTS floor, 3.8.4 latest), real `scalac` compile + real JVM execution (never typecheck-only).
- v1.1 added: `typealias`, interface delegation, single-level `inner class`, full default-argument-value
  support (trailing run, single non-trailing drop, `copy()` partial application, constructor omission),
  `@JvmInline value class`/unsigned-primitive erase-and-forward, generic-constructor type-argument inference.
  22/22 v1.1 requirements Validated at milestone close (`.planning/milestones/v1.1-MILESTONE-AUDIT.md`).

### Consumer-side path (v1.2)

- The same core surface (classes, generics, data/enum/sealed, extension functions, context parameters,
  `Mirror`) reconstructed from `@Metadata` + ASM alone, with **zero kotlinc dependency**, proven
  byte-for-byte structurally equivalent to the IR-plugin oracle via a differential-equivalence test harness.
- The v1.1 fidelity surface layered on additively ("refuse more, ship less" — CPARITY-06): every unreached
  construct is a located skip-with-warning, never silent.
- Falsifiable acceptance bar: real published `io.arrow-kt:arrow-core:2.2.3` (zero Kettle anywhere in Arrow's
  own build) compiles `-Werror` and executes correctly, both matrix legs, `-Ycheck:all` clean both legs
  (CVALID-01); a real two-kotlinc-major version-skew slice (1.9.25 vs 2.4.0) consumed correctly, both legs
  (CVALID-02). 22/22 v1.2 requirements Validated (`.planning/milestones/v1.2-MILESTONE-AUDIT.md`).

### v1.3 delivery-breadth work so far

- **SHARE-01/02/03**: jar classification and the on-disk cache-key format extracted into
  `kettle-consumer-support`, reused unchanged by the Gradle path (now delegating rather than duplicating) and
  by the sbt path.
- **TSPIKE-01/02**: real measured scratch-project probes settled sbt-major scope (1.x only) and ruled out a
  shared "shadow Maven repo" substitution mechanism across tools (see `ARCHITECTURE.md`).
- **SBT-01..04**: one `addSbtPlugin(...)` line substitutes derived jars on both `Compile` and `Runtime`;
  cached (second consecutive build is a no-op, proven by identical file mtimes across a cold/warm/re-derive
  three-run sequence); isolated (a hostile-neighboring-plugin negative control and a genuine
  `Class.forName`-based fork-proof both PASS); validated against real published Arrow executing the exact
  same output string as the v1.2 Gradle precedent, byte-for-byte.

## Deferred (explicit, with reasons)

| Item | Why deferred |
|---|---|
| sbt 2.x support | Measured mutually incompatible with sbt 1.x plugin artifacts (different cross-suffix, `_2.12_1.0` vs `_sbt2_3` — `26-SPIKE-VERDICT.md` §2); a v1.4+ candidate only if a future spike shows it cheap, not currently in progress. |
| Real Maven Central / sbt-plugin-registry publication of `kettle-sbt-plugin` | A distribution concern, not a delivery-correctness one — `27-CONTEXT.md`'s explicit deferral. The plugin is fully proven working; it is only published to the project's own local test repository today. |
| Metals/BSP-visible derived symbols (navigate-to-definition into synthetic runtime-backing members), sbt and Mill | Tracked as `METALS-01` (v2). A real, unverified risk that a classpath override may not propagate to each tool's independently-computed BSP export path — needs its own targeted spike, not attempted this milestone. |
| `kettle doctor`/`--dry-run` diagnostic subcommand across delivery layers | Tracked as `DOCTOR-01` (v2). Not attempted this milestone. |
| A true scala-cli-native wrapper (pre-resolve + derive + substitute via a shadow repo or `--jar`/`using` rewriting) | Tracked as `SCALACLI-02` (v2). Would require the shadow-Maven-repo idea TSPIKE-02 measured NO-GO, plus demonstrated user demand; not pursued. |
| BOUNDS-01 (all-interface intersection-bound runtime round trip) | A real Kotlin↔Scala JVM erasure divergence (`erasedGlb` commutativity) plus Kettle's own `JvmErasure` erasing a bounded type parameter to `Object` in forwarders — a genuine architectural finding, not a bug fixable in-milestone. Deferred to v2 by explicit 2026-09-03 decision (v1.1 Phase 15). |
| BOUNDS-02 (f-bounded type parameters, class-level and method-level) | Class-level hits a pre-existing TASTY tag-selection bug (`APPLIEDtpt`/162 vs the semantic `APPLIEDtype`/161); method-level hits the same erasure residual as BOUNDS-01. Both refused with a located diagnostic, deferred to v2 in full (v1.1 Phase 16). |
| Value-class deep cut (generic/nullable/`Any` position, non-primitive underlying type, nested value class, interface-implementing value class, `kotlin.Result`, class-member/property/constructor-param positions) | All refused with a located `FUTURE-05` diagnostic rather than mis-erased. Only the top-level-function, primitive/`String`-underlying case ships (v1.1 Phase 17). |
| `EXTRACT-02`'s `PermittedSubclasses` | Captured during extraction but not yet consumed by any mapping step — real Arrow's Java-8 bytecode carries no such attribute, so nothing in v1.2's own acceptance bar forced consumption. Revisit if a future validation target needs it. |
| Nested-plain-class (non-`data`) `val` accessor-name gap | `Owner$Nested.name()` emitted vs kotlinc's real `getName()` — a frozen shared-mapper/emitter naming choice found at v1.2 Phase 24, confirmed orthogonal to metadata-version skew. Closing it is a future shared-mapper change, not scoped to any current milestone. |
| Default argument values on abstract/interface members; arbitrary-subset default omission via true Scala default-getters | v1.1 Phase 14 shipped concrete-member defaults and a bounded omission set (trailing run + one non-trailing drop) only. Both remain deferred v2+. |
| Unsigned-arithmetic semantics (overflow, unsigned comparison/division) | Only the raw round-trip value ships (v1.1 Phase 17) — a Scala consumer gets the raw bits kotlinc's own unsigned op produced, nothing more. Permanently out of scope as currently framed. |
| Reified generics, coroutines/`suspend`, compiler contracts, `@DslMarker`, Kotlin Multiplatform `expect`/`actual` | No representable Scala 3 shape exists for any of these — reclassified out of scope (not merely deferred) once each was confirmed to have zero runtime/TASTY analog (FUTURE-01/03/08/09). |
| Scala 2 → TASTY generation | A third, still-unstarted generation path (`.class` + Scala 2 pickled metadata, no compiler plugin) — a sequencing choice (Kotlin paths ship first), not a rejection. |

## In progress / not started

- **Mill delivery (Phase 28, MILL-01/02/03)** — not started. Target Mill line already decided (`1.0.6`,
  `26-SPIKE-VERDICT.md`), and a working `runClasspath`-override template already measured in the Phase 26
  spike, but no `kettle-mill-plugin` module exists yet. One item is explicitly folded into MILL-01's own
  scope rather than pre-solved: whether a forked `os.proc`/`Jvm.callProcess` invocation of `ConsumerMain`
  from a Mill task keeps ASM/`kotlin-metadata-jvm` out of the Mill daemon's classloader — deferred from
  Phase 26 to Phase 28 by name, not silently assumed safe.
- **scala-cli honest answer (Phase 29, SCALACLI-01)** — not started. The architectural fact to document
  (scala-cli has no post-resolution extension point) is already measured and locked; the documented redirect
  (`scala-cli export --sbt|--mill` then apply the corresponding plugin) is designed but not yet written or
  proven end-to-end, and depends on Phase 28 (Mill) existing to fully cover both export targets.

## Known gaps and limitations found along the way

- **Arrow package-facade overload-matching limitation (frozen `kettle-tasty-emitter`/`kettle-mapper` code).**
  A member whose signature takes (or default-argument-bridges to) a `kotlin.jvm.functions.FunctionN`
  parameter, when reached through a Kotlin package-object facade, hits a genuine runtime-backing
  overload-disambiguation limit in the frozen emitter/mapper code — surfaced first at v1.2 Phase 24
  (`Comparison.kt`'s `sort` family, `Option.catch`/`toOption`, the entire Raise-DSL surface,
  `MemoizedDeepRecursiveFunction`), and reproduced identically by the v1.3 sbt delivery layer against the
  same real Arrow jar (`27-GATE-EVIDENCE.md` §4: `arrow/core/Comparison$package$.sort`,
  `arrow/core/Either$package$.NicheAPI`/`RedundantAPI`, `MemoizedDeepRecursiveFunction$default` all recorded
  as `Kettle: skipped` lines). This is a genuine, located limitation of the shared translation core, not a
  delivery-layer bug — it affects both the Gradle and sbt delivery paths identically, and does not touch any
  construct either path's own acceptance bar requires (`Either`/`Option`/`Ior`/extension-function/variance
  usage all derive and execute correctly). No fix is scheduled; it is confined precisely away from every
  shipped acceptance bar to date.
- **`kettle-sbt-plugin` version drift risk.** `kettle-sbt-plugin/build.sbt`'s `kettleVersion` literal must be
  kept in sync by hand with the root Gradle build's own `version` — there is no automated single source of
  truth across the Gradle/sbt tooling boundary (`27-RESEARCH.md` Pitfall C, noted in `MODULES.md`). Not a bug
  today (both are `0.1.0-SNAPSHOT`), but a real maintenance hazard for a future real release.
- **DELIVER-02's cache-invalidation granularity (v1.2, carried forward).** "A dependency-version bump
  invalidates exactly the right targets" is proven only at Gradle-transform-cache-invalidation granularity,
  never at Zinc per-file incremental-compilation granularity. Non-blocking — the narrower requirement wording
  is satisfied — but worth knowing if you rely on fine-grained incremental rebuilds downstream of a derived
  jar changing.
- **Inner class of a generic outer, on the consumer path (v1.2 Phase 24).** A located skip with Java-interop
  fallback, not a crash — matches the pre-existing IR-plugin path's own limits, not a new consumer-path gap.
