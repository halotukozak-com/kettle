---
phase: 31-null-aware-with-args-extensions
verified: 2026-04-28T00:00:00Z
status: passed
score: 7/7 must-haves verified
re_verification: false
---

# Phase 31: Null-Aware With-Args Extensions Verification Report

**Phase Goal:** 6 NullableReceiver-with-args cases (4 UArray contentEquals mangled + 2 CharSequence contentEquals overloads) generate as `extension (self: T | Null)` blocks accepting parameters.
**Verified:** 2026-04-28
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | 4 UArray relay files contain `extension (self: _root_.kotlin.UXxxArray | Null)` blocks with correct mangled JVM names | VERIFIED | `kotlin_interop_uByteArrayOps_relay.scala` line 16: `extension (self: _root_.kotlin.UByteArray | Null)` with `contentEquals-kV0jMPg`; same pattern in uInt/uLong/uShort relay files |
| 2 | Each UArray null-aware block implements 3-branch null pre-check + Boolean unbox | VERIFIED | Lines 17-22 of uByteArray relay: `if self == null && other == null then true`, `else if self == null \|\| other == null then false`, `.asInstanceOf[java.lang.Boolean].booleanValue()` |
| 3 | `kotlin_text_extensions.scala` contains `extension (self: CharSequence | Null)` block with 2 contentEquals overloads | VERIFIED | Lines 347-356: `extension (self: CharSequence | Null)` block with `contentEquals(other: CharSequence | Null)` and `contentEquals(other: CharSequence | Null, ignoreCase: java.lang.Boolean | Null)` — per SUMMARY deviation note, actual stdlib 2.1.20 cases are CharSequence + CharSequence+ignoreCase (not StringBuffer, which has non-nullable receiver) |
| 4 | Both CharSequence contentEquals bodies pre-check null and delegate to `StringsKt__StringsJVMKt` | VERIFIED | Lines 348-355: 3-branch guard then `kotlin.text.StringsKt__StringsJVMKt.contentEquals(self, other)` |
| 5 | NullableReceiver-with-args filter removed from CodeGenerator; partition widened to `fn.receiverType.isNullable` | VERIFIED | CodeGenerator.scala line 189-194: Phase 31 NULLARG-06 comment where filter was; line 311: `fn.receiverType.isNullable` (no `&& fn.parameters.isEmpty`) |
| 6 | `SkipReason.NullableReceiver.isAvoidable` returns false; thresholds tightened to 22 / == 0 | VERIFIED | SkipReason.scala line 73: `case _: NullableReceiver => false`; SkipReductionTest line 112: `PostPhaseAvoidableThreshold: Int = 22`; SKIP-08e line 157: `assertEquals(nullableReceiver.size, 0, ...)`; GATE-01a line 92: `avoidable.size <= 22`; GATE-01b lines 151-153: `assertEquals(nullableReceiver.size, 0, ...)` |
| 7 | Phase 29/30 regressions absent: UArray apply/update relay blocks coexist; ArrayContentEqualsSyntax present | VERIFIED | uByteArray relay lines 9-15: non-null `extension (self: _root_.kotlin.UByteArray)` apply/update block intact; `runtime/src/main/scala/kotlin/collections/ArrayContentEqualsSyntax.scala` exists with 28 lines |

**Score:** 7/7 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `plugin/src/main/scala/kotlininterop/WrapperGenerator.scala` | ceqJvmNames table + hasCeq guard + null-aware extension block emission | VERIFIED | Lines 419-424: ceqJvmNames Map with all 4 mangled names; line 439-440: hasCeq guard; lines 482-495: nullableBlock emission with null-pre-check |
| `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` | Filter block removed; partition widened to `fn.receiverType.isNullable`; buildNullGuardedDefSyntax helper | VERIFIED | Line 189-194: filter replaced with comment; line 311: partition uses only `isNullable`; line 532: `buildNullGuardedDefSyntax` helper present |
| `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` | NullAwareUArrayContentEqualsTest class with >= 8 unit + 1 pipeline regression test | VERIFIED | Class at line 710; 11 named tests (T1-T7, T9-T12) + 4 parametrised T8 variants = 15 total |
| `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` | NullableWithArgsEmissionTest class with >= 6 tests asserting CharSequence emission | VERIFIED | Class at line 1367; 8 tests (NULLARG-05a through NULLARG-06, Phase 30 invariant, filter removal) |
| `plugin/src/test/scala/kotlininterop/SkipReductionTest.scala` | PostPhaseAvoidableThreshold = 22; SKIP-08e == 0 | VERIFIED | Line 112: `PostPhaseAvoidableThreshold: Int = 22`; lines 154-164: assertEquals(nullableReceiver.size, 0, ...) |
| `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala` | GATE-01a <= 22; GATE-01b NullableReceiver == 0 | VERIFIED | Line 92: `avoidable.size <= 22`; lines 151-153: assertEquals(nullableReceiver.size, 0, ...) |
| `plugin/src/main/scala/kotlininterop/SkipReason.scala` | NullableReceiver.isAvoidable = false with Phase 31 rationale | VERIFIED | Lines 67-73: Phase 31 close-out comment + `case _: NullableReceiver => false` |
| `runtime/src/test/scala/kotlin/collections/UArrayContentEqualsTest.scala` | >= 16 munit tests for 4 UArray null contracts | VERIFIED | 25 tests present (142 lines) |
| `runtime/src/test/scala/kotlin/text/CharSequenceContentEqualsTest.scala` | >= 8 munit tests for CharSequence + StringBuffer null contracts | VERIFIED | 12 tests present (97 lines); uses reflection to invoke JVM statics directly (runtime module has no access to example/src_managed relay objects) |

