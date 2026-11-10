---
phase: 139-fixture-02b-bulk-migration-wave
plan: 05
subsystem: kettle-compiler-plugin tests
tags: [fixtures, plugin-derive, FIXTURE-02b, sealed]
requirements: [FIXTURE-02b]
key-files:
  created: [kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures/{sealed,sealedmulti,sealednested,nestedsubtype,sealedobjid,sealedjvm17,whensealed}-*]
  modified: [SealedHierarchyAcceptanceTest, NestedSubtypeAcceptanceTest, WhenOverSealedAcceptanceTest]
  deleted: [MultiFileSealedHierarchyAcceptanceTest.kt, NestedSealedHierarchyAcceptanceTest.kt, SealedObjectIdentityAcceptanceTest.kt, SealedObjectJvm17AcceptanceTest.kt (all tests migrated, class empty)]
---

# Phase 139 Plan 05: Sealed hierarchies to plugin-derive fixtures

36 folder fixtures replace 29 embedded-compile tests across 7 classes. Every restored emit-time assertion is enforced by
`manifest_check.py --final` (floor rev 7248aca7 honoured, 5 waivers, all `REREAD-NOT-IN-ORIGINAL:blank`). Parity:
removed=29 added=36 fail_to_pass=0 unexplained=0. Full worktree run: 192/192 cases passed (factory 188/188 plus 4 surviving Kotlin tests).

## Mapping (old class#test -> folder(s) -> expect)

