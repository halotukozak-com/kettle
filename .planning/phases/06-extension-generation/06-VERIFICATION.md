---
phase: 06-extension-generation
verified: 2026-04-10T00:00:00Z
status: passed
score: 8/8 must-haves verified
re_verification: false
gaps: []
human_verification: []
---

# Phase 6: Extension Generation Verification Report

**Phase Goal:** Extension methods on inline class receivers are generated with correct `-impl` static dispatch call bodies; hash-mangled operator names are cleanly skipped; runtime tests confirm actual method dispatch
**Verified:** 2026-04-10
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| #  | Truth                                                                                                                    | Status     | Evidence                                                                                                                                            |
|----|--------------------------------------------------------------------------------------------------------------------------|------------|-----------------------------------------------------------------------------------------------------------------------------------------------------|
| 1  | MetadataReader reads inline class member functions via `kmClass.getFunctions()` and emits `KotlinExtensionFunction` records with JVM name and inline class receiver | ✓ VERIFIED | `MetadataReader.scala` lines 140-158: `kmClass.getFunctions().asScala.toList` iterates, `JvmExtensionsKt.getSignature(fn).nn.getName.nn` extracts JVM name, emits `KotlinExtensionFunction(name = jvmName, receiverType = KotlinType(className), containingClass = className)` |
| 2  | Hash-mangled methods (e.g. `plus-LRDsOJo`) are skipped with `SkipReason.InlineClassMangledMethod` before reaching BytecodeVerifier | ✓ VERIFIED | `CodeGenerator.scala` lines 118-126: `trackFilter` pred checks `name.contains("-") && !name.endsWith("-impl") && containingClass == receiverType.className` → `Some(SkipReason.InlineClassMangledMethod(...))`; `SkipReason.scala` line 23 confirms the case exists |
| 3  | CodeGenerator generates `-impl` static dispatch bodies with `_root_` prefix and receiver unwrapping                      | ✓ VERIFIED | `CodeGenerator.scala` lines 383-430: `isImplMethod` guard, `stripSuffix("-impl")` for Scala name, `_root_.$proxyFqn.\`$jvmName\`($argsStr)` for conflicting classes, `_root_.$fqClass.\`$jvmName\`(self.rawValue, ...)` for normal opaque inline classes |
| 4  | Protocol methods (toString-impl, hashCode-impl, etc.) are excluded from member function extraction                        | ✓ VERIFIED | `MetadataReader.scala` lines 135-138: `inlineClassProtocolMethods` Set with 8 entries; `jvmSig.filterNot(inlineClassProtocolMethods.contains)` applied before emitting |
| 5  | Scala method name strips `-impl` suffix so user sees `def toIsoString` not `def toIsoString-impl`                        | ✓ VERIFIED | `CodeGenerator.scala` line 393: `fn.name.stripSuffix("-impl")` for Scala method name; `CodeGeneratorTest.scala` lines 436-437 assert `content.contains("def toIsoString")` and `!content.contains("def toIsoString-impl")` |
| 6  | `TypeMapper.isInlineClass()` public helper exists for param unwrap check                                                 | ✓ VERIFIED | `TypeMapper.scala` line 91: `def isInlineClass(className: String): Boolean = inlineClassScalaNames.contains(className)`; used in `CodeGenerator.scala` line 408 |
| 7  | Runtime integration test exists, imports generated relay extensions, and asserts actual return values                     | ✓ VERIFIED | `example/src/test/scala/KotlinDurationTest.scala`: 5 tests, `import kotlin.interop.all.*`, `Long` receiver, asserts `"PT1H"`, `"PT0S"`, `isNegative()`, `isFinite()` |
| 8  | Relay infrastructure wires `generateConflictingRelays()` output into `kotlin.interop.all` export                         | ✓ VERIFIED | `GeneratorMain.scala` lines 179, 195-196: calls `WrapperGenerator.generateConflictingRelays(implMethodsByClass)` then `relayExports = WrapperGenerator.conflictingRelayObjectNames`, combined into `allExports` for `kotlin_interop_all.scala` |