### Key Link Verification

| From | To | Via | Status | Details |
|------|----|-----|--------|---------|
| WrapperGenerator.generateOpaqueOperatorRelays | `_root_.kotlin.UByteArray | Null` receiver in relay file | ceqJvmNames table + hasCeq guard + nullableBlock emission | VERIFIED | Generated file line 16 confirms `extension (self: _root_.kotlin.UByteArray | Null)` |
| WrapperGenerator (UInt/ULong/UShort) | Remaining 3 relay files | Same ceqJvmNames path | VERIFIED | All 3 files contain correct mangled names: KJPZfPQ, lec5QzE, FGO6Aew |
| CodeGenerator renderPackageFile | `buildNullGuardedDefSyntax` for nullable+with-args fns | nullableBlocks split at line 365: `withArgsFns.map(fn => buildNullGuardedDefSyntax(fn))` | VERIFIED | Lines 357-377: withArgsFns routed to string-template path; combined into `extension (self: T | Null) { ... }` block |
| Generated kotlin_text_extensions.scala contentEquals body | `kotlin.text.StringsKt__StringsJVMKt.contentEquals` JVM static | Post-null-check delegate call | VERIFIED | Line 351: `else kotlin.text.StringsKt__StringsJVMKt.contentEquals(self, other)` |
| SkipReductionTest SKIP-08e | Phase 31-01 + 31-02 emission | assertEquals(nullableReceiver.size, 0) asserts 6 cases no longer avoidable | VERIFIED | Lines 154-164 confirmed |
| MilestoneGateTest GATE-01a | SkipReductionTest PostPhaseAvoidableThreshold | Synced at 22 | VERIFIED | Both reference 22 with Phase 31 rationale |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| NULLARG-01 | 31-01 | UIntArray contentEquals null-aware extension | SATISFIED | Generated relay `contentEquals-KJPZfPQ` in uIntArrayOps relay |
| NULLARG-02 | 31-01 | ULongArray contentEquals null-aware extension | SATISFIED | Generated relay `contentEquals-lec5QzE` in uLongArrayOps relay |
| NULLARG-03 | 31-01 | UByteArray contentEquals null-aware extension | SATISFIED | Generated relay `contentEquals-kV0jMPg` in uByteArrayOps relay |
| NULLARG-04 | 31-01 | UShortArray contentEquals null-aware extension | SATISFIED | Generated relay `contentEquals-FGO6Aew` in uShortArrayOps relay |
| NULLARG-05 | 31-02 | CharSequence contentEquals overloads emit via StringsKt statics | SATISFIED | kotlin_text_extensions.scala lines 347-356; actual overloads: CharSequence + CharSequence+ignoreCase (deviation from plan: StringBuffer overload has non-nullable receiver, emits via non-nullable path) |
| NULLARG-06 | 31-02 + 31-03 | NullableReceiver-with-args filter removed; gate flip | SATISFIED | CodeGenerator filter comment at line 189; partition widened line 311; NullableReceiver.isAvoidable=false; SKIP-08e == 0; GATE-01a <= 22; GATE-01b == 0 |
| All 6 in REQUIREMENTS.md | — | All marked [x] complete | SATISFIED | `grep -c "\[x\].*NULLARG"` returns 6 |

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| No blockers or warnings found | — | — | — | — |

All key source files were scanned:
- No TODO/FIXME/placeholder comments in modified files
- No stub implementations (`return null`, `return {}`, etc.)
- No semicolons in Scala source (project rule honoured)
- `buildNullGuardedDefSyntax` uses string-template (not scalameta) — this is the documented pattern for 3-branch if/else emission, not a stub

### Human Verification Required

None. All critical paths are verifiable programmatically via generated file content inspection and test assertion code review.

### Deviation Notes (NULLARG-05)

The plan specified `contentEquals(CharSequence)` + `contentEquals(StringBuffer)` as the 2 NullableReceiver cases. Actual stdlib 2.1.20 cases are `contentEquals(CharSequence)` + `contentEquals(CharSequence, ignoreCase: Boolean)`. The StringBuffer overload has a non-nullable `CharSequence` receiver and was correctly emitted via the non-nullable extension path (not the nullable path). This deviation was detected during Plan 31-02 execution, auto-fixed, and documented in the 31-02-SUMMARY.md. The generated `kotlin_text_extensions.scala` confirms the correct 2 nullable-receiver overloads.

The runtime `CharSequenceContentEqualsTest` tests the JVM static dispatch logic directly via reflection (both `contentEquals(CharSequence, CharSequence)` and `contentEquals(CharSequence, StringBuffer)` JVM statics) because the `runtime/` module has no access to `example/src_managed` generated relay objects. This is consistent with the UArrayContentEqualsTest approach established in Plan 31-01.

### Gaps Summary

None. All must-haves are verified.

---

_Verified: 2026-04-28_
_Verifier: Claude (gsd-verifier)_