| Old test | Folder(s) | expect | Restored checks |
|---|---|---|---|
| SealedHierarchy#a Scala 3 consumer sees a sealed trait (split) | sealed-a-scala-3-consumer-sees-a-sealed-trait-not-an | compile-success | - (TastyInspector half stays in Kotlin, no compile call) |
| #an exhaustive match over a Kotlin sealed interface | sealed-an-exhaustive-match-over-a-kotlin-sealed | compile-success | blank |
| #a non-exhaustive match over a Kotlin sealed interface | sealed-a-non-exhaustive-match-over-a-kotlin-sealed | compile-error (`match may not be exhaustive`) | - |
| #a Kotlin sealed class maps to a sealed abstract class | sealed-a-kotlin-sealed-class-maps-to-a-sealed-abstract-a / -b / -c | compile-success (blank) / compile-error (`match may not be exhaustive`) / compile-error (`Expr is abstract; it cannot be instantiated`, scalaOptions blank) | blank on -a |
| #a Kotlin object subtype participates in exhaustiveness | sealed-a-kotlin-object-subtype-participates-in-a / -b | compile-success (blank) / compile-error (`match may not be exhaustive`) | blank on -a |
| #a hierarchy with a nested subclass is emitted OPEN | sealed-a-hierarchy-with-a-nested-subclass-is-emitted | compile-error (`value Tree is not a member of kettle.sample`) | wm (expected.warnings: one warning containing `exhaustiveness` and `Leaf`) |
| #the TASTY is really read | sealed-the-tasty-is-really-read-not-silently-ignored | compile-error (`type NeverDeclaredShape is not a member of kettle.sample`, scalaOptions blank) | - |
| MultiFile#subclasses declared in separate files are all discovered | sealedmulti-subclasses-declared-in-separate-files-are-all | compile-success | W + files (Shape/Circle/Square.tasty) + blank |
| #a non-exhaustive match over a multi-file hierarchy | sealedmulti-a-non-exhaustive-match-over-a-multi-file | compile-error (`match may not be exhaustive`) | - |
| #discovery does not depend on source file order | sealedmulti-discovery-does-not-depend-on-source-file-order-a / -b | compile-success (W+blank, root file passed last) / compile-error (W) | W (+blank on -a) |
| #a subclass added in a fourth file | sealedmulti-a-subclass-added-in-a-fourth-file-is-also-a / -b | compile-error (`match may not be exhaustive`, W+files Triangle.tasty) / compile-success (W+files+blank) | W+files (+blank on -b) |
| #the TASTY is really read (multi) | sealedmulti-the-tasty-is-really-read-not-silently-ignored | compile-error (`type NeverDeclaredShape is not a member of kettle.sample`) | - |
| Nested#a root match covering only the intermediate node | sealednested-a-root-match-covering-only-the-intermediate | compile-success | W + blank |
| #a root match expanded into the intermediate node's own leaves | sealednested-a-root-match-expanded-into-the-intermediate | compile-success | blank |
| #expanded but missing one leaf | sealednested-a-root-match-expanded-but-missing-one-leaf-is | compile-error (`match may not be exhaustive`) | - |
| #a match over the intermediate node itself | sealednested-a-match-over-the-intermediate-node-itself-is-a / -b | compile-success (blank) / compile-error (`match may not be exhaustive`) | blank on -a |
| #the intermediate node does not claim its parent's other children | sealednested-the-intermediate-node-does-not-claim-its-parent | compile-error (`Unreachable case`) | - |
| #the TASTY is really read (nested) | sealednested-the-tasty-is-really-read-not-silently-ignored | compile-error (`type NeverDeclaredLeaf is not a member of kettle.sample`) | - |
| NestedSubtype#a scala 3 consumer constructs a nested subtype | nestedsubtype-a-scala-3-consumer-constructs-a-nested-subtype | success (`7`) | - |
| #an exhaustive match over all three nested cases | nestedsubtype-an-exhaustive-match-over-all-three-nested-cases | success (`failure:boom\|success:7\|partial:boom/7`) | - |
| #a match missing one nested case | nestedsubtype-a-match-missing-one-nested-case-is-genuinely | compile-error (`match may not be exhaustive`) | - |
| #applied type arguments on a nested subtype | nestedsubtype-applied-type-arguments-on-a-nested-subtype | compile-error (`Required: kettle.sample.Outcome[String, String]`, scalaOptions blank) | - |
| SealedObjectIdentity#a singleton case returned by a real Kotlin function | sealedobjid-a-singleton-case-returned-by-a-real-kotlin | success (`off`) | W |
| SealedObjectJvm17#a Kotlin object child of a JVM 17+ sealed class | sealedjvm17-a-kotlin-object-child-of-a-jvm-17-sealed-class | success (`kettle.sample.Off$`) | W + jt (jvmTarget=17) |
| #an exhaustive match over the JVM 17+ sealed hierarchy | sealedjvm17-an-exhaustive-match-over-the-jvm-17-sealed | success (`off\|on:5`) | W + jt |
| WhenOverSealed#consumer typechecks cleanly under -Werror | whensealed-a-scala-3-consumer-of-the-when-dispatching | compile-success | - |
| #the Scala 3 caller EXECUTES the Kotlin when dispatch | whensealed-the-scala-3-caller-executes-the-kotlin-when | success (`circle:1.5\|square:2.0`, scalaOptions blank) | - |
| #consumer's own exhaustive match compiles clean | whensealed-a-scala-3-consumer-s-own-exhaustive-match-over | compile-success | - |
| #the same match minus the Square case | whensealed-the-same-match-minus-the-square-case-is | compile-error (`E029`) | - |
| #consumer's own exhaustive match EXECUTES | whensealed-the-scala-3-consumer-s-own-exhaustive-match | success (`circle:1.5\|square:2.0`, scalaOptions blank) | - |

Counts: 33 manifest rows; 29 migrated, 1 split, 3 stays-derive-only; 36 folders created; 36 new PASS factory cases; 0 in-place
FAIL->PASS; 3 BEFORE FAILs (E018 collapsed-Scala family: NestedSubtype exhaustive-match, WhenOver typechecks-cleanly, WhenOver
EXECUTES) removed with their tests and replaced by PASS brace-style fixtures (consumers recovered from `git show 0c221ed1`).

## Residue and kept-in-Kotlin
- Residue (ScalaOracle.compile sites kept): none. All three surviving class files have zero `ScalaOracle.compile(` sites.
- Stays-derive-only (no scalac): SealedHierarchy#a Kotlin sealed interface compiles without crashing (W + Shape/Circle/Square.tasty);
  NestedSubtype#a nested subtype tasty is emitted (W + 12 file checks); WhenOverSealed#a Kotlin when-over-sealed dispatch method
  compiles (W + 4 tasty files). All stay verbatim in Kotlin. SealedHierarchy#a Scala 3 consumer sees a sealed trait is split: the
  TastyInspector assertions (no values/valueOf/fromOrdinal) stay in Kotlin.
- The folder fixtures sealed-a-scala-3..., sealedmulti-... etc. do not duplicate the W/files checks of the stays-derive-only tests unless the original asserted them at that call site.

