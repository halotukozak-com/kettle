---
phase: 04-detection-registry
verified: 2026-04-10T14:35:30Z
status: passed
score: 9/9 must-haves verified
re_verification: false
---

# Phase 4: Detection + Registry Verification Report

**Phase Goal:** The pipeline knows which Kotlin classes are inline, what their underlying JVM types are, and can pass inline class receivers through verification
**Verified:** 2026-04-10T14:35:30Z
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths (from ROADMAP.md Success Criteria)

| #   | Truth                                                                                                           | Status     | Evidence                                                                                          |
| --- | --------------------------------------------------------------------------------------------------------------- | ---------- | ------------------------------------------------------------------------------------------------- |
| 1   | MetadataReader scans k=1 Class entries and the skip report shows Duration methods as detected (not silently absent) | ✓ VERIFIED | MetadataReader.scala lines 106-122: Class branch with Attributes.isValue gate; test "scanJarFull detects inline classes in kotlin-stdlib" passes |
| 2   | The inline class registry maps kotlin/time/Duration to underlying JVM type `J` (long)                          | ✓ VERIFIED | BytecodeVerifier.scala lines 11-23: registerInlineClasses maps kotlin/Long → "J"; BytecodeVerifierTest "verify accepts Duration receiver after registerInlineClasses" passes |
| 3   | BytecodeVerifier accepts a `long` receiver when the metadata receiver is `kotlin.time.Duration`                 | ✓ VERIFIED | BytecodeVerifier.scala line 192: `case n if inlineClassJvmTypes.contains(n) => inlineClassJvmTypes(n)` in kotlinTypeToJvm; test passes with paramTypes = List("J") |
| 4   | TypeMapper resolves inline class types via the registry rather than returning an unmapped fallback               | ✓ VERIFIED | TypeMapper.scala lines 79-83, 133-135: inlineClassScalaNames overlay checked before classNameMap; TypeMapperTest "resolves inline class type after registration" passes |

**Score:** 4/4 success criteria verified

### Plan 01 Must-Have Truths

| #   | Truth                                                                                                        | Status     | Evidence                                                                                |
| --- | ------------------------------------------------------------------------------------------------------------ | ---------- | --------------------------------------------------------------------------------------- |
| 1   | MetadataReader.scanJarFull returns inlineClasses containing kotlin/time/Duration when scanning kotlin-stdlib | ✓ VERIFIED | Test passes: MetadataReaderTest line 88-93                                              |
| 2   | Duration entry has underlyingPropertyName 'rawValue' and underlyingType className 'kotlin/Long'              | ✓ VERIFIED | Test passes: MetadataReaderTest lines 95-101                                            |
| 3   | InlineClassInfo case class exists in Model.scala with className, underlyingPropertyName, underlyingType, typeParams fields | ✓ VERIFIED | Model.scala lines 91-96                                                     |
| 4   | ScanResult has inlineClasses field with default Nil that preserves all existing call sites                   | ✓ VERIFIED | MetadataReader.scala lines 11-16; ScanResult(Nil, Nil) still compiles (71 tests pass)  |
| 5   | SkipReason has InlineClassMangledMethod case                                                                 | ✓ VERIFIED | SkipReason.scala line 21                                                                |

### Plan 02 Must-Have Truths

| #   | Truth                                                                                                                   | Status     | Evidence                                                                                                  |
| --- | ----------------------------------------------------------------------------------------------------------------------- | ---------- | --------------------------------------------------------------------------------------------------------- |
| 1   | After registerInlineClasses, BytecodeVerifier accepts extension functions with Duration receiver where JVM first param is long (J) | ✓ VERIFIED | BytecodeVerifierTest lines 47-76; test passes                                                  |
| 2   | After registerInlineClasses, TypeMapper resolves kotlin/time/Duration to dotted FQN 'kotlin.time.Duration'              | ✓ VERIFIED | TypeMapperTest lines 198-206; test passes                                                                  |
| 3   | GeneratorMain wires inline class registration between Step 1 (metadata scan) and Step 2 (bytecode verify)               | ✓ VERIFIED | GeneratorMain.scala lines 38-45: inlineClasses extracted, registered at Step 1.5 before collectStaticMethods at line 51 |
| 4   | Skip report shows Duration methods as detected (not silently absent)                                                    | ✓ VERIFIED | BytecodeVerifier accepts Duration receiver after registration — Duration methods flow through rather than being dropped |
| 5   | All 62+ existing tests still pass — no regression in existing type mapping or bytecode verification                     | ✓ VERIFIED | `sbt "plugin/test"` — Total 71, Failed 0, Errors 0, Passed 71                                            |

