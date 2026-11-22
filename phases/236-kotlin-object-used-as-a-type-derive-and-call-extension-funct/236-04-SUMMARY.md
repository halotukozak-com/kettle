# 236-04 Summary: call Kotlin object-typed members from Scala

Status: implementation complete and verified locally; NOT pushed in its rebased form (force push denied, see Blockers).

## Commits (local branch worktree-agent-a58dabafc1a055aa2, rebased on origin/main)
- 480c953ed test: pin module-class overloads for object types
- 4880e47f4 feat: call object-typed members through the object's module class
- b1613abd9 test: call the arrow-collectors object receivers with inferred type arguments
- 31ed3e4f6 style: satisfy ktlint and detekt for the object type overload code
- 7b0f0d018 fix: keep an object singleton type unchanged when comparing overload call shapes
(Below them, rebased: c98b4deda, 3b755eba1, 46e4971a5, d13a62308 from the earlier part of the PR.)
Remote head before this work: 91e011e78; the pushed-but-unrebased head was 3ebe921d6.

## Why CI was red
CI builds the merge of the PR into main. Main gained a `when` over `Scala3TypeRef` in `OverloadCollisionResolution.kt` that is non-exhaustive once `ModuleSingleton` exists, so `kettle-mapper` failed to compile (build and detekt jobs failed, all dependent jobs skipped). The fix needs main's code, so the branch must be rebased onto main (fix commit 7b0f0d018).

## Verified (JUnit XML counts, all 0 failures / 0 errors / 0 skipped)
- Object-as-type fixtures (6 each): 3.9.0, 3.3.9, 3.10.1.
- generic-vc 26, unsup151 270, value-class 54 on each of the three legs (before the rebase).
- ArrowCollectorsObjectTypeTest 2 on each leg (before and after the rebase).
- Emitter: 21 classes / 407 tests on 3.9.0 (before the rebase); after the rebase *ObjectType* 3 classes / 18 tests.
- Mapper after the rebase: 52 classes / 622 tests.
- ktlintCheck, detektMain, detektTest, detektTestFixtures, detektRedPathCheck clean after the rebase. Compile-time exhaustiveness is the test for the mapper fix.

## Parity (what was measured)
Measured: SHA-256 of every entry of the derived arrow-core jar and the derived kotlin-stdlib jar, before (91e011e78) and after.
- arrow-core: jar and all 270 entries byte-identical (no arrow-core member names an object type).
- kotlin-stdlib: 1608 entries, exactly one differs: `kotlin/time/MeasureTime$package$.class` (the `measureTime` and `measureTimedValue` overloads over `TimeSource.Monotonic`). All `.tasty` entries identical. That class is the expected one.
- Not measured: tasty-hash snapshot over the test suites, javap-parity over the modules, test-count diff, detekt budget scripts.

differing outside the list: 0
PR jobs: pending (CI red on the unrebased head, cause above; rebased head not pushed)
legs: 3.3.9 3.9.0 3.10.1 pass (local fixtures and arrow-collectors test)

## Replace versus overload (javap evidence)
In the derived stdlib `MeasureTime$package$` the old descriptor `(Lkotlin/time/TimeSource$Monotonic;Lkotlin/jvm/functions/Function0;)J` is replaced by `(Lkotlin/time/TimeSource$Monotonic$;...)J`; the body does `getstatic TimeSource$Monotonic.INSTANCE` then calls the host method. No old-descriptor overload is kept; no other derived call site names it.

## Deviations and notes
- The expected value in the member fixture is `[1, 2]` (Java list toString), not `List(1, 2)` as the earlier spike value showed.
- Consumer syntax: derived members take type parameters on the extension clause, so the arrow-collectors consumer uses expected types, not explicit type arguments.
- Collision skip: an overload is skipped with a reason when the host method is missing, the descriptor is already declared, or the object class is unreadable or has no INSTANCE.
- Not bridged (still host descriptors): default-argument forwarders, operator aliases, property getters naming an object type.
- Scala subclass overrides of such members are not callable from Kotlin; a returned object is the Scala module singleton, not the host INSTANCE.
- Nested, data-object, interface and overridden-member scope fixtures are not part of this PR.
