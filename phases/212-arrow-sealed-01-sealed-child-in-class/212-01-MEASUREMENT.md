# 212-01 Measurement: sealed type declared inside another class

Measured 2026-11-22 on `origin/main` 89a371a63 in the throw-away worktree `.claude/worktrees/sealed-probe` (branch `measure/sealed-nested-child`, nothing committed, probe files deleted and `build.gradle.kts` reverted afterwards; `git status --short` empty, 0 commits ahead). SCRATCH = `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p212-01`. Probe sources, dumps and logs are in `planning-files/probe-sources/` and `planning-files/dumps/`.

## Verdict (machine lines)

```
212 design: leaf-first
212 emitter change: none
```

## 1. Mapper dump (Task 1) - `dumps/mapper-dump.txt`, log `dumps/212-01-dump.log` (BUILD SUCCESSFUL)

Method: a scratch test in `kettle-tasty-emitter` (it already has mapper + metadata-frontend on its test classpath) ran `MetadataModuleExtractor.extractFrom(jar, classpath)` over the three real 2.3.0 Arrow jars and `module.mapped()`, printing the Kotlin decl tree, the mapped Scala3 tree and every `UnsupportedFeature`.

| Declaration | Family | Kotlin `sealedSubclasses` (dotted, `isTopLevel`) | Children map cleanly? | Refusal as printed (`declarationName`) |
|---|---|---|---|---|
| `RaiseAccumulate.Value` | A (siblings) | `RaiseAccumulate.Error`, `RaiseAccumulate.Ok`, both `top=false` | yes: `Error`, `Ok` are in the owner companion's `nestedClasses`, owner `RaiseAccumulate`, no refusal of their own. `Error` ctor param is `Function0<Nothing>` and maps. | `sealed class arrow.core.raise.Value` |
| `Target.TargetWithFoci` | A (siblings; itself a child of top-level `Target`) | `DataClassDsl, Iso, Lens, Prism, SealedClassDsl, ValueClassDsl`, all `top=false` | yes: all six in `nestedClasses` (the `List<Focus>` ctor params map) | `sealed class arrow.optics.plugin.internals.TargetWithFoci` |
| `CircuitBreaker.State` | B (self-nested) | `State.Closed`, `State.HalfOpen`, `State.Open`, all `top=false` | yes: all three mapped under the hosted object `State` (`Open`/`HalfOpen` have INTERNAL ctors, `Duration`/`TimeMark`/`CompletableDeferred` params) | `sealed class arrow.resilience.State` |
| `CircuitBreaker.OpeningStrategy` | B | `OpeningStrategy.Count`, `OpeningStrategy.SlidingWindow` | yes, plus their `Companion` objects hosted (`object Count`, `object SlidingWindow`) | `sealed class arrow.resilience.OpeningStrategy` |
| `Schedule.Decision<Input,Output>` (sealed interface) | B | `Decision.Continue`, `Decision.Done`, both `top=false` | yes: both mapped (`Continue` carries `Duration` and the suspend `step`) | `sealed interface arrow.resilience.Decision` |

Each refusal text is exactly `its subclass(es) ... are declared inside another class body, which Kettle does not emit; it is emitted as an ordinary open type instead, so Scala 3 exhaustiveness checking will not apply to it`. Note: the printed `declarationName` is the PACKAGE-qualified bare name (`arrow.core.raise.Value`, not `...RaiseAccumulate.Value`); any ratchet or pin that matches on the declaration name must expect that form.

Facts that differ from or add to the plan text:
- ksp lane: the top-level `Target` is already `sealed=true` today with `@Child` for `Copy` and `TargetWithFoci`. Only the intermediate node `TargetWithFoci` is refused (`sealed=false`).
- No child of the five has a diagnostic of its own (all `total unsupported` entries are the sealed refusals plus unrelated `REIFIED_TYPE_PARAMETER`/`VALUE_CLASS` function refusals). D-3 therefore has no census case: no census parent stays open because a child fails to map.
- Metadata `permittedSubclasses` is empty for all five (`[]`), matching the javap finding.
- NOT done: the plugin-source (IR extractor) dump of the vendored `RaiseAccumulate.kt`. I did not compare `IrModuleExtractor.toKSealedSubclass` with the metadata lane at run time; the plan text says both give `isTopLevel=false`, which I only confirmed for the metadata lane.

