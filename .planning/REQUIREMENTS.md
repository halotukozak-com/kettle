# Requirements: Kettle v2.8 — kotlinx-html/kotlinx-datetime Residual Gap Fixes

**Defined:** 2026-10-24
**Core Value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` resolves and
typechecks it directly from Kettle-generated TASTY, with no Java-interop fallback needed. This milestone
closes the 5 real, disclosed Kettle engine gap residuals Phase 102 itself scoped out of HTMLDSL-01/02 as
explicit Scope Decisions — mirroring the v2.4-sweep → v2.5-fix and v2.6-sweep → v2.7-fix sequencing one
level deeper, since these were disclosed by a fix phase's own closing research, not a dedicated sweep.

## Scope Note

All 5 requirements below are drawn directly from `102-GATE-EVIDENCE.md`'s own Scope Decisions section and
`.planning/milestones/v2.7-MILESTONE-AUDIT.md`'s tech-debt disclosure — the residuals Phase 102 measured
and named but did not fix, because fixing them was outside HTMLDSL-01/02's own literal wording. Explicitly
excluded from this milestone (user-confirmed 2026-10-24, see PROJECT.md's Out of Scope section): `BOUNDS-02`
(waiting on upstream `scala/scala3#27176`, milestoned `3.10.1` — per the user's own standing "wait for
upstream, don't build a workaround" decision), `KMP-08`/`KMP-09` (`.klib` ingestion and Android `.aar`
support — genuinely separate binary formats/architecturally new front-ends, not bug fixes), and 2 stale
`docs/FEATURE_PARITY.md`/`examples/feature-showcase/README.md` wording items (cosmetic, unrelated to this
milestone's engine-fix focus).

`HTMLDSL-04` is explicitly flagged as the highest-risk item: unlike the other four, its fix touches the
mapper's own default-argument-overload derivation shape (flat single-combined-argument-list vs. two
curried lists) for every default-argument function in the engine, not just kotlinx-html's tag builders.
Per this project's standing "measure before designing a fix" discipline, this requirement may turn out to
be a much larger engine change than its one-line description suggests, or may need its own narrower
sub-scope once research measures the real blast radius — treat it as a hypothesis to verify, not a
guaranteed fix, the same way `LOGCRASH-01` was treated in v2.7.

`DATETIME-01` is explicitly flagged as genuinely unmeasured: no prior phase has confirmed whether this is a
real, fixable Kettle gap or a disclosed non-defect (no live test calls the `UtcOffset`-producing site, and
no derived `$package$` class currently exposes a callable `UtcOffset(...)` factory at all) — research
determines the outcome before any fix is attempted.

## v1 Requirements

Requirements for this milestone. Each maps to a roadmap phase.

### kotlinx-html

- [x] **HTMLDSL-03**: `kotlinx-html`'s generic-receiver default-argument bridges (`html`, `body`, `div`,
  `p`, `htmlObject`, `htmlVar` — each currently carrying exactly 2 `$default` skip entries) resolve
  correctly from a real Scala 3 caller against the real published `kotlinx-html-jvm:0.12.0` jar, instead of
  the generic receiver's own type parameter erasing to `Object` instead of its `TagConsumer` bound when the
  `$default` descriptor is computed.
- [x] **HTMLDSL-04**: `kotlinx-html`'s `html` block overload (`FIDELITY-01`) and the curried-call-shape
  mechanism that generalizes it — Kettle deriving a default-argument function's defaulted trailing
  parameters as flat-arity overloads sharing ONE combined argument list, never two curried lists — is fixed
  (or, if measurement shows the real fix is materially larger than this milestone's scope, narrowed and
  disclosed rather than forced) so that the library's own canonical curried call shape resolves for every
  duplicated tag name, not only via the single-combined-argument-list workaround Phase 102 already proved.
  Delivered narrowed: bare-block calls (including `html`'s and the nested `html { body { p { ... } } }`
  chain) resolve via flat overloads that keep the block; the explicit-argument-plus-braces two-list shape, a
  lone `null` leading argument, and `html`'s two reduced-form erasure collisions remain disclosed limits.
