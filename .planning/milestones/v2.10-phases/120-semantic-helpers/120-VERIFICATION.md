---
phase: 120-semantic-helpers
verified: 2026-11-05T00:00:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 120: Semantic Helpers Verification Report

**Phase Goal:** Raw structural type-shape checks and ASM access-flag bit-tests are replaced with named semantic extension predicates, with zero behavior change outside one explicitly-disclosed, narrow gap closure.
**Verified:** 2026-11-05
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `Scala3TypeRef.isScalaArray` exists exactly once, correctly defined, and replaces all 3 raw structural checks with zero duplicates remaining | ✓ VERIFIED | Read `Scala3Tree.kt:82` directly: `val isScalaArray: Boolean get() = packageName == scalaPkg && simpleName == Name("Array")`, declared once as a computed member property next to `isApplied`. Independently re-ran `grep -rn "isScalaArray" kettle-*/src/main`: exactly 4 hits — 1 declaration (`Scala3Tree.kt:82`) and 3 usages (`JvmErasure.kt:103`, `Scala3TreePickler.kt:552`, `FunctionMapping.kt:297`). A repo-wide `grep -rn 'simpleName == Name("Array")' kettle-*/src/main` returns exactly 1 hit — the declaration line itself (an unavoidable literal-substring overlap, since the declaration's own body contains that literal) — and 0 hits anywhere else. |
| 2 | `JvmErasure.kt`'s guard reads `ref.isApplied && ref.isScalaArray` and this actually changes behavior for a non-`scala`-package `Array`-named type | ✓ VERIFIED | Read `JvmErasure.kt:103` directly: `ref.isApplied && ref.isScalaArray ->`. Traced the logic by hand: for `Scala3TypeRef(Name("com.example"), Name("Array"), typeArguments=[INT])`, the old guard (`ref.isApplied && ref.simpleName == Name("Array")`) would match (true && true) and wrongly emit the array-descriptor branch (`[I`). With `isScalaArray` requiring `packageName == scalaPkg`, this type now fails the array branch, falls through to the plain `ref.isApplied ->` branch, which strips type arguments and recurses, landing in the final `else` branch where `packageName != null` produces `Lcom/example/Array;` — the correct, now-fixed descriptor. This is independently confirmed, not just asserted: a fresh `./gradlew :kettle-model:test --rerun` shows `JvmErasureTest`'s new test (`a type named Array outside package scala erases to its own class descriptor`) passing, asserting exactly this input/output pair. |
| 3 | All 5 named ASM predicates exist in `AsmAccessFlags.kt`, each `internal`, each called from its correct original call site, with zero raw ACC_/bit-test patterns remaining outside that one file | ✓ VERIFIED | Read `AsmAccessFlags.kt` in full: 5 declarations, all `internal` — `MethodNode.isStatic`, `MethodNode.isInstanceVisible`, `InnerClassNode.isStatic`, `ClassNode.isInterfaceFlag`, `ClassNode.isAnnotationClass`. Independently re-ran `grep -rn "Opcodes.ACC_\|access and" kettle-metadata-frontend/src/main`: 0 hits outside `AsmAccessFlags.kt`, exactly 5 hits inside it (one per declaration). Independently grepped each of the 5 touched call-site files and confirmed each predicate used at its claimed site: `MetadataClassExtractor.kt` uses `.isStatic` 3x (lines 516, 526, 527), `AsmClassFacts.kt` uses `entry.isStatic` (line 33, on an `InnerClassNode`), `ClasspathIndex.kt` uses `.isInterfaceFlag` (line 46), `MetadataTypeMapperImpl.kt` uses `.isAnnotationClass` (line 345), `InheritedPropertyNames.kt` uses `.isInstanceVisible` (line 136) — 7 total call sites across the 5 files, matching the premise-corrected count (4 HELPER-02 predicates for 6 sites + 1 HELPER-03 compound predicate for 1 site). |
| 4 | A fresh, independently-run test suite is green for all 4 touched modules, with `kettle-model` showing exactly +1 test and the other 3 byte-identical to their pre-120 baselines | ✓ VERIFIED | Independently ran all 4 fresh (`--rerun`, no cached results): `:kettle-model:test` → `BUILD SUCCESSFUL`, aggregated JUnit XML `138/0/0/0` (137+1, matching 120-01's recorded `BASE_MODEL`=137 exactly). `:kettle-mapper:test` → `BUILD SUCCESSFUL`, `440/0/0/0` (byte-identical to 119-06's recorded baseline of 440). `:kettle-tasty-emitter:test` → `BUILD SUCCESSFUL in 1m 39s`, `731/0/0/0` (byte-identical to 119-06's recorded post-Phase-119 head of 731). `:kettle-metadata-frontend:test` → `BUILD SUCCESSFUL`, `152/0/0/0` (byte-identical to 119-06's recorded post-Phase-119 head of 152). |
| 5 | Diff scope is confined to exactly the claimed 10 production files + 1 test file; HELPER-01/02/03 are each correctly ticked and traced | ✓ VERIFIED | `git diff --name-status f29822ab..51fbd447 -- '*/src/main/*'` prints exactly the 10 claimed files (`A` AsmAccessFlags.kt, `M` the other 9). `git diff --name-status f29822ab..51fbd447 -- '*/src/test/*'` prints exactly `M JvmErasureTest.kt`. `git diff --name-only f29822ab..51fbd447 -- kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm` is empty (zero touches; `AsmCode.kt` independently confirmed to live in this excluded directory, untouched). Full repo-wide `git diff --name-only f29822ab..51fbd447` lists exactly those 11 code files plus the 3 `120-0[1-3]-SUMMARY.md` docs — nothing else (120-04's own SUMMARY/VALIDATION/REQUIREMENTS commit lands after `51fbd447`, as expected per the task's stated PHASE_HEAD). `.planning/REQUIREMENTS.md` lines 69/73/76 read `- [x] **HELPER-01/02/03**` and lines 147-149 read `\| HELPER-0N \| Phase 120 \| Complete \|` for all three; no other requirement ID incidentally flipped. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` | `isScalaArray` member predicate added | ✓ VERIFIED | Line 82, computed member property, correct definition, `scalaPkg` stays `private` in the companion. |
| `kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt` | Array-branch guard uses `isScalaArray`, closing the mis-erasure gap | ✓ VERIFIED | Line 103, `ref.isApplied && ref.isScalaArray ->`; logic hand-traced to confirm the behavior change for a non-`scala` `Array`-named type. |
| `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` | Repeated-param `require` uses `isScalaArray`, zero behavior change | ✓ VERIFIED | Line 552, `require(!param.isVararg \|\| (param.type.isScalaArray && param.type.typeArguments.size == 1))`; the original check already tested package+name, so this is verbatim-equivalent. |
| `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` | Vararg primitive-element refusal uses `isScalaArray` | ✓ VERIFIED | Line 297, `mapped.isScalaArray`; the inner element-type check is untouched, confirmed by direct read. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt` | New file, 5 named `internal` ASM access-flag predicates | ✓ VERIFIED | All 5 present, all `internal`, confirmed via direct read. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` | Uses `.isStatic` at 3 original sites, `Opcodes` import removed | ✓ VERIFIED | Lines 516, 526, 527 all use `.isStatic`; no `Opcodes.ACC_` or `access and` remain in the file. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt` | Uses `InnerClassNode.isStatic` | ✓ VERIFIED | Line 33, `entry.isStatic` passed to `Nesting(...)`. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClasspathIndex.kt` | Uses `ClassNode.isInterfaceFlag` | ✓ VERIFIED | Line 46, `classFile.node.isInterfaceFlag`. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapperImpl.kt` | Uses `ClassNode.isAnnotationClass` | ✓ VERIFIED | Line 345, `!resolved.classFile.node.isAnnotationClass`. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt` | Uses `MethodNode.isInstanceVisible` | ✓ VERIFIED | Line 136, `it.isInstanceVisible`. |
| `kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt` | 1 new test method, pure addition (absent at PHASE_BASE) | ✓ VERIFIED | `git show f29822ab:...JvmErasureTest.kt \| grep ...` returns nothing for the new test name; the current file contains it at line 54. The diff is a KDoc update (comment-only change to the class doc) plus a pure test-method addition — the pre-existing 3 `@Test` methods' bodies are byte-identical before/after. |
| `.planning/phases/120-semantic-helpers/120-04-SUMMARY.md` | PHASE_BASE/PHASE_HEAD SHAs, 7-module before/after table, scope guards, pure-addition proof | ✓ VERIFIED | Present with both SHAs (`f29822ab`/`51fbd447`), full 7-module table, all guards; all claims independently re-derived above and matched. |
| `.planning/phases/120-semantic-helpers/120-VALIDATION.md` | `status: complete`, 4 green task rows, `## Scope Decision Outcome` section | ✓ VERIFIED | Confirmed present with the expected structure (not re-quoted here; content matches 120-04-SUMMARY's claims). |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `JvmErasure.descriptorOf` array branch | `Scala3TypeRef.isScalaArray` | `ref.isApplied && ref.isScalaArray ->` | ✓ WIRED | Confirmed at line 103; hand-traced to prove the real behavior change for a non-`scala` `Array`-named applied type. |
| `Scala3TreePickler.defDef`'s repeated-param `require` | `Scala3TypeRef.isScalaArray` | `param.type.isScalaArray && param.type.typeArguments.size == 1` | ✓ WIRED | Confirmed at line 552; behavior-neutral per the original check already testing package+name. |
| `FunctionMapping`'s vararg primitive refusal | `Scala3TypeRef.isScalaArray` | `mapped.isScalaArray` | ✓ WIRED | Confirmed at line 297; reachability argument (vararg arrays only ever come from `Scala3TypeRef.array`, hard-coded to package `scala`) independently plausible and confirmed by the empty `kettle-mapper` case-list diff in 120-04's gate. |
| `MetadataClassExtractor`/`AsmClassFacts`/`ClasspathIndex`/`MetadataTypeMapperImpl`/`InheritedPropertyNames` | `AsmAccessFlags.kt`'s 5 predicates | named extension-property calls, 7 total sites | ✓ WIRED | All 5 call sites confirmed present and correctly typed (receiver type matches: `MethodNode`/`InnerClassNode`/`ClassNode`), with zero raw `Opcodes.ACC_`/`access and` patterns left in any of the 5 files. |
| HELPER-01/02/03 (REQUIREMENTS.md) | Phase 120 | traceability rows | ✓ WIRED | All 3 checkboxes `[x]` and all 3 traceability rows `\| HELPER-0N \| Phase 120 \| Complete \|` present; no other requirement row incidentally flipped. |
| ROADMAP.md Phase 120 SC2/SC3 | 120-04-SUMMARY.md / ROADMAP closing note | premise-correction text | ✓ WIRED | ROADMAP.md's Phase 120 section carries the exact premise-correction text (SC2: one new RED-first test, not an existing test depending on the looser check; SC3: 4 HELPER-02 predicates not 3, 5 total for 7 sites), matching the independently re-verified repo state exactly. |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|-------------|-------------|-------------|--------|----------|
| HELPER-01 | 120-01, 120-02, 120-04 | `Scala3TypeRef.isScalaArray` replaces 3 raw structural checks, closing a disclosed `JvmErasure.kt` mis-erasure gap | ✓ SATISFIED | `isScalaArray` verified present and correctly defined; all 3 call sites wired; the one real behavior change hand-traced and confirmed by a fresh, independently-run `kettle-model` test (138/0/0/0, +1 pure-addition pin); REQUIREMENTS.md marked complete and traced to Phase 120. |
| HELPER-02 | 120-03, 120-04 | Named ASM access-flag extension predicates replace raw bit-tests in `kettle-metadata-frontend` | ✓ SATISFIED | 4 predicates (`MethodNode.isStatic`, `InnerClassNode.isStatic`, `ClassNode.isInterfaceFlag`, `ClassNode.isAnnotationClass`) verified present, `internal`, and wired at all 6 original sites; fresh `kettle-metadata-frontend` test run green (152/0/0/0, byte-identical); REQUIREMENTS.md marked complete and traced to Phase 120. |
| HELPER-03 | 120-03, 120-04 | A named compound access-flag predicate replaces `InheritedPropertyNames.kt`'s raw bit-mask test | ✓ SATISFIED | `MethodNode.isInstanceVisible` verified present, `internal`, and wired at its one original site; REQUIREMENTS.md marked complete and traced to Phase 120. |

No orphaned requirements found: HELPER-01/02/03 are the only requirement IDs declared across the phase's 4 plans' frontmatter and the only ones mapped to Phase 120 in REQUIREMENTS.md's traceability table.

### Anti-Patterns Found

| File | Line | Pattern | Severity | Impact |
|------|------|---------|----------|--------|
| — | — | None found | — | `grep -nE "TODO\|FIXME\|XXX\|HACK\|PLACEHOLDER"` against all 11 touched files (10 production, 1 test) returned no matches. A separate scan for phase/plan/requirement-ID comment slop (`Phase 120`, `120-0[1-4]`, `HELPER-0[123]`) inside those same source/test files also returned no matches, consistent with the project's code-style preference against such citations in comments. |

### Human Verification Required

None. Every claim in this phase is mechanically verifiable: predicate/helper declaration and call-site counts are grep-verifiable, the one disclosed behavior change is directly traceable by reading `descriptorOf`'s branch logic and is pinned by a deterministic unit test, test-suite equivalence is proven by 4 freshly, independently-run (`--rerun`) test suites with exact count matches against recorded baselines, diff scope is git-verifiable, and requirement bookkeeping is grep/git-verifiable.

### Gaps Summary

No gaps found. Independent re-derivation confirms:
- `Scala3TypeRef.isScalaArray` exists exactly once, correctly defined as `packageName == scalaPkg && simpleName == Name("Array")`, and is used at exactly the 3 original call sites (`JvmErasure.kt`, `Scala3TreePickler.kt`, `FunctionMapping.kt`) with zero other raw structural duplicates remaining outside the declaration itself.
- `JvmErasure.kt`'s guard now reads `ref.isApplied && ref.isScalaArray`, and hand-tracing the branch logic confirms this genuinely changes behavior for a non-`scala`-package `Array`-named type (`com.example.Array[Int]` now correctly erases to `Lcom/example/Array;` instead of the wrong `[I`), independently confirmed by a fresh, green `JvmErasureTest` run.
- All 5 named ASM predicates exist in `AsmAccessFlags.kt`, each declared `internal`, and are each called at least once from the correct original call site across the 5 touched `kettle-metadata-frontend` files; a repo-wide grep for `Opcodes.ACC_`/`access and` in that module now shows hits only inside `AsmAccessFlags.kt` itself.
- A fresh, independently-run test suite is green across all 4 directly-involved modules, with `kettle-model` showing exactly +1 test (138 total, 0 failures) versus its pre-120-01 baseline of 137, and `kettle-mapper` (440), `kettle-tasty-emitter` (731), and `kettle-metadata-frontend` (152) all byte-identical to their pre-phase baselines.
- `git diff --name-status f29822ab..51fbd447` confirms the production-scope diff is confined to exactly the 10 declared files (1 added, 9 modified) and the test-scope diff to exactly the 1 declared test file; the ASM/classfile directory guard shows zero touches, with `AsmCode.kt` independently confirmed to live in that excluded directory, untouched.
- HELPER-01/02/03 are all ticked `[x]` and traced to Phase 120 in REQUIREMENTS.md, with no other requirement incidentally flipped; ROADMAP.md's SC2/SC3 carry the correct premise-correction text matching the independently re-verified repo state.
- The "one named exception" framing is confirmed correct by direct `git show` comparison: the new `JvmErasureTest` method is entirely absent at PHASE_BASE and present only at PHASE_HEAD — a pure addition, not an existing test flipping status. The surrounding diff is a KDoc-only change to the class comment plus the one new `@Test` method; the 3 pre-existing test bodies are untouched.
- No anti-pattern comments (TODO/FIXME/stub markers or phase/requirement-ID citations) were introduced in any of the 11 touched source/test files.

---

*Verified: 2026-11-05*
*Verifier: Claude (gsd-verifier)*
