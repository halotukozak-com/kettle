---
phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure
plan: 02
subsystem: compiler-interop
tags: [scala3, tasty, dotc, scalac, kettle-tasty-emitter, runtime-backing, pickler]

# Dependency graph
requires:
  - phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure (101-01)
    provides: RED-first regression fixture (kettle.mutableobj.MutableObjectFixture/MixedMutableAndImmutableObjectFixture) and measured crash baseline both write-path tests must flip
provides:
  - Scala3TreePickler.kt's moduleClass widened to pair a mutable object-body value with its own mutableSetterDefDef sibling, mirroring pickleClass's own cls.values.flatMap shape
  - RuntimeBackingSpec.kt's facadeForwarders extended with a new setterForwarders list dispatching to the real compiled set<Name> instance method, plus a new kotlinSetterName naming-convention helper
  - 101-01's 2 RED crash tests replaced by real value-asserted round trips; a new negative control proving the immutable-value path never gets a setter forwarder
affects: [101-03-real-library-proof-flip, 101-04-close-gate-disclosure]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "A module/object/companion's own mutable value now gets the SAME two-sided fix shape (TASTY pickler + runtime-backing forwarder) a class-body var already had -- the recurring Phase 100-style pattern of 'wire up already-general machinery that was simply never called for this shape'"
    - "A setter Forwarder's own exposed facade name must be scalaJvmOperatorName-encoded (mutable_$eq), not the bare TASTY-visible mutable_= -- confirmed empirically (a first attempt using the literal unencoded name reproduced a real NoSuchMethodError at runtime) before being fixed to reuse the same encoding table extensionOperatorAliasForwarders already uses"

key-files:
  created: []
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MutableObjectRuntimeBackingTest.kt

key-decisions:
  - "Encoded the new setterForwarders' own Forwarder.name through the pre-existing scalaJvmOperatorName(...) table (producing mutable_$eq) rather than the plan's own literal \"${value.name}_=\" text -- the literal name reproduced a real NoSuchMethodError at runtime because real scalac's own compiled assignment call site invokes the NameTransformer-ENCODED name, not the bare TASTY-visible one. This is the plan's own documented risk (fixing only one half trades a compile crash for a runtime NoSuchMethodError) manifesting and being caught empirically, exactly as the plan's own objective warned it might."
  - "Used ConsumerJarOracle.assertRoundTripsAgainst (the multi-sibling-jar variant) for both rewritten write-path tests, matching this fixture's own extraRuntimeJars=siblings shape, rather than the single-jar assertRoundTrips."
  - "Added the immutable-value negative control as its own new @Test (not an extension of the existing read-baseline test), asserting result.success == false against the real -Werror compiler output (E052 Reassignment to val), never an execution attempt."

requirements-completed: []

# Metrics
duration: 11min
completed: 2026-10-23
---

# Phase 101 Plan 02: Fix Both LOGCRASH-01 Locations Together Summary

**Scala3TreePickler.kt's `moduleClass` now pairs a mutable object-body value with a sibling `mutableSetterDefDef`, and `RuntimeBackingSpec.kt`'s `facadeForwarders` now emits a real, `NameTransformer`-encoded setter forwarder to the compiled `set<Name>` instance method -- both halves landed together, flipping 101-01's 2 RED scalac-crash tests into real value-asserted round trips (`"5"` measured on a real JVM for both fixtures) while the immutable-value path stays a genuine compile-time rejection, never a crash.**

## Performance

- **Duration:** 11 min
- **Started:** 2026-10-23T08:49:03Z
- **Completed:** 2026-10-23T09:00:00Z (approx.)
- **Tasks:** 2
- **Files modified:** 3

