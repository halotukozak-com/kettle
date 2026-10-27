---
phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure
plan: 03
subsystem: derivation
tags: [kotlin-metadata, interface-delegation, member-extraction, primitive-boxing, kettle-metadata-frontend]

# Dependency graph
requires:
  - phase: 96-01
    provides: "RED-first bare SC4 acceptance fixture, MetadataMemberExtractionTest D1-D7 unit contracts, FidelityReachDifferentialTest IR-parity assertion"
  - phase: 96-02
    provides: "RED-first JsonObject/JsonArray value assertions and FidelityReachProofTest's tightened delegationMemberDiag.isEmpty() check"
provides:
  - "MetadataMemberExtractor extracts MemberKind.DELEGATION functions and properties as ordinary declared members instead of skipping them"
  - "A delegated property carries isOverride = true, so the mapper aliases it to its real JVM getter name"
  - "A shared PRIMITIVE_BOX_DESCRIPTORS table (MetadataClassExtractor.kt) and a returnsOwnBox(type, descriptor) helper that flags overridesPrimitiveGenericSupertypeMember on a DELEGATION member's return/type only when the real compiled descriptor is that member's OWN primitive box"
  - "ListIterator/MutableListIterator recognized as Kotlin built-in classifiers/interfaces in MetadataTypeMapper, so a List/MutableList delegation over a classfile-less built-in adds no spurious unresolved-classifier diagnostic"
affects: ["96-04"]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "DELEGATION-scoped descriptor-based boxing: the own-box flag is derived from the member's REAL compiled descriptor (fn.erasedDescriptor() / property.getterSignature?.descriptor), never from a declared signature read off a resolved supertype -- this is what lets it work for classfile-less built-ins (List, Function1) where no interface signature can be read at all."

key-files:
  created: []
  modified:
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt

key-decisions:
  - "IntCellDeleg (a delegated `var value: T` bound to Int) stays a named, disclosed residual, not fixed: a real kotlinc compile of the fixture (javap -p -c) confirms the delegated getter's own specialized form is boxed (`Integer getValue()`), but the delegated setter's own specialized form is deliberately UNBOXED (`void setValue(int)`) -- kotlinc never boxes a primitive setter parameter. KPropertyDecl has one `type` field shared by both getter and setter mapping, so the same box flag necessarily reaches both; splitting getter-box from setter-unbox needs a new kettle-model field, which is out of this plan's declared scope (kettle-metadata-frontend only, per the plan's own scope guard)."
  - "The box rule stays scoped to MemberKind.DELEGATION only, not generalized to DECLARATION members (research Open Question 1, unmeasured) -- D6's negative control pins this."
  - "Own-box match only (descriptor's return must equal the DECLARED Kotlin classifier's own box), never a looser any-box match -- D5's negative control (declared kotlin/Int, real descriptor boxes Long) pins this precision."

requirements-completed: []

# Metrics
duration: 25min
completed: 2026-10-22
---

# Phase 96 Plan 03: Metadata-Path Interface-Delegation Member Exposure Fix Summary

**MetadataMemberExtractor stops dropping kotlinc's real MemberKind.DELEGATION forwarders, marks delegated properties isOverride, and applies a descriptor-decided own-box flag to primitive-bound generic delegation returns -- turning every 96-01/96-02 RED test GREEN (except one disclosed, out-of-scope setter-boxing residual) with zero test edits.**

## Performance

- **Duration:** 25 min
- **Started:** 2026-10-22T10:48:00Z (approx, before Task 1 edits)
- **Completed:** 2026-10-22T11:13:20Z
- **Tasks:** 3 completed
- **Files modified:** 3