### Extra row (coordinator scope addition): top-level sealed `Shape`, child in an UNRELATED class `Holder`
Real kotlinc 2.0.21 (`/opt/homebrew/bin/kotlinc`; not the repo-pinned version) compiled `planning-files/probe-sources/Shape.kt`: `sealed class Shape` + `class Holder { class Circle : Shape(); class Square : Shape() }`, and `sealed class Shape2` + `class Holder2 { class Pub; private class Hidden; companion object }`.
- Kotlin metadata for `Shape` DOES list `kettle.unrel.Holder.Circle` and `Holder.Square` in `sealedSubclasses` (`top=false`); `Shape2` lists `Holder2.Hidden` and `Holder2.Pub`. So the parent's own metadata names the children.
- Today Kettle: refusal site is the top-level path (`buildCompanionObjectDef` predicate: the child path must start with `"Shape."`, it starts with `Holder.`), `SEALED_HIERARCHY_NOT_EMITTABLE` with the same text, `Shape` emitted unsealed (`sealed=false`, no `@Child`). `kettle.unrel.Shape: ... Holder.Circle, Holder.Square are declared inside another class body ...`.
- `Holder.Circle` and `Holder.Square` ARE emitted hosted in the companion of `Holder` (`nestedClasses=2`, owner `kettle.unrel.Holder`).
- Variant with a private child: `Holder2.Hidden` is NOT hosted (`emittableNestedDecls` filters on `isJvmPubliclyVisible`, so the private class silently disappears from the mapped output; `Holder2` hosts only `Pub` and `Companion`). `Shape2` is refused with both children named.

## 2. Scala 3 target shape and pickler probe (Task 2)

### 2a. Hand-written Scala 3 (no Kettle)
`planning-files/probe-sources/{A,B,C,D,E,Use,BadUse}.scala`: (a) `object RaiseAccumulate { sealed abstract class Value[+A]; Error; Ok[+A] }` (siblings), (b) `object CircuitBreaker { sealed abstract class State; object State { Closed, HalfOpen, Open } }` (children two levels deep), (c) `sealed abstract class Target` with `Target.TargetWithFoci` a sealed child AND a sealed parent, (d) `object Schedule { sealed trait Decision[-I,+O]; object Decision { Continue, Done } }`, (e) `sealed abstract class Shape` with children in an UNRELATED `object Holder`. Compiled with the real scalac 3.3.9, 3.9.0 and 3.10.1 compilers from the Gradle cache (`java -cp <oracle classpath> dotty.tools.dotc.Main -Werror`): all five compile with an exhaustive `match` under `-Werror` on all three legs; `BadUse.scala` (missing a child) gives `match may not be exhaustive ... would fail on pattern case: _: hand.CircuitBreaker.State.HalfOpen` / `_: hand.Holder.Square` on all three legs.
Note: `scala-cli` could not be used for 3.10.1 (HTTP 429 from Maven Central); I did not retry. The Gradle-cached compilers were used instead for all three legs.

TASTY dump (`dumps/dump-{CircuitBreaker,Target,RaiseAccumulate,Holder}-<leg>.txt`, produced with `dotty.tools.dotc.core.tasty.TastyPrinter`): the sealed hosted class is a `TYPEDEF State` inside the module-class TEMPLATE of `CircuitBreaker$` with flags `SEALED ABSTRACT` and one `ANNOTATION` per child: `TYPEREF Child -> TERMREFpkg scala.annotation.internal`, `APPLY(TYPEAPPLY(SELECTin <init>(NEW Child), TYPEREFsymbol <child>))`. The child type is a `TYPEREFsymbol` whose prefix is `THIS -> TYPEREFsymbol State$ -> THIS -> ...` (owner chain depth 2 for `State.Closed`). I only diffed the three legs mechanically (3.3.9 vs 3.9.0 differ in 23 lines per file, which are header/version/name-table lines; 3.3.9 vs 3.10.1 differ in 60-636 lines, which I did NOT examine). The dumps show the target SHAPE; the verdict below does not rest on diffing them against Kettle output.