## Accomplishments
- Widened `Scala3TreePickler.kt`'s `moduleClass` member-list construction from `obj.values.map { plain(valDef(it, owner = null)) }` to a `.flatMap` that also emits `mutableSetterDefDef(value, owner = null)` for every mutable value, mirroring `pickleClass`'s own already-correct `cls.values.flatMap` pattern verbatim, with zero signature change to `mutableSetterDefDef` (its `owner: Scala3ClassDef?` parameter already accepted `null`).
- Added a new `setterForwarders` list to `RuntimeBackingSpec.kt`'s `facadeForwarders`, one `Forwarder` per mutable `objectDef.values` entry, dispatching to the real compiled `set<Name>` instance method via a new `kotlinSetterName` helper -- and extended the module's closing `resolveVarargDescriptorCollisions` call to include it (`methodForwarders + valueForwarders + setterForwarders + extensionOperatorAliasForwarders`).
- Caught and fixed, empirically, the exact risk the plan's own objective warned about: a first run with the setter forwarder's exposed name left as the literal, unencoded `"${value.name}_="` compiled fine (confirming Location 1's fix worked) but crashed at EXECUTION with `NoSuchMethodError: void ...MixedMutableAndImmutableObjectFixture$.mutable_$eq(int)` -- real scalac's own compiled assignment call site invokes the `NameTransformer`-ENCODED name. Fixed by routing the name through the pre-existing `scalaJvmOperatorName(...)` table (the same encoding `extensionOperatorAliasForwarders` already uses for an operator alias), producing `mutable_$eq`, and re-ran: both write-path tests passed with the real round-tripped value `"5"`.
- Rewrote `MutableObjectRuntimeBackingTest.kt`'s 2 RED crash tests into real round-trip assertions via `ConsumerJarOracle.assertRoundTripsAgainst`, and added a new negative-control `@Test` proving `MixedMutableAndImmutableObjectFixture.immutable = 99` still fails to COMPILE (`E052: Reassignment to val immutable`), never executes, never crashes -- confirming no setter forwarder is ever built for a non-mutable value.
- Ran the full `kettle-tasty-emitter` module fresh (751 tests, 0 failures, 0 errors across 76 test classes) and confirmed zero diff anywhere under `kettle-metadata-frontend/src/main` or `kettle-mapper/src/main` -- the fix landed entirely inside the two named `kettle-tasty-emitter` files, exactly as 101-RESEARCH.md predicted.

## Task Commits

Each task was committed atomically:

1. **Task 1: Implement both fix locations together, flip 101-01's 2 RED tests to real value-asserted round trips** - `8141b0bd` (fix)
2. **Task 2: Module-wide regression sweep and zero-diff guard on kettle-metadata-frontend/kettle-mapper** - verification-only task, no file changes, no commit (confirmed via `git status --short` before and after: clean except the 5 pre-existing excluded untracked `.planning/phases/{38,39,40,40.1,57}-*` directories)

**Plan metadata:** this SUMMARY's own commit (pending, see below)

## Files Created/Modified
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` - `moduleClass`'s `obj.values` member-list construction widened to `.flatMap` + conditional `mutableSetterDefDef(value, owner = null)`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` - new `setterForwarders` list in `facadeForwarders`, new private `kotlinSetterName` helper, extended `resolveVarargDescriptorCollisions` call
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/MutableObjectRuntimeBackingTest.kt` - 101-01's 2 RED crash tests rewritten into real value-asserted round trips; new negative-control test for `.immutable`

## Decisions Made
- Encoded the setter forwarder's own exposed name via `scalaJvmOperatorName(...)` (producing `mutable_$eq`) rather than the plan's own literal `"${value.name}_="` text -- see Deviations below; this was caught by running the tests, not assumed.
- Used `ConsumerJarOracle.assertRoundTripsAgainst` (the multi-sibling-jar variant already used by this file's own read-path baseline test's manual equivalent) for both rewritten write-path tests.
- Added the immutable negative control as a dedicated new `@Test`, not an extension of the existing read-baseline test, to keep each test's own single responsibility clear.

## Deviations from Plan

### Auto-fixed Issues

**1. [Rule 1 - Bug] Setter forwarder's exposed name needed `NameTransformer` encoding, not the plan's literal text**
- **Found during:** Task 1, first test run after both fix locations landed exactly as the plan's own `<interfaces>` block specified
- **Issue:** The plan's own interface text specified `name = "${value.name}_="` (e.g. literally `mutable_=`) for the new `setterForwarders`' `Forwarder`. Running `MutableObjectRuntimeBackingTest` with this exact text produced a real, measured `java.lang.NoSuchMethodError: 'void kettle.mutableobj.MixedMutableAndImmutableObjectFixture$.mutable_$eq(int)'` at execution time -- the TASTY-pickling half (Location 1) compiled cleanly (no more scalac crash), but real scalac's own compiled call site for the assignment invokes the `NameTransformer`-encoded method name (`mutable_$eq`), not the bare, unencoded TASTY-visible name the plan's literal text produced.
- **Fix:** Routed the setter forwarder's `name` through the pre-existing `scalaJvmOperatorName(...)` encoding table (the SAME function `extensionOperatorAliasForwarders` already uses for an operator alias, confirmed by reading its own KDoc, which documents this exact encode-at-every-call-site mechanism), producing `mutable_$eq`. `mutableSetterDefDef`'s own TASTY DEFDEF name stays unencoded (matching real dotc's own pickling convention) -- only the REAL, patched-onto-the-host-class JVM method name needed the encoding.
- **Files modified:** `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`
- **Verification:** Re-ran `MutableObjectRuntimeBackingTest` + `MutablePropertyGroundTruthTest` after the fix; both previously-failing write-path tests passed with the real round-tripped value `"5"`.
- **Committed in:** `8141b0bd` (part of Task 1's commit -- the bug was caught and fixed before the task's own commit, so no separate commit was needed)

---

**Total deviations:** 1 auto-fixed (1 bug, Rule 1)
**Impact on plan:** This is exactly the risk the plan's own objective explicitly named ("fixing only one half trades a compile-time crash for a runtime NoSuchMethodError") -- except in this case BOTH locations were implemented exactly as specified, and the plan's own literal naming guess for the NEW forwarder (not previously-existing code) was the one piece that needed an empirical correction. No scope creep: the fix reuses the exact same pre-existing `scalaJvmOperatorName` encoding table the codebase already has for an identical purpose (an operator alias), applying it to a new call site.

## Issues Encountered
None beyond the deviation documented above, which was caught and fixed within Task 1's own verification loop before any commit.

## Exact Diff Landed

### `Scala3TreePickler.kt` (moduleClass, ~line 805)

```diff
         val members = obj.enumCases.map { plain(enumCaseValDef(it)) } +
             obj.methods.map { defDef(it, owner = null, targetName = varargTargetNames[VarargOverloadDisambiguation.keyOf(it)]) } +
-            obj.values.map { plain(valDef(it, owner = null)) } +
+            obj.values.flatMap { value ->
+                // A MUTABLE value gets its own setter DEFDEF as an immediately-following sibling, mirroring
+                // pickleClass's own identical placement for a class-body var and real scalac's own measured
+                // object-body shape (MutablePropertyGroundTruthTest).
+                listOf(plain(valDef(value, owner = null))) +
+                    if (value.isMutable) listOf(plain(mutableSetterDefDef(value, owner = null))) else emptyList()
+            } +
             obj.typeAliases.map { typeAlias(it) } +
             nested +
             standaloneNested
```

### `RuntimeBackingSpec.kt` (facadeForwarders, two insertion points)

Insertion 1 -- new `setterForwarders` list, immediately after `valueForwarders`'s own closing brace:

```diff
             }
