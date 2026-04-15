# Phase 14: InlineClassMangledMethod Proxy - Context

**Gathered:** 2026-04-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 14 eliminates all ~238 `InlineClassMangledMethod` skips by generating hash-mangled operator methods (e.g. `plus-LRDsOJo`) on inline class families:
- **UInt, ULong, UByte, UShort** — unsigned integer families (~190 methods)
- **Duration** — time measurement family (~30 methods)
- **ValueTimeMark, array families** — smaller sets (~18 methods)

Generation reuses the existing `WrapperGenerator.renderConflictingWrapper` pattern (`Class.forName` + `getDeclaredMethods.find(name + arity)` + `.invoke(null, args)`) proven in v1.1 for `-impl` proxies. Extensions dispatch through the companion proxy, not directly to the mangled JVM method.

**In scope:** MANG-01..05 (5 requirements).

**Out of scope (other phases / deferred):**
- Non-mangled new operator support (not a skip, not needed)
- Success gate verification (Phase 15)
- kotlin-reflect classpath addition (explicitly rejected; use java.lang.reflect)

</domain>

<decisions>
## Implementation Decisions

### Scala-side naming

- **User-facing method name**: strip hash suffix. `plus-LRDsOJo` → `def plus(...)`. Matches Kotlin source-level name and the generator's 1:1 naming principle.
- **Private proxy name**: backticked JVM literal `` `plus-LRDsOJo` `` in the companion object. Consistent with existing `renderConflictingWrapper` pattern (`WrapperGenerator.scala:228`). Ugliness doesn't leak — proxies are private.
- **Name clashes**: when 2+ mangled methods strip to the same Scala name (e.g. two `plus` overloads with different param types), rely on Scala 3 overload resolution. If genuinely ambiguous (Scala can't distinguish even with different param types), emit `OverloadConflict` SkipReason (already wired in Phase 13) for the losing overload; keep first-seen.

### Operator symbol generation

- **Generate BOTH named and Scala infix symbol**: `def plus(x: T): T` AND `def +(x: T): T`. Users get idiomatic `a + b`; existing `a.plus(b)` still works.
- **Standard binary operator mappings**:
  - `plus` → `+`
  - `minus` → `-`
  - `times` → `*`
  - `div` → `/`
  - `rem` → `%`
- **Comparison (`compareTo`)**: generate named `def compareTo(x: T): Int` AND generate a `given Ordering[T]` companion-object instance: `given Ordering[UInt] with def compare(a: UInt, b: UInt) = a.compareTo(b)`. Scala users get free `<`, `>`, `<=`, `>=` via `scala.math.Ordering.Implicits`.
- **Unary operators**: generate named + Scala unary symbols where they exist:
  - `unaryMinus` → `def unary_- : T` (Scala 3 syntax)
  - `unaryPlus` → `def unary_+ : T`
  - `not` → `def unary_! : Boolean`
  - `inc`/`dec` — named only (no Scala unary equivalent; Scala has no `++`/`--`)
- **Collision handling**: when a generated symbol extension would shadow a Scala built-in (e.g. `UInt.+` potentially shadowing `Int.+` after AnyVal mapping), `ScalaBuiltinShadow` filter (Phase 11) catches it and drops the symbol version while keeping the named version.

### Suffix enumeration strategy (Claude's discretion confirmed)

- **Widen existing predicate** in `GeneratorMain.scala:57`:
  - Current: `fn.name.endsWith("-impl") && fn.containingClass == fn.receiverType.className`
  - New: `fn.name.contains("-") && fn.containingClass == fn.receiverType.className` (captures both `-impl` suffix AND hash-mangled)
- **MetadataReader already catches** these — no separate bytecode scan needed. Minimal structural change per CONTEXT-adjacent research.
- **Remove `InlineClassMangledMethod` trackFilter step** in CodeGenerator.scala:120-126 after proxies exist. Filter becomes dead (all mangled methods now have proxies; any residual falls through and is caught by compile-test).
- **Keep `InlineClassMangledMethod` enum case** in SkipReason for orphan case — a hyphen-mangled method whose receiver class isn't a known inline class. Emit from missingJvmClassReason or a narrow guard if encountered.

### Runtime test coverage

- **Density**: 3+ operators per inline class family × 5 families = ~15-20 runtime tests.
- **Coverage per family**: arithmetic (+/-) + comparison (compareTo) + unary (unaryMinus or not) = 3 ops baseline. Add edge cases (overflow, MIN/MAX, unsigned-specific) where the dispatch is non-trivial.
- **Location**: `example/` module integration tests — compiled against real stdlib jars, mirrors `KotlinResultTest` (v2.0) pattern. Tests call generated extensions in actual Scala 3 code, exercising the full pipeline (reflection → JVM dispatch → return value).
- **Sample test names**:
  - `UInt plus test: 1u + 2u == 3u`
  - `ULong times test: 100uL * 200uL == 20000uL`
  - `UByte compareTo: 10u.toUByte.compareTo(5u.toUByte) > 0`
  - `Duration plus: 1.seconds + 500.milliseconds == 1.5.seconds`
  - `UInt unaryMinus` (or similar unary proof per family)
- **Plugin-side tests**: separate unit tests for WrapperGenerator proxy emission (synthetic `InlineClassInfo`) and for predicate widening. Don't substitute for runtime tests.

### FunctionN risk (deferred to execution)

- **Position**: case-by-case during execution. Inline class operators (plus, minus, compareTo, etc.) take value types (primitives or inline classes), NOT lambdas — so the FunctionN limitation likely doesn't apply.
- **If encountered**: add a narrow filter to skip with `InlineClassMangledMethod` SkipReason. Don't wrestle with FunctionN adaptation in this phase.

### Atomic landing

- **Constraint**: the three-component change (GeneratorMain predicate widening → WrapperGenerator proxy extension → CodeGenerator filter removal) must land in the correct order within the same plan execution to avoid broken intermediate states:
  1. First: WrapperGenerator knows how to emit proxies for mangled methods (code written, not yet triggered)
  2. Then: GeneratorMain predicate widens (triggers proxy emission)
  3. Last: CodeGenerator filter removal (stops dropping mangled methods from extension generation)
- **Planner decision**: whether this is 1 plan with 3 tasks or 3 plans with inter-dependencies. Preference: 1 plan with 3 sequential tasks for atomicity.

### Claude's Discretion

- Exact arity enumeration per inline class (scan classfiles at execution time; cache if hot).
- Exact set of operators to generate symbols for (standard mapping table stays but edge cases may surface).
- Whether `Ordering[T]` instance goes in companion object or a separate typeclass file.
- Exact format of edge-case runtime tests (MIN/MAX, overflow, zero).
- Internal naming for the widened predicate helper function.

</decisions>

<specifics>
## Specific Ideas

- **Reuse the `renderConflictingWrapper` reflection pattern** from `WrapperGenerator.scala:225`. The `totalJvmParams = 1 + fn.parameters.size` arity offset is load-bearing — copy it verbatim, do NOT reinvent.
- **Embed JVM name as string literal** in reflection lookup, NEVER as a Scala-derived identifier. Backtick-quoted `` `plus-LRDsOJo` `` in Scala source encodes as `plus$minusLRDsOJo` in bytecode — the JVM stores the literal hyphen. `m.getName == "plus-LRDsOJo"` is correct; `m.getName == plusMangledName` where `plusMangledName` is a backticked val is wrong.
- **Ordering instance placement**: inside the opaque type companion object. `object UInt { given Ordering[UInt] with { ... } }`. Auto-imported when users do `import kettle.unsigned.UInt`.
- **Unary `not` on Boolean-returning inline classes**: rare case, might only apply to Duration's `isPositive`/`isNegative`. Case-by-case during execution.
- **Symbol extension ordering**: emit named `plus` FIRST, then symbol `+`. If compile-test rejects the symbol (ambiguity), only the symbol gets dropped; named survives.

</specifics>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project-level
- `.planning/PROJECT.md` — kettle vision and v2.1 active milestone
- `.planning/REQUIREMENTS.md` — MANG-01..05 requirement text
- `.planning/STATE.md` — current milestone status

### Research (this milestone)
- `.planning/research/SUMMARY.md` — Phase 14 rationale (highest-volume category); atomic landing constraint
- `.planning/research/FEATURES.md` — measured count: 238 InlineClassMangledMethod across UInt/ULong/UByte/UShort/Duration families
- `.planning/research/ARCHITECTURE.md` — Phase 14 component touch points; smallest structural change (widen predicate)
- `.planning/research/PITFALLS.md` — **CRITICAL**: wrong `totalJvmParams` offset (must be `1 + fn.parameters.size`); `$minus` bytecode encoding vs JVM hyphen; compile-test insufficient (runtime tests mandatory)

### Phase 11 + 12 + 13 context (carries forward)
- `.planning/phases/11-foundation/11-CONTEXT.md` — ScalaBuiltinShadow filter (drops mangled symbol extensions that would shadow Scala built-ins)
- `.planning/phases/11-foundation/11-VERIFICATION.md`
- `.planning/phases/12-type-system-boxing/12-VERIFICATION.md`
- `.planning/phases/13-facade-closure-detection-wiring/13-CONTEXT.md` — OverloadConflict emission pattern (falls back when name clash can't be disambiguated)
- `.planning/phases/13-facade-closure-detection-wiring/13-VERIFICATION.md`

### Source files Phase 14 will modify
- `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala`:
  - Extend `renderConflictingWrapper` (line ~322) to include proxies for mangled non-`-impl` methods
  - Extend `renderWrapper` (line ~403) similarly if non-conflicting inline classes also have mangled methods
- `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`:
  - Widen `implMethodsByClass` predicate (line 54-59): `fn.name.contains("-") && fn.containingClass == fn.receiverType.className`
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`:
  - Remove `InlineClassMangledMethod` trackFilter step (line ~120-126) after proxies work
  - Extend `buildMethodDefs` (or similar) to emit Scala operator symbol extensions alongside named extensions (via new `scalaOperatorSymbolFor(kotlinName)` helper)
  - Add Ordering[T] given instance generation in opaque type companion
  - Add Scala unary operator extension emission

### Source files Phase 14 will reference (read, not modify)
- `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala` — `collectStaticMethods` already exposes all methods including mangled ones; no change needed
- `plugin/src/main/scala/kotlininterop/MetadataReader.scala` — already reads mangled names via `JvmExtensionsKt.getSignature`

### Tests Phase 14 will add
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — proxy emission for mangled methods
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — operator symbol generation, Ordering instance, unary extensions
- `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — InlineClassMangledMethod count drops to 0 (or to small residual orphan count)
- `example/src/test/scala/` — **~15-20 runtime tests** per the test coverage decision. New file or extend `KotlinResultTest` pattern.

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- **`renderConflictingWrapper`** (`WrapperGenerator.scala:322`): the template for mangled method proxies. Already uses `getDeclaredMethods.find(m => m.getName == jvmName && m.getParameterCount == totalJvmParams)` with correct `totalJvmParams = 1 + fn.parameters.size`. Extend it to include non-`-impl` mangled methods alongside existing `-impl` proxies.
- **`conflictingClassProxyObjects`** map (`WrapperGenerator.scala:23`): tracks which inline classes need proxy objects. No change needed — mangled methods on conflicting classes use this same infrastructure.
- **`renderWrapper`** (`WrapperGenerator.scala:403`): non-conflicting inline classes (e.g. Result). Check whether any need mangled proxy support — Result's inline class has no mangled operators (wraps Any?), so probably no change.
- **`KotlinResultTest`** (example/ module): runtime test pattern using reflection to call generated Scala code. Model for new runtime tests.
- **`adaptFunctionArg`** (CodeGenerator): if any mangled method ends up taking FunctionN, this helper is available — but unlikely per CONTEXT.

### Established Patterns
- **Proxy via companion object**: `Duration.companion.`plus-LRDsOJo`(self, other)` dispatched via reflection; extension bodies call the proxy, not the JVM method directly.
- **String-literal JVM name in reflection**: never Scala-derived identifier (avoids `$minus` encoding trap).
- **Arity offset**: `1 + fn.parameters.size` — the inline class receiver is param 0 for static methods.
- **Filter→proxy→filter-removal**: proven in v1.1 for `-impl`, same shape for mangled operators.

### Integration Points
- GeneratorMain.implMethodsByClass → WrapperGenerator.generate (triggers proxy emission for all -- / hyphen-containing method names matching receiver)
- WrapperGenerator companion proxies → CodeGenerator.buildMethodDef (extension bodies call `Duration.`plus-LRDsOJo`(self, other)`)
- ScalaBuiltinShadow filter → drops any generated operator-symbol extensions that collide with Scala built-ins (Phase 11 infrastructure)
- OverloadConflict emission in dedup → handles any same-name clashes after hash-stripping (Phase 13 infrastructure)

### Established in v2.0 (carries forward)
- Scala 3.8.3 Dotty classpath fix for two-pass compile-test
- Relay pattern for kotlin.time.Duration.class (Scala 3 compiler classfile scan issue)
- `_root_` prefix for -impl dispatch — generalizes to mangled operators

</code_context>

<deferred>
## Deferred Ideas

- **Operator symbols for compareTo** (e.g. `def <(other)` beyond Ordering instance) — deferred; Ordering[T] already covers the use case for Scala callers.
- **Symbol generation for inc/dec** — no Scala equivalent; stays named-only.
- **FunctionN adaptation for mangled methods that take lambdas** — deferred to v3; skip with SkipReason if encountered.
- **Auto-discovery of new Kotlin operator names** — staying with standard mapping table. If Kotlin adds new operators, we update the mapping.
- **Third-party inline class support** (Arrow's NonEmptyList etc.) — Phase 14 targets kotlin.* families; third-party inline classes are a Phase 15+ concern.
- **Bytecode rewriting to emit mangled calls directly** (avoid reflection overhead) — deferred; reflection proven sufficient in v1.1.

</deferred>

---

*Phase: 14-inlineclassmangledmethod-proxy*
*Context gathered: 2026-04-15*
