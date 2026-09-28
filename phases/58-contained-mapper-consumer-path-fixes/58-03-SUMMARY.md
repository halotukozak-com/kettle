---
phase: 58-contained-mapper-consumer-path-fixes
plan: 03
subsystem: mapper
tags: [kotlin-metadata, asm, permitted-subclasses, sealed-hierarchy, consumer-path, jep-409]

# Dependency graph
requires: []
provides:
  - "KClassDecl.permittedSubclasses -- JVM internal names from the class file's PermittedSubclasses attribute (JEP 409), populated on the metadata (consumer) path only"
  - "SealedHierarchySynthesis.permittedSubclassesDisagreement -- the explicit @Metadata/PermittedSubclasses precedence rule, as the last fallback of unrepresentableReason"
  - "real-bytecode consumer-path proofs: a clean fixture, an ASM-patched missing-child fixture, an ASM-patched extra-child fixture, and a real-published-library measurement (http4k-core/okhttp/kotlinx-datetime/arrow-core)"
affects: [58-07]

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Cross-checking a JVM-level bytecode fact (ASM PermittedSubclasses) against a Kotlin-metadata-level fact (@Metadata sealedSubclasses) with an explicit precedence rule that refuses rather than picks a side on disagreement"

key-files:
  created:
    - kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/PermittedSubclassesExtractionTest.kt
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/PermittedSubclassesPrecedenceTest.kt
    - kettle-consumer/src/test/kotlin/dev/kettle/consumer/PermittedSubclassesDisagreementTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/PermittedSubclassesRealLibraryTest.kt
    - .planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-03-permitted-subclasses-real-jars.txt
  modified:
    - kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
    - kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt

key-decisions:
  - "Precedence rule: attribute absent -> @Metadata authoritative unchanged; equal as sets -> unchanged; different -> refuse to seal (SEALED_HIERARCHY_NOT_EMITTABLE), never pick a side"
  - "Measured, not forced: no real published library (http4k-core, okhttp, kotlinx-datetime, arrow-core) ever disagrees; the rule is proven by real ASM-patched bytecode, not merely unit-level fixtures"
  - "Zero KotlinToScala3Mapper.kt / IR-front-end changes -- the disagreement check composes into the mapper's existing unrepresentableReason fallback chain and the IR path stays permanently empty for this field"

patterns-established:
  - "A new cross-check field on KClassDecl that only one front end populates is neutralized in KModuleNormalizer.normalizeClass so the IR/metadata differential harness is unaffected"

requirements-completed: [EXTRACT-07]

# Metrics
duration: 16min
completed: 2026-09-28
---

# Phase 58 Plan 03: Consumer-Path PermittedSubclasses Cross-Check Summary

**Sealed hierarchies extracted on the consumer (metadata) path now cross-check the real JVM `PermittedSubclasses` attribute against `@Metadata`'s own sealed-subclass list, refusing to seal on any disagreement instead of picking a side -- measured disagreement-free on http4k-core, okhttp, kotlinx-datetime and arrow-core.**

## Performance

- **Duration:** ~16 min (14:53 - 15:09 local)
- **Tasks:** 3
- **Files modified:** 5 (main), 4 created (tests + evidence)

## Accomplishments
- `KClassDecl.permittedSubclasses` carries the real ASM `PermittedSubclasses` attribute (JVM internal names) on the consumer path only; the IR path and the differential harness are provably unaffected.
- `SealedHierarchySynthesis.permittedSubclassesDisagreement` implements the explicit three-way precedence rule as the last fallback of `unrepresentableReason`, with zero changes to `KotlinToScala3Mapper.kt`.
- Real-bytecode proofs: the unmodified `dataEnumSealedFixture` keeps sealing; an ASM-patched copy missing a real child, and one with a bogus extra entry, both refuse to seal with a located, named reason; the original fixture jar is never mutated (SHA-256 checked).
- Real-library measurement: http4k-core (JVM 21, major version 65) has 8 sealed classes, all carrying `PermittedSubclasses`, zero disagreements; okhttp/kotlinx-datetime/arrow-core's sealed classes are all pre-17 bytecode (major 52) and legitimately carry no attribute at all.

## Task Commits

Each task was committed atomically (TDD: test RED -> feat GREEN):

