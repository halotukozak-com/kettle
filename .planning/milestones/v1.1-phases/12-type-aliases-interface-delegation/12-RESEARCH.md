# Phase 12 Research — Type Aliases & Interface Delegation

**Researched:** 2026-08-31 (orchestrator inline — phase-researcher agent repeatedly killed by an environment sleep error; findings read directly from source with Read/Grep)
**Confidence:** HIGH for code sites and the delegation eligibility question; MEDIUM for the exact package-level `TYPEDEF` byte shape (needs the ground-truth task this research prescribes)

## Summary

Both constructs are small and additive. `typealias` is ~3 files (extractor + `KFileDecl` model + mapper);
the pickler already emits exactly the right node. Interface delegation is **confirmed zero production code
for the common case** — `DELEGATED_MEMBER` forwarders pass `IrModuleExtractor.isEligibleMember()` unchanged
— so DELEG-01 is a javap probe + a rung-3 acceptance test.

---

## 1. `typealias` — exact code sites

### The drop site
`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:124-130`:

```kotlin
file.declarations.forEach { decl ->
    when (decl) {
        is IrClass -> extractClass(pkg, decl, file)?.let(classes::add)
        is IrSimpleFunction if decl.isEligibleMember() -> functions += extractFunction(decl, file)
        is IrProperty if !decl.hasExtensionReceiver() && !decl.hasContextParameters() -> properties += extractProperty(decl, file)
        else -> Unit // IrTypeAlias, IrScript, IrField, fake overrides: out of Phase 3 scope
    }
}
```

`IrTypeAlias` is silently dropped by `else -> Unit`. Add an `is IrTypeAlias if <public && representable>` arm.

### `IrTypeAlias` accessors (Kotlin 2.4.0 IR)
- `.name: Name` — the alias's simple name
- `.expandedType: IrType` — the aliased type (already fully resolved; Fir2Ir expands the alias, so at every
  *use site* the alias is gone — this declaration is the only place it survives)
- `.typeParameters: List<IrTypeParameter>` — non-empty only for a generic alias (deferred; see §Refuse)
- `.visibility` — filter to `PUBLIC` like everything else (`KotlinToScala3Mapper` also re-filters, but the
  extractor filters classes/functions too, so be consistent)
- `.isActual` / `expect` — KMP, already out of scope project-wide

### Model change
`kettle-model/.../intermediate/KotlinDecls.kt` — `KFileDecl` (line ~377) currently carries
`topLevelFunctions`, `topLevelProperties`. Add `topLevelTypeAliases: List<KTypeAliasDecl> = emptyList()`.
New tiny `KTypeAliasDecl(name: String, target: KTypeRef, location: KSourceLocation)`.
`KFileDecl.hasTopLevelDeclarations` (line ~410) is currently
`topLevelFunctions.isNotEmpty() || topLevelProperties.isNotEmpty()` — extend it to also count
`topLevelTypeAliases`, so a file that declares *only* a `typealias` still gets a `$package` object.

### Mapper change
`kettle-mapper/.../KotlinToScala3Mapper.kt` `mapFile` (line 127-182). The `$package` synthetic
`Scala3ObjectDef` is built at line 164-172 when `file.hasTopLevelDeclarations`. It already has a
`typeAliases: List<Scala3TypeAlias>` parameter (defaulted empty). Populate it:
`typeAliases = file.topLevelTypeAliases.mapNotNull { mapTypeAlias(it) }` where `mapTypeAlias` maps the
target `KTypeRef` through the existing type-mapping path and returns `null` (with a `refuse(...)`) for an
unrepresentable target. Also: the `if (methods.isNotEmpty() || values.isNotEmpty())` guard at line 162 must
become `|| typeAliases.isNotEmpty()` so a typealias-only file still emits its unit.

### Pickler — NO CHANGE
`Scala3TreePickler.kt:720-726` `typeAlias(alias: Scala3TypeAlias)` already emits exactly
`TYPEDEF <name> <bare type>` (no `TEMPLATE`) — the correct Scala 3 type-alias shape. `pickleObject` already
iterates `obj.typeAliases.map { plain(typeAlias(it)) }` (line 674). Nothing to add. The KDoc even notes
"`owner` is always `null` here because every `Scala3TypeAlias` target measured so far (04-01) is either a
package-rooted or owner-qualified `Scala3TypeRef`" — a package-level user alias fits that exactly.

