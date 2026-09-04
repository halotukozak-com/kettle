---
phase: 06-extension-functions-objects
verified: 2026-08-26T14:39:22Z
status: passed
score: 2/2 must-haves verified
---

# Phase 6: Extension Functions & Objects Verification Report

**Phase Goal:** Kotlin extension functions are usable from Scala 3 as first-class extension methods, matching
Arrow's primary API delivery mechanism.

**Success Criteria:**
1. A Kotlin extension function is callable from Scala 3 using dot-syntax on the receiver type, correctly tagged
   as an `Extension` in TASTY
2. Multiple generated extension methods sharing the same name, imported together in one Scala 3 file, do not
   produce spurious ambiguity errors

**Verified:** 2026-08-26T14:39:22Z
**Status:** passed
**Re-verification:** No — initial verification (no prior VERIFICATION.md existed)

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | A Kotlin extension function (top-level, object-member, class-member) is represented as a Scala 3 extension method, tagged `EXTENSION` in TASTY, and dot-callable from a real Scala 3 consumer, on BOTH matrix legs (EXT-01) | ✓ VERIFIED | `ExtensionAcceptanceTest` (8 tests, real kotlinc → Kettle plugin → real scalac), re-run live this session on both `-PscalaTestVersion=3.3.8` and `=3.8.4`: dot-syntax resolution for zero-arity and one-parameter top-level extensions, object-member extension, class-member extension (loadable TASTY), a genuine negative control (plain non-extension function proven NOT dot-callable but still callable ordinarily), and "consumer never names the ExtKt/`$package` facade" — all 8 PASSED both legs (16 executions). Supporting layers (`ExtensionGroundTruthTest` 9/9, `ExtensionReceiverIrProbeTest` 7/7, `ExtensionShapeAcceptanceTest` 5/5) also re-run live both legs, all PASSED. |
| 2 | Two Kettle-emitted extension methods sharing a name on different receiver types, imported together in one Scala 3 file, resolve without spurious ambiguity — genuinely proven where SIP-54 exists (3.8.4), with the 3.3.8 gap documented as an accepted, discoverable (not silent) permanent limitation per the RESOLVED user decision (EXT-02) | ✓ VERIFIED (scope-narrowed per RESOLVED decision) | `ExtensionAmbiguityAcceptanceTest` (4 tests), re-run live: on `-PscalaTestVersion=3.8.4`, all 4 tests PASSED — package-level (two files) and object-level (two Kotlin objects) same-named extensions import together and resolve with zero warnings/no `"Ambiguous"` diagnostic, plus a receiver-type-discrimination test proving the compiler genuinely picked the correct overload. On `-PscalaTestVersion=3.3.8`, the version-independent test (Kettle emits both same-named methods without deduplication) PASSED, and the 3 SIP-54-dependent tests report `SKIPPED` (JUnit5 `Assumptions.assumeTrue`) carrying the named, grep-findable `SIP54_SKIP_REASON` constant — confirmed present in source at `ExtensionAmbiguityAcceptanceTest.kt` lines 146/166/188/225-229, citing dotty commit `9464bf0086` and the 2026-08-26 RESOLVED STATE.md decision. This is a genuine discoverable skip, not a silent pass or silent skip. |

**Score:** 2/2 truths verified