+            // A module/object/companion's own MUTABLE value gets a setter forwarder too -- mirrors
+            // valueForwarders' own getter shape immediately above, dispatching to the real compiled
+            // set<Name> instance method (javap-confirmed on kotlin-logging-jvm's own
+            // KotlinLoggingConfiguration: setLoggerFactory/setLogStartupMessage), never a direct field
+            // write (a Kotlin object's own var compiles a PRIVATE static field plus a real PUBLIC INSTANCE
+            // setter method -- the field itself may not even be stably visible/named across kotlinc
+            // versions).
+            val setterForwarders = objectDef.values.mapNotNull { value ->
+                nullable {
+                    assume(value.isMutable)
+                    val host = value.jvmOwnerInternalName.ifEmpty { objectDef.jvmFacadeInternalName }
+                    assume(host.isNotEmpty())
+                    val descriptor = runCatching {
+                        JvmDescriptors.methodDescriptor(listOf(value.type), Scala3TypeRef.UNIT)
+                    }.getOrAbort()
+                    Forwarder(
+                        // The facade's own exposed name must be the REAL JVM-legal, NameTransformer-encoded
+                        // name (`mutable_$eq`), not the bare TASTY-visible `mutable_=` -- real scalac's own
+                        // compiled call site for an assignment invokes the ENCODED name (measured via the
+                        // same mechanism scalaJvmOperatorName's own KDoc documents for an operator alias;
+                        // mutableSetterDefDef's own TASTY DEFDEF name stays unencoded, matching dotc).
+                        name = scalaJvmOperatorName("${value.name}_="),
+                        descriptor = descriptor,
+                        hostInternalName = host,
+                        hostIsStatic = value.jvmOwnerIsStatic,
+                        hostName = kotlinSetterName(value.name),
+                        companionOuterInternalName = companionOuterInternalName,
+                        companionFieldName = companionFieldNameFor(host),
+                    )
+                }
+            }
             // A getter-less, @JvmField-hoisted companion val (KmProperty.getterSignature == null,