**Total Score:** 9/9 must-haves verified

### Required Artifacts

| Artifact                                                                     | Expected                                                    | Status     | Details                                                                                  |
| ---------------------------------------------------------------------------- | ----------------------------------------------------------- | ---------- | ---------------------------------------------------------------------------------------- |
| `plugin/src/main/scala/kotlininterop/Model.scala`                            | InlineClassInfo case class                                  | ✓ VERIFIED | Lines 91-96, contains `case class InlineClassInfo(` with all four fields                |
| `plugin/src/main/scala/kotlininterop/MetadataReader.scala`                   | Inline class scanning in scanJarFull, extended ScanResult   | ✓ VERIFIED | Lines 11-16 (ScanResult with inlineClasses field), lines 106-122 (Class branch with Attributes.isValue), lines 29/41/44 (accumulation in scanJarFull) |
| `plugin/src/main/scala/kotlininterop/SkipReason.scala`                       | InlineClassMangledMethod skip reason variant                | ✓ VERIFIED | Line 21: `case InlineClassMangledMethod(className: String, methodName: String)`          |
| `plugin/src/test/scala/kotlininterop/MetadataReaderTest.scala`               | Tests proving DET-01 detection works against real kotlin-stdlib | ✓ VERIFIED | Lines 88-110: three inline class tests, all pass                                     |
| `plugin/src/main/scala/kotlininterop/TypeMapper.scala`                       | registerInlineClasses() method and inlineClassScalaNames overlay | ✓ VERIFIED | Lines 79-83: mutable map + method; lines 133-135: checked before classNameMap       |
| `plugin/src/main/scala/kotlininterop/BytecodeVerifier.scala`                 | registerInlineClasses() method and inlineClassJvmTypes overlay  | ✓ VERIFIED | Lines 9-23: mutable map + method; line 192: inline class case in kotlinTypeToJvm    |
| `plugin/src/main/scala/kotlininterop/GeneratorMain.scala`                    | Wiring of inline class registration in pipeline between Steps 1 and 2 | ✓ VERIFIED | Lines 38-45: Step 1.5 block with TypeMapper.registerInlineClasses and BytecodeVerifier.registerInlineClasses |
| `plugin/src/test/scala/kotlininterop/TypeMapperTest.scala`                   | Test proving VER-02 — TypeMapper resolves Duration after registration | ✓ VERIFIED | Lines 198-206: test "resolves inline class type after registration" passes         |
| `plugin/src/test/scala/kotlininterop/BytecodeVerifierTest.scala`             | Test proving VER-01 — BytecodeVerifier accepts Duration receiver after registration | ✓ VERIFIED | Lines 47-76: test "verify accepts Duration receiver after registerInlineClasses" passes |

### Key Link Verification

| From                          | To                            | Via                                                              | Status     | Details                                                                           |
| ----------------------------- | ----------------------------- | ---------------------------------------------------------------- | ---------- | --------------------------------------------------------------------------------- |
| `MetadataReader.scala`        | `Model.scala`                 | InlineClassInfo construction in extractAll                       | ✓ WIRED    | Line 114: `ScanResult(Nil, Nil, Nil, List(InlineClassInfo(` — pattern confirmed  |
| `MetadataReader.scala`        | `kotlin.metadata.Attributes`  | Attributes.isValue(kmClass) gate in Class branch                 | ✓ WIRED    | Line 108: `if Attributes.isValue(kmClass) && Attributes.getVisibility(kmClass) == Visibility.PUBLIC` |
| `GeneratorMain.scala`         | `TypeMapper.scala`            | TypeMapper.registerInlineClasses(inlineClasses) call            | ✓ WIRED    | Line 43: `TypeMapper.registerInlineClasses(inlineClasses)`                       |
| `GeneratorMain.scala`         | `BytecodeVerifier.scala`      | BytecodeVerifier.registerInlineClasses(inlineClasses) call      | ✓ WIRED    | Line 44: `BytecodeVerifier.registerInlineClasses(inlineClasses)`                 |
| `BytecodeVerifier.scala`      | `Model.scala`                 | registerInlineClasses takes List[InlineClassInfo]                | ✓ WIRED    | Line 11: `def registerInlineClasses(classes: List[InlineClassInfo]): Unit`       |
| `TypeMapper.scala`            | `Model.scala`                 | registerInlineClasses takes List[InlineClassInfo]                | ✓ WIRED    | Line 81: `def registerInlineClasses(classes: List[InlineClassInfo]): Unit`       |