## Accomplishments
- `MetadataMemberExtractor.extractFunction`/`extractProperty` no longer skip `MemberKind.DELEGATION` -- kotlinc's real interface-delegation forwarders (compiled with bodies on the delegating class) are now extracted exactly like declared members, matching `IrModuleExtractor`'s own IR-path behaviour.
- A delegated property now carries `isOverride = true`, so `KotlinToScala3Mapper` aliases it to its real JVM getter name -- this is what fixes the delegated-`var` "Failure to disambiguate overloaded reference" Scala compile error (`LoudGreeter.uses`).
- A single shared `PRIMITIVE_BOX_DESCRIPTORS` table (Kotlin's 8 JVM-primitive-backed builtins, each mapped to the descriptor of its own JVM box) replaces the former bare class-name set, and backs a new `returnsOwnBox(type, descriptor)` helper that flags `overridesPrimitiveGenericSupertypeMember` on a DELEGATION member's return/property type -- decided from the member's REAL compiled descriptor, not a declared signature, which is what makes it work for classfile-less built-in supertypes (`List<Int>`, `(Int) -> Int`) where no interface signature can be read at all.
- `kotlin/collections/ListIterator` and `MutableListIterator` are now recognized Kotlin built-in classifiers/interfaces, closing the spurious "unresolved classifier" diagnostic a `List`/`MutableList` delegation over a classfile-less built-in used to add.
- Every RED test from 96-01 and 96-02 is now GREEN with zero test-file edits, except one explicitly out-of-scope residual (IntCellDeleg, a setter-boxing generality probe) which this plan's own text pre-authorized leaving as a named residual.

## Task Commits

Each task was committed atomically:

1. **Task 1: Fix parts 1 and 2 -- keep DELEGATION members, mark delegated properties isOverride, correct the KDoc** - `3624340d` (fix)
2. **Task 2: Fix part 3 -- descriptor-decided own-box flag on DELEGATION returns and property types, via one shared table** - `aba4d270` (fix)
3. **Task 3: Recommended cleanup -- ListIterator built-ins, then a targeted cross-module GREEN confirmation** - `3459a3d2` (fix)

No separate plan-metadata commit was made: per the orchestrator's instructions, STATE.md/ROADMAP.md/REQUIREMENTS.md are explicitly out of scope for this plan (not in its `files_modified` list) and are left to the closing plan 96-04.

## Files Created/Modified
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` - stopped skipping `MemberKind.DELEGATION` in both `extractFunction`/`extractProperty`, added `isOverride = property.kind == MemberKind.DELEGATION`, added the `returnsOwnBox` helper and wired it into both functions' return/type mapping, corrected the stale "skipped defensively" KDoc bullet
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - replaced the private `PRIMITIVE_BACKED_CLASS_NAMES` set literal with a shared `internal val PRIMITIVE_BOX_DESCRIPTORS: Map<ClassName, String>`, with `PRIMITIVE_BACKED_CLASS_NAMES` now derived from its keys (the reader at `primitiveBoundOverridePositions` is unchanged)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` - added `"kotlin/collections/ListIterator"` and `"kotlin/collections/MutableListIterator"` to both `KOTLIN_BUILTIN_CLASSIFIERS` and `KOTLIN_BUILTIN_INTERFACES`

## Measured Task 1 intermediate state (parts 1+2 only, before part 3)

Run: `./gradlew :kettle-metadata-frontend:test --rerun` and `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --rerun`, both with `~/.kettle/consumer-cache` cleared first.

| Test | Outcome after Task 1 | Evidence |
|---|---|---|
| `MetadataMemberExtractionTest` (15 tests) | 2 failed (D2, D4) | `TEST-...MetadataMemberExtractionTest.xml`: `tests="134"` whole-module, 2 failures (D2 "own-box descriptor" function case, D4 "own-box descriptor" property case) -- D1, D3, D5, D6, D7 all GREEN |
| UserIface, MapDeleg, ListDeleg, CharSeqDeleg, CmpDeleg, ScorerDeleg, "no DELEGATION drop" | PASSED | Matches plan's predicted GREEN set exactly |
| IntListDeleg, FnDeleg, IntBoxDeleg | FAILED | `NoSuchMethodError: 'int kettle.deleg.Ints.get(int)'`, `'int kettle.deleg.Doubler.invoke(int)'`, `'int kettle.deleg.IntBox.getV()'` -- exactly the three shapes the plan named as the expected intermediate state |
| IntCellDeleg (generality probe) | FAILED (pre-existing from 96-01 baseline) | `NoSuchMethodError: 'void kettle.deleg.IntCell.value_$eq(java.lang.Object)'` |
| ListIterator guard | FAILED (expected fixed by Task 3) | located "unresolved classifier" diagnostic present |

All outcomes matched the plan's `<behavior>` block for Task 1 exactly -- no deviation.

## RED -> GREEN table (after all three tasks)

| Test | 96-01/96-02 RED baseline | GREEN now | Evidence |
|---|---|---|---|
| `MetadataMemberExtractionTest` D1-D7 (15 tests) | D1, D2, D3, D4, D5 RED | All 7 GREEN | `tests="134" failures="0"` (whole `kettle-metadata-frontend` module) |
| `InterfaceDelegationMetadataPathAcceptanceTest` UserIface | RED (`NoSuchMethodError: uses_$eq(int)`) | GREEN | `TEST-...InterfaceDelegationMetadataPathAcceptanceTest.xml`: `tests="12" failures="1"` (only IntCellDeleg) |
| `InterfaceDelegationMetadataPathAcceptanceTest` MapDeleg, ListDeleg, CharSeqDeleg | RED | GREEN | same XML |
| `InterfaceDelegationMetadataPathAcceptanceTest` IntListDeleg (`Ints.get`) | RED (`value get is not a member`) | GREEN (real JVM `6\|3\|true\|2`) | same XML |
| `InterfaceDelegationMetadataPathAcceptanceTest` FnDeleg (`Doubler.invoke`) | RED | GREEN (`42`) | same XML |
| `InterfaceDelegationMetadataPathAcceptanceTest` IntBoxDeleg | GREEN already in 96-01 baseline (property-level own-box boxing already round-tripped) | still GREEN | same XML |
| `InterfaceDelegationMetadataPathAcceptanceTest` "no delegated member is dropped" | RED | GREEN | same XML |
| `InterfaceDelegationMetadataPathAcceptanceTest` ListIterator guard | GREEN (guard) in 96-01 baseline, RED again after Task 1/2 (expected, closed by Task 3) | GREEN | same XML |
| `InterfaceDelegationMetadataPathAcceptanceTest` IntCellDeleg (generality probe) | RED (`NoSuchMethodError: value_$eq(Object)`) | still RED, different message now (`value_$eq(java.lang.Integer)`) | **disclosed residual, see below** |
| `FidelityReachDifferentialTest` CachingRepo/IntRepo IR-parity | RED | GREEN | `TEST-...FidelityReachDifferentialTest.xml`: `tests="4" failures="0"` |
| `FidelityReachDifferentialTest` "only located, benign diagnostics" | RED | GREEN | same XML |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest` JsonObject Map-style access | RED (`value get is not a member of ... JsonObject`) | GREEN, value `"3\|true\|false\|2\|false\|2"` | `TEST-...KotlinxSerializationJsonRealLibraryConsumerProofTest.xml`: `tests="11" failures="0"` |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest` JsonArray List-style access | RED (`value get is not a member of ... JsonArray`) | GREEN, value `"8\|2\|true"` | same XML |
| `KotlinxSerializationJsonRealLibraryConsumerProofTest` "Json Default round-trips built-in serializers" (SC3) | GREEN (unchanged requirement, Phase 95) | still GREEN | same XML |
| `FidelityReachProofTest` CachingRepo `delegationMemberDiag.isEmpty()` | RED | GREEN | `TEST-...FidelityReachProofTest.xml`: `tests="15" failures="0"` |
| `KotlinLoggingRealLibraryConsumerProofTest` (comment-only edit in 96-02) | GREEN (unaffected) | still GREEN | `TEST-...KotlinLoggingRealLibraryConsumerProofTest.xml`: `tests="4" failures="0"` |
| Migrated acceptance tests (NothingErasure, KReflectType, JvmStaticObjectMember) + `InterfaceDelegationAcceptanceTest`/`InterfaceDelegationProbeTest` | GREEN (regression check) | still GREEN, zero regressions | console log: every test name `PASSED` |

## IntCellDeleg outcome (named residual, not fixed)

Measured with a real `kotlinc` compile of the isolated fixture shape (`interface Cell<T> { var value: T }`, `class IntCellImpl : Cell<Int> { override var value: Int = 0 }`, `class IntCell(c: Cell<Int>) : Cell<Int> by c`), then `javap -p -c` on the compiled `IntCell` class:

```
public java.lang.Integer getValue();   // the delegated getter's own specialized form -- BOXED
public void setValue(int);             // the delegated setter's own specialized form -- UNBOXED
public java.lang.Object getValue();    // generic bridge
public void setValue(java.lang.Object); // generic bridge
```

kotlinc's own specialized delegated getter for a primitive-bound generic property IS boxed (confirming this plan's fix is correct for the getter), but its own specialized delegated SETTER is deliberately left UNBOXED -- a primitive setter parameter is never boxed, even though the paired getter's return is. `KPropertyDecl` has a single `type: KTypeRef` field shared by both the getter-return and setter-parameter mapping in `KotlinToScala3Mapper`, so applying `overridesPrimitiveGenericSupertypeMember = true` (needed for the getter) necessarily also reaches the setter, producing a Scala setter call shaped for a boxed `Integer` parameter against a real method that takes unboxed `int`. The failure changed shape (confirming the getter side is now correct) but the setter side still throws `NoSuchMethodError`, now quoting `'void kettle.deleg.IntCell.value_$eq(java.lang.Integer)'` instead of the pre-fix `'...value_$eq(java.lang.Object)'`.