- [x] **HTMLDSL-05**: A name colliding between a top-level property and a top-level function across two
  files of the same package (currently refused, not merged, since Scala cannot hold both a `val` and a
  `def` of one name in one object) is either genuinely resolved for the shapes `kotlinx-html` exercises, or
  confirmed as a permanent Scala-side limitation and disclosed as such rather than silently left ambiguous.
- [x] **HTMLDSL-06**: Reaching `kotlinx-html`'s `body` via a directly-constructed `HTML` receiver, currently
  blocked by an unrelated derived-constructor parameter-type mismatch, resolves correctly from a real Scala
  3 caller against the real published jar.

### kotlinx-datetime / ktor-client-core

- [x] **DATETIME-01**: `kotlinx-datetime`'s `UtcOffset` and `ktor-client-core`'s `HttpClient` co-located-name
  reachability is measured for the first time (no prior phase has called either site), and either fixed if
  a real, tractable gap is found, or disclosed as a confirmed non-defect if the measurement shows no real
  call site is actually blocked. Measured and closed as a confirmed non-defect: `UtcOffset`'s four arities
  run end to end, and `HttpClient`'s overloads are merged, with its engine-factory form proven and its two
  `HttpClientConfig<*>`-block forms blocked by the already-disclosed invariant star-projection limit, not by
  a name collision.

## Out of Scope

Explicitly excluded. Documented to prevent scope creep.

| Feature | Reason |
|---------|--------|
| `BOUNDS-02` (method-level F-bounds via `@JvmMultifileClass` facade parts) | Confirmed upstream `scalac` limitation, filed at `scala/scala3#27176`, fixed upstream but not yet released (milestoned `3.10.1`); user's own standing decision is wait-for-upstream, not build-a-workaround |
| `KMP-08` (`.klib` ingestion) | A genuinely separate binary format/problem, architecturally a brand-new front-end, not a bug fix in this milestone's sense |
| `KMP-09` (Android `.aar` target support) | A distinct KMP target with its own packaging/API-level desugaring wrinkles, not named in this milestone's scope |
| 2 stale `docs/FEATURE_PARITY.md`/`examples/feature-showcase/README.md` wording items | Cosmetic documentation staleness, unrelated to this milestone's engine-fix focus — a future docs pass's concern |
| `jackson-module-kotlin`'s reified family, `kotlin.time.Instant`'s mangled-method reachability | Already confirmed permanent boundaries (v2.6), not new scope — see `PROJECT.md`'s Out of Scope section |

## Traceability

Which phases cover which requirements. Updated during roadmap creation.

| Requirement | Phase | Status |
|-------------|-------|--------|
| HTMLDSL-03 | Phase 103 | Complete |
| HTMLDSL-04 | Phase 106 | Complete |
| HTMLDSL-05 | Phase 105 | Complete |
| HTMLDSL-06 | Phase 104 | Complete |
| DATETIME-01 | Phase 107 | Complete |

**Coverage:**
- v1 requirements: 5 total
- Mapped to phases: 5/5 (ROADMAP.md created 2026-10-24: Phases 103-107, one phase per requirement)
- Validated: 5/5 (HTMLDSL-03, Phase 103; HTMLDSL-06, Phase 104; HTMLDSL-05, Phase 105; HTMLDSL-04, Phase 106 (narrowed); DATETIME-01, Phase 107 (confirmed non-defect))
- Unmapped: 0

---
*Requirements defined: 2026-10-24*
*Last updated: 2026-10-26 after Phase 107 closed (DATETIME-01 Complete, confirmed non-defect,
`PHASE107-GATE: PASS`) — `UtcOffset`'s four arities run end to end against the real
`kotlinx-datetime-jvm:0.8.0` jar, and `ktor-client-core`'s `HttpClient` overloads are merged, with its
engine-factory form proven and its two `HttpClientConfig<*>`-block forms blocked by the already-disclosed
invariant star-projection limit, not by a name collision. All 5 of v2.8's requirements are now Complete.*