**Score:** 8/8 truths verified

### Required Artifacts

| Artifact                                                                | Expected                                                  | Status     | Details                                                                                                              |
|-------------------------------------------------------------------------|-----------------------------------------------------------|------------|----------------------------------------------------------------------------------------------------------------------|
| `plugin/src/main/scala/kotlininterop/MetadataReader.scala`             | Inline class member function extraction from `getFunctions()` | ✓ VERIFIED | `getFunctions` present at lines 140, 166; `inlineClassProtocolMethods` skip set at lines 135-138; substantive (343 lines) |
| `plugin/src/main/scala/kotlininterop/CodeGenerator.scala`              | `InlineClassMangledMethod` trackFilter and `-impl` body generation | ✓ VERIFIED | `InlineClassMangledMethod` at line 123; `isImplMethod` guard at line 384; `stripSuffix("-impl")` at line 393; `_root_` dispatch at lines 418-422; wired: called by `generateFiles` and `generateFilesFull` |
| `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala`         | Test verifying Duration member functions are extracted     | ✓ VERIFIED | Lines 111-142: 3 new tests asserting `toIsoString-impl` presence, protocol method exclusion, and hash-mangled passthrough |
| `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala`          | Tests for `-impl` body and mangled method skip            | ✓ VERIFIED | Lines 387-460: 3 Phase 6 tests for `InlineClassMangledMethod`, `-impl` body with proxy dispatch, and parameterized `-impl` body |
| `example/src/test/scala/KotlinDurationTest.scala`                      | Runtime integration test for Duration extension methods    | ✓ VERIFIED | 42 lines, 5 munit tests, `import kotlin.interop.all.*`, exercises `toIsoString()`, `isNegative()`, `isFinite()` with concrete value assertions |
| `plugin/src/main/scala/kotlininterop/TypeMapper.scala`                 | `isInlineClass()` public helper                           | ✓ VERIFIED | Line 91: `def isInlineClass(className: String): Boolean`; used in `CodeGenerator.scala` |
| `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala`           | `generateConflictingRelays()` + relay safety filter       | ✓ VERIFIED | `generateConflictingRelays` at line 106; `isSafeTypeForRelay` at line 154; `renderConflictingRelay` at line 168; `conflictingClassProxyObjects` at line 23 |
| `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`              | Step 7b relay call and `kotlin.interop.all` export wiring  | ✓ VERIFIED | Lines 179, 195-196: `generateConflictingRelays` called, `relayExports` concatenated into `allExports` |

### Key Link Verification

| From                           | To                                      | Via                                                                             | Status     | Details                                                                                               |
|--------------------------------|-----------------------------------------|---------------------------------------------------------------------------------|------------|-------------------------------------------------------------------------------------------------------|
| `MetadataReader.scala`         | `CodeGenerator.scala`                   | `KotlinExtensionFunction` with JVM name in `fn.name` (e.g. `toIsoString-impl`) | ✓ WIRED    | `MetadataReader` emits records with `name = jvmName`; `CodeGenerator.generateFilesFull` consumes the list |
| `CodeGenerator.generateFilesFull` | `SkipReason.InlineClassMangledMethod` | `trackFilter` pred `name.contains("-") && !name.endsWith("-impl")`              | ✓ WIRED    | `CodeGenerator.scala` lines 118-126; `SkipReason.scala` line 23 case exists; `lastSkippedMethods` populated |
| `CodeGenerator.buildMethodDef` | `_root_` static dispatch               | `isImplMethod` branch with `dispatchTarget.backtick-jvmName(argsStr)`           | ✓ WIRED    | `CodeGenerator.scala` lines 384-430: complete implementation; pattern `_root_.$proxyFqn.\`$jvmName\`` |
| `KotlinDurationTest.scala`     | relay in `kotlin.interop.all`          | `import kotlin.interop.all.*` → `toIsoString()` on `Long` receiver              | ✓ WIRED    | `KotlinDurationTest.scala` line 13 import; methods called lines 19, 25, 30, 35, 40 |
| `WrapperGenerator.generateConflictingRelays` | `kotlin_interop_all.scala` | `conflictingRelayObjectNames` exported via `GeneratorMain` `allExports`         | ✓ WIRED    | `GeneratorMain.scala` lines 195-197: relay names merged into `coreExports` for the `export` declarations |
| `WrapperGenerator` `_DurationOps` proxy | `CodeGenerator.buildMethodDef` dispatch target | `conflictingClassProxyObjects` map lookup at `CodeGenerator.scala` line 417 | ✓ WIRED    | Proxy FQN retrieved via `WrapperGenerator.conflictingClassProxyObjects(fn.containingClass)` |