## Disclosures
- Literal check: all 7 `success` fixtures (`7`, `failure:boom|success:7|partial:boom/7`, `off`, `kettle.sample.Off$`, `off|on:5`, `circle:1.5|square:2.0` x2) passed on the first real run with the original literal pre-filled instead of PLACEHOLDER; the actual equals the original literal in every case (no mismatch).
- Original-test finding: `SealedHierarchyAcceptanceTest#a hierarchy with a nested subclass is emitted OPEN...` claimed the consumer fails because the open type "demands a default case". The real failure is `value Tree is not a member of kettle.sample` (the private nested `Tree.Leaf` is not emitted, so the consumer's `kettle.sample.Tree.Leaf` pattern does not even resolve). The original `assertFalse(success)` passed for that different reason. The fixture pins the real diagnostic; the refuse-to-seal diagnostic itself is pinned stricter (exactly one Kettle warning containing `exhaustiveness` and `Leaf`, versus `any`).
- Negative-compile expected.check substrings are stricter than the originals (`exhaustiv|match` -> `match may not be exhaustive`; `E029`; `Unreachable case`; `is not a member of kettle.sample`; `Expr is abstract; it cannot be instantiated`).
- Scalac options: originals that passed no `options =` (instantiate, tasty-read, applied-type-args, and the two when-EXECUTES consumers) carry `scalaOptions=` (blank).
- Multi-file fixtures: source files are prefixed `1_`, `2_`, ... so the runner's name sort preserves the original compile order (including the root-last order of the order-independence test).
- All new Scala is braced (the originals' indentation-syntax consumers in Task 2 were rewritten with braces).
- Waivers used (5 rows, all `REREAD-NOT-IN-ORIGINAL:blank`): the floor listed `blank` for the whole row but the original asserted blank consumer output only on the compiling leg; diagnosed legs are compile-error folders where blank cannot apply, and the compiling legs carry `blank`.
- Commit body of the second landing commit (c58df3e6) says "13 ... fixture folders"; the correct count is 12 (nestedsubtype 4, sealedobjid 1, sealedjvm17 2, whensealed 5). The first commit body count of 24 is correct.
- Validation: the unfiltered class-restricted run (full resource tree) was done once on the final state, after both tasks' edits, rather than separately between the two commits; a filtered run (only this plan's 37 then-existing folders) was used for iteration. Both commits were landed from that one green state.
- Foreign dirty main-tree files observed at start (none of them owned paths of this plan; all untouched): 67 modified files across buildSrc, docs/FEATURE_PARITY.md, kettle-compiler-plugin src/main (4 files) and src/test, kettle-mapper, kettle-model, kettle-tasty-emitter, kettle-testkit, kettle-util, kettle-metadata-frontend, kettle-consumer, kettle-gradle-plugin; staged: buildSrc/settings.gradle.kts, kettle-testkit ScalaVersion.kt (A) / ScalaVersions.kt (D); 3 untracked. Name matches only: kettle-mapper NestedObjectSealedChildTest.kt and kettle-metadata-frontend DataEnumSealedExtractionTest.kt (not mine). Owned paths were clean in the main tree before and after landing.

## Commands
- Filtered loop (this plan's fixtures only, other folders temporarily parked outside the worktree, restored afterwards): `./gradlew :kettle-compiler-plugin:test --rerun --continue --console=plain --tests ...FactoryTest --tests SealedHierarchyAcceptanceTest --tests NestedSubtypeAcceptanceTest --tests WhenOverSealedAcceptanceTest` -> 5m 2s (the 14 PLACEHOLDER compile-error fixtures failing with real diagnostics in the earlier first run, 23m 23s under concurrent load).
- Final full run (all 188 folders): same command -> BUILD SUCCESSFUL in 18m 53s, factory 188/188, SealedHierarchyAcceptanceTest 2, NestedSubtypeAcceptanceTest 1, WhenOverSealedAcceptanceTest 1.
- `manifest_check.py --final --floor-rev 7248aca7` -> MANIFEST CHECK OK rows=33 waivers=5.
- `cases.py` + `parity_diff.py` -> removed=29 added=36 fail_to_pass=0 unexplained=0.
- Commits: 5fd6e6fd (Task 1), c58df3e6 (Task 2).

## Self-Check: PASSED
Both commits verified on master via `git show --stat`; only owned paths changed; main-tree owned paths refreshed from HEAD and clean.