```

Insertion 2 -- final composition line extended:

```diff
             val collisionsResolved = resolveVarargDescriptorCollisions(
-                methodForwarders + valueForwarders + extensionOperatorAliasForwarders,
+                methodForwarders + valueForwarders + setterForwarders + extensionOperatorAliasForwarders,
                 objectDef.jvmFacadeInternalName.ifEmpty { objectDef.simpleName },
             )
```

Insertion 3 -- new helper, immediately after `startsWithIsPrefix` (kotlinGetterName's own sibling helper):

```diff
+        /** Kotlin's own JavaBean-style setter-method convention for a property named [propertyName]. */
+        private fun kotlinSetterName(propertyName: String): String =
+            "set" + propertyName.replaceFirstChar { it.uppercaseChar() }
```

`git diff --stat c2629691 -- '*/src/main/*'` confirms exactly these two files touched:
```
 .../kettle/emitter/classfile/RuntimeBackingSpec.kt | 37 +++++++++++++++++++++-
 .../dev/kettle/emitter/pickle/Scala3TreePickler.kt |  8 ++++-
 2 files changed, 43 insertions(+), 2 deletions(-)
```

## RED-to-Real-Value-Assertion Transition (101-01's 2 tests)

| Test | 101-01 RED state (pre-fix) | 101-02 GREEN state (post-fix), measured |
|---|---|---|
| `assigning MutableObjectFixture x ...` | `InvocationTargetException` wrapping `AssertionError: assertion failed: setter x_= entered in object MutableObjectFixture at undeclared phase getters` | Compiles under `-Werror`, executes on a real JVM, returns `"5"` (println: `MUTABLE-OBJECT-WRITE-REAL-VALUE-X: 5`) |
| `assigning MixedMutableAndImmutableObjectFixture mutable ...` | `InvocationTargetException` wrapping `AssertionError: assertion failed: setter mutable_= entered in object MixedMutableAndImmutableObjectFixture at undeclared phase getters` | Compiles under `-Werror`, executes on a real JVM, returns `"5"` (println: `MUTABLE-OBJECT-WRITE-REAL-VALUE-MIXED: 5`) |

Intermediate measured failure (before the `scalaJvmOperatorName` fix, Location 1 alone landed):
```
java.lang.NoSuchMethodError: 'void kettle.mutableobj.MixedMutableAndImmutableObjectFixture$.mutable_$eq(int)'
java.lang.NoSuchMethodError: 'void kettle.mutableobj.MutableObjectFixture$.x_$eq(int)'
```
(Confirms the TASTY half alone is insufficient -- exactly the risk the plan's objective named.)

Both 101-01's pre-existing read-path baseline test (`"0|0|1"`) and the `MutablePropertyGroundTruthTest` ground-truth control (3/3 assertions) stayed green, unregressed, throughout.

## Immutable-Value Negative Control (new)

New test: `assigning MixedMutableAndImmutableObjectFixture immutable fails to compile, never a runtime crash` -- PASSED.

Measured real `-Werror` compiler output:
```
MUTABLE-OBJECT-IMMUTABLE-COMPILE-RESULT: success=false
-- [E052] Type Error: .../WriteProbeImmutable.scala:5:52
5 |    MixedMutableAndImmutableObjectFixture.immutable = 99
  |    ^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^^
  |    Reassignment to val immutable
