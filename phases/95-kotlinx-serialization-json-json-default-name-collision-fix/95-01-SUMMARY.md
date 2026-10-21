---
phase: 95-kotlinx-serialization-json-json-default-name-collision-fix
plan: 01
subsystem: test-authoring (kettle-compiler-plugin, kettle-testkit)
tags: [kotlinx-serialization-json, companion-handle, name-collision, RED-GREEN, TDD-RED]
dependency-graph:
  requires: []
  provides:
    - "CompanionFactoryRelocationAcceptanceTest: synthetic end-to-end contract for a companion hidden by a same-named top-level factory"
    - "KotlinxSerializationJsonRealLibraryConsumerProofTest: real-library Json.Default / JsonPrimitive reachability contract"
  affects:
    - "plans 02 and 03 (the fix itself): both test classes are now the GREEN target"
tech-stack:
  added: []
  patterns:
    - "isolated-unit Scala probe compilation (one @Test, one Scala object, its own out dir) so one failing probe never masks another"
key-files:
  created:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt
decisions:
  - "Pre-plan base for this parallel-wave plan, captured before any commit: a483ecde33734e49116a4a436fa636011756e31b"
  - "Both negative controls (enum factory, companion-less factory) measured GREEN today -- no tripwire pinning was needed"
  - "Measured JsonPrimitive.serializer()'s real serial name via javap on the real (undeived) kotlinx-serialization-json-jvm-1.11.0.jar: kotlinx.serialization.json.JsonPrimitive (from a buildSerialDescriptor$default call, not PrimitiveSerialDescriptor as research guessed -- same string either way)"
  - "Measured the real JsonElement.kt-sourced Kettle facade name as JsonElement\\$package\\$ (not JsonElementKt\\$package\\$), confirming research's prediction; updated both forbidden-declaration entries accordingly"
  - "JsonPrimitive(\"abc\").content measured GREEN today (plain application, not a selection) -- written as a positive assertion with no pinning needed"
metrics:
  duration: "~35 minutes wall clock (two gradle test runs plus two javap/unzip measurements)"
  completed: 2026-10-21
---

# Phase 95 Plan 01: RED-first contract tests for the Json.Default name-collision fix Summary

Wrote the two end-to-end test classes the fix (plans 02/03) must turn GREEN, against the unmodified engine,
and measured every probe's real outcome today instead of assuming the research doc's predictions.

**Pre-plan base (captured before any commit in this worktree):** `a483ecde33734e49116a4a436fa636011756e31b`

## What was done

### Task 1 — `CompanionFactoryRelocationAcceptanceTest.kt` (new file, 8 `@Test`s)

A synthetic three-file Kotlin fixture (`Cfg.kt`, `CfgFactory.kt`, `Controls.kt`) drives the real kotlinc +
Kettle compiler-plugin + `scalac 3.9.0 -Werror` + JVM pipeline. `Cfg` has a companion named `Default`; a
same-named top-level `fun Cfg(from: Cfg = Cfg.Default, width: Int, build: (StringBuilder) -> Unit = {})` in
a different file has one non-trailing and one trailing default. `Controls.kt` supplies an enum negative
control (`Mode`) and a companion-less negative control (`Plain`).

Every probe test asserts `kettleWarnings.isEmpty()` and `runtimeBacking.skipped.isEmpty()` first (both held
for every probe, no deviation needed), then the compile/value assertion.

### Task 2 — `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (edited)

- Replaced the old `!result.success` tripwire (`JSON_DEFAULT_ACCESS_SCALA` / `Json Default itself is
  unreachable ...`) with three positive-assertion tests: a bare qualified reference, an explicit
  `import ... Json.Default`, and a member-access-through-the-handle probe.
- Added `JsonBuilderBothAritiesProbe` (both arities of the real builder, GREEN regression guard),
  `JsonPrimitiveSerializerProbe` (same-library generality probe, RED today), and
  `JsonPrimitiveFactoryProbe` (GREEN regression guard).
- Replaced the dead `JsonKt$package$.Json` forbidden-declaration entry with the two real measured entries
  `Json$package$.Json` (pre-fix) and `Json$.apply` (predicted post-fix, harmless if absent today).
- Measured the real `JsonElement.kt` facade name (`JsonElement$package$`, not `JsonElementKt$package$`) and
  corrected the two `getJsonObject`/`getJsonPrimitive` forbidden entries to match.
- Reworded the two `Json(no-op)`-as-stand-in-for-`Json.Default` comments in `SERIALIZERS_SCALA` (the
  `Shapes.json` one and the `DefaultProbe` one) to drop the "pinned elsewhere" framing, without touching any
  Scala source line, the `JsonObject.get` area, or its own comment (scope-guarded, belongs to a different
  phase).

No build-file change was needed; `kotlinxSerializationJsonProbe` wiring in
`kettle-testkit/build.gradle.kts:954-1098,1320` already existed.

## RED/GREEN evidence table

### `CompanionFactoryRelocationAcceptanceTest` (8 tests, 4 RED / 4 GREEN, exactly as the plan predicted)

