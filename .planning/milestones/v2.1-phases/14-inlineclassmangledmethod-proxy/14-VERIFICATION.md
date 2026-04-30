---
phase: 14-inlineclassmangledmethod-proxy
verified: 2026-04-18T16:00:00Z
status: passed
score: 11/11 must-haves verified
re_verification: false
---

# Phase 14: InlineClassMangledMethod Proxy Verification Report

**Phase Goal:** All hash-mangled operator methods on inline classes (UInt, ULong, UShort, UByte, Duration and related families) generate as Scala extension methods via runtime reflection proxy — InlineClassMangledMethod skip count drops from ~238 to 0.
**Verified:** 2026-04-18
**Status:** PASSED
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | Skip report shows InlineClassMangledMethod avoidable count = 0 (orphan case only for unknown inline classes) | VERIFIED | SkipReportIntegrationTest line 20-25: asserts `avoidableMangledSkips.size == 0`; orphan filter in CodeGenerator lines 171-178 only fires when `!isKnownInlineClass` |
| 2 | Hash-mangled operator names appear in WrapperGenerator proxy blocks alongside -impl proxies | VERIFIED | WrapperGenerator `renderConflictingRelay` lines 313-357 generate `mangledProxies` with `setAccessible(true)` and literal JVM names; `renderWrapper` lines 544-578 generate proxies for non-conflicting path |
| 3 | Scala callers can use operator symbols (+, -, *, /, %) AND named methods — both resolve to same proxy | VERIFIED | CodeGenerator `buildMethodDefs` lines 444-464: when `isMangledMember && fn.isOperator`, emits both named def and symbol alias via `operatorMap`; T2a-T2c tests in CodeGeneratorTest confirm |
| 4 | Scala callers get Ordering[T] comparison on inline class families via given Ordering instance | VERIFIED | CodeGenerator lines 310-329 emit `given Ordering[$receiverScala] with def compare(a, b) = a.compareTo(b)` for receivers with mangled compareTo; T2d test confirms |
| 5 | Runtime integration tests assert actual return values for 3+ ops per family x 5 families | VERIFIED | KotlinMangledOperatorsTest: UInt (11 tests), UByte (4), UShort (5), ULong (4), Duration (8) = 32 runtime tests total, all asserting concrete values |
| 6 | Broad InlineClassMangledMethod trackFilter removed from CodeGenerator filter chain | VERIFIED | CodeGenerator lines 136-138: comment states "InlineClassMangledMethod skip removed in Phase 14"; orphan-case filter at lines 171-178 only skips mangled methods on unknown classes |
| 7 | GeneratorMain implMethodsByClass predicate widened to `contains("-")` | VERIFIED | GeneratorMain line 57: `fn.name.contains("-") && fn.containingClass == fn.receiverType.className` |
| 8 | WrapperGenerator emits reflection proxies with arity `1 + fn.parameters.size` and `setAccessible(true)` | VERIFIED | WrapperGenerator lines 337-340 (mangled relay path): `totalJvmParams = 1 + fn.parameters.size` and `setAccessible(true)` in invoke call; also lines 287-290 (impl relay path) |
| 9 | Scala unary operator extensions (unary_-, unary_+, unary_!) emitted | VERIFIED | CodeGenerator operatorMap lines 427-429: `("unaryPlus", "unary_+"), ("unaryMinus", "unary_-"), ("not", "unary_!")`; T2e and T2f tests confirm both `def unaryMinus` and `def unary_-` are emitted |
| 10 | `given Ordering[T]` appears correctly for types with mangled compareTo | VERIFIED | CodeGenerator lines 314-327 derive unique receiver Scala types from mangled compareTo functions and emit `given Ordering[...]` blocks at package level |
| 11 | All plugin tests (192) and example tests (578) pass; zero new compilation errors | VERIFIED | Commit e356cc7 message: "578 example tests total (up from 538)"; SUMMARY self-check: plugin 192/192, example 578/578; commits 6071ae9 and e356cc7 both exist in git log |

