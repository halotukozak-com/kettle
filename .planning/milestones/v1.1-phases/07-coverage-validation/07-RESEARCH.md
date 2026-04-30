# Phase 7: Coverage + Validation - Research

**Researched:** 2026-04-11
**Domain:** End-to-end validation of inline class pipeline across all four target jars
**Confidence:** HIGH

## Summary

Phase 7 is a pure validation phase — no new architecture, only confirmation that the Phase 4-6 work is functionally correct. The research question is: what is the actual current state of the system, and what gaps remain before the three COV requirements can be signed off?

The answer is encouraging: the example module compiles cleanly (81 generated files, cache hit, zero errors), all 531 example tests pass, all 93 plugin unit tests pass, and the generated output already includes relay files for Duration, UInt, ULong, UByte, UShort, and their array variants. KotlinDurationTest has 5 runtime tests that all pass. Unsigned type relay files are generated and exported via `kotlin.interop.all.*`, but there are zero runtime tests exercising them.

The compile-failures.txt shows 8 skip entries that are pre-existing, not regressions: 5 wrapper compilation failures for generic Arrow classes (NonEmptyList, NonEmptySet, AtomicMemoizationCache, ConcurrentMapMemoizationCache) and kotlin.Result (all generic inline classes with type parameters that WrapperGenerator cannot currently handle), and 6 extension method failures for UIntProgression and ULongProgression types not in the TypeMapper (compile-test correctly removed them). These are known limitations, not introduced by Phases 4-6. The skip report for InlineClassMangledMethod already works in the plugin unit tests (SkipReportTest, InlineClassModelTest, CodeGeneratorTest) but is not explicitly verified at the integration level (the full-pipeline skip report printed to stderr is not asserted by any test).

**Primary recommendation:** Add unsigned type runtime tests (at least one per type), then assert that the full pipeline generates the skip report entry for InlineClassMangledMethod via an integration-level plugin test.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- Duration validation: verify existing KotlinDurationTest passes with correct values (created in Phase 6); add additional Duration extension method tests if coverage is thin; ensure Duration extensions appear in generated output files
- Unsigned type validation: run generator against kotlin-stdlib, verify UInt/ULong/UByte/UShort wrapper files generated; verify unsigned type extension methods compile cleanly in two-pass; add runtime tests for at least one unsigned type if feasible
- Zero compilation regression: run full generation pipeline against all 4 jars; compare compilation error count must be zero (same as v1.0 gate); skip report must show InlineClassMangledMethod as a categorized entry

### Claude's Discretion
- Whether to add unsigned type runtime tests or just compile-test validation
- How to structure the zero-regression validation (integration test vs manual verification)
- Whether additional Duration methods beyond toIsoString need runtime testing

### Deferred Ideas (OUT OF SCOPE)
None — this is the final phase of v1.1
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| COV-01 | kotlin.time.Duration extensions generate and pass runtime tests | KotlinDurationTest already has 5 passing tests (toIsoString x2, isNegative x2, isFinite x1). Duration relay file generated with 9 impl methods (isNegative, isPositive, isInfinite, isFinite, toComponents x4, toIsoString). Coverage thin on toComponents and isInfinite/isPositive — additional tests recommended. |
| COV-02 | Unsigned types (UInt, ULong, UByte, UShort) extensions generate correctly | Wrapper files and relay files already generated for all 4 types plus array variants. All 9 relay exports present in kotlin_interop_all.scala. Zero runtime tests for unsigned types. Each type has toX conversion methods (toByte, toShort, toInt, toLong, toFloat, toDouble) in the relay. |
| COV-03 | Zero compilation errors maintained across all 4 existing jars after changes | example/compile succeeds (cache hit, 81 files). example/test passes (531 tests). compile-failures.txt exists but contains only 8 pre-existing failures (generic inline class wrappers + UIntProgression/ULongProgression type references). InlineClassMangledMethod skip reason is unit-tested but not asserted in a live pipeline run. |
</phase_requirements>

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| munit | 1.0.3 | Test framework (already in use) | Already the test framework in both plugin and example modules |
| sbt | 1.10.7 | Build tool | Project already uses sbt |
| scala3-compiler (via scala3Version) | 3.6.4 | Inline compilation via CompileTestHarness | Already embedded in plugin jar |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| kotlin-stdlib | 2.1.20 | Source of Duration, UInt, ULong, UByte, UShort inline classes | Already on plugin test classpath |

**No new dependencies required for this phase.**

## Architecture Patterns