1 error found
```
Confirms `value.isMutable == false` correctly suppresses the new `setterForwarders` entry entirely -- no forwarder is ever built for `.immutable`, and the Scala compiler itself rejects the illegal assignment to a genuine `val` as a COMPILE error, never an execution attempt, never a crash.

## Module-Wide Regression Sweep (Task 2)

`./gradlew :kettle-tasty-emitter:test --rerun`: **BUILD SUCCESSFUL**, 751 tests, 0 failures, 0 errors, across 76 test classes (fresh JUnit XML aggregation, not a sampled subset). Confirmed specifically, by name, for every test class the plan's own `must_haves` named:

| Test class | Tests | Failures |
|---|---|---|
| `ObjectShapeAcceptanceTest` | 4 | 0 |
| `RuntimeBackingSpecTest` | 84 | 0 |
| `ModuleFacadeRuntimeBackingTest` | 30 | 0 |
| `OperatorAliasRuntimeBackingSpecTest` | 5 | 0 |
| `ValueClassRuntimeBackingSpecTest` | 6 | 0 |
| `DirectBoxBridgeRuntimeBackingSpecTest` | 16 | 0 |
| `MutableObjectRuntimeBackingTest` | 4 | 0 |
| `MutablePropertyGroundTruthTest` | 3 | 0 |

## Zero-Diff Guard

```
$ git diff --stat c2629691 -- 'kettle-metadata-frontend/src/main/*' 'kettle-mapper/src/main/*'
(empty)
$ git diff --stat c2629691 -- '*/src/main/*'
 .../kettle/emitter/classfile/RuntimeBackingSpec.kt | 37 +++++++++++++++++++++-
 .../dev/kettle/emitter/pickle/Scala3TreePickler.kt |  8 ++++-
 2 files changed, 43 insertions(+), 2 deletions(-)
```
Confirms zero diff anywhere under `kettle-metadata-frontend/src/main` or `kettle-mapper/src/main`, and that the entire fix is confined to the two named `kettle-tasty-emitter` files -- neither upstream module needed any change, exactly as 101-RESEARCH.md's own direct read predicted.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness
- Both LOGCRASH-01 fix locations are landed together, verified via a real compile-and-execute round trip (never merely a silenced crash), with the immutable negative control and ground-truth control both green, and the whole `kettle-tasty-emitter` module unregressed (751/751 tests).
- 101-03 can now flip `KotlinLoggingRealLibraryConsumerProofTest.kt`'s existing `SetterGapProbe` from its `assertThrows` tripwire to a real value assertion against the actual `kotlin-logging-jvm:8.0.4` library -- the underlying mechanism it depends on (both pickler and runtime-backing halves) is now proven correct on a from-scratch fixture.
- No blockers. The two pre-existing, unrelated, uncommitted in-flight changes named in 101-RESEARCH.md's own scope guards (`kettle-metadata-frontend/.../MetadataClassExtractor.kt`, `kettle-testkit/.../ScratchDiagTest.kt`) were not present in `git status` at any point during this plan's execution and were not touched. The 5 pre-existing untracked `.planning/phases/{38,39,40,40.1,57}-*` directories were also confirmed never staged.

## Self-Check: PASSED

Both modified source files (`Scala3TreePickler.kt`, `RuntimeBackingSpec.kt`) and the modified test file (`MutableObjectRuntimeBackingTest.kt`) were confirmed present on disk with the described changes (re-read after editing). Commit `8141b0bd` was confirmed present via `git log --oneline -3`. The full-module test run (751 tests, 0 failures) and the zero-diff guard were re-confirmed via direct `git diff --stat` and JUnit XML aggregation immediately before writing this summary, not assumed from an earlier run.

---
*Phase: 101-kotlin-logging-scalac-compiler-crash-research-fix-disclosure*
*Completed: 2026-10-23*
