---
phase: 14-default-argument-values-full
plan: 02
subsystem: mapper
tags: [defarg, default-arguments, non-trailing, jvm-erasure, runtime-backing, asm, fidelity-01]

# Dependency graph
requires:
  - phase: 14-default-argument-values-full
    provides: "14-01 ground truth + 14-DEFARG-VERDICT.md locked design (interleave dummies at original
      positions driven by mask + defaultMethodDescriptor; trailing path byte-identical)"
  - phase: 11-retroactive-formalization-row-27-spike
    provides: "FIDELITY-01a sibling-overload mechanism (trailing run only) that DEFARG-02 generalizes"
provides:
  - "DefaultForwarderRuntimeBacking.emitBody interleaves each dropped-parameter dummy at its ORIGINAL
    declaration position (mask + real $default descriptor driven), advancing local slots by real JVM
    argument size; the strict-trailing-drop path is byte-identical to the pre-DEFARG-02 output"
  - "KotlinToScala3Mapper synthesizes one extra Scala overload per NON-trailing single defaulted parameter
    (mask = 1 shl index); a defaulted parameter inside the trailing run and abstract/extension/contextual
    functions are deliberately excluded"
  - "JvmErasure: a deliberate documented duplicate of JvmDescriptors inside kettle-mapper computing
    erased overload keys (return type excluded)"
  - "resolveDefaultOverloadCollisions: mandatory erased-signature collision guard refusing a colliding
    SYNTHESIZED overload with a located UnsupportedConstruct.DEFAULT_ARGUMENT diagnostic; module still
    compiles (first-seen wins)"
affects: [14-03-defarg-01, 14-04-defarg-03, 14-05-closing]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "mask-driven per-original-position argument reconstruction in a $default forwarder body (replaces
      the trailing-suffix-only 'load supplied, append dummies' shape)"
    - "erased-signature (JVM-descriptor) collision guard as a list-in/list-out mapper pass, distinct from
      resolveOperatorAliasCollisions' Scala3TypeRef structural equality"

key-files:
  created:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/JvmErasure.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/DefaultArgumentMappingTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentCollisionAcceptanceTest.kt
  modified:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/DefaultForwarderRuntimeBacking.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentAcceptanceTest.kt

key-decisions:
  - "emitBody drives argument reconstruction off mask + Type.getArgumentTypes(defaultMethodDescriptor):
    originalParamCount = defaultArgTypes.size - receiverCount - 2 (the trailing int mask + Object marker);
    slot counter advances by real JVM argument size so a long non-trailing drop reads the next supplied
    param from slot 3, not slot 2"
  - "No new RuntimeBackingSpec.DefaultForwarder field and no .kettle-backing sidecar line-format change —
    the info needed to interleave is already in mask + defaultMethodDescriptor + droppedParamDescriptors"
  - "The erasure-collision guard runs BOTH inside mapFunction (with fn.location, for a single-declaration
    self-collision) and chained at every mapped-function call site (for a cross-declaration collision)"
  - "JvmErasure is a deliberate hand-synced duplicate of JvmDescriptors: kettle-mapper depends only on
    kettle-model, so the emitter's copy is unreachable"

patterns-established:
  - "When a $default forwarder drops a NON-trailing parameter, the dummy must be interleaved at the
    dropped parameter's original position; appending it at the end permutes the $default call and is a
    silently wrong result (or a VerifyError)"

requirements-completed: []

# Metrics
duration: ~2h
completed: 2026-09-03
---

# Phase 14 Plan 02: Non-Trailing Function Default Arguments + Erasure-Collision Guard Summary

**A Kotlin function with a single non-trailing defaulted parameter (`fun f(a, b = 1, c)`) is now callable from Scala omitting that parameter — positionally and by name — with `b` holding the real Kotlin default; a mandatory JVM-erasure collision guard refuses (never aborts) any synthesized overload whose erased signature collides with an existing one.**

## Performance

- **Duration:** ~2h
- **Completed:** 2026-09-03
- **Tasks:** 3
- **Files modified:** 9 (4 created, 5 modified)