1. **Task 1: KClassDecl.permittedSubclasses populated from real bytecode** - `0014d58b` (test, RED) -> `8ed5d0db` (feat, GREEN)
2. **Task 2: the explicit precedence rule in SealedHierarchySynthesis** - `c1769774` (test, RED) -> `c7a0753c` (feat, GREEN)
3. **Task 3: real-bytecode consumer-path proofs** - `17dec33b` (test; both new test classes passed on first run, no separate RED commit needed per `tdd="false"`)

## Files Created/Modified
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` - added `KClassDecl.permittedSubclasses: List<String>` (last constructor param) plus an `init` guard requiring it empty unless `isSealed`
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` - populates `permittedSubclasses` from `AsmClassFacts.permittedSubclassesOf(classFile.node)` when sealed
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt` - KDoc updated from "captured but not yet consumed" to describe the real consumer (`KClassDecl.permittedSubclasses`, cross-checked by the mapper)
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt` - neutralizes `permittedSubclasses` to empty on both sides of the IR/metadata differential comparison
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/SealedHierarchySynthesis.kt` - added `permittedSubclassesDisagreement` and the private `jvmInternalName` helper; wired as the last fallback of `unrepresentableReason`
- `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/PermittedSubclassesExtractionTest.kt` - 5 tests (raw-attribute fact, extracted-vs-raw-vs-metadata equality, non-sealed empty, nested dot-to-dollar translation, constructor guard)
- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/PermittedSubclassesPrecedenceTest.kt` - 7 tests (absent, agree-reordered, agree-nested, disagree-metadata-extra, disagree-bytecode-extra, precedence-over-non-emittable, end-to-end `module.map()`)
- `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PermittedSubclassesDisagreementTest.kt` - 3 tests over the real fixture and two ASM-patched copies (missing child, bogus extra child), each asserting the original jar's SHA-256 is unchanged
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/PermittedSubclassesRealLibraryTest.kt` - 1 test measuring sealed/withAttribute/maxMajor/disagreements per real published jar, printing `PERMITTED[...]` lines
- `.planning/phases/58-contained-mapper-consumer-path-fixes/evidence/58-03-permitted-subclasses-real-jars.txt` - the real measurement evidence

## Decisions Made
- The precedence rule text and its rationale are in the `permittedSubclassesDisagreement` KDoc (three bullets: absent/equal/different) rather than duplicated elsewhere.
- `jvmInternalName(KTypeRef)` was added as a new private helper in `SealedHierarchySynthesis.kt` after confirming (grep) that `JvmErasure.internalNameOf` operates on `Scala3TypeRef`, not `KTypeRef`, and no existing helper covers this conversion.
- No `KotlinToScala3Mapper.kt` change was needed: the disagreement check composes into the existing `unrepresentableReason` fallback chain the mapper already calls.

## Deviations from Plan

None - plan executed exactly as written. Task 3's two new test classes both passed on their very first run (no bugs to fix), so there was no separate feat-fix commit beyond the single `test(58-03)` commit for that task, consistent with its own `tdd="false"` marking.

## New findings

- **No real disagreement exists in any measured library.** http4k-core (JVM 21) is the only one of the four real published libraries in this measurement whose sealed classes are compiled JVM 17+; all 8 of its sealed classes carry `PermittedSubclasses`, and every one agrees with `@Metadata`'s own list. okhttp, kotlinx-datetime and arrow-core all compile their sealed classes to pre-17 bytecode (major version 52), so `withAttribute=0` for those three is the correct, expected measurement -- not a gap in extraction or a missed case.
- The precedence rule is therefore, on all real evidence gathered so far, "cannot happen under real kotlinc" -- but it is now a real, tested refusal path rather than an assumption, proven against genuinely ASM-patched real bytecode (not just hand-built `KClassDecl` fixtures) in `PermittedSubclassesDisagreementTest`.
- No `## Escalation` section is needed: no real jar disagreement was found.

## Issues Encountered
None.

## User Setup Required
None - no external service configuration required.

## Next Phase Readiness
EXTRACT-07's mechanism, tests and real-library evidence are complete and committed. Per this plan's own explicit instruction, `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` and `.planning/STATE.md` were deliberately NOT touched -- plan 58-07 (the phase's closing plan) owns that bookkeeping, including ticking EXTRACT-07.

---
*Phase: 58-contained-mapper-consumer-path-fixes*
*Completed: 2026-09-28*

## Self-Check: PASSED

All 11 claimed files found on disk; all 5 claimed commits (`0014d58b`, `8ed5d0db`, `c1769774`, `c7a0753c`, `17dec33b`) found in git history.
