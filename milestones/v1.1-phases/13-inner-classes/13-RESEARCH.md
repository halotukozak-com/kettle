# Phase 13 Research — Inner Classes

**Researched:** 2026-09-02 (orchestrator inline — subagent researcher unreliable this session; findings read
directly from source with Read/Grep, same approach as Phase 12)
**Confidence:** HIGH for code sites and the recommended implementation shape; MEDIUM for the exact
`$outer`/constructor JVM shape kotlinc emits (needs the ground-truth task this research prescribes)

## Summary

**Recommended implementation folds the outer instance into the existing `primaryConstructorParams` list as
an ordinary leading value parameter at EXTRACTION time.** If that works (very likely — it's the same
"a receiver is structurally identical to a regular value parameter" principle already used for
`extensionReceiver`), then the mapper, pickler, and ALL runtime backing need **zero further changes** —
they already treat every entry in `primaryConstructorParams` uniformly. This is Option B at its cheapest:
not just "moderate", but potentially a 2-file, ~15-line change plus a new `isInner` refusal path for the
cases this phase does not attempt.

---

## 1. Current state — the silent drop (the bug INNER-01 closes)

`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`:
- `extractClass` (line ~161) builds `ctorParams` (line ~223-227):
  ```kotlin
  val ctorParams =
      irClass.primaryConstructor
          ?.parameters
          .orEmpty()
          .filter { it.kind == IrParameterKind.Regular }
          .map { it.toKValueParam() }
  ```
  This filters to `IrParameterKind.Regular` ONLY — an inner class's constructor also carries a leading
  `IrParameterKind.DispatchReceiver` parameter (the outer instance), which is silently dropped here. Today,
  nothing reads `irClass.isInner` anywhere in the codebase (`grep -rn isInner` across all `src/main` = zero
  hits).
- `nested` (line ~296-299) recurses `extractClass` on every `IrClass` child of `irClass.declarations`,
  `inner` or not — an `inner class` already flows into `KClassDecl.nested` today, just with its outer
  parameter missing, silently producing a wrong-arity constructor. A Scala consumer who somehow constructs
  one gets a real, silent runtime failure (wrong arg count / `NoSuchMethodError`), never a diagnostic.

`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt`:
- `KClassDecl` (line ~308-330) has no `isInner` field. `KValueParam` (line ~129) is a plain
  `(name, type, hasDefault)` triple — structurally generic enough that an outer-instance parameter fits with
  zero model changes to `KValueParam` itself.

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`:
- `mapTopLevelClass`'s `KDeclKind.CLASS, KDeclKind.INTERFACE` branch (line ~244-300) routes every
  `decl.nested` entry (filtered `!isCompanion && visibility == PUBLIC`) into the outer's companion object
  via `mapClassDef` + `.copy(owner = ...)` (line ~263-267) — the `Either.Left`/`Ior.Both` mechanism, frozen
  by `NestedClassShapeAcceptanceTest`'s `NESTED_CLASS_TYPEDEF_TAGS` triple. **This routing does not currently
  distinguish `inner` from static nested** — both go through identically. An `inner` class must NOT silently
  fall through here unless its outer parameter is already correctly present in `primaryConstructorParams`
  (in which case the existing routing is actually CORRECT and needs no branching at all — see §2).

## 2. Recommended shape — fold outer into `primaryConstructorParams`

1. **`KClassDecl` gains `isInner: Boolean = false`** (mirrors `isValueClass`, `isCompanion` — a plain flag,
   not yet a behavior).
2. **`IrModuleExtractor.extractClass`**: read `irClass.isInner`. When true:
   - extract the outer type from `irClass.primaryConstructor?.parameters?.singleOrNull { it.kind == IrParameterKind.DispatchReceiver }` (its `.type.toKTypeRef()`)
   - **prepend** a synthetic `KValueParam(name = <collision-safe outer name>, type = outerType)` to
     `ctorParams` (the SAME list that becomes `primaryConstructorParams`) — reuse the collision-avoidance
     idiom `receiverName()` already provides for the extension-receiver case (line ~112 `RECEIVER_BASE_NAME`,
     used at `extractFunction` for `receiverName(it, regular.map{...} + contextParams.map{...})`); a natural
     choice is a sibling `OUTER_BASE_NAME = "outer"` const with the same collision-safe naming helper.
   - Refuse (not silently drop) an `inner` class whose outer is itself generic (captured outer type params —
     STACK.md: `Inner<Q, Outer(P)>` in IR dumps) — out of this phase's scope per REQUIREMENTS.md's Deferred
     note. A located `UnsupportedConstruct` diagnostic, `refuse()`-style — but note `refuse()` lives in the
     MAPPER (`KotlinToScala3Mapper`), not the extractor (the extractor has no diagnostic registry access —
     confirmed for `typealias` in Phase 12, where the extractor passes a `typeParameterNames` field through
     to the mapper to refuse there rather than silently dropping in the extractor). **Same pattern here:**
     thread `isInner` (and, if present, a "this outer is generic" flag) through to `KClassDecl`/the mapper,
     and refuse there — never drop silently in the extractor.
3. **Mapper — likely NO code change needed for the happy path.** If the outer parameter is already a normal
   entry in `decl.primaryConstructorParams` by the time `mapTopLevelClass` runs, the existing nested-class
   companion-member routing (line ~244-300) picks it up exactly like any other constructor parameter — no
   new branch needed for construction/pickling. What DOES need a small addition: refuse `isInner == true`
   with a captured-generic-outer, and (if the ground-truth task finds the generic-outer case is common
   enough to matter) consider deferring ALL `inner`-of-generic-outer, not just the captured-type-param case.
4. **Pickler, runtime backing — NO CHANGE.** Both already treat `primaryConstructorParams` uniformly; this
   is the entire appeal of folding the outer in at extraction time rather than modeling it as a distinct
   concept end-to-end.

**If the ground-truth measurement (§3) shows this DOESN'T work** — e.g. real scalac's own `Outer#Inner`
convention conflicts with treating the outer as an ordinary constructor param in some way not yet
anticipated — the phase downgrades INNER-01 to **safe refusal**: read `isInner`, refuse in the mapper with a
located `INNER_CLASS`-category diagnostic (parallel to `TYPE_ALIAS`/`NESTED_CLASS`), full support to v2.