## Accomplishments

- `DefaultForwarderRuntimeBacking.emitBody` generalized: walks ORIGINAL value-parameter positions driven
  by `mask` + the real `$default` descriptor, pushing a correctly-shaped dummy at each dropped position
  and loading the next supplied local slot otherwise (advancing by real JVM argument size). A `require`
  guards `bitCount(mask) == droppedParamDescriptors.size`. The strict-trailing-drop path is byte-identical
  to the pre-DEFARG-02 output.
- `KotlinToScala3Mapper.mapFunction` synthesizes one extra overload per non-trailing single defaulted
  parameter (`mask = 1 shl index`), alongside the unchanged trailing-run overloads. Parameters inside the
  trailing run, and abstract/extension/contextual functions, are excluded.
- `JvmErasure` added to `kettle-mapper` (deliberate documented duplicate of `JvmDescriptors`), plus
  `resolveDefaultOverloadCollisions` refusing a colliding synthesized overload with a located
  `UnsupportedConstruct.DEFAULT_ARGUMENT` diagnostic while the module still compiles.
- Rung-3 proof on the fast leg: `middleDefault(1, 3)` and `middleDefault(a = 1, c = 3)` both execute to
  exactly `5`; `tag("a", "z")` executes to exactly `"a-z"` (non-commutative interleaving proof); a genuine
  `clash(a, b = 1, c, d = 2)` collision is refused and its surviving overloads still execute.

## Task Commits

1. **Task 1: Generalize the default-forwarder body** — `f273002` (feat)
2. **Task 2: Synthesize the non-trailing overload + erasure guard** — `1843659` (feat)
3. **Task 2 refinement: guard inside mapFunction for a precise source line** — `ee797bd` (fix)
4. **Task 3: rung-3 end-to-end proof incl. collision refusal** — `6eb48f4` (test)

**Plan metadata:** (this SUMMARY + STATE + ROADMAP update)

## Evidence recorded (per plan `<output>`)

### `DefaultForwarderRuntimeBackingTest` — exact asserted instruction lists

1. **trailing single drop** (`fun f(a: Int, b: Int = 1)` drop `b`; `defaultMethodDescriptor
   (IIILjava/lang/Object;)I`, `mask 2`):
   `[ILOAD 1, ICONST_0, LDC 2, ACONST_NULL, INVOKESTATIC kettle/sample/F.f$default(IIILjava/lang/Object;)I, IRETURN]`
   — held in the named constant `TRAILING_DROP_INSTRUCTIONS`; **byte-identical to the pre-DEFARG-02 output.**
2. **non-trailing single drop** (`fun f(a: Int, b: Int = 1, c: Int)` drop `b`; `(IIIILjava/lang/Object;)I`,
   `mask 2`): `[ILOAD 1, ICONST_0, ILOAD 2, LDC 2, ACONST_NULL, INVOKESTATIC ...f$default(IIIILjava/lang/Object;)I, IRETURN]`
   — the dummy sits BETWEEN the two loads; the second supplied param is read from slot 2, not slot 3.
3. **wide (long) non-trailing drop** (`fun f(a: Long, b: Long = 1L, c: Long)` drop `b`;
   `(JJJILjava/lang/Object;)J`, `mask 2`): `[LLOAD 1, LCONST_0, LLOAD 3, LDC 2, ACONST_NULL, INVOKESTATIC ...f$default(JJJILjava/lang/Object;)J, LRETURN]`
   — the second supplied param is at slot 3 (a `long` occupies two slots).
4. **instance-method forwarder** (`receiverSource ALOAD_THIS`,
   `(Lkettle/sample/Box;IIIILjava/lang/Object;)I`, `mask 2`): `[ALOAD 0, ILOAD 1, ICONST_0, ILOAD 2, LDC 2, ACONST_NULL, INVOKESTATIC kettle/sample/Box.f$default(Lkettle/sample/Box;IIIILjava/lang/Object;)I, IRETURN]`
   — the `receiverCount = 1` offset applies to `defaultArgTypes` indexing but NOT to the local-slot counter.

