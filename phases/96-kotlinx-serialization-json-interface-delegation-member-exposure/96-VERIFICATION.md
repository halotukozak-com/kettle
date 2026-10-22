---
phase: 96-kotlinx-serialization-json-interface-delegation-member-exposure
verified: 2026-10-22T00:00:00Z
status: passed
score: 5/5 must-haves verified
---

# Phase 96: kotlinx-serialization-json — Interface-Delegation Member Exposure Verification Report

**Phase Goal:** `JsonObject`'s own Map-style element access (`get`/`containsKey`/`size`, inherited via Kotlin
interface delegation `by content`) is reachable from a real Scala 3 caller against the real published
`kotlinx-serialization-json-jvm` jar — the metadata front-end's member classifier no longer drops a
`MemberKind.DELEGATION` member outright.
**Verified:** 2026-10-22
**Status:** passed
**Re-verification:** No — initial verification

## Goal Achievement

### Observable Truths

| # | Truth | Status | Evidence |
|---|-------|--------|----------|
| 1 | `JsonObject.get("n")` returns a real value from a real JVM against the real published jar (SC1) | ✓ VERIFIED | Fresh `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` run by this verifier: 11/11 PASSED, including `JsonObject's Map-style element access ... returns real values`. JUnit XML (`TEST-dev.kettle.testkit.consumer.KotlinxSerializationJsonRealLibraryConsumerProofTest.xml`): `tests="11" failures="0" errors="0"`. |
| 2 | `containsKey`/`size`/`isEmpty()`/`keys` (and `JsonArray`'s `get`/`size`/`contains`) likewise dispatch correctly at runtime (SC2) | ✓ VERIFIED | Same fresh run, same test class; `JsonArray's List-style element access ... returns real values` also PASSED. Production code confirmed present: `MetadataMemberExtractor.kt` no longer skips `MemberKind.DELEGATION` (verified by direct read, lines 83-104, 170-199); `isOverride = property.kind == MemberKind.DELEGATION` present once. |
| 3 | `JsonPrimitive.content` (declared, non-delegated) is unaffected — zero regression (SC3) | ✓ VERIFIED | Same fresh run; `Json Default round-trips built-in serializers` PASSED (this is the `DefaultProbe` carrying the SC3 assertion per 96-02-SUMMARY.md). |
| 4 | A bare `class X(...) : Interface by delegate` fixture (not just `JsonObject`) proves the fix generalizes (SC4) | ✓ VERIFIED | Fresh `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPathAcceptanceTest*" --rerun` run by this verifier: 12/12 PASSED, including Map/List/List\<Int\>/CharSequence/Function1/delegated-var/Box\<Int\>/Comparator/generic-user-iface-control shapes, plus the disclosed `IntCellDeleg` tripwire (itself passing as a pinned-failure assertion, not a value assertion — this is the one disclosed, non-gating residual). |
| 5 | No hidden `MemberKind.DELEGATION` drop remains anywhere in the metadata front-end, with zero regression to the rest of the module | ✓ VERIFIED | Fresh `./gradlew :kettle-metadata-frontend:test --rerun`: `BUILD SUCCESSFUL`. Summed JUnit XML across the module: `tests=134 failures=0 errors=0 skipped=0` — matches the SUMMARY/GATE-EVIDENCE claim of 134/0 exactly. |

**Score:** 5/5 truths verified

### Required Artifacts

| Artifact | Expected | Status | Details |
|----------|----------|--------|---------|
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` | No longer skips `MemberKind.DELEGATION` in `extractFunction`/`extractProperty`; sets `isOverride` on delegated properties; applies a descriptor-decided own-box flag | ✓ VERIFIED | Grepped directly: `MemberKind.FAKE_OVERRIDE, MemberKind.DELEGATION` combined-skip line is gone (0 matches); `fn.kind == MemberKind.DELEGATION && returnsOwnBox(...)` present; `property.kind == MemberKind.DELEGATION && returnsOwnBox(...)` present; `isOverride = property.kind == MemberKind.DELEGATION` present once; `returnsOwnBox` helper defined at line 220. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` | New `PRIMITIVE_BOX_DESCRIPTORS` table and the shared helper | ✓ VERIFIED | `internal val PRIMITIVE_BOX_DESCRIPTORS: Map<ClassName, String>` present at line 36; `PRIMITIVE_BACKED_CLASS_NAMES` now derived from its keys (line 45), matching the claimed refactor. |
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` | Recognizes `ListIterator`/`MutableListIterator` as Kotlin built-ins | ✓ VERIFIED | `"kotlin/collections/ListIterator"` and `"kotlin/collections/MutableListIterator"` each appear twice (once in `KOTLIN_BUILTIN_CLASSIFIERS`, once in `KOTLIN_BUILTIN_INTERFACES`). |
| `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationMetadataPathAcceptanceTest.kt` | SC4 bare generality fixture, 12 shapes | ✓ VERIFIED | File exists; fresh re-run 12/12 PASSED. |
| `.planning/REQUIREMENTS.md` | `[x] **SERFIX-02**` and traceability row `Complete` | ✓ VERIFIED | Both present (line 32, line 113). |
| `.planning/ROADMAP.md` | Phase 96 section + Progress row `4/4 \| Complete` | ✓ VERIFIED | Progress row at line 718; all 4 plan checkboxes ticked at lines 562-565; dated premise corrections for SC1/SC3 present. |
| `docs/FEATURE_PARITY.md` | Old Known-gap bullet removed; new fix row; disclosed residual bullets | ✓ VERIFIED | `grep -c "own Map-style element access is unreachable"` → 0; new fix row present at line 214; kotlinx-collections-immutable bullet extended (lines 429-433) naming the still-dropped `java.util.*`/`CharSequence`/`Function1` upcast as Phase 99's mechanism; `IntCellDeleg` setter residual bullet present (lines 434-443); unmeasured declared-override generalization bullet present (lines 444-449). |

### Key Link Verification

| From | To | Via | Status | Details |
|------|-----|-----|--------|---------|
| `MetadataMemberExtractor` DELEGATION member | Scala 3 caller | `KotlinToScala3Mapper`'s `isOverride`-aliasing + `DerivedJarAssembler`/TASTY emission | ✓ WIRED | Proven end-to-end by a real kctfork compile → real derivation → real scalac `-Werror` compile → real JVM execution in both the `InterfaceDelegationMetadataPathAcceptanceTest` (synthetic fixture) and `KotlinxSerializationJsonRealLibraryConsumerProofTest` (real published jar), both re-run fresh by this verifier with matching green results. |
| Descriptor-decided own-box flag | Primitive-bound generic delegation returns | `returnsOwnBox` reading `fn.erasedDescriptor()` / `property.getterSignature?.descriptor` | ✓ WIRED | `IntListDeleg`/`FnDeleg`/`IntBoxDeleg` shapes all PASSED in the fresh acceptance-test run, which specifically require this path (classfile-less built-in supertypes where no interface signature is otherwise readable). |

### Requirements Coverage

| Requirement | Source Plan | Description | Status | Evidence |
|---|---|---|---|---|
| SERFIX-02 | 96-01, 96-02, 96-03, 96-04 | `JsonObject`'s own Map-style element access reachable from Scala via interface delegation | ✓ SATISFIED | All 5 observable truths above verified fresh; `.planning/REQUIREMENTS.md` and `.planning/ROADMAP.md` both correctly reflect completion; no orphaned requirements found for Phase 96 (SERFIX-02 is the phase's single declared requirement, matching the task statement). |

### Anti-Patterns Found

None found in the three production files touched (`MetadataMemberExtractor.kt`, `MetadataClassExtractor.kt`,
`MetadataTypeMapper.kt`). No `TODO`/`FIXME`/placeholder/stub patterns; the fix is a real behavioral change
(removing a skip branch, adding a real table-driven helper), not a stub. The one disclosed residual
(`IntCellDeleg`'s setter) is correctly represented as a pinned tripwire test (`assertThrows`), not a silently
skipped or `@Disabled` test, and not a hidden regression.

### Human Verification Required

None. Every observable truth was independently re-measured this session against real JUnit XML output from
fresh (`--rerun`), not-previously-cached test runs, and cross-checked against production source.

### Gaps Summary

No gaps found. This verification independently re-ran (not merely trusted) the three commands the task asked
for:

1. `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun`
   → 11/11 PASSED (JUnit XML: `tests="11" failures="0" errors="0"`), matching the GATE-EVIDENCE/SUMMARY claims
   including the specific `JsonObject`/`JsonArray` value-assertion tests.
2. `./gradlew :kettle-compiler-plugin:test --tests "*InterfaceDelegationMetadataPathAcceptanceTest*" --rerun`
   → 12/12 PASSED, matching the claimed 12/12 including the disclosed `IntCellDeleg` tripwire.
3. `./gradlew :kettle-metadata-frontend:test --rerun` → `BUILD SUCCESSFUL`, summed JUnit XML across the whole
   module: `tests=134 failures=0 errors=0 skipped=0`, exactly matching the 134/0 claim in both
   `96-04-SUMMARY.md` and `96-GATE-EVIDENCE.md`.

Production code was read directly (not inferred from SUMMARY prose) and confirmed to contain all three parts
of the claimed fix: the DELEGATION skip branch removed, `isOverride` set on delegated properties, the shared
`PRIMITIVE_BOX_DESCRIPTORS` table plus `returnsOwnBox` helper, and the `ListIterator`/`MutableListIterator`
built-in registration.

Bookkeeping is consistent across `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`,
and `docs/FEATURE_PARITY.md` — each reflects the phase's actual close state, the old "unreachable" Known-gap
bullet is gone, and all disclosed residuals (`IntCellDeleg` setter gap, the `java.util.*`/`CharSequence`/
`Function1` upcast scoped to Phase 99, and the unmeasured declared-override generalization) are present and
worded as the task described, with no sign the disclosures themselves are wrong or missing.

The working tree's five untracked directories (`38-companion-surface-backing/`,
`39-default-parameter-bridge-exposure/`, `40-generic-array-vararg-support/`,
`40.1-query-facade-supertype-fix/`, `57-ergonomics-ground-truth-spikes-verdicts/`) are pre-existing leftovers
unrelated to Phase 96, per the task's own note; this verification did not touch them and does not flag them.

The two previously-disclosed `kettle-gradle-plugin` failure clusters (the `ScalaCliExportMillTest`
network-stall timeout, and the standing baseline cluster `KettleKmpGroundTruthDualTargetTest`/
`MillPluginArrowValidationTest`/`SbtPluginArrowValidationTest`) were not re-run by this verifier, per the
task's explicit instruction that they are already correctly disclosed as non-gating/pre-existing in
`96-GATE-EVIDENCE.md` and should not be re-flagged absent a reason to doubt the disclosure itself — none was
found.

**Overall verdict: the phase goal is genuinely achieved.** SERFIX-02 is fully and verifiably delivered: the
production fix exists exactly where claimed, every test count this verifier independently re-measured matches
the claimed numbers exactly, and all bookkeeping/documentation artifacts are internally consistent and
accurately disclose the one known, out-of-scope residual.

---

_Verified: 2026-10-22_
_Verifier: Claude (gsd-verifier)_