Splitting getter-box from setter-unbox would need a new field on `KPropertyDecl` (`kettle-model`), which is outside this plan's declared scope (`kettle-metadata-frontend` only, per the plan's own scope guard forbidding `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` edits). Per the plan's own explicit instruction, this is recorded as a disclosed residual for 96-04 to pin as a tripwire, not a reason to stop or to over-reach scope.

## Known residuals (for 96-04's disclosure)

- `JsonObject`/`JsonArray`/`Registry`/`Names`/`Text`/`Doubler` are still NOT assignable to `java.util.Map`/`java.util.List`/`CharSequence`/`Function1` from Scala. Their built-in supertype is still dropped as an "unresolved supertype classifier" (`MetadataClassExtractor.kt`'s `index.resolve(...)` branch, ~line 140-150) -- that mechanism is Phase 99's COLL-01. `kotlin/CharSequence` and `kotlin/Function1` are dropped the same way, and they are NOT in Phase 99's currently named classifier list, so this phase's fix makes the delegated MEMBERS (get/size/length/invoke) real and callable, while the upcast-to-the-Java-supertype-type itself remains unfixed.
- IntCellDeleg (a delegated `var value: T` bound to Int) throws `NoSuchMethodError` on its setter -- see "IntCellDeleg outcome" above. A disclosed, out-of-scope residual requiring a `kettle-model` field split, not a `kettle-metadata-frontend` fix.
- The descriptor-based own-box boxing rule is scoped to `MemberKind.DELEGATION` members only. A DECLARED `override fun invoke(i: Int): Int` in `class D : (Int) -> Int` keeps today's (unboxed, unflagged) behaviour -- research Open Question 1, unmeasured, a disclosed follow-up, not part of this plan's required scope.

## Decisions Made
- Kept the own-box match strict (descriptor's return must be the declared classifier's OWN box), not a looser "any box" match, per the plan's explicit instruction -- confirmed correct by D5's negative control (declared `kotlin/Int`, descriptor boxes `Long`) staying unflagged.
- Did not attempt a `kettle-model` field split to fix IntCellDeleg's setter -- the plan's own scope guard forbids touching `kettle-model`, and the plan explicitly pre-authorized leaving this as a named residual rather than stopping or over-reaching scope.
- Reformatted two expressions (`extractProperty`'s box-flag computation) across an extra local val/line break to stay under the repo's 120-char `max_line_length` (`.editorconfig`) while keeping the exact acceptance-criteria-grepped substrings (`property.kind == MemberKind.DELEGATION && returnsOwnBox(`) intact on one line.

## Deviations from Plan

None beyond the two decisions named above (both explicitly pre-authorized by the plan's own text: the own-box strictness and the IntCellDeleg residual handling). Every production edit stayed inside the three files the plan named (`MetadataMemberExtractor.kt`, `MetadataClassExtractor.kt`, `MetadataTypeMapper.kt`); zero test-file edits; zero edits to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/`kettle-compiler-plugin/src/main`; zero edits to `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` (confirmed empty diff below).

## Issues Encountered
None. The only notable finding (IntCellDeleg's setter-boxing shape) was anticipated and explicitly pre-scoped by the plan itself as an unmeasured generality probe.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
- All three required fix parts (stop dropping DELEGATION, isOverride on delegated properties, descriptor-decided own-box flag) plus the recommended ListIterator cleanup are in and committed.
- Every 96-01/96-02 RED test is GREEN with zero test-file edits, confirmed via fresh (`--rerun`, cache-cleared) test runs, not prediction.
- `git diff --stat <start-sha>..HEAD -- '*/src/main/*'` touches exactly the three files this plan was scoped to; `'*/src/test/*'` diff is empty; `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` diff is empty.
- 96-04 (the closing plan) should: tick SERFIX-02/SC4 as satisfied in REQUIREMENTS.md (noting the two disclosed residuals above are out of this requirement's scope -- the COLL-01 upcast gap is Phase 99's and the IntCellDeleg setter gap needs a future `kettle-model` field), update `docs/FEATURE_PARITY.md`'s known-gap entry, and run the milestone-level gate.
- No blockers for 96-04.

## Self-Check

Commands actually run in this session, confirming every claim above:

```
git log --oneline d7b32d6b..HEAD
=> 3459a3d2 fix(96-03): recognize ListIterator/MutableListIterator as Kotlin built-ins
   aba4d270 fix(96-03): descriptor-decided own-box flag on DELEGATION returns and property types
   3624340d fix(96-03): stop dropping DELEGATION members, mark delegated properties isOverride

git cat-file -e 3624340d && git cat-file -e aba4d270 && git cat-file -e 3459a3d2 && echo "all 3 commits resolve"
=> all 3 commits resolve

[ -f kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt ] && echo FOUND
[ -f kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt ] && echo FOUND
[ -f kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt ] && echo FOUND
=> all FOUND

grep -F "MemberKind.FAKE_OVERRIDE, MemberKind.DELEGATION" MetadataMemberExtractor.kt | wc -l   # 0
grep -F "|| property.kind == MemberKind.DELEGATION" MetadataMemberExtractor.kt | wc -l         # 0
grep -F "isOverride = property.kind == MemberKind.DELEGATION" MetadataMemberExtractor.kt | wc -l  # 1
grep -F "skipped defensively" MetadataMemberExtractor.kt | wc -l                                 # 0
grep -c "internal val PRIMITIVE_BOX_DESCRIPTORS" MetadataClassExtractor.kt                       # 1
grep -rn '"Ljava/lang/Integer;"' kettle-metadata-frontend/src/main | wc -l                       # 1
grep -F "fn.kind == MemberKind.DELEGATION && returnsOwnBox(" MetadataMemberExtractor.kt | wc -l   # 1
grep -F "property.kind == MemberKind.DELEGATION && returnsOwnBox(" MetadataMemberExtractor.kt | wc -l  # 1
grep -c '"kotlin/collections/ListIterator"' MetadataTypeMapper.kt    # 2
grep -c '"kotlin/collections/MutableListIterator"' MetadataTypeMapper.kt  # 2
=> all matched exactly as shown

START_SHA=d7b32d6becbb5ea20984b7b17f5648cfc3bef988
git diff --stat "$START_SHA"..HEAD -- '*/src/main/*'
=> MetadataClassExtractor.kt | 17 ++++++---
   MetadataMemberExtractor.kt | 43 +++++++++++++++++++---
   MetadataTypeMapper.kt      |  4 ++
   3 files changed, 53 insertions(+), 11 deletions(-)

git diff --stat "$START_SHA"..HEAD -- '*/src/test/*'
=> (empty)

git diff --stat "$START_SHA"..HEAD -- .planning/REQUIREMENTS.md .planning/ROADMAP.md .planning/STATE.md
=> (empty)

./gradlew :kettle-metadata-frontend:test --rerun --console=plain
=> BUILD SUCCESSFUL in 9s; whole-module XML sum: tests=134 skipped=0 failures=0 errors=0

./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPath*" --tests "*FidelityReachDifferentialTest*" \
  --tests "*NothingErasureAcceptanceTest*" --tests "*KReflectTypeAcceptanceTest*" --tests "*JvmStaticObjectMemberAcceptanceTest*" \
  --tests "*InterfaceDelegation*" --rerun --console=plain
=> BUILD FAILED in 1m 47s (exactly 1 failure: IntCellDeleg, the disclosed residual)
   TEST-...InterfaceDelegationMetadataPathAcceptanceTest.xml: tests="12" failures="1"
   TEST-...FidelityReachDifferentialTest.xml: tests="4" failures="0"
   every NothingErasure/KReflectType/JvmStaticObjectMember/InterfaceDelegationAcceptanceTest/InterfaceDelegationProbeTest case: PASSED

./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" \
  --tests "*FidelityReachProofTest*" --tests "*KotlinLoggingRealLibraryConsumerProofTest*" --rerun --console=plain
=> BUILD SUCCESSFUL in 1m 3s
   TEST-...KotlinxSerializationJsonRealLibraryConsumerProofTest.xml: tests="11" failures="0"
   TEST-...FidelityReachProofTest.xml: tests="15" failures="0"
   TEST-...KotlinLoggingRealLibraryConsumerProofTest.xml: tests="4" failures="0"

grep -n '"3|true|false|2|false|2"\|"8|2|true"' KotlinxSerializationJsonRealLibraryConsumerProofTest.kt
=> line 353: assertEquals("3|true|false|2|false|2", value)
   line 390: assertEquals("8|2|true", value)

(real kotlinc + javap probe, /tmp/intcell-probe, removed after use)
kotlinc Shapes.kt -d out.jar && javap -p -c -classpath out.jar kettle.deleg.IntCell
=> public java.lang.Integer getValue();  (boxed, specialized)
   public void setValue(int);            (unboxed, specialized)
   confirms the IntCellDeleg residual's root cause exactly as described above

git status --short
=> only the 5 pre-existing untracked phase directories (38-, 39-, 40-, 40.1-, 57-); no scratch files,
   no unexpected modifications
```

All checks above were executed in this session and passed/matched as shown.

## Self-Check: PASSED

---
*Phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure*
*Completed: 2026-10-22*