### Test Anatomy: Example Module Runtime Tests

All example runtime tests follow the same pattern established in KotlinDurationTest:

```scala
// example/src/test/scala/KotlinFooTest.scala
import kotlin.interop.all.*  // imports relay objects via _typeInterop.*

class KotlinFooTest extends munit.FunSuite:
  test("description") {
    val raw: UnderlyingType = ...
    val result = raw.methodName()
    assertEquals(result, expected)
  }
```

Key constraints:
- Never import `kotlin.time`, `kotlin.UInt`, etc. directly — this triggers the Scala compiler to scan the broken Kotlin stdlib classfile.
- `kotlin.interop.all.*` is the only safe import for inline class methods.
- Raw values for unsigned types must be cast carefully (e.g. Byte values may be negative in signed representation but map to unsigned semantics).

### Relay Object Naming Convention (CONFIRMED)

Generated relay object and file naming for an inline class with JVM name `kotlin/time/Duration`:

| Item | Value |
|------|-------|
| relay file | `kotlin_interop_duration_relay.scala` |
| relay object FQN | `kotlin.interop._durationInterop` |
| exported by all.scala as | `export kotlin.interop._durationInterop.*` |
| extension receiver | `Long` (underlying type) |

For `kotlin/UInt` (underlying `Int`):

| Item | Value |
|------|-------|
| relay file | `kotlin_interop_uInt_relay.scala` |
| relay object FQN | `kotlin.interop._uIntInterop` |
| extension receiver | `Int` |

This pattern generalises: `simpleName.head.toLower + simpleName.tail` is the base. So UByte → uByte, UShort → uShort, ULong → uLong.

### Available Methods per Unsigned Type (from generated relay files)

**UInt (receiver: Int):** toByte, toShort, toInt, toLong, toFloat, toDouble  
**ULong (receiver: Long):** toByte, toShort, toInt, toLong, toFloat, toDouble  
**UByte (receiver: Byte):** toByte, toShort, toInt, toLong, toFloat, toDouble  
**UShort (receiver: Short):** toByte, toShort, toInt, toLong, toFloat, toDouble  
**UIntArray (receiver: Array[Int]):** isEmpty  
**UByteArray (receiver: Array[Byte]):** (check relay file)  
**ULongArray (receiver: Array[Long]):** (check relay file)  
**UShortArray (receiver: Array[Short]):** (check relay file)

### Duration Methods Available (from relay file)

`kotlin_interop_duration_relay.scala` provides on `Long`:
- `isNegative(): Boolean`
- `isPositive(): Boolean`
- `isInfinite(): Boolean`
- `isFinite(): Boolean`
- `toComponents(action: (Long, Int, Int, Int, Int) => Any): Any`
- `toComponents(action: (Long, Int, Int, Int) => Any): Any`
- `toComponents(action: (Long, Int, Int) => Any): Any`
- `toComponents(action: (Long, Int) => Any): Any`
- `toIsoString(): String`

KotlinDurationTest currently covers: toIsoString (2 tests), isNegative (2 tests), isFinite (1 test).  
Missing coverage: isPositive, isInfinite, toComponents variants.

### Duration Raw Encoding (CONFIRMED from test comments and STATE.md)

```
rawValue = nanoseconds * 2  (NOT nanoseconds directly)
1 hour   = 3600 * 1e9 * 2   = 7_200_000_000_000L
1 second = 1e9 * 2          = 2_000_000_000L
1 minute = 60 * 1e9 * 2     = 120_000_000_000L
0        = 0L
-1 sec   = -2_000_000_000L
```

### Skip Report Mechanism (CONFIRMED)

`GeneratorMain.formatSkipReport` collects `CodeGenerator.lastSkippedMethods.map(_._2) ++ compileTestSkips` and groups by `getClass.getSimpleName.stripSuffix("$")`. So `InlineClassMangledMethod` appears when:
1. `CodeGenerator` processes a function whose name contains "-" but not ending in "-impl", AND
2. `fn.containingClass == fn.receiverType.className`

Duration has multiple hash-mangled methods (e.g. `plus-LRDsOJo`, `minus-LRDsOJo`) that pass MetadataReader and reach CodeGenerator's filter. They will appear in the InlineClassMangledMethod count when kotlin-stdlib is processed.

### Integration Test for Skip Report (GAP IDENTIFIED)

No integration test currently asserts that running the full pipeline against kotlin-stdlib produces a skip report that includes `InlineClassMangledMethod`. The SkipReportTest only tests the formatting logic with hand-crafted inputs. COV-03 requires verifying this at the pipeline level.