**Note on EXT-02 scope narrowing:** This is a documented, user-approved decision (STATE.md, "RESOLVED (2026-08-26,
user decision)"), not a gap. SIP-54 (multi-source extension-method resolution) is architecturally absent below
Scala 3.4.0 (confirmed by 06-01 against dotty's own git history: commit `9464bf0086` first shipped in 3.4.0,
never backported to 3.3.x). The project's documented LTS floor (3.3.8) is unchanged; EXT-02's acceptance is
scoped to the 3.8.4 "Next" leg, with the 3.3.8 gap explicitly and discoverably documented rather than silently
skipped. Independently re-verified this session: the skip is real (JUnit5 `Assumption`, named constant,
KDoc-documented), and the 3.8.4 assertion is real (genuine ambiguity-free resolution, live-tested).

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-model/.../intermediate/KotlinDecls.kt` | `KFunctionDecl.extensionReceiver: KValueParam?`, `isExtension`, collision invariant | ✓ VERIFIED | Present exactly as claimed: `extensionReceiver: KValueParam? = null`, `isExtension` computed property, `require()` collision guard against `valueParameters`. `isOutOfScope` definition unchanged (`skippedParameterKinds.isNotEmpty()`). No TODO/FIXME/placeholder found. |
| `kettle-model/.../scala3/Scala3Tree.kt` | `Scala3DefDef.receiverParam: Scala3Param?`, `isExtension`, `hasParamClause` + collision invariants | ✓ VERIFIED | Present: `receiverParam: Scala3Param? = null`, `isExtension` computed property, two `require()` invariants (receiver implies `hasParamClause`; receiver name doesn't collide with `params`). No stub/placeholder found. |
| `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt` | Reads `ExtensionReceiver`-kind `IrValueParameter` into `KFunctionDecl.extensionReceiver`; `receiverName()` naming policy | ✓ VERIFIED, ✓ WIRED | `extractFunction` filters `function.parameters` for `IrParameterKind.ExtensionReceiver` (`singleOrNull`), constructs `KValueParam` via `receiverName()`; `skippedParameterKinds` narrowed to `Context` only. `receiverName()`/`RECEIVER_BASE_NAME`/`PLAIN_IDENTIFIER` present and match the "reuse legal identifier, else `self` + underscore-suffix until collision-free" policy exactly as documented. No stub logic. |
| `kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt` | `defDef()` emits receiver `PARAM` clause, conditional `SPLITCLAUSE`, trailing `EXTENSION` byte | ✓ VERIFIED, ✓ WIRED | `defDef()` computes `receiverClause` (from `def.receiverParam`, evaluated before the own-params clause per the intern-order comment), `splitClause` (only when receiver present AND own params non-empty), and `flags` (`TastyFormat.EXTENSION()` written iff `def.isExtension`) — flags block written LAST after `tpt(def.returnType, owner)`, matching 06-01's frozen ground truth. `receiverParam == null` path emits zero extra bytes (pure additive). |
| `kettle-mapper/.../KotlinToScala3Mapper.kt` | `mapFunction` threads `fn.extensionReceiver` → `Scala3DefDef.receiverParam`; generic-receiver + collision diagnostics; no dedup/grouping | ✓ VERIFIED, ✓ WIRED | `mapFunction` reads `fn.extensionReceiver`, rejects an unrepresentable (generic) receiver type via `Scala3TypeMapping.unrepresentableReason` with a diagnostic (not an exception), rejects a name collision via diagnostic, and constructs `receiverParam = Scala3Param(receiver.name, Scala3TypeMapping.toScala3(receiver.type))`, threaded into the returned `Scala3DefDef`. No grouping/dedup pass exists — confirmed by direct read; each extension function maps to one independent `Scala3DefDef`. |
| `kettle-tasty-emitter/.../ExtensionGroundTruthTest.kt`, `ExtensionShapeAcceptanceTest.kt` | Frozen TASTY shape ground truth (9 tests) + real-scalac shape acceptance (5 tests) | ✓ VERIFIED, ✓ PASSING | Re-run live this session on both `-PscalaTestVersion=3.3.8` and `=3.8.4`: 9/9 and 5/5 PASSED both legs (28 total executions). |
| `kettle-compiler-plugin/.../ExtensionReceiverIrProbeTest.kt` | Real Kotlin IR receiver-shape ground truth (7 tests) | ✓ VERIFIED, ✓ PASSING | Re-run live both legs (version-independent — no scalac involved): 7/7 PASSED both legs. |
| `kettle-mapper/.../ExtensionMappingTest.kt` | Mapper-level unit tests for receiver threading (9 tests) | ✓ VERIFIED, ✓ PASSING | Re-run live (version-independent, pure Kotlin unit tests): 9/9 PASSED, 0 failures/errors (confirmed via JUnit XML report, `tests="9" skipped="0" failures="0" errors="0"`). |
| `kettle-compiler-plugin/.../ExtensionAcceptanceTest.kt` | Real-pipeline EXT-01 acceptance (8 tests) | ✓ VERIFIED, ✓ PASSING | Re-run live both legs: 8/8 PASSED both legs (16 total executions). |
| `kettle-compiler-plugin/.../ExtensionAmbiguityAcceptanceTest.kt` | Real-pipeline EXT-02 acceptance (4 tests), scoped to 3.8.4 for 3 of 4 tests per RESOLVED decision | ✓ VERIFIED, ✓ PASSING | Re-run live: 4/4 PASSED on 3.8.4 (`tests="4" skipped="0" failures="0" errors="0"`); on 3.3.8, 1/4 PASSED + 3/4 documented `SKIPPED` via named `SIP54_SKIP_REASON` (`tests="4" skipped="3" failures="0" errors="0"`) — genuinely discoverable skip, not silent, matching the RESOLVED scope decision exactly. |
| `.planning/REQUIREMENTS.md` | EXT-01/EXT-02 marked `[x]` Complete only after real-pipeline evidence exists | ✓ VERIFIED | Lines 58/60 show `[x] **EXT-01**`/`[x] **EXT-02**`; traceability table (lines 136-137) shows `Complete`/`Complete`. Matches 06-06-SUMMARY.md's recorded diff. |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `IrParameterKind.ExtensionReceiver` (real Kotlin IR) | `KFunctionDecl.extensionReceiver` | `IrModuleExtractor.extractFunction` → `receiverName()` | ✓ WIRED | Direct read of `function.parameters.singleOrNull { it.kind == IrParameterKind.ExtensionReceiver }`, confirmed live against real kotlinc via `ExtensionReceiverIrProbeTest`/`IrModuleExtractorTest` (both PASSED). |
| `KFunctionDecl.extensionReceiver` | `Scala3DefDef.receiverParam` | `KotlinToScala3Mapper.mapFunction` | ✓ WIRED | Direct source read confirms threading with generic-receiver and collision guards; `ExtensionMappingTest`'s EXT-02 same-name/different-receiver case (no dedup) and receiver-threading-in-all-3-routings cases both PASSED. |
| `Scala3DefDef.receiverParam` (+ `isExtension`) | Pickled `PARAM`/`SPLITCLAUSE`/`EXTENSION` TASTY bytes | `Scala3TreePickler.defDef()` | ✓ WIRED | `defDef()` branches directly on `def.receiverParam`/`def.isExtension`; live-tested by `ExtensionGroundTruthTest`/`ExtensionShapeAcceptanceTest`, both re-run this session, PASSED both legs. Zero-diff guarantee for non-extension defs confirmed by `GOLDEN_BOX_ASTS`/`SOLO_PRE_ENUM_ASTS` staying byte-identical (per 06-03-SUMMARY, and confirmed no regression by the full downstream gate below). |
| Real Kotlin extension source (top-level/object-member/class-member) | Real scalac dot-syntax resolution | Full pipeline: `IrModuleExtractor` → `KotlinToScala3Mapper` → `Scala3TreePickler` → `.tasty` → real `scalac -Werror` | ✓ WIRED | `ExtensionAcceptanceTest` (8 tests) exercises this exact end-to-end path with genuine Kotlin source — re-run live, PASSED both matrix legs, including the load-bearing negative control (untagged plain function genuinely NOT dot-callable). |
| Two same-named `Scala3DefDef`s on different receivers | Ambiguity-free import together | Full pipeline + real scalac SIP-54 resolution | ✓ WIRED (3.8.4) / ✓ DOCUMENTED SKIP (3.3.8) | `ExtensionAmbiguityAcceptanceTest` re-run live: genuine ambiguity-free resolution proven on 3.8.4 (4/4 PASSED, zero `"Ambiguous"` diagnostics, receiver-type discrimination proven); on 3.3.8 the 3 SIP-54-dependent assertions report a named, documented `SKIPPED` (not silently passed, not silently omitted) while the version-independent "Kettle emits both without dedup" assertion PASSED on both legs. |

### Requirements Coverage

| Requirement | Source Plans | Description | Status | Evidence |
|-------------|--------------|--------------|--------|----------|
| EXT-01 | 06-01, 06-02, 06-03, 06-04, 06-05, 06-06 | Generated TASTY represents Kotlin extension functions as Scala 3 extension methods with correct `Extension` tagging so dot-syntax resolves | ✓ SATISFIED | REQUIREMENTS.md line 58 shows `[x] EXT-01`. Full chain proven: ground-truth TASTY/IR shapes (06-01) → model fields (06-02) → pickler (06-03) → extractor (06-04) → mapper (06-05) → real-pipeline acceptance (06-06, `ExtensionAcceptanceTest`, re-run live, PASSED both legs unconditionally — EXT-01 has no SIP-54 dependency). |
| EXT-02 | 06-01, 06-03, 06-05, 06-06 | Multiple generated extension methods sharing a name can be imported together in one Scala 3 file without spurious ambiguity errors | ✓ SATISFIED (scope-narrowed per RESOLVED decision) | REQUIREMENTS.md line 60 shows `[x] EXT-02`. Genuinely proven on the 3.8.4 "Next" leg (where SIP-54, the underlying Scala 3 language mechanism, exists) via `ExtensionAmbiguityAcceptanceTest`, re-run live, 4/4 PASSED. The 3.3.8 LTS-floor leg is an accepted, permanent, explicitly-documented limitation per the user-approved STATE.md RESOLVED decision (2026-08-26) — not a bug, not a silent skip: `SIP54_SKIP_REASON` is a named, grep-findable constant asserted via JUnit5 `Assumptions.assumeTrue`, independently confirmed present and functioning this session. |

No orphaned requirements: REQUIREMENTS.md's "Extension Functions & Objects" section declares exactly
EXT-01/EXT-02, and every plan's `requirements:` frontmatter across 06-01 through 06-06 collectively covers
both, with 06-06 as the sole plan permitted to (and which did) flip them to `[x]`.

The "& Objects" phase-title suffix is confirmed genuinely vestigial, not silently unaddressed scope:
ROADMAP.md line 184 explicitly states "the '& Objects' suffix is vestigial — no requirement ID maps to objects
for Phase 6; TYPE-05 (Phase 3) already covers Kotlin objects/companion objects and is Complete" — and
REQUIREMENTS.md confirms TYPE-05 is `[x] Complete` under Phase 3. No plan in 06-01..06-06 budgets any
object-specific work, and none was found during source verification.

### Anti-Patterns Found

None. `grep -n -E "TODO|FIXME|XXX|HACK|PLACEHOLDER"` across all Phase 6 production and test files
(`KotlinDecls.kt`, `Scala3Tree.kt`, `IrModuleExtractor.kt`, `Scala3TreePickler.kt`, `KotlinToScala3Mapper.kt`,
`ExtensionGroundTruthTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `ExtensionShapeAcceptanceTest.kt`,
`ExtensionMappingTest.kt`, `ExtensionAcceptanceTest.kt`, `ExtensionAmbiguityAcceptanceTest.kt`) returned zero
matches. No empty-return stubs, no console-log-only handlers. The one intentional "skip" in the phase
(`ExtensionAmbiguityAcceptanceTest`'s 3.3.8-leg `assumeTrue`) is a legitimate, project-endorsed JUnit5 idiom
for a documented, user-approved scope boundary — not an anti-pattern; it is grep-findable via its own named
constant and cited by KDoc, git commit, and STATE.md, satisfying the "never silent" bar this verification was
asked to hold it to.

### Human Verification Required

None. Every observable truth is proven by real kotlinc + real Kettle plugin + real scalac (`-Werror`) on both
supported Scala matrix legs where applicable, re-executed live during this verification session (not read
passively from SUMMARYs).

### Gaps Summary

No gaps found. Both observable truths hold. All 19 named commits from the phase
(`0daec6c`, `e0aeb36`, `8bf183b`, `fd4aebb`, `22d3b1f`, `cfb112d`, `ca2aad6`, `50b0f08`, `5019359`, `cd15501`,
`d45aa4f`, `c672ae5`, `a39a239`, `9c230ba`, `f44e1bc`, `f210380`, `8cad88f`, `f674b1d`, `42f544f`) exist in
`git log`, confirmed individually this session. All Phase 6-specific test suites were independently re-run
live: `ExtensionGroundTruthTest` (9/9), `ExtensionReceiverIrProbeTest` (7/7), `ExtensionShapeAcceptanceTest`
(5/5), `ExtensionMappingTest` (9/9), `ExtensionAcceptanceTest` (8/8) — all PASSED on both matrix legs
(3.3.8 and 3.8.4) — and `ExtensionAmbiguityAcceptanceTest` (4/4 PASSED on 3.8.4; 1/4 PASSED + 3/4 documented
SKIPPED on 3.3.8, exactly matching the RESOLVED scope decision). A full regression check
(`:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test`, 594 total
tests across all four modules) shows zero failures and zero errors, confirming Phase 3/4/5's data-class, enum,
and sealed-hierarchy acceptance suites (which reuse the same `pickleClass`/`defDef` trailing-flags idiom
extension functions now also use) did not regress. `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md` are
already consistent with this result (EXT-01/EXT-02 `[x]` Complete, Phase 6 marked complete). The
"Extension Functions & Objects" title's "& Objects" suffix is confirmed genuinely vestigial, per ROADMAP.md's
own explicit scope note and REQUIREMENTS.md's TYPE-05 (Phase 3) already covering it — not silently unaddressed
scope.

Phase 6 is verified **passed**. No further bookkeeping changes are needed.

---

*Verified: 2026-08-26T14:39:22Z*
*Verifier: Claude (gsd-verifier)*