### Requirements Coverage

| Requirement | Source Plan | Description                                                                             | Status      | Evidence                                                                                                |
| ----------- | ----------- | --------------------------------------------------------------------------------------- | ----------- | ------------------------------------------------------------------------------------------------------- |
| DET-01      | 04-01-PLAN  | MetadataReader scans k=1 (Class) entries and detects inline classes via Attributes.isValue | ✓ SATISFIED | MetadataReader.scala lines 106-122; MetadataReaderTest 3 inline class tests pass; Duration + UInt/ULong/UByte/UShort detected |
| DET-02      | 04-01-PLAN  | Inline class registry maps Kotlin class name → underlying JVM type + property name      | ✓ SATISFIED | InlineClassInfo model has all fields; scanJarFull returns Duration with underlyingType kotlin/Long and underlyingPropertyName rawValue |
| VER-01      | 04-02-PLAN  | BytecodeVerifier accepts underlying JVM type when matching inline class receivers        | ✓ SATISFIED | BytecodeVerifier.scala line 192 inline class case in kotlinTypeToJvm; BytecodeVerifierTest passes with paramTypes List("J") |
| VER-02      | 04-02-PLAN  | TypeMapper resolves inline class types using the registry                               | ✓ SATISFIED | TypeMapper.scala lines 133-135: overlay checked first; TypeMapperTest "resolves inline class type after registration" passes |

No orphaned requirements: all four IDs (DET-01, DET-02, VER-01, VER-02) are claimed by plans in this phase and verified against the codebase. REQUIREMENTS.md traceability table marks all four as Phase 4 Complete.

### Anti-Patterns Found

No anti-patterns found. Scanned all 7 modified/created files:

- No TODO/FIXME/placeholder comments in implementation files
- No empty implementations or stub return values
- No console.log-only handlers
- `return null` patterns in MetadataReader.scala lines 113-120 are null-guards against the kotlin-metadata API returning null (not stubs)
- `ScanResult(Nil, Nil)` on error paths (lines 89, 98, 120-121) are legitimate empty-result fallbacks, not stubs

### Human Verification Required

None — all observable truths are verifiable programmatically:

- Detection against real kotlin-stdlib jar: covered by MetadataReaderTest (runs against actual jar)
- Registry wiring: covered by TypeMapperTest and BytecodeVerifierTest (construct real InlineClassInfo, test resolution)
- Pipeline placement: verified by reading GeneratorMain source (Step 1.5 block before Step 2)
- Regression: all 71 tests pass

## Summary

Phase 4 goal is fully achieved. The pipeline now:

1. **Detects** inline classes from k=1 Class entries in jars via the Attributes.isValue gate — confirmed against kotlin-stdlib finding Duration (rawValue/Long) and all 4 unsigned types
2. **Models** inline class data in InlineClassInfo with all required fields, stored in ScanResult.inlineClasses
3. **Registers** detected classes into BytecodeVerifier's inlineClassJvmTypes (kotlin/Long → "J") and TypeMapper's inlineClassScalaNames before bytecode verification runs
4. **Accepts** Duration extension functions through BytecodeVerifier where the JVM receiver is long (J) rather than rejecting them on type mismatch
5. **Resolves** inline class types via registry in TypeMapper

All 7 commits from both plans are present. All 71 tests pass with zero regression. All 4 requirement IDs satisfied.

---

_Verified: 2026-04-10T14:35:30Z_
_Verifier: Claude (gsd-verifier)_