### Mapper overload sets and masks

- `sum3(a: Int, b: Int = 10, c: Int = 100)` → 3 overloads: `[a,b,c]` mask `null`, `[a,b]` mask `4`,
  `[a]` mask `6` (trailing run only — unchanged from pre-DEFARG-02).
- `middleDefault(a: Int, b: Int = 1, c: Int)` → 2 overloads: `[a,b,c]` mask `null`, `[a,c]` mask `2`
  (`droppedParams = [b]`).
- `two(a: Int, b: Int = 1, c: String = "x", d: Int)` → 3 overloads: `[a,b,c,d]` mask `null`, `[a,c,d]`
  mask `2`, `[a,b,d]` mask `4`. Erased signatures `(ILjava/lang/String;I)` and `(III)` are distinct —
  nothing refused.
- `clash(a: Int, b: Int = 1, c: Int, d: Int = 2)` → pre-collision 3 overloads: `[a,b,c,d]` mask `null`,
  `[a,b,c]` mask `8` (drop-`d`, trailing), `[a,c,d]` mask `2` (drop-`b`, non-trailing). Drop-`d` and
  drop-`b` both erase to `clash(III)` → **drop-`b` is refused**; drop-`d` (first-seen) survives.

### Collision diagnostic (verbatim, reconstructed from the refusal call + `UnsupportedFeature.render()`)

```
function Clash.clash: omitting its defaulted parameter would produce the JVM signature clash(III), which another overload of the same name already occupies; that specific overload is skipped and the parameter must be supplied explicitly [at Clash.kt:3] [default argument; tracked as FIDELITY-01]
```

(In the mapper unit test the owner renders as `kettle.sample.Clash.clash` because the fixture is a class
holder; in the acceptance fixture `clash` is a top-level function, so the owner is the bare file-facade
base name `Clash`.)

### Which `clash` overload survived, and the value asserted

First-seen-wins → the **drop-`d` overload `[a,b,c]`** survives (exactly as the plan predicted).
`DefaultArgumentCollisionAcceptanceTest` asserts `clash(1,2,3,4) + clash(1,2,3) == 18` (full arity `10`
plus the surviving drop-`d` overload `1+2+3 + real default d(2) = 8`). See deviation 2 — the plan text
stated `16` from an arithmetic slip.

### Executed acceptance values (fast leg, 3.8.4)

| Call | Value |
|------|-------|
| `middleDefault(1, 3)` | `5` |
| `middleDefault(a = 1, c = 3)` | `5` |
| `tag("a", "z")` | `"a-z"` |
| `tag("a", "+", "z")` | `"a+z"` |
| `clash(1,2,3,4) + clash(1,2,3)` (collision consumer) | `18` |
| `safe(3)` (unrelated fn in the collision fixture) | `8` |

### Fast-leg full gate

`./gradlew build --continue -PscalaTestVersion=3.8.4` → **BUILD SUCCESSFUL in 7m 29s**. No previously-green
test produced a new `kettleWarnings` entry; `ARROW-COVERAGE-BASELINE.md` and the pickler golden bytes are
unmoved (no working-tree change to any Arrow/baseline file).

### Sidecar / requirement confirmations

- **No new `RuntimeBackingSpec.DefaultForwarder` field** and **no `.kettle-backing` line-format change** —
  only two stale "TRAILING" KDoc passages were corrected.
- `Scala3TreePickler.kt` untouched.
- **NO requirement ID ticked.** `.planning/REQUIREMENTS.md` and `.planning/FEATURE-PARITY.md` are
  unmodified (verified `git status --porcelain` clean for both throughout).

## Deviations from Plan

### Auto-fixed / adjusted

**1. [Rule 3 - Blocking] Erasure-collision guard also runs inside `mapFunction`**
- **Found during:** Task 3 (collision acceptance test)
- **Issue:** The plan's collision acceptance test requires the diagnostic to contain a `Clash.kt:\d+`
  line number, but for a top-level function the `mapFile` call site only has a file-level location
  (line `0`), so the post-pass alone renders `[at Clash.kt]` with no line.