Options (Claude's Discretion):
1. Add a plugin test that calls `MetadataReader.scanJarFull` + `CodeGenerator.generateFilesFull` + checks `CodeGenerator.lastSkippedMethods` contains InlineClassMangledMethod entries.
2. Add an integration-level test in `plugin/src/test/scala/kotlininterop/` that runs the full GeneratorMain pipeline against the kotlin-stdlib jar and parses the skip report from stderr.
3. Document with a manual verification step.

Option 1 is the lightest and most reliable since it tests the exact component chain without process forking.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Unsigned primitive test values | Custom boxing/unboxing | Direct Scala primitive literals (e.g. `42.toByte`) | Relay methods operate on raw JVM primitives; no boxing needed at call site |
| InlineClassMangledMethod assertion | Custom string parsing of stderr | `CodeGenerator.lastSkippedMethods` field | The mutable field is populated during `generateFilesFull` and directly accessible in plugin tests |
| Skip report format | New reporting code | `GeneratorMain.formatSkipReport` (already `private[kotlininterop]`) | Already tested, already wired |
| Compilation validation | Running `sbt example/compile` in a test | `CompileTestHarness.validate` / `validateWithWrappers` | Already embedded and called by GeneratorMain |

## Common Pitfalls

### Pitfall 1: Unsigned Byte Sign Extension
**What goes wrong:** `42.toByte` in Scala gives `42: Byte` for small positives, but values > 127 become negative (e.g., UByte(200) in Kotlin is `200.toByte` = `-56` in signed Byte). Test assertions must account for this.  
**How to avoid:** For toInt tests on UByte, use `raw.toInt()` and assert the unsigned value (e.g., expect `200` not `-56`).  
**Warning signs:** Tests pass locally but assert the wrong value if using assertEquals directly on the Byte.

### Pitfall 2: Importing kotlin.time, kotlin.UInt, etc. in Test Code
**What goes wrong:** Fatal compiler error "class file broken" for the entire compile unit.  
**How to avoid:** Never reference these package names in test source. Always call via `Long.toIsoString()` or `Int.toByte()` after `import kotlin.interop.all.*`.  
**Warning signs:** Fatal error from sbt during test compilation, not a runtime assertion failure.

### Pitfall 3: UInt.toInt() Conflicts with Scala's Built-in Int.toInt
**What goes wrong:** The relay generates `def toInt(): Int` as an extension on `Int`. Scala already has `Int.toInt` as a method. This may cause ambiguity or silently call the wrong method.  
**How to avoid:** Verify the generated relay dispatch calls `_UIntRelay.\`toInt-impl\`` correctly (reflection-based, not Scala's native `.toInt`). A runtime test asserting correct unsigned semantics (e.g., the result equals the raw Int value since UInt.toInt-impl simply returns the raw bits) validates correctness.  
**Warning signs:** The test compiles but returns unexpected values, or fails with ambiguous reference.

### Pitfall 4: compile-failures.txt Conflated with New Regressions
**What goes wrong:** The 8 existing entries in compile-failures.txt (generic Arrow wrappers, kotlin.Result, UIntProgression/ULongProgression methods) may be mistaken for regressions introduced by Phases 4-6.  
**How to avoid:** These failures predate Phase 4. The WrapperCompileFailed entries are for generic inline classes (NonEmptyList[E], etc.) where the wrapper generator emits type params it cannot yet bind. The UIntProgression/ULongProgression failures are type references not in TypeMapper's classNameMap. Both categories are known limitations, not regressions.  
**Warning signs:** Reporting the failure count as if it should be zero — the definition of "zero compilation errors" in COV-03 means zero errors in the actual generated output files that are kept (not the ones removed by compile-test).

### Pitfall 5: toComponents Return Type is Any
**What goes wrong:** `toComponents` relay returns `Any` because the action lambda's result type is `Any`. Writing an assertion on the return value requires pattern matching or ignoring the return.  
**How to avoid:** Test `toComponents` by passing a lambda that captures results via a `var` or using `assertEquals` on captured values inside the lambda.

## Code Examples

### UInt Runtime Test Pattern (NEW)
```scala
// Source: based on kotlin_interop_uInt_relay.scala + KotlinDurationTest.scala pattern
import kotlin.interop.all.*

class KotlinUnsignedTypesTest extends munit.FunSuite:

  test("UInt.toInt returns underlying raw value") {
    val raw: Int = 42
    assertEquals(raw.toInt(), 42)  // UInt(42).toInt() = 42
  }

  test("UByte.toByte gives Byte bit pattern") {
    val raw: Byte = 50
    assertEquals(raw.toByte(), 50.toByte)
  }

  test("ULong.toLong gives Long bit pattern") {
    val raw: Long = 100L
    assertEquals(raw.toLong(), 100L)
  }

  test("UShort.toInt widens Short to Int") {
    val raw: Short = 32767
    assertEquals(raw.toInt(), 32767)
  }
```

### Skip Report Integration Test Pattern (NEW)
```scala
// Source: based on SkipReportTest.scala + MetadataReaderTest.scala + CodeGeneratorTest.scala
class SkipReportIntegrationTest extends munit.FunSuite:

  val kotlinStdlibJar: String = TestUtils.kotlinStdlibJar

  test("full pipeline skip report contains InlineClassMangledMethod entries for kotlin-stdlib") {
    val scanResult = MetadataReader.scanJarFull(kotlinStdlibJar)
    TypeMapper.registerInlineClasses(scanResult.inlineClasses)
    BytecodeVerifier.registerInlineClasses(scanResult.inlineClasses)
    val _ = WrapperGenerator.generate(scanResult.inlineClasses,
      scanResult.functions
        .filter(fn => fn.name.endsWith("-impl") && fn.containingClass == fn.receiverType.className)
        .groupBy(_.containingClass)
    )
    CodeGenerator.generateFilesFull(scanResult.functions, scanResult.properties)
    val skipped = CodeGenerator.lastSkippedMethods
    val mangledSkips = skipped.filter(_._2.isInstanceOf[SkipReason.InlineClassMangledMethod])
    assert(mangledSkips.nonEmpty,
      s"Expected InlineClassMangledMethod entries in skip report, got: ${skipped.map(_._2.getClass.getSimpleName).distinct}")
    // Verify formatSkipReport includes InlineClassMangledMethod category
    val report = GeneratorMain.formatSkipReport(skipped.map(_._2))
    assert(report.exists(_.contains("InlineClassMangledMethod")),
      s"Skip report should mention InlineClassMangledMethod, got: $report")
  }
```

### Duration Additional Test Pattern
```scala
// Source: KotlinDurationTest.scala (existing) + duration relay method list
  test("Duration.isPositive returns true for positive duration") {
    val oneSecond: Long = 2_000_000_000L
    assert(oneSecond.isPositive())
  }

  test("Duration.isInfinite returns false for finite duration") {
    val finite: Long = 2_000_000_000L
    assert(!finite.isInfinite())
  }

  test("Duration.toComponents decomposes 90 minutes correctly") {
    val ninetyMin: Long = 90L * 60L * 1_000_000_000L * 2L  // 90 min in raw encoding
    var hours = -1L
    var minutes = -1
    ninetyMin.toComponents((h, m, _, _) => { hours = h; minutes = m })
    assertEquals(hours, 1L)
    assertEquals(minutes, 30)
  }
```

## State of the Art

| Component | Current State | Evidence |
|-----------|--------------|----------|
| Duration relay | Generated, 9 methods, all tests pass | kotlin_interop_duration_relay.scala, KotlinDurationTest 5/5 |
| UInt/ULong/UByte/UShort relay | Generated, 6 conversion methods each | kotlin_interop_u{Type}_relay.scala exists |
| UInt/ULong/UByte/UShort array relay | Generated, isEmpty method | kotlin_interop_u{Type}Array_relay.scala exists |
| All relay exports | In kotlin.interop.all | kotlin_interop_all.scala has 9 relay exports |
| Plugin unit tests | All 93 pass | sbt plugin/test |
| Example tests | All 531 pass | sbt example/test |
| compile-failures.txt | 8 pre-existing failures | Generic inline classes + unknown progression types |
| Skip report InlineClassMangledMethod | Unit-tested, not integration-tested | SkipReportTest, CodeGeneratorTest confirm unit behavior |

## Open Questions

1. **UInt.toInt() name collision risk**
   - What we know: Relay generates `def toInt(): Int` as extension on `Int`. Scala `Int` already has `toInt` method.
   - What's unclear: Whether Scala 3 prefers the built-in or the extension at call sites; whether reflection dispatch is actually invoked.
   - Recommendation: Write a runtime test that verifies the return value via the relay matches expected semantics, to confirm the dispatch path is actually exercised.

2. **toComponents lambda return type semantics**
   - What we know: Return type in relay is `Any` (action lambda returns `Any`); the actual Kotlin implementation probably returns `Unit`.
   - What's unclear: Whether `null` or `()` is returned when called via reflection.
   - Recommendation: Test toComponents by capturing values inside the lambda, not asserting on the return value of the method itself.

3. **InlineClassMangledMethod count expectation**
   - What we know: Duration has hash-mangled methods (plus-LRDsOJo etc.). Unsigned types likely also have mangled arithmetic operators.
   - What's unclear: Exact count across all four jars.
   - Recommendation: Assert `> 0` rather than an exact count to avoid test brittleness across Kotlin versions.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 |
| Config file | none — registered via `testFrameworks += new TestFramework("munit.Framework")` in build.sbt |
| Quick run (plugin) | `sbt "plugin/testOnly kotlininterop.SkipReportIntegrationTest"` |
| Quick run (example) | `sbt "example/testOnly KotlinDurationTest"` |
| Full suite command | `sbt "plugin/test; example/test"` |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COV-01 | Duration relay generates with 9+ methods | unit (WrapperGeneratorTest or MetadataReaderTest) | `sbt "plugin/test"` | Yes (partial — no assertion on relay count) |
| COV-01 | KotlinDurationTest 5 tests pass | runtime integration | `sbt "example/testOnly KotlinDurationTest"` | Yes |
| COV-01 | isPositive, isInfinite, toComponents also tested | runtime integration | `sbt "example/testOnly KotlinDurationTest"` | No — Wave 0 gap |
| COV-02 | UInt/ULong/UByte/UShort relay files generated | unit | `sbt "plugin/test"` | Partially (WrapperGeneratorTest checks UInt but not relay) |
| COV-02 | At least one unsigned type runtime test passes | runtime integration | `sbt "example/testOnly KotlinUnsignedTypesTest"` | No — Wave 0 gap |
| COV-03 | InlineClassMangledMethod in skip report from live stdlib scan | integration | `sbt "plugin/testOnly kotlininterop.SkipReportIntegrationTest"` | No — Wave 0 gap |
| COV-03 | Zero new compile-failures introduced by Phase 4-6 | compile | `sbt "example/compile"` | Yes (passes) |

### Sampling Rate
- **Per task commit:** `sbt "plugin/test"` (93 tests, ~30s)
- **Per wave merge:** `sbt "plugin/test; example/test"` (624 tests)
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `example/src/test/scala/KotlinUnsignedTypesTest.scala` — covers COV-02 runtime validation
- [ ] Additional tests in `example/src/test/scala/KotlinDurationTest.scala` for isPositive, isInfinite, toComponents — covers COV-01 thin coverage
- [ ] `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` — covers COV-03 InlineClassMangledMethod live pipeline assertion

## Sources

### Primary (HIGH confidence)
- Direct source code inspection — GeneratorMain.scala, WrapperGenerator.scala, CodeGenerator.scala, TypeMapper.scala, SkipReason.scala, CompileTestHarness.scala, MetadataReader.scala, Model.scala
- Generated output files in `example/target/scala-3.6.4/src_managed/main/kotlin-interop/` — 82 files total
- `compile-failures.txt` — 8 entries, all pre-existing
- `sbt "plugin/test"` run — 93 passed, 0 failed (observed directly)
- `sbt "example/test"` run — 531 passed, 0 failed (observed directly)
- `sbt "example/testOnly KotlinDurationTest"` run — 5 passed (observed directly)
- `KotlinDurationTest.scala` — 5 existing tests, file read directly
- `kotlin_interop_duration_relay.scala`, `kotlin_interop_u*.scala` — all relay files read directly
- `kotlin_interop_all.scala` — 9 relay exports confirmed

### Secondary (MEDIUM confidence)
- STATE.md key decisions — Duration raw encoding (nanoseconds * 2), relay pattern constraints, Phase 6 decisions
- CONTEXT.md — locked decisions for this phase

## Metadata

**Confidence breakdown:**
- Current system state: HIGH — directly observed via sbt runs and file inspection
- Standard stack: HIGH — no new dependencies, everything already in build.sbt
- Architecture: HIGH — patterns confirmed by reading existing relay files and tests
- Pitfalls: HIGH — unsigned byte sign extension and import constraints confirmed by existing code comments
- Test gaps: HIGH — confirmed by grep for UInt/ULong/UByte/UShort in test files (no hits) and checking KotlinDurationTest method coverage

**Research date:** 2026-04-11
**Valid until:** Stable — generated output cached, would only change if sbt clean is run