### Alias to a function type (TYPEALIAS-02)
The target `KTypeRef` is a Kotlin function type, which the existing `Scala3TypeMapping` already lowers to
`kotlin.jvm.functions.FunctionN` (FIDELITY-07, shipped). So `typeAlias()` → `typeRef(target)` handles it
with zero extra work — but ground-truth it (a `TYPEDEF` whose RHS is a `FunctionN` applied type) on both
legs.

---

## 2. `typealias` ground-truth (the measurement task — carries NO requirement ID)

Copy the idiom from `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ArrowShapeGroundTruthTest.kt`
(`ScalaOracle.compile(scala) → TastyDump.parse → AstDecoder.decode`), new file
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TypeAliasGroundTruthTest.kt`.

Measure, on **3.3.8 and 3.8.4**:
1. `type Name = pkg.Target` at package level — the `TYPEDEF` tag sequence and where it sits relative to the
   `$package` module's `TYPEDEF`/`VALDEF`. (Expected: a bare `TYPEDEF(name)` with a type RHS, no `TEMPLATE`,
   as a member of the `<File>$package` module — matches what `typeAlias()` already produces.)
2. `type F = Int => String` (function-type alias) — RHS shape.
3. **Transparency check** — does `Mirror.Product` derivation and a `match` still resolve when a Scala
   consumer names a Kettle-emitted case class *through* the alias? Write a rung-3 test:
   `type B = pkg.Box` (Box a Kotlin `data class`), then in Scala `summon[Mirror.Of[B]]` and
   `(b: B) match { case Box(x) => x }`. Expected: works automatically — a Scala 3 `type` alias is
   definitionally transparent, the typer sees through it to the real symbol. If it does NOT work, that is a
   finding for the plan (would need the alias to carry more than a bare `TYPEDEF`, or to be `opaque`-negative
   — unlikely).

**Open question the measurement resolves:** does a package-level `TYPEDEF` need to be a direct child of the
`PACKAGE` (a third top-level entry) rather than a member of the `$package` module? Both are legal Scala 3;
the `$package`-module route reuses all existing machinery. Measure which real scalac produces for
`//> top-level type X = Y` and match it — but the `$package` route is very likely fine (scalac itself puts
package-level type members on the package object).

---

## 3. Interface delegation — the javap probe (measurement task, NO requirement ID)

### `isEligibleMember()` — the predicate (IrModuleExtractor.kt:437-441)
```kotlin
private fun IrSimpleFunction.isEligibleMember(): Boolean =
    !isFakeOverride &&
        correspondingPropertySymbol == null &&
        !isSynthesizedDataClassMember() &&
        !isSynthesizedEnumMember()
```

A kotlinc `DELEGATED_MEMBER` forwarder:
- has a **real body** (forwards to `$$delegate_0`), so `isFakeOverride == false` ✓ passes
- is a method → `correspondingPropertySymbol == null` ✓ passes (for delegated *properties*, the `IrProperty`
  filter `!hasExtensionReceiver() && !hasContextParameters()` also passes)
- not data-class / enum synthetic ✓ passes

**Conclusion: delegated method AND property forwarders already flow through the extractor unchanged.**
DELEG-01 is very likely **zero production code**.

### What to javap/dump (new `InterfaceDelegationGroundTruthTest` or a probe inside the acceptance test)
Fixture:
```kotlin
package kettle.sample
interface Repo { fun find(id: Int): String; val count: Int }
class Backing : Repo { override fun find(id: Int) = "row$id"; override val count = 3 }
class Store(b: Backing) : Repo by b
```
`javap -p -v` the compiled `Store.class`. Record:
- the forwarder method names + descriptors (`find(I)Ljava/lang/String;`, `getCount()I`)
- their access flags — is `ACC_SYNTHETIC` / `ACC_BRIDGE` set? (if `ACC_SYNTHETIC`, and if any Kettle filter
  drops synthetic members, that's the one thing to fix — but the extractor's filters above do NOT check
  `ACC_SYNTHETIC`)
- the `$$delegate_0` field — confirm it's an `IrField`, dropped by `else -> Unit`, absent from emitted TASTY
- `IrDeclarationOrigin` of the forwarders (expected `DELEGATED_MEMBER`) — for documentation only