| Test | Outcome | First error line (if RED) |
|---|---|---|
| a bare qualified reference to the companion named like the factory resolves and returns the real singleton | **RED** | `None of the overloaded alternatives of method Cfg in package kettle.sample ... match expected type ?{ Default: ? }` |
| an explicit import of the companion resolves | **RED** | `Ambiguous overload. The overloaded alternatives of method Cfg in package kettle.sample ... all match expected type a type that can be selected or applied` |
| the reduced-arity factory still drops both the non-trailing and trailing defaults | GREEN | — |
| the full-arity factory still executes | GREEN | — |
| the full-arity factory accepts the companion singleton itself | **RED** | `None of the overloaded alternatives of method Cfg ... match expected type ?{ Default: ? }` |
| a member of the companion reached through its handle | **RED** | `None of the overloaded alternatives of method Cfg ... match expected type ?{ Default: ? }` |
| an enum with a same-named factory keeps today's behaviour | GREEN (measured first, asserted `"B"`, no pinning needed) | — |
| a class without a companion keeps its same-named package-level factory | GREEN (measured first, asserted `"3\|7"`, no pinning needed) | — |

`kettleWarnings` and `runtimeBacking.skipped` were empty for every probe (printed, confirmed via the passing
assertions — no probe failed on those checks).

### `KotlinxSerializationJsonRealLibraryConsumerProofTest` (10 tests, 4 RED / 6 GREEN, exactly as the plan predicted)

| Test | Outcome | First error line (if RED) |
|---|---|---|
| a bare qualified reference to Json Default resolves and returns the real singleton | **RED** | `None of the overloaded alternatives of method Json in package kotlinx.serialization.json ... match expected type ?{ Default: ? }` |
| an explicit import of Json Default resolves | **RED** | `Ambiguous overload. The overloaded alternatives of method Json in package kotlinx.serialization.json ... both match expected type a type that can be selected or applied` |
| Json Default's own members are reachable through its handle | **RED** | `None of the overloaded alternatives of method Json ... match expected type ?{ Default: ? }` |
| both arities of the Json builder still forward their default | GREEN | — |
| JsonPrimitive's companion serializer is reachable | **RED** | `None of the overloaded alternatives of method JsonPrimitive in package kotlinx.serialization.json ... match expected type ?{ serializer: ? }` |
| the JsonPrimitive factory still builds a primitive | GREEN (measured first) | — |
| the real jar derives and none of the JSON smoke call sites is skipped or refused | GREEN (forbidden-declaration guard, updated entries) | — |
| Json Default round-trips built-in serializers | GREEN (unchanged) | — |
| JsonObject's own Map element access is unreachable ... | GREEN (unchanged, other phase's area, untouched) | — |
| a sealed hierarchy encodes and decodes polymorphically ... | GREEN (unchanged) | — |

## Measured values recorded for the fix plans

- **JsonPrimitive's measured serial name:** `kotlinx.serialization.json.JsonPrimitive`. Source:
  `javap -c -p kotlinx/serialization/json/JsonPrimitiveSerializer.class` on the real (un-derived)
  `kotlinx-serialization-json-jvm-1.11.0.jar`'s `<clinit>`:
  `10: ldc #180 // String kotlinx.serialization.json.JsonPrimitive` followed by
  `26: invokestatic ... SerialDescriptorsKt.buildSerialDescriptor$default`. (Research guessed the call was
  `PrimitiveSerialDescriptor`; it is actually `buildSerialDescriptor$default`, but the `ldc` string argument
  is the same literal either way.)
- **Real `JsonElement.kt` facade name:** `kotlinx/serialization/json/JsonElement$package$` (confirmed by
  printing `DerivedTastyInspector.tastyEntries(d.jar).keys` from a real `DerivedJarAssembler.assemble` run:
  `... JsonElement$package.tasty ...`, no `JsonElementKt$package` entry exists). Matches research's
  prediction; the two forbidden entries were corrected to `JsonElement$package$.getJsonObject` /
  `.getJsonPrimitive`.
- **Control/measure-first probes, all GREEN today, no pinning needed:**
  `kettle.sample.Mode(1).toString` → `"B"`; `kettle.sample.Plain("abc")`/`new Plain(7)` → `"3|7"`;
  `kotlinx.serialization.json.JsonPrimitive("abc").content` → `"abc"`.

## Probe corrections made to get RED-for-the-right-reason

None needed. Every probe failed on its first measured run with exactly the predicted E134/E051 fragment
(or passed GREEN exactly as predicted); no probe had to be rewritten to dodge an unrelated error.

## Deviations from Plan

None — plan executed exactly as written. Both negative controls in Task 1 and both measure-first probes in
Task 2 (`JsonPrimitiveFactoryProbe`, the two negative controls) measured GREEN on the first run, so no
tripwire-pinning branch was exercised.

One pre-existing, unrelated fact worth noting for the acceptance-criteria grep
(`getConfiguration|getClassDiscriminator\(|...`): line 106 of the edited file already contained the literal
forbidden-declaration string `"kotlinx/serialization/json/Json.getConfiguration"` *before* this plan touched
the file (confirmed via `git diff HEAD~1 -- <file> | grep getConfiguration`, which shows no `+`/`-` prefix on
that line — it is unchanged context). That string is the required JVM-method-name spelling for a
forbidden-declaration list entry, not Scala call-site getter syntax, and predates this plan. No action taken
on it per the scope guard (edit only the named areas).

## Self-Check

- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt` — FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` — FOUND (modified)
- Commit `72f3238f` — FOUND (`git log --oneline --all | grep 72f3238f`)
- Commit `86aa03f5` — FOUND (`git log --oneline --all | grep 86aa03f5`)
- `git diff --stat a483ecde..HEAD -- '*/src/main/*'` — empty (confirmed, no production file touched)
- `git status --short` — clean (no stray scratch files; no 38/39/40/40.1/57 phase dirs staged)

## Self-Check: PASSED
