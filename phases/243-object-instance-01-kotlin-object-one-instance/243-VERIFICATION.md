---
phase: 243-object-instance-01-kotlin-object-one-instance
verified: 2026-12-09
status: human_needed
verdict: PARTIAL (delivered and green on Scala 3.9.0 here; other legs rest on CI; two "unchanged" claims only partly proven)
score: 4/4 requirements substantively delivered, criterion 1 PASS (3.9.0 run here, other legs via CI), criterion 2 PARTIAL
requirements: [OBJ-01, OBJ-02, OBJ-03, OBJ-04]
---

# Phase 243 (OBJECT-INSTANCE-01) Verification

Verified against `origin/main` d5e6e0004 (merge of PR #404; PR #402 = 3304ab77a) in a detached worktree (removed afterwards). All local runs: Scala 3.9.0 (the default leg), no `-PscalaTestVersion`, filtered with `-Pkettle.fixtureFilter`.

## Cited commits and PRs

| Item | State |
|---|---|
| 6913042d1, ff8ab29e8, 921ccc610, f28530afe, bacdc54e0, e8dade9e9 | all exist (`git cat-file -e`) and are ancestors of origin/main |
| PR #402 | MERGED 2026-12-09T13:01Z |
| 243-03b commit | the SUMMARY lists no hash; the work is `99e28afef` ("Let a constructible class's bare name be its Kotlin companion instance"), on main |
| Issues #369, #380, #381, #396 | all CLOSED |

## Runs (fresh, in the worktree)

| Run | Result |
|---|---|
| `:kettle-compiler-plugin:test PluginDeriveFixtureFactoryTest -Pkettle.fixtureFilter=object` | 102 tests, 0 failed, 0 skipped (JUnit XML). Includes all 32 `object-*` folders and all 16 `objectshape-*` folders (every one of the 48 has its own PASSED line, mode and `-jar` twins both), plus `object-companion-*` (6: identity, members, apply/constructor, each with `-jar`). |
| `:kettle-testkit:test ConsumerFixtureFactoryTest -Pkettle.fixtureFilter=object` | 7 passed, 0 failed: `arrow-object-as-val-none`, `core-registry-object-greet`, `core-registry-object-size`, `data-object-bare-singleton-greet`, `data-object-sealed-sibling-exhaustive-match`, `http4k-bodymode-data-object-match`, `kotlinx-serialization-json-object-map-access` |
| same, filter `koin-core-static` | 1 passed (`koin-core-static-only-component`, the plan 01 failure that plan 02 owned) |
| same, filter `http4k` | 10 passed, 0 failed |
| `:kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test` | 280 / 738 / 1038 tests, 0 failed, 0 skipped. These match the counts in 243-05-SUMMARY exactly. Part of the Gradle run was served from the build cache (6 executed, 6 cached), so some of those results are cache hits of an identical-input run, not re-executions. |

Not re-run: the full plugin-derive suite (summary claim 1424 incl. 1 skipped), the full consumer factory (601), the build-tool plugin suites, the other Scala legs, Kotlin lines, community builds, `GuideDocsTest`, site node tests. The summaries' totals for those are therefore NOT PROVEN by me; CI covers them (below).

## CI on main (d5e6e0004)

- CI workflow: success. Jobs seen green: build, detekt, lint, test-launchers (3.9.0); test-plugin, test-rest, test-gradle-plugin and showcase on 3.3.9, 3.9.0 and 3.10.1; plugin on Kotlin 1.9 through 2.4 on 3.3.9 and 3.9.0 (and 1.9 on 3.10.1, list truncated at 30 rows).
- Community build: success.
- External tools workflow: failure, job "launcher suites", test `KettleGradlePluginFunctionalTest > a project on an older Java toolchain still gets its class files attributed` (Gradle cannot resolve a Java toolchain). The same workflow also failed on bf01e61b7 on 2026-12-08, before PR #402 merged, so it is not caused by this phase. I did not investigate it further.

## Success criteria

| # | Criterion | Verdict | Evidence |
|---|---|---|---|
| 1 | The cases of #369, #380, #381, #396 run correctly in both delivery modes on every Scala leg | PASS on 3.9.0 (run here); other legs PASS only via CI, not re-run | See per-issue rows below. Both delivery modes are covered by `mode=new-plugin-derive` fixtures and their `-jar` twins (derived-jar mode). CI on main is green on 3.3.9, 3.9.0, 3.10.1 for test-plugin, test-rest, test-gradle-plugin, showcase. |
| 2 | `javaClass`, `::class` and kotlinx.serialization of an object are unchanged for Kotlin code | PARTIAL | `object-as-val-matrix` (and `-jar`) rows pass: `11 names` (`kettle.sample.Marker, Marker, kettle.sample.Marker`), `11 sameClass: true`, `11 objectInstance: true` (`Marker::class.objectInstance === Marker`, with kotlin-reflect), `11 sealedSubclasses`. These values are the ordinary Kotlin ones and the Kotlin class bytes are Kotlin's own. BUT: there is no pre-phase baseline run (the row values were first written in the spike commit 58e421423 and never changed since, so they pin the new behaviour, not a before/after comparison). Serialization: the only evidence is `java.io.Serializable` on a `data object` (`11 serialization: false`, `11 serialization-kotlin: false false`, i.e. no `readResolve` and the deserialized copy is not the instance, in Kotlin itself). No fixture serializes a `@Serializable object` with kotlinx.serialization; the `kotlinx-serialization-*` consumer fixtures cover the library's own types, not an object of the user. So "kotlinx.serialization of an object unchanged" is NOT PROVEN by a test. |

Per issue:

| Issue | Case | Fixtures that cover it | Verdict |
|---|---|---|---|
| #369 | Arrow `None` built in Scala is Kotlin's `None` (`fold`, `match`, `eq`) | consumer `arrow-object-as-val-none`, expected `none\|true\|case-none,case-none\|Option.None` | PASS (3.9.0 here) |
| #380 | Scala override taking/returning the object, called from Kotlin | `object-as-type-scala-override`, `-extension-parameter-return-member`, `-nested-data-interface-override` (+ `-jar`), matrix row `7 override: scala-11 true` | PASS (3.9.0 here) |
| #381 | Object passed to Kotlin is Kotlin's instance; sealed `when`; `===` | `object-as-val-matrix` rows 1, 2, 6, `-nested*`, `-nonexhaustive*` (+ `-jar`), consumer `data-object-sealed-sibling-exhaustive-match` | PASS (3.9.0 here) |
| #396 | `object Derived : Base(7, "seven")` used as `Base` (no VerifyError) | matrix row `5 base: 7:seven true` (both modes), `objectshape-companion-extends-class` | PASS (3.9.0 here) |

Wording note: the 243-03 summary's "Not done" list (constructible-class companions, enum companions) was later partly closed by 03b and 04; the final state is the one verified here.

## Requirements

- **OBJ-01** (Kotlin's own instance, objects with nested declarations, Scala override taking or returning an object reached from Kotlin): VERIFIED on 3.9.0. Matrix rows 1-8, `object-as-val-nested*`, `object-as-type-scala-override*`, `arrow-object-as-val-none` pass.
- **OBJ-02** (static members of objects and companions, bare companion name passed to Kotlin): VERIFIED on 3.9.0 with the documented exceptions. `object-static-overloads*`, `object-jvmfield-var*`, `object-companion-identity*`, `object-companion-apply*`, matrix rows `9 jvmstatic`, `9 jvmfield`, `10 bare companion: true true`, consumer `koin-core-static-only-component` pass. The bare name is NOT Kotlin's instance for companions that declare `@JvmStatic`/`const`/`@JvmField`, for classes hosting nested declarations, data/value/sealed classes and enums (documented limits, see OBJ-03). I note that "static members of companions" with `@JvmStatic` therefore work, but through the old companion-module shape.
- **OBJ-03** (remaining shapes work or are documented): VERIFIED. 16 `objectshape-*` folders (both modes) pass: default package, private constructor (and the two rejection fixtures), nested typealias, member named like a nested type, Scala library on a derived jar, companion extending its class. The failures are documented in `docs/guide/unsupported-constructs.md`, "Object and companion shapes": 5 bullets, limits only, no table of fixed behaviour (checked; the two old rows "Passing a Kotlin object from Scala into Kotlin" and "A Scala override of a member that takes a Kotlin object" are gone from docs).
- **OBJ-04** (old second-instance code gone, docs say what changed, main green on every Scala leg): PARTIAL, mostly met.
  - Code: `git grep` on main finds 0 hits for `isModuleOf`, `objectPositions`, `loadModuleInstance`, `resolveSuperInit`, `addPermittedSubclass`, `addFacadeToSealedSupertypes`, `ClassFileEditorSuperInit`, `parentInternalName`, `withSingletonObjects`, `isSingletonCase`, `isNamespaceHandle`, `objectProblem`. The model has `Scala3KotlinObject`/`Scala3KotlinCompanion` kinds and `Scala3ValRole.OBJECT_INSTANCE`. `isKotlinObject` still exists but only as `Scala3ClassDef.kind is Scala3KotlinObject` (a derived property, not the old flag). Residue: `loadHostInstance` remains in `CaseClassModuleForwarders.kt`, which is the case-class companion path (still a legitimate module), and one stale KDoc in `ClassFileEditorTest.kt:254` still names the deleted `ClassFileEditor.SuperCtorArg.HostPrivateField`. The Scala module machinery (`MODULE$`, `Foo$`) is deliberately kept for case-class companions, enums, data/value/sealed classes with a companion and the excluded companion shapes (SingletonDecls.kt still builds a `MODULE$` namespace value). So "second instance code gone" is true for plain Kotlin objects and eligible companions, not for the excluded shapes, which the docs list. 243-05 also kept the erasure overload backing and the module-facade `equals` override and states it did not prove the latter removable.
  - Docs: `docs/guide/features.md` row 13 reads "the Kotlin class plus one stable value that is Kotlin's own instance ... a jar derived by an earlier version has the old `Foo$` shape and must be re-derived; [limits]". VERIFIED.
  - Main green: CI and Community build success on d5e6e0004 on all three legs; External tools "launcher suites" is red, but also red before the merge and on an unrelated Gradle toolchain test.
  - Arrow `None` from the published jar (VALIDATION.md row): covered by the consumer fixture over the real arrow-core derive, not by a separate published-jar check.

## Other findings

- `243-VALIDATION.md` is still `status: draft`, `nyquist_compliant: false`, "Approval: pending"; ROADMAP and REQUIREMENTS still show OBJ-01..04 and Phase 243 as `[ ]`.
- `243-03b-SUMMARY.md` has no commit hash and 243-04/05 summaries have no self-check section.
- Summary test counts: the 1424 / 601 / 1000 totals were not re-run; the unit-test counts (280, 738, 1038) and the object-filtered fixture counts do match.
- PR #404 (value-class getters) did not regress the object fixtures: they all pass on its merge commit.

## Human decision

1. Whether to accept the matrix `java.io.Serializable` rows and the `javaClass`/`::class` rows as "unchanged for Kotlin code", or to add a fixture with a `@Serializable object` (kotlinx.serialization) and a before/after comparison against the pre-phase output.
2. Whether OBJ-04 "second-instance code is gone" counts with the documented retained module shapes (enums, data/value/sealed, `@JvmStatic`/`const`/`@JvmField` companions, hosting classes).
3. Whether to remove the stale `SuperCtorArg` KDoc.