### Generic supertype (`class IntStore : Repo<Int> by b`)
Check whether the forwarders carry resolved type args (`find(id: Int): Int`) or raw. If resolved → works
for free. If raw/broken → the plan **refuses the generic-supertype delegation case** with a located
diagnostic and ships the monomorphic case (per 12-CONTEXT.md "still refuse" list). Do not build
generic-supertype delegation in this phase.

---

## 4. Plan decomposition (respects closing-plan-only requirement ticks — a tracked past bug)

Recommended **3 plans**, fully sequential (concurrent-Gradle-build hazard):

| Plan | Wave | requirements | Content |
|------|------|-------------|---------|
| 12-01 Ground truth & delegation probe | 1 | `[]` | `TypeAliasGroundTruthTest.kt` (both legs: package `TYPEDEF` shape, function-type-alias RHS, transparency/`Mirror`-through-alias); javap probe of `Store.class` delegation forwarders + generic-supertype check; a short findings note appended to this RESEARCH.md or a `12-DELEGATION-PROBE.md`. **If the probe shows delegation is zero-code, say so explicitly.** |
| 12-02 `typealias` implementation | 2 | `[]` | Extractor `IrTypeAlias` arm + `KTypeAliasDecl` + `KFileDecl.topLevelTypeAliases` + `hasTopLevelDeclarations` extension; mapper `mapTypeAlias` + `$package` `typeAliases` population + the typealias-only-file guard; refusals (cycles, generic alias, variance, nested/inner target). Unit tests in `kettle-mapper` + `kettle-tasty-emitter`. (Delegation needs no impl plan if the probe confirms zero-code; if a small filter tweak is needed, fold it here.) |
| 12-03 Closing | 3 | TYPEALIAS-01, TYPEALIAS-02, DELEG-01 | Rung-3 acceptance tests: `TypeAliasAcceptanceTest` (monomorphic alias named in a consumer signature + `Mirror` + `match` through it; function-type alias used as a value) and `InterfaceDelegationAcceptanceTest` (every delegated member — method + `val`/`var` — called, forwards correctly, `Store` usable as `Repo`), both with the dual-channel assertion (`kettleWarnings.isEmpty()` AND `attribution.runtimeBacking.skipped.isEmpty()`), both matrix legs. Full `./gradlew build --continue` on 3.3.8 AND 3.8.4; both showcases rebuilt on both consumer legs. Tick the 3 IDs; update `FEATURE-PARITY.md` footer + rows. Diff `REQUIREMENTS.md`. |

If the 12-01 probe proves delegation is genuinely zero-code AND `typealias` ground truth matches the existing
`typeAlias()` output exactly, 12-02 + 12-03 could merge — but keep them split for the bookkeeping discipline.

---

## 5. Regression-guard commands

```bash
# Both matrix legs, full gate (sequential — NEVER parallel):
./gradlew build --continue -PscalaTestVersion=3.3.8
./gradlew build --continue -PscalaTestVersion=3.8.4

# Tripwires (run on both legs):
./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.Scala3TreePicklerTest' --tests 'dev.kettle.emitter.NestedClassShapeAcceptanceTest' -PscalaTestVersion=3.8.4
./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.MirrorAcceptanceTest' -PscalaTestVersion=3.8.4
./gradlew :kettle-testkit:test --tests '*TastyQueryReadBackTest*' -PscalaTestVersion=3.8.4

# Showcases (both consumer legs):
examples/feature-showcase/run.sh          # 3.3.8 consumer leg
examples/arrow-showcase/run.sh            # 3.3.8 consumer leg
scala-cli run examples/feature-showcase/scala-consumer/Main.scala --scala 3.8.4
scala-cli run examples/arrow-showcase/scala-consumer/Main.scala --scala 3.8.4
```

Golden-byte guards: `typealias` adds a member to the `$package` module only — it must not move any existing
class/enum/sealed golden bytes. `Scala3TreePicklerTest` + `ArrowShapeGroundTruthTest` are the guards.

---

## Validation Architecture

`workflow.nyquist_validation` is `true`. JUnit 5 + Gradle + `ScalaOracle` + `TastyDump`/`AstDecoder` — no
new framework.