- **Fix:** `mapFunction` now finishes by calling `resolveDefaultOverloadCollisions(listOf(primary) +
  forwarders, ownerFullName, fn.location)` — a single-declaration self-collision is refused with that
  function's own precise `fn.location`. The five call-site post-passes are kept for cross-declaration
  collisions. The plan's `resolveDefaultOverloadCollisions` shape, unit-test contract and call-site
  chaining (`grep -c ... -ge 4`) are all still satisfied.
- **Files modified:** `KotlinToScala3Mapper.kt`, `DefaultArgumentMappingTest.kt` (test 5 sets the function
  location instead of the holder-class location)
- **Verification:** `DefaultArgumentMappingTest` test 5 asserts `render()` contains `Clash.kt:3`;
  `DefaultArgumentCollisionAcceptanceTest` asserts `Regex("Clash\\.kt:\\d+")`. Both green.
- **Committed in:** `ee797bd`

**2. Collision acceptance value is `18`, not the plan's stated `16`**
- **Found during:** Task 3
- **Issue:** The plan wrote `assert ... exactly 16 (10 + 1+2+3+2 = 10 + 6)`. `1+2+3+2` is `8`, not `6`.
- **Fix:** The test asserts `18`. The plan's first-seen-wins prediction (drop-`d` survives) is correct
  and unchanged; only the arithmetic differs. Recorded in the test's own comment.
- **Committed in:** `6eb48f4`

**3. [Housekeeping] Removed the now-unused `assertFalse` import** from `DefaultArgumentAcceptanceTest.kt`
(its only use was the deleted negative scope-boundary assertion). Committed in `6eb48f4`.

---

**Total deviations:** 2 substantive (1 blocking-fix, 1 test-value correction) + 1 housekeeping.
**Impact on plan:** No scope creep. `Scala3TreePickler.kt` untouched; no sidecar field/format change; no
requirement ID ticked. The blocking-fix keeps the guard's design and contract intact and only adds
precision to the diagnostic location.

## Issues Encountered

- `buildDefaultForwarder` (`RuntimeBackingSpec.kt`) composes `defaultMethodDescriptor` as
  `def.params + forward.droppedParams`, which is NOT original order for a non-trailing drop. For the
  plan's fixtures (`middleDefault` all-`Int`, `tag` all-`String`, the long case all-`Long`) reordering
  same-typed params does not change the descriptor, so this is harmless here. A genuinely mixed-type
  non-trailing drop would produce a `defaultMethodDescriptor` that does not match kotlinc's real
  `$default`, which `verify()` would catch and SKIP with a warning (never mis-emit). The plan restricts
  `RuntimeBackingSpec.kt` to KDoc-only changes, so this was left as-is; a future mixed-type non-trailing
  case (or DEFARG-03) may want `buildDefaultForwarder` to reconstruct original order from `mask`.

## Next Phase Readiness

Ready for 14-03 (DEFARG-01, `copy()` partial application). The generalized `emitBody` and the
`resolveDefaultOverloadCollisions` guard are both in place; `Scala3TreePickler.kt` remains byte-identical.

---
*Phase: 14-default-argument-values-full*
*Completed: 2026-09-03*

## Self-Check: PASSED

- All 4 created files + `14-02-SUMMARY.md` present on disk.
- Task commits `f273002`, `1843659`, `ee797bd`, `6eb48f4` all present in `git log`.
- `git status --porcelain` for `.planning/REQUIREMENTS.md`, `.planning/FEATURE-PARITY.md`,
  `DefaultArgumentGroundTruthTest.kt`, `ConstructorDefaultGroundTruthTest.kt`, `Scala3TreePickler.kt` all
  clean (untouched).
- Fast-leg full gate `./gradlew build --continue -PscalaTestVersion=3.8.4` BUILD SUCCESSFUL in 7m 29s.