### Requirements Coverage

| Requirement | Source Plan | Description                                                                  | Status     | Evidence                                                                                                                          |
|-------------|------------|------------------------------------------------------------------------------|------------|-----------------------------------------------------------------------------------------------------------------------------------|
| GEN-01      | 06-01      | Extension methods on inline class receivers generate correct `-impl` static call bodies | ✓ SATISFIED | `CodeGenerator.scala` `isImplMethod` branch (lines 384-430) generates `_root_.kotlin.time._DurationOps.\`toIsoString-impl\`(self)` |
| GEN-02      | 06-01      | Hash-mangled operator methods skipped with `SkipReason.InlineClassMangledMethod` | ✓ SATISFIED | `CodeGenerator.scala` `trackFilter` at lines 118-126; `CodeGeneratorTest.scala` line 387 confirms skip tracking |
| GEN-03      | 06-02      | Runtime integration tests validate actual method dispatch (not just compilation) | ✓ SATISFIED | `KotlinDurationTest.scala`: 5 tests with concrete value assertions (`"PT1H"`, `"PT0S"`, boolean returns), relay via embedded `Class.forName` reflection |

All 3 requirements claimed by phase plans are accounted for. No orphaned requirements found for Phase 6.

### Anti-Patterns Found

| File | Pattern | Severity | Impact |
|------|---------|----------|--------|
| None found | — | — | — |

No TODO/FIXME/placeholder comments, no empty implementations, no stub returns found in the six modified files. All test assertions are concrete (non-trivial value checks).

### Human Verification Required

None. All observable truths are verifiable from the source code structure:

- Value assertions in runtime tests (`"PT1H"`, `"PT0S"`) are deterministic and not UI/visual behavior
- Method dispatch correctness is confirmed by the test assertions themselves (wrong dispatch would produce wrong string values)
- The relay pattern uses embedded reflection with string literals; correct class name resolution is testable programmatically

### Deviation Note: Relay vs. Direct Import (Plan 02)

Plan 06-02 specified `import kotlin.time._ktInterop.*` with an opaque `Duration` type in the runtime test. The actual implementation uses a relay in `kotlin.interop` with `Long` as the receiver — this is the correct solution to a real constraint (Scala 3 compiler fatal error when any source file references `kotlin.time` due to broken `Duration.class` encoding in the Kotlin stdlib). The relay still proves end-to-end dispatch: the relay methods use embedded `Class.forName("kotlin.time.Duration")` reflection to invoke the actual JVM `-impl` static methods. The goal (runtime proof of actual JVM dispatch) is fully achieved.

### Commit Verification

All three phase commits verified in git history:

- `5150fa8` — `feat(06-01): MetadataReader reads inline class member functions with JVM names`
- `124ec56` — `feat(06-01): CodeGenerator -impl body generation and hash-mangled skip filter`
- `5cd5412` — `feat(06-02): add Duration runtime integration test with relay infrastructure`

---

_Verified: 2026-04-10_
_Verifier: Claude (gsd-verifier)_