## 3. Ground-truth measurement (the phase's first task — carries NO requirement ID)

New `InnerClassGroundTruthTest` (`kettle-tasty-emitter/src/test/`), same idiom as
`ArrowShapeGroundTruthTest`/`TypeAliasGroundTruthTest` (`ScalaOracle.compile` → `TastyDump.parse` →
`AstDecoder.decode`), plus a javap step:

1. **javap a Kotlin `inner class`** (`class Outer(val label: String) { inner class Inner(val n: Int) { fun describe() = "$label:$n" } }`):
   record the `$outer` field name, the constructor descriptor (`<init>(LOuter;I)V` expected — outer type
   first), and confirm the outer param position/type.
2. **Real-scalac ground truth**: dump `class Outer(label: String) { class Inner(n: Int) { def describe = ... } }`
   (Scala's own native inner class) — record its `TYPEPARAM`/`TEMPLATE`/constructor shape for comparison
   ONLY (Kettle is not attempting to MATCH this shape — Option B deliberately does NOT produce a genuine
   Scala inner class, it produces a companion-hosted class with a leading `outer` param — this dump is a
   reference point, not a target).
3. **The actual decision test**: with the prototype extraction change from §2 applied (on a throwaway branch
   if the plan wants extra safety, though this change is small enough it may just be developed directly with
   tests-first), a real `invokeObjectMethod` proving:
   `val o = new Outer("L"); val i = Outer.Inner(o, 5); i.describe() == "L:5"` — or whatever the actual
   generated call shape is once `mapClassDef` + the companion-member routing processes the inner class with
   its folded-in outer param — asserted on **both** matrix legs.
4. **The regression guard** (mandatory, run every time this phase touches the extractor/mapper):
   `NestedClassShapeAcceptanceTest` (its `NESTED_CLASS_TYPEDEF_TAGS` triple must be byte-identical —
   confirms non-`inner` nested classes are completely unaffected), `ArrowEitherAcceptanceTest`,
   `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest` — all unchanged, both legs.

## 4. Plan decomposition (closing-plan-only requirement ticks — a tracked past bug)

Recommended **3 plans**, sequential (concurrent-Gradle-build hazard):

| Plan | Wave | requirements | Content |
|------|------|--------------|---------|
| 13-01 Ground truth | 1 | `[]` | `InnerClassGroundTruthTest.kt` — javap + real-scalac dump; a written note on which of Option B / safe-refusal this phase will ship, based on the measurement. No production change. |
| 13-02 Implementation (or refusal) | 2 | `[]` | Per 13-01's verdict: either the `KClassDecl.isInner` + extractor outer-param-folding + mapper refusal-for-generic-outer change (§2), OR (if 13-01 recommends refusal) the safe-refusal path only. Unit tests in kettle-model/kettle-compiler-plugin/kettle-mapper. |
| 13-03 Closing | 3 | INNER-01 | Rung-3 acceptance test (`InnerClassAcceptanceTest`) proving construction + a method reading both outer and inner state, dual-channel assertion, both legs — OR, if refusal shipped, an acceptance test proving the located diagnostic fires and no silent trap remains. Regression guard re-run (§3.4) both legs. Full gate + both showcases. Tick INNER-01; update `FEATURE-PARITY.md`. |

## 5. Regression-guard commands

```bash
./gradlew build --continue -PscalaTestVersion=3.3.8
./gradlew build --continue -PscalaTestVersion=3.8.4
./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.NestedClassShapeAcceptanceTest' -PscalaTestVersion=3.8.4
./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.ArrowEitherAcceptanceTest' --tests 'dev.kettle.plugin.ArrowIorAcceptanceTest' --tests 'dev.kettle.plugin.NestedSubtypeAcceptanceTest' -PscalaTestVersion=3.8.4
examples/feature-showcase/run.sh
examples/arrow-showcase/run.sh
scala-cli run examples/feature-showcase/scala-consumer/Main.scala --scala 3.8.4
scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala 3.8.4
```

## Validation Architecture

`workflow.nyquist_validation` is `true`. JUnit 5 + Gradle + `ScalaOracle` + `TastyDump`/`AstDecoder` + javap
— no new framework.

### Phase Requirements → Test Map

| Req ID | Behavior | Test type | Automated command | File |
|--------|----------|-----------|-------------------|------|
| INNER-01 | Single-level `inner class` constructible with wired outer reference, executes correctly on both legs — OR safely refused with a located diagnostic, no silent trap | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.InnerClassAcceptanceTest' -PscalaTestVersion=3.3.8` (and 3.8.4) | ❌ W0 `InnerClassAcceptanceTest.kt` |
| (none) | `$outer` field/ctor shape measured; Option-B-vs-refusal decision recorded | ground truth | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.InnerClassGroundTruthTest' -PscalaTestVersion=3.3.8` (and 3.8.4) | ❌ W0 |
| (none) | Non-`inner` nested-class routing unchanged | regression | `NestedClassShapeAcceptanceTest`, `ArrowEitherAcceptanceTest`, `ArrowIorAcceptanceTest`, `NestedSubtypeAcceptanceTest` | existing |

### Sampling Rate
- Per task: single test, fast leg.
- Per plan: `./gradlew build --continue -PscalaTestVersion=3.8.4`.
- Closing plan gate: full build both legs + both showcases both consumer legs.

### Wave 0 Gaps
- [ ] `InnerClassGroundTruthTest.kt` (13-01)
- [ ] `KClassDecl.isInner` field, extractor outer-param-folding (13-02, if Option B) or `INNER_CLASS` refusal category (13-02, either path)
- [ ] `InnerClassAcceptanceTest.kt` (13-03)

### Manual-Only
None.

## Still Refuse (either outcome)

- `inner class` of a generic outer with captured outer type parameters.
- Multi-level nested `inner` (`Outer.Middle.Inner`).
- `inner` declared inside a companion / `object`.
- Full path-dependent construction syntax (`outer.Inner(...)`, i.e. Option A) — v2.

## Sources

- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — `extractClass`
  (161-306), `ctorParams` (223-227), `nested` (296-299), `extractFunction`'s receiver-folding precedent
  (309-345, esp. `RECEIVER_BASE_NAME`/`receiverName()`).
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KClassDecl` (308-330),
  `KValueParam` (129-137).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapTopLevelClass` (232-300+),
  the nested-class companion-member routing (244-300), `mapTypeAlias`'s extractor-can't-refuse /
  mapper-refuses-with-propagated-reason precedent (Phase 12, directly reusable pattern).
- `.planning/research/STACK.md` §6 "`inner class` + outer reference" (IR accessors, JVM shape, Option A/B).
- `.planning/research/PITFALLS.md` Pitfall 5 (the `$outer` NPE trap, the `Either.Left` regression risk).
- `.planning/phases/13-inner-classes/13-CONTEXT.md`.