### 2b. Kettle pickler over real mapper output (the verdict evidence)
Method: for each lane the scratch test took the real mapped units (`MetadataModuleExtractor` + `mapped()`), post-processed the hosted classes (`copy(isSealed = true, annotations = children as Scala3Annotation(TypeArg(owner-chain Scala3TypeRef)))` where the ref is `Scala3TypeRef.inPackage(pkg, Outer)` folded with `Scala3TypeRef(null, name, owner = prev)`, the same shape `Scala3TypeMapping.ownerQualified` builds), wrote them with the production `Scala3TastyEmitter().writeTo(unit, dir, createRootClassFile = true)`, then compiled a Scala consumer against the output with the real scalac (`ScalaOracle`), `-Werror`, once per leg (3.3.9, 3.9.0, 3.10.1). Logs `dumps/212-01-tasty-<leg>.log`, results `dumps/tasty-probe-<leg>.txt`. Requires `kettle-runtime` (CoroutineSuspended) on the classpath for the resilience units; I added it to the scratch worktree's test classpath only.

| Shape | Exhaustive match, `-Werror` | Match missing a child | 3.3.9 | 3.9.0 | 3.10.1 |
|---|---|---|---|---|---|
| `RaiseAccumulate.Value` (siblings, generic `+A`) | compiles clean | error naming `RaiseAccumulate.Ok[Int]` | pass | pass | pass |
| `CircuitBreaker.State`, `OpeningStrategy` (depth-2 owner chain) | compiles clean | error naming `State.HalfOpen` | pass | pass | pass |
| `Schedule.Decision[String,String]` (generic sealed interface; also `Mirror.SumOf` summoned) | compiles clean | (not probed) | pass | pass | pass |
| `Target` + `Target.TargetWithFoci` (sealed node that is itself a `@Child`) | compiles clean, root match expanding into the six leaves also clean | error naming 4 missing leaves | pass | pass | pass |
| top-level `Shape`, children `Holder.Circle`/`Holder.Square` in an unrelated class | compiles clean | error naming `Holder.Square` | pass | pass | pass |
| top-level `Shape2` with a PRIVATE hosted child `Holder2.Hidden` (hand-built: `Pub.copy(simpleName = Hidden, isPrivate = true)` added to the `Holder2` companion; `@Child` list `Hidden`, `Pub`) | `case Pub` + `case _` clean; `case Pub` alone is diagnosed `would fail on pattern case: _: kettle.unrel.Holder2.Hidden` | | pass | pass | pass |

(On 3.3.9 the exhaustivity message is an Error, on 3.9.0 and 3.10.1 a Warning promoted by `-Werror`; both fail the compile.)

Verdict: FEASIBLE, no emitter change. The pickler already writes: SEALED on a hosted class, `@Child` with an owner chain of depth 2, a sealed hosted node that is also a `@Child`, a generic sealed interface, children named across units (`Shape` in one unit, `Holder.Circle` in another), and a private hosted child. `212 emitter change: none`.

Caveats found while probing (affect the fixtures in 212-02/03, not the design):
1. `Mirror.SumOf` summon (the red recipe in 212-COMMON section B) fails on a correctly sealed hierarchy whose children are NOT case classes: scalac says `child class Ok is not a generic product because it is not a case class`. It fails the same way for `RaiseAccumulate.Value`, `CircuitBreaker.State`, `Shape`. It works for `Schedule.Decision` (data class children). So the Mirror red fixture is only usable for data-class children; for plain-class shapes the red must be the non-exhaustive-match negative fixture or `emitChecks=no-kettle-warnings`.
2. `Schedule.Decision[Int, String]`: with a sealed `Decision`, scalac reports `Unreachable case` for `Done[?]` (error under `-Werror`) because Kettle maps `Done<Output> : Decision<Any?, Output>` to a parent `Decision[Object, Output]`, and `Decision[Object, O] <: Decision[Int, O]` is false in Scala (`Int` is not an `AnyRef`). Using `Decision[String,String]` is clean. This is an existing `Any?` to `java.lang.Object` typing property that only becomes visible once the type is sealed; the fixture's scrutinee must use a reference-type input, and it may merit its own note in the docs.
3. The probe emitted only the TASTY plus root class files and compiled Scala against them. Nothing was run on the JVM and the `-jar` derived-jar path (assembler, runtime backing) was not exercised; sealing is TASTY-only and the class files already exist, so no JVM change is expected, but this is not measured.

## 3. Design choice (Task 3)