**Score:** 11/11 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` | Widened implMethodsByClass predicate (`contains("-")`) | VERIFIED | Line 57: `fn.name.contains("-")` confirmed |
| `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` | Reflection proxies for mangled non-impl methods with `1 + fn.parameters.size` arity | VERIFIED | Lines 337-340 (relay mangled path); both `setAccessible(true)` guard and literal JVM name emission confirmed |
| `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` | Operator-symbol extension emission, Ordering[T] given, unary extensions | VERIFIED | operatorMap (lines 421-436); `given Ordering` emission (lines 310-329); isMangledMember branch (lines 444-464) |
| `example/src/test/scala/KotlinMangledOperatorsTest.scala` | Runtime assertions for 5 families, ≥15 tests | VERIFIED | 280 lines, 32 tests covering UInt/UByte/UShort/ULong/Duration with actual value assertions |
| `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` | Unit tests for proxy emission | VERIFIED | T1a-T1f tests at lines 182-293: backtick JVM name, arity offset, literal string, setAccessible |
| `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` | Unit tests for operator symbols, Ordering, unary | VERIFIED | T2a-T2h tests at lines 1197-1314 |
| `plugin/src/test/scala/kotlininterop/SkipReportIntegrationTest.scala` | End-to-end assertion: avoidable InlineClassMangledMethod count = 0 | VERIFIED | Lines 20-25: `assertEquals(avoidableMangledSkips.size, 0, ...)` |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| `GeneratorMain.implMethodsByClass` | `WrapperGenerator.generate` | `fn.name.contains("-")` predicate passes all hyphen-named member functions | WIRED | GeneratorMain line 57 feeds all `-` containing methods into `implMethodsByClass`; passed to `WrapperGenerator.generate` at line 61 |
| `WrapperGenerator.renderConflictingRelay` | `JVM Method.invoke` at runtime | Literal JVM name string + `getParameterCount == totalJvmParams` | WIRED | Lines 339-340: `m.getName == "$jvmName" && m.getParameterCount == $totalJvmParams`; `_m.setAccessible(true); _m.invoke(null, ...)` |
| `CodeGenerator.buildMethodDefs` | WrapperGenerator companion proxies | isMangledMember branch emits named def + symbol alias; body calls backtick-quoted JVM proxy | WIRED | Lines 444-464: stripped name + operator symbol alias; line 488-626: `buildMethodDef` generates body referencing proxy via backtick method name |
| `CodeGenerator` Ordering given | `scala.math.Ordering` | `given Ordering[T] with def compare(a, b) = a.compareTo(b)` | WIRED | Lines 310-329: emitted at package level as standalone given instances |
| `SkipReportIntegrationTest.fullPipelineSkipped` | `WrapperGenerator.generate` | Runs full pipeline in correct order before `CodeGenerator.generateFilesFull` | WIRED | Lines 53-67: `WrapperGenerator.generate(...)` called before `CodeGenerator.generateFilesFull(...)` ensuring `conflictingClassProxyObjects` is populated |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| MANG-01 | 14-01-PLAN.md | Widen `implMethodsByClass` predicate to capture hash-mangled non-impl methods | SATISFIED | `fn.name.contains("-")` at GeneratorMain line 57 |
| MANG-02 | 14-01-PLAN.md | WrapperGenerator emits reflection proxies for mangled non-impl methods with correct arity | SATISFIED | `renderConflictingRelay` mangledProxies block; `1 + fn.parameters.size` arity; `setAccessible(true)` |
| MANG-03 | 14-01-PLAN.md | CodeGenerator emits Scala operator-symbol extensions alongside named extensions | SATISFIED | `operatorMap` + `buildMethodDefs` isMangledMember branch; T2a-T2c unit tests pass |
| MANG-04 | 14-01-PLAN.md | `given Ordering[T]` instances in extension file for types with mangled compareTo | SATISFIED | CodeGenerator lines 310-329; T2d unit test |
| MANG-05 | 14-01-PLAN.md | Runtime integration tests assert actual return values for 3+ ops per family x 5 families | SATISFIED | 32 tests across UInt/UByte/UShort/ULong/Duration in KotlinMangledOperatorsTest |

### Anti-Patterns Found

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| `WrapperGenerator.scala` (line 484) | `renderConflictingWrapper` proxy methods lack `setAccessible(true)` — uses `.get.invoke(null, ...)` directly | Info | Not blocking: conflicting classes (UInt, Duration, ULong) use the relay file path, not the opaque-companion path. These proxy methods in the companion object are never called for conflicting classes in practice. The relay path (which IS used) correctly has `setAccessible(true)`. |

No blocking or warning-level anti-patterns found. The info-level discrepancy is architectural: `renderConflictingWrapper` handles conflicting classes via type alias (not opaque companion), and these classes always route through the relay file. The missing `setAccessible` in `renderConflictingWrapper` proxy methods is unreachable for the classes that need it.

### Human Verification Required

None. All behavioral assertions are covered by passing automated tests (192 plugin + 578 example). The reflection proxy runtime behavior is validated by KotlinMangledOperatorsTest which asserts concrete return values against live JVM reflection calls.

### Gaps Summary

No gaps found. All 11 observable truths are verified against the actual codebase. The phase goal — InlineClassMangledMethod skip count drops to 0, operators generate via reflection proxies — is fully achieved.

Key achievements:
- `implMethodsByClass` widened from `endsWith("-impl")` to `contains("-")`, capturing all mangled operators
- WrapperGenerator relay path emits `setAccessible(true)`-guarded proxies for mangled operators (Int/Byte/Short underlying types only, Long excluded due to ULong/Duration conflict)
- CodeGenerator emits both named (`plus`) and symbolic (`+`) extensions from a single mangled method; `given Ordering[T]` instances emitted at package level for types with mangled `compareTo`
- Broad `InlineClassMangledMethod` filter removed from CodeGenerator; orphan case retained for unknown inline classes
- 32 runtime tests cover all 5 inline class families with actual value assertions
- Test counts: 192/192 plugin, 578/578 example (40 new tests)

---

_Verified: 2026-04-18T16:00:00Z_
_Verifier: Claude (gsd-verifier)_