### Phase Requirements → Test Map

| Req ID | Behavior | Test type | Automated command | File |
|--------|----------|-----------|-------------------|------|
| TYPEALIAS-01 | A Scala consumer names a monomorphic Kotlin `typealias` in a called signature; `Mirror` derivation + `match` resolve through the alias; executes to asserted value both legs | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.TypeAliasAcceptanceTest' -PscalaTestVersion=3.3.8` (and `3.8.4`) | ❌ W0 — `TypeAliasAcceptanceTest.kt` |
| TYPEALIAS-02 | A Kotlin `typealias` to a function type is emitted and usable as an ordinary function value from Scala, executes | acceptance (rung-3) | same test class, second `@Test` | ❌ W0 |
| DELEG-01 | Every member of a delegated interface (`class Store : Repo by b`) — methods + `val`/`var` — is callable from Scala, forwards to the backing instance, returns asserted value; `Store` usable where `Repo` expected | acceptance (rung-3) | `./gradlew :kettle-compiler-plugin:test --tests 'dev.kettle.plugin.InterfaceDelegationAcceptanceTest' -PscalaTestVersion=3.3.8` (and `3.8.4`) | ❌ W0 — `InterfaceDelegationAcceptanceTest.kt` |
| (no ID) | Package-level `TYPEDEF` byte shape + function-type-alias RHS measured both legs; transparency confirmed | ground truth | `./gradlew :kettle-tasty-emitter:test --tests 'dev.kettle.emitter.TypeAliasGroundTruthTest' -PscalaTestVersion=3.3.8` (and `3.8.4`) | ❌ W0 — `TypeAliasGroundTruthTest.kt` |
| (no ID) | Delegation forwarder flags/origin/descriptors; `$$delegate_0` absent from TASTY; generic-supertype behavior | probe (javap) | inside `12-01`; findings in `12-DELEGATION-PROBE.md` | ❌ W0 |

### Sampling Rate
- Per task commit: the single affected test on the fast leg (`-PscalaTestVersion=3.8.4`).
- Per plan: `./gradlew build --continue -PscalaTestVersion=3.8.4`.
- Closing plan (12-03) gate: full `build --continue` on **both** legs + both showcases on both consumer legs.

### Wave 0 Gaps
- [ ] `TypeAliasGroundTruthTest.kt` (12-01)
- [ ] `12-DELEGATION-PROBE.md` findings note (12-01)
- [ ] `KTypeAliasDecl` model type + `KFileDecl.topLevelTypeAliases` field (12-02)
- [ ] `TypeAliasAcceptanceTest.kt`, `InterfaceDelegationAcceptanceTest.kt` (12-03)
- [ ] No new framework — all present.

### Manual-Only
None — every behavior is rung-3 automated on both legs.

---

## Still Refuse (located diagnostic, never abort — per 12-CONTEXT.md)

- **typealias:** alias cycles (`typealias A = B; typealias B = A`); generic alias (`typealias N<T> = …`) —
  needs type-lambda `LAMBDAtpt`, deferred v2; alias with declaration-site variance if scalac rejects it;
  alias whose target is unrepresentable (propagate the underlying `unrepresentableReason`); alias to a
  nested / `inner` reference.
- **delegation:** diamond delegation with conflicting forwarders; `by` to a generic interface with variance
  conflicts; generic-supertype delegation if the probe shows raw/broken forwarders; delegate whose type is
  unrepresentable.

## Sources

- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` — lines 100-160,
  124-130 (drop site), 244-278 (class member extraction), 437-459 (`isEligibleMember` / synthetic filters).
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` — `Scala3TypeAlias` (465-472),
  `Scala3ObjectDef.typeAliases` (484-493).
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` — `KFileDecl` (377-392),
  `hasTopLevelDeclarations` (410), `KModule` (414).
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` — `pickle()`
  (96-112), `pickleObject` typeAliases iteration (674), `typeAlias()` (712-726).
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapFile` (127-182), the
  `$package` `Scala3ObjectDef` construction (164-179), existing `mirrorTypeAlias` usages (373, 423, 454).
- `.planning/research/{SUMMARY,STACK,ARCHITECTURE,PITFALLS}.md`, `.planning/phases/12-…/12-CONTEXT.md`.