Read `NestedClassRouting.kt` (`mapHostedClass`, `withHostedDeclarations`, `buildCompanionObjectDef`, `hostCompanionNestedDecls`), `ClassDefMapping.kt` line 41, `ClassDefMappingSealed.kt`.

Call sites of `mapHostedClass` (all `mapNotNull` over an owner's emittable nested decls): `withHostedDeclarations` (L246, objects), `buildCompanionObjectDef` (L493, top-level class), `hostCompanionNestedDecls` (L418, Kotlin companion, with `Companion$` prefixed simple names), and the recursion inside `mapHostedClass` itself (L219). Four loops.

Option (a) leaf-first. In `mapHostedClass` map the class's own nested decls first (for family B the children), then the class; a module-level registry of successfully hosted nested dotted paths (filled by `mapHostedClass`, `hostNestedObjects`, `hostNestedEnums` on success) feeds the predicate `{ it.isTopLevel || it.type.dottedName.removePrefix(pkg) in registry }` that replaces the default in `mapHostedClass`. For family A the owner loop must map the non-sealed siblings before the sealed ones and sealed children before sealed parents, then restore source order for the output list. A child that maps to null is never added to the registry, so the parent sees it absent and degrades with the existing refusal text (failed-child visibility: yes, by construction). The `Companion$` prefix: a sealed class declared inside a Kotlin companion carries hosted simple name `Companion$Row` but Kotlin dotted `Widget.Companion.Row`; no census row has this shape, so it stays refused (the registry would not contain the dotted form) and is listed as remaining refusal.

Option (b) map-then-seal recompute. Map every hosted class unsealed, then recompute `isSealed`/`annotations` from a parallel walk of the Kotlin and Scala trees at the end of `mapTopLevelClass`. One call site, but: `mapClassDef` raises the refusal inside `computeSealedAnnotations` while mapping, so the first pass would need the refusal suppressed and re-raised in the second pass with the same text; the second pass needs the `KClassDecl` for every hosted class (parallel walk, or a second registry) and rebuilds `Scala3ClassDef.annotations` outside `mapClassDef`, duplicating the `@Child`/`ParentRewrite` logic that already lives there.

Chosen: leaf-first. It reuses `computeSealedAnnotations` unchanged (one predicate swap), keeps the refusal text and site, and matches how `buildCompanionObjectDef` already works ("nested children map first so the class's sealed check sees which ones mapped"). The price is ordering discipline in the four owner loops; centralize it in one `hostClasses(decls, pkg, ownerRef)` helper called by all four so the sort lives in one place.

### Predicates
- Family A (siblings, `RaiseAccumulate.Value`, `Target.TargetWithFoci`): child emittable when `isTopLevel`, or `dottedName` minus package (`RaiseAccumulate.Error`) is in the registry; the siblings are in the registry because the owner loop maps non-sealed decls first and sealed children before their sealed parent.
- Family B (self-nested, `CircuitBreaker.State`, `OpeningStrategy`, `Schedule.Decision`): same registry predicate; the children (`CircuitBreaker.State.Closed`) are in the registry because `mapHostedClass` maps its nested decls before its own `mapClassDef`.
- `@Child` argument: `TypeArg(ownerQualified(pkg, <path>))` (depth-2 owner chain proven above); a hosted object child `TermOwnerArg`.

### Unrelated-class child (coordinator question)
Can the parent's `@Child` list be built from the parent's own metadata plus the hosted-class naming rules? The NAME yes: `Shape`'s `sealedSubclasses` carries `kettle.unrel.Holder.Circle`, the hosted path is `Holder.Circle` (owner `Holder`'s companion), and `ownerQualified(pkg, "Holder.Circle")` produces exactly the ref that scalac accepted in the probe (pass on 3 legs, TASTY of `Shape` and `Holder` written as separate units, in either order, no cross-unit pickling dependence). What the name alone cannot tell is whether `Holder.Circle` WILL be emitted (public/internal visibility, plain identifier, inner-class refusal, `mapClassDef` non-null, enclosing `Holder` itself hosted). Emitting `@Child` for a class that never gets emitted would make scalac claim a false exhaustive match, which is the exact hazard the refusal protects against. So correct support needs either (1) cross-unit mapping order (map the units that host other units' sealed children first, then the sealed parent, with the module-wide registry above) or (2) a pre-pass that computes a conservative "hostable" predicate from the `KModule` alone (visibility, identifier, kind) and accepts the residual risk of a `mapClassDef` null. Option (1) is exact. Size: SMALL-to-MEDIUM, one PR, once the registry from 212-02/03 exists: it is a unit-ordering step in `KotlinToScala3Mapper.mapModule` plus switching the top-level predicate in `buildCompanionObjectDef` to the same registry (plus a mapper test with a real-shape `Shape`/`Holder`, plus a fixture). It does not need an emitter change. Not needed for the Arrow census (0 rows).
Private child (`Holder2.Hidden`): the Scala side works (probe row above). The mapper side is a separate feature: `emittableNestedDecls` drops non-public classes, so the hidden child would have to be hosted with `isPrivate = true` in the companion of an UNRELATED class (the 151-22/45 `hostHiddenChildren` machinery only hosts the parent's OWN hidden children). MEDIUM-to-LARGE, its own PR, with the extra hazard that the parent is in a different unit than the hidden child (ordering plus visibility of a private class in a sibling companion). Recommend keeping it an intended negative (D-2) unless the user wants it; that needs the user's entry-by-entry approval.

## 4. Old pins that 212-02/03 must flip (grep over `kettle-mapper`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`, `kettle-tasty-emitter` tests and `docs`)

No existing mapper or consumer test pins the refusal of a HOSTED sealed class with nested children (searched for `declared inside another class body` and `SEALED_HIERARCHY_NOT_EMITTABLE`). Tests that mention the text and STAY valid:
- `kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/PermittedSubclassesPrecedenceTest.kt:113` (text of the reason for a top-level parent; `Nested.Inner` child, not hosted).
- `kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/SealedMappingTest.kt:190` (top-level `Shape`, child `Circle` with `isTopLevel=false` and no owner prefix: stays refused).
- `NestedClassMappingTest.kt:292` (unmappable nested child stays OPEN), `SealedHiddenChildMappingTest.kt:363-428`, `NestedObjectSealedChildTest.kt:118`, `kettle-consumer/.../SealedRefusalTest.kt:118,216`, `PermittedSubclassesDisagreementTest.kt:125,153`, `kettle-testkit/.../DataObjectFixtureTest.kt:118`, `Http4kConsumerProofTest.kt:179-191` (names only `BodyMode`/`ServerConfig`).
Docs to edit: `docs/guide/unsupported-constructs.md` line 68 (enum table row) and line 141 (class-shape row, "Sealed hierarchy with an unemittable child"). External: the census ratchet in `~/gsd-dashboard` (outside the repo) must expect the declaration names in the form `arrow.core.raise.Value` etc.
I did not find a baseline file inside the repo listing these refusals (`git grep` for `RaiseAccumulate|CircuitBreaker|TargetWithFoci` finds only `kettle-compiler-plugin/arrow-sources.manifest` and `ArrowConsumerProofTest.kt`, neither pins a sealed refusal).

## 5. Scope of 212-02 and 212-03 as measured
- 212-02 (family B) and 212-03 (family A) are both one registry plus the owner-loop ordering; both can land in ONE small mapper change if the user prefers (they share the helper). The plan's split still works: 212-02 = reorder inside `mapHostedClass` + registry + predicate for self-nested children; 212-03 = sibling ordering helper (non-sealed first, sealed child before sealed parent, source order restored).
- Remaining causes if a census child does not map: none found (all 5 declarations have all children mapping), so D-3 has no census instance.
- Fixture consequences (see Caveats 1 and 2): red via negative fixture or `no-kettle-warnings`, `Mirror.SumOf` only for the data-class shapes (`Schedule.Decision`), scrutinee `Decision[String, String]`.

## 6. What I could not verify
- IR (plugin-source) lane run-time dump of `RaiseAccumulate.kt` vs the metadata lane.
- Kettle-emitted TASTY was not diffed tree-by-tree against scalac's own TASTY; the evidence is scalac consuming it (exhaustive and non-exhaustive on 3 legs).
- The 3.3.9 versus 3.10.1 TASTY dump differences (60-636 lines) were not examined.
- The derived-jar (`-jar`) and plugin modes and JVM runtime behavior.
- kotlinc 2.0.21 (not the repo-pinned line) built the unrelated-class jar.
