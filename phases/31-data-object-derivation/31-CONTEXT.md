---
phase: 31
slug: data-object-derivation
status: draft
created: 2026-09-09
---

# Phase 31 Context — Data Object Derivation

## Phase Boundary

Ground truth: `project_kettle_data_object_gap` (Claude's own memory — the original discovery pointer) and
`examples/consumer-showcase/README.md` § "What this found" (finding #1) — both document the SAME real,
measured failure, found during v1.3 while building `examples/consumer-showcase/` against real, unmodified
`org.http4k:http4k-core:6.58.0.0`.

**The finding**: a Kotlin `data object` (the zero-constructor-parameter singleton variant of `data class`,
Kotlin 1.9+) aborts the **WHOLE containing jar's derivation** — not just its own type. http4k-core has real
`data object` singletons nested in sealed hierarchies, so the jar can't be consumed at all today.

> **Correction (31-RESEARCH.md, verified 2026-09-09):** `GzipCompressionMode$Memory` is NOT a `data object`
> (it's an ordinary class with `int` ctor params) — the earlier draft of this doc was wrong. The REAL nested
> `data object`s in `http4k-core:6.58.0.0` are: `BodyMode.Memory` / `BodyMode.Stream` (in `sealed class
> BodyMode`), `ParamMeta.FileParam` (in `sealed class ParamMeta`), `ServerConfig.StopMode.Immediate`. The
> real BARE `data object` is `org.http4k.routing.Wildcard`. All nested cases are declared in the parent's
> class body (not as top-level siblings) — that shape is downstream-blocker #1 below.

**Where it breaks** (measured, confirmed by reading the code 2026-09-09 — do NOT re-derive, but DO verify the
full path in research):
- `kettle-metadata-frontend` extracts a `data object` faithfully: `MetadataClassExtractor.kt:101`
  (`ClassKind.OBJECT -> KDeclKind.OBJECT`) and `:265` (`isData = kmClass.isData`, straight off
  kotlin-metadata) → a `KClassDecl` with `isData = true`, `kind = KDeclKind.OBJECT`,
  `primaryConstructorParams = []`.
- `kettle-model`'s `KClassDecl.init` then throws. **TWO `require`s both reject this shape, not one**:
  - `KotlinDecls.kt:404` — `require(!isData || primaryConstructorParams.isNotEmpty())` ("a data class …
    must have at least one parameter").
  - `KotlinDecls.kt:408` — `require(!isData || kind == KDeclKind.CLASS)` ("marked data but its kind is
    $kind").
  ROADMAP/REQUIREMENTS characterise this as "a one-line `require` guard" — that's optimistic; **both**
  guards encode "data ⇒ class-with-params" and both must learn that `data object` (`isData && kind ==
  OBJECT && params.isEmpty()`) is legal. Research owns confirming whether that's the whole fix.
- `kettle-mapper` already has `KDeclKind.OBJECT` handling (`KotlinToScala3Mapper.kt:267`) and multiple
  `if (decl.isData)` branches (`:332`, `:791`, `:796`, `:800`, `isCase = decl.isData` at `:836`), so the
  downstream representation path MAY largely exist already — but the model-level `require` throws before the
  mapper is ever reached, so it's untested for this shape. Research must ground-truth whether mapper +
  `kettle-tasty-emitter` actually produce a correct Scala 3 **`case object`** for a `data object` once the
  `require`s are relaxed, or whether a downstream gap surfaces.

**What Phase 31 owes** — `ROADMAP.md` § "Phase 31" Success Criteria, verbatim, do not re-derive:
1. `KotlinDecls.kt:404`'s `require` guard is fixed to account for `kind == KDeclKind.OBJECT`, confirmed by a
   real bare `data object` fixture deriving successfully — real scalac compile + real JVM execution of a
   singleton reference (not just a passing unit assertion). *(Note: also `:408` per the finding above — SC1's
   intent is "a `data object` derives", not "exactly one line changed".)*
2. A `data object` nested inside a sealed hierarchy (matching http4k's own shape — a `sealed interface` with
   `data object` cases) derives successfully and participates correctly in exhaustive Scala 3 pattern
   matching, real-scalac-compiled and real-JVM-executed.
3. Real, unmodified `org.http4k:http4k-core:6.58.0.0` — containing real `BodyMode$Memory`/
   `GzipCompressionMode$Memory` `data object` singletons nested in sealed hierarchies — derives cleanly
   end-to-end (the WHOLE jar, not just the one type), confirmed by a real scalac compile and real JVM
   execution referencing these singletons.

**Frozen boundary this phase**: among the 4 v1.4-unfrozen modules, `kettle-model/src/main` is certain (the
two `require`s). `kettle-mapper/src/main` and `kettle-tasty-emitter/src/main` are IN scope **only if**
research shows the representation path is genuinely missing/broken downstream — do not pre-emptively edit
them; investigate first. `kettle-metadata-frontend/src/main` is very unlikely to need a change (it already
extracts the shape correctly). **STILL frozen**: all 5 delivery-layer modules (`kettle-consumer`,
`kettle-gradle-plugin`, `kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`).

## Implementation Decisions

**Investigation-first, no premature fix commitment.** Wave 0 = a real ground-truth pass: (a) build a bare
`data object` fixture + a `sealed interface` + `data object` cases fixture, run them through the real
`DerivedJarAssembler`, watch the `require` fire; (b) relax the `require`s in a scratch branch and trace what
the mapper + emitter actually produce — does a `data object` become a well-formed Scala 3 `case object`?
does the sealed-hierarchy case participate in exhaustive match? (c) `javap`/TASTY-inspect the derived output
vs a native Scala 3 `case object` reference. Only then design the real fix. Mirrors this project's
"ground-truth plan before implementation" convention (v1.1 Phase 11, v1.2 Phase 19, v1.3 Phase 26, v1.4
Phase 30).

**Regression fixture shape.** BOTH a synthetic/minimal fixture set (bare `data object`; `data object` in a
sealed hierarchy — matching http4k's actual shape) AND the real `org.http4k:http4k-core:6.58.0.0`
end-to-end re-run (DATAOBJ-02) — mirroring Phase 30's `CorruptedClassfileFixtureTest` + `OkHttpConsumerProofTest`
pairing. Do not substitute one for the other.

**Where the tests run.** Reuse `kettle-testkit`'s existing consumer-proof pattern — a new
`Http4kConsumerProofTest` (or similarly named) mirroring `OkHttpConsumerProofTest.kt`'s shape (a new
`http4kProbe` resolvable Gradle configuration for real `org.http4k:http4k-core:6.58.0.0` + its real
transitive deps, injected as a `-D` system property like `kettle.okhttpJvm.files`), plus the synthetic
fixtures in whatever source set matches Phase 30's `corruptFixture` precedent. Model-level `require` behaviour
gets a plain `kettle-model` unit test too.

**Scala 3 target shape.** A Kotlin `data object` → a Scala 3 **`case object`** (singleton, structural
`toString`/`equals`/`hashCode`, `Mirror.Singleton`, exhaustive-match participation). A `data object` has NO
`copy`/`componentN` by Kotlin's own design (unlike `data class`) — so nothing extra is owed there; confirm
the mapper doesn't try to synthesise them.

## Canonical References

- `project_kettle_data_object_gap` (Claude's own memory) — the original discovery.
- `project_kettle_engine_gaps_from_examples` (Claude's own memory) — lists this as gap #1 of 5, with the
  `KotlinDecls.kt:404` pointer.
- `examples/consumer-showcase/README.md` § "What this found", finding #1 — the same finding for a general
  audience; also documents findings #2-5 (Phases 32/33's scope) for cross-reference.
- `.planning/ROADMAP.md` § "Phase 31" — the 3 success criteria verbatim + the milestone's cross-cutting rules
  (frozen-boundary handling, sequential builds, closing-plan-only requirement ticks).
- `.planning/REQUIREMENTS.md` — DATAOBJ-01 / DATAOBJ-02 exact wording.
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — the `KClassDecl.init` block
  (both `require`s at `:404` and `:408`); read the surrounding `init` for other invariants a `data object`
  might trip (e.g. `:401` companion guard is fine; check `enumEntries`, `sealedSubclasses`, `isSealed`).
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt:101`/`:265` — where
  `kind`/`isData` are set.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `:267` (`KDeclKind.OBJECT`
  branch), `:332`/`:791`/`:796`/`:800`/`:836` (`isData` branches).
- Phase 30's `OkHttpConsumerProofTest.kt` + its `okhttpProbe` Gradle wiring in `kettle-testkit/build.gradle.kts`
  — the exact pattern to copy for `http4kProbe` / `Http4kConsumerProofTest`.

## Specific Ideas

- The nested-in-sealed shape is the interesting one: http4k's `BodyMode` is (likely) a `sealed interface`/
  `sealed class` with `data object Memory` (and other) cases. Kettle already maps Kotlin sealed hierarchies
  to Scala 3 `sealed` + `Mirror.SumOf` (v1.0 Phase 5, v1.2 Phase 21). Check that a `data object` case slots
  into that machinery as a `case object` child with the right `PermittedSubclasses`/child-ref wiring — this
  is where a downstream (mapper/emitter) gap is most likely to hide, not in the bare singleton.
- Check whether `MetadataMemberExtractor.kt:204` (`owner.isData && kind == MemberKind.SYNTHESIZED`) does
  anything surprising for a `data object`'s synthesised members (`toString`/`equals`/`hashCode` with no
  `componentN`).
- A `data object`'s `@Metadata` may or may not carry the same synthesised-member set as a `data class`;
  ground-truth with a real `javap`/metadata dump of a compiled `data object`.

## Deferred Ideas (OUT OF SCOPE)

- MULTIFILE-01/02 (Phase 33), BYTEARRAY-01/02 + ABSTRACT-01/02 (Phase 32), EXAMPLE-01 (Phase 34), SCALA39-01/02
  (Phase 35) — not this phase.
- `examples/consumer-showcase/` reverting to real http4k — Phase 34's closing-acceptance concern, not here
  (this phase proves the fix with its own new `kettle-testkit` consumer-proof test against real http4k-core).
- Any `value class` / `data class` `copy`/`componentN` fidelity re-audit — a `data object` has none by
  design; out of scope.
- Any delivery-layer change — out of v1.4's whole scope.
- The separate `okhttp3/Handshake` `APPLIEDtpt`/162 `MatchError` (Phase 30's routed-forward finding) — Phase
  34 / v1.5, unrelated to `data object`.
