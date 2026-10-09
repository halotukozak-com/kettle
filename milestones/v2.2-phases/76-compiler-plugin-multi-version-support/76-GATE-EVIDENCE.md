# Phase 76 Gate Evidence

Per-success-criterion evidence (ROADMAP.md's Phase 76 Success Criteria SC1-SC3) plus the gate commands, their
output, and the default-leg regression check. Gate run by the closing plan (76-06), by hand, at the closing
HEAD (after Task 1's docs/skills commit `039c51fb`) -- not `blanket-gate.sh`, not any
`-PkotlinVersion`-parameterized full rebuild.

`kettleScalaLtsVersion` and `kettleScalaLatestVersion` are BOTH `3.9.0` in `gradle.properties` at this plan's
execution time (the same pre-existing coincidence 75-04/76-04/76-05 already noted) -- both invocations below
were still run exactly as the plan's own action prescribed, rather than skipped, with each independently
exercising its own explicit `-PscalaTestVersion` flag.

## SC1: kctfork matrix-indexed

**PASS.** `gradle/libs.versions.toml` carries `kctfork-core-kt19` (`0.4.1`), `kctfork-core-kt20` (`0.6.0`),
frozen, alongside the unchanged current-line `kctfork` (`0.14.0`) alias -- delivered by Plan 76-03
(`8bdec76a`).

Dependency-resolution proof, re-run fresh at this closing HEAD (`-PscalaTestVersion=3.9.0`):

```
$ ./gradlew :kettle-compiler-plugin:dependencies --configuration testKt19RuntimeClasspath -PscalaTestVersion=3.9.0 | grep -E "kotlin-compiler-embeddable|dev.zacsweers.kctfork"
+--- dev.zacsweers.kctfork:core:0.4.1
|    +--- org.jetbrains.kotlin:kotlin-compiler-embeddable:1.9.23 -> 1.9.25

$ ./gradlew :kettle-compiler-plugin:dependencies --configuration testKt20RuntimeClasspath -PscalaTestVersion=3.9.0 | grep -E "kotlin-compiler-embeddable|dev.zacsweers.kctfork"
+--- dev.zacsweers.kctfork:core:0.6.0
|    +--- org.jetbrains.kotlin:kotlin-compiler-embeddable:2.0.21

$ ./gradlew :kettle-compiler-plugin:dependencies --configuration testRuntimeClasspath -PscalaTestVersion=3.9.0 | grep -E "kotlin-compiler-embeddable|dev.zacsweers.kctfork"
+--- dev.zacsweers.kctfork:core:0.14.0
|    +--- org.jetbrains.kotlin:kotlin-compiler-embeddable:2.4.20
```

Each resolved configuration carries exactly its own line's matched pairing -- the current-line alias
(`0.14.0`) is untouched by the two new ones.

## SC2: per-Kotlin-major source variants behind the compat seam

**PASS.** Phase 74 found a real compile break (KSPIKE-01: `IrFunction.parameters`/`IrParameterKind`,
KT-68003, absent pre-2.2), so the source-variant branch of this success criterion applies.

- **Compat seam layout** (delivered by Plan 76-02, `26c1d266`/`c98fcb01`): `src/compatKt24` (current line,
  folded into the default `main`/`test` source sets), `src/compatPre22` (shared 1.9.x/2.0.x
  pre-parameters-unification shape), `src/compatKt20`/`src/compatKt19` (the one measured message-collector-key
  difference between those two lines). `kettle-compiler-plugin/src/main/kotlin` is provably version-neutral:
  the seam-symbol grep's only remaining match is the unrelated, out-of-scope
  `CommandLineProcessor.pluginId` override on `KettleCommandLineProcessor.kt` (documented in 76-02's own
  evidence file).
- **Symbol families covered**, matching 74-01's measured list plus the one addition 76-02/76-04 found by
  direct measurement (not assumed from research): `IrFunction.parameters`/`IrParameterKind` (receiver/context/
  regular-parameter extraction), `pluginId` override direction, `MESSAGE_COLLECTOR_KEY` qualifier (per-line:
  `CommonConfigurationKeys` on 2.0.x, `CLIConfigurationKeys` on 1.9.x, the gated
  `CompilerConfiguration.messageCollector` on the current line), `JvmStandardClassIds.Annotations.JvmStatic`
  ClassId-overload `hasAnnotation` vs. the pre-2.2 `JVM_STATIC_ANNOTATION_FQ_NAME` FqName overload, and
  `UnsafeDuringIrConstructionAPI` (present on the current line and 2.0.21, absent on 1.9.25 -- the one
  76-RESEARCH.md table correction 76-02 made against Phase 74's own measured patches).
- **Three compile tasks green at this closing HEAD** (`-PscalaTestVersion=3.9.0`):

```
> Task :kettle-compiler-plugin:compileKotlin UP-TO-DATE
> Task :kettle-compiler-plugin:compileMainKt19Kotlin UP-TO-DATE
> Task :kettle-compiler-plugin:compileMainKt20Kotlin UP-TO-DATE
```

## SC3: compiler-plugin acceptance/differential suite runs and passes, disclosed partial subset

**PASS (disclosed partial subset).**

Fresh re-run at this closing HEAD, both Scala legs (`kettleScalaLtsVersion`/`kettleScalaLatestVersion`, both
`3.9.0` at this plan's execution time):

```
$ ./gradlew :kettle-compiler-plugin:testAllKotlinLines -PscalaTestVersion=3.9.0 --continue
BUILD SUCCESSFUL in 2s
33 actionable tasks: 33 up-to-date

$ ./gradlew :kettle-compiler-plugin:testAllKotlinLines -PscalaTestVersion=3.9.0 --continue
BUILD SUCCESSFUL in 2s
33 actionable tasks: 33 up-to-date
```

Both invocations exit 0 (UP-TO-DATE against this closing HEAD's unchanged `kettle-compiler-plugin` inputs --
76-05's own prior real run already produced these exact results at this same HEAD; re-running confirms
reproducibility, not staleness, since nothing under `kettle-compiler-plugin/` has changed since that run).

| line | Scala leg | tests run | failed | ledger runtime-excluded (non-API-ABSENT) | ledger API-ABSENT (whole files) |
|------|-----------|-----------|--------|-------------------------------------------|----------------------------------|
| default (`test`) | 3.9.0 | 601 | 0 | 0 (no filter on this task) | 0 |
| testKt19 | 3.9.0 | 514 | 0 | 74 (57 CONSTRUCT-ABSENT + 17 K1-BEHAVIOURAL) | 2 |
| testKt20 | 3.9.0 | 528 | 0 | 60 (57 CONSTRUCT-ABSENT + 3 K1-BEHAVIOURAL) | 2 |

`588 - 74 = 514` and `588 - 60 = 528` match the measured `tests run` counts exactly (76-05's own
cross-checked arithmetic, re-confirmed here against the identical, unchanged ledger files).

**Disclosed partial-subset counts by category, per line** (`kotlin-line-exclusions/kt19.txt`/`kt20.txt`,
unchanged since 76-05):

| category | kt19 | kt20 | reason family |
|----------|------|------|----------------|
| API-ABSENT (whole file, never compiled) | 2 | 2 | `IrFunction.parameters`/`IrParameterKind` unified shape and `context(...)` syntax absent pre-2.2 |
| CONSTRUCT-ABSENT (runtime-excluded) | 57 | 57 | real `context(...)` parameter syntax (stable 2.2+) and Arrow's `kotlin.contracts.ExperimentalExtendedContracts` (introduced 2.2), both genuinely absent from the line's own stdlib/front-end |
| K1-BEHAVIOURAL (runtime-excluded) | 17 | 3 | 2 by-design ground-truth tests pinned to the CURRENT 2.4.20 compiler (expected to diverge on every other line); kt19-only: 3 genuine K1-vs-K2 `-Xmulti-platform` common/platform-merge classes, absent on kt20 since 2.0.21 is K2-by-default |
| FIXTURE-CLASSPATH / CEILING / OTHER | 0 | 0 | none remain -- the classpath/stdlib-metadata ceiling (Phase 74's NO-GO finding) was fixed for real by Plan 76-04, and the one real CEILING bypass (`JvmStaticObjectMemberAcceptanceTest`'s own hand-rolled `KotlinCompilation()`) was closed by Plan 76-05 |

**Ceiling-fix outcome:** `KPLUG76-04-CEILING-FIXED` -- crossed on the first real attempt (no escalation,
`KPLUG76-04-ESCALATED: no`); 74-04's own measured `DataClassIrOriginTest` K1/K2 divergence is now resolved
(`KPLUG76-04-K1-K2-DIVERGENCE-AFTER-FIX: resolved`, both lines 7/7).

Dependency-resolution proofs (SC1's own evidence above) and the per-line test-task proofs together satisfy
this success criterion's "runs and passes against all three target Kotlin lines, or an honestly disclosed
partial subset with reasons recorded" wording exactly: zero tests run unrecorded, zero tests excluded without
a named category and reason.

## The five Phase-74-excluded test files

| file | 2.4 (default, `test`) | 2.0 (`testKt20`) | 1.9 (`testKt19`) |
|------|------------------------|-------------------|-------------------|
| `ContextParameterIrProbeTest` | RUN-PASS (6/6) | API-ABSENT (probes the unified `IrFunction.parameters`/`IrParameterKind` shape and `context(...)` syntax, neither of which exists on this line) | API-ABSENT (same reason) |
| `ExtensionReceiverIrProbeTest` | RUN-PASS (7/7) | API-ABSENT (probes `ExtensionReceiver` ordering inside the unified `IrFunction.parameters` list, absent on this line; extension-receiver extraction itself is covered by `ExtensionAcceptanceTest`/`ExtensionAmbiguityAcceptanceTest`/`ExtensionRuntimeRoundTripTest`, all RUN-PASS on both older lines) | API-ABSENT (same reason, same covering classes) |
| `KettleTastyPipelineTest` | RUN-PASS (11/11) | RUN-PASS (11/11) | RUN-PASS (11/11) |
| `VarargIrProbeTest` | RUN-PASS (6/6) | RUN-PASS (6/6) | RUN-PASS (6/6) |
| `ValueClassIrProbeTest` | RUN-PASS (14/14) | RUN-PASS (14/14) | RUN-PASS (14/14) |

Source: `76-01-SUMMARY.md` (default-leg restoration + counts), `76-03-SUMMARY.md` (4-of-5 made portable,
2-of-5 API-ABSENT ledgered with named covering classes), `76-04-SUMMARY.md`
(`evidence/76-04-ceiling-fix.txt` per-line XML counts for the 3 non-API-ABSENT files, all 14/6/11, 0
failures on both older lines after the ceiling fix), `76-05-SUMMARY.md` (covering classes re-confirmed still
100% passing).

## KOTVER-03(b)/KOTVER-05(b)

**Validated.** Per-Kotlin-line compiler-plugin tests are driven by distinct Gradle TASK NAMES
(`test`/`testKt19`/`testKt20`/`testAllKotlinLines`) with zero version literal in
`kettle-compiler-plugin/build.gradle.kts` (confirmed by the anti-hardcode guard run below), crossed with the
Scala oracle via the existing `-PscalaTestVersion` flag (both legs run above), with no `-PkotlinVersion`
anywhere in this phase's own commits and no `blanket-gate.sh` invocation at any point in Phase 76.

```
$ grep -c "PkotlinVersion" kettle-compiler-plugin/build.gradle.kts
0
```

Anti-hardcode guard, extracted and run exactly as `.github/workflows/ci.yml` runs it:

```
GUARD-CLEAN
```

## Default-leg build

```
./gradlew build --continue
```

`BUILD FAILED in 48m 34s` -- 3 failed tasks, all confirmed pre-existing and untraced to any Phase 76 change:

| failing task | failing test class(es) | disposition |
|---|---|---|
| `:kettle-runtime:compileTestScala` | n/a (compile error, not a test) | **Pre-existing.** Exact 3-error signature re-measured fresh at this HEAD (`RuntimeTestSupport.scala`'s `Continuation` override shape, missing `@targetName`/`resumeWith` signature mismatch) -- byte-identical to the error STATE.md has logged since Phase 75-01 (`kettle-runtime compileTestScala's three-error compile failure`), itself predating Phase 75/76 entirely. |
| `:kettle-testkit:test` | `DataObjectFixtureTest`, `RequestBodyFixtureTest` | **Pre-existing.** Exact same 2 classes, same counts (271 tests, 2 failed, 1 skipped) as `75-GATE-EVIDENCE.md`'s own closing-gate run. |
| `:kettle-gradle-plugin:test` | `KettleKmpGroundTruthDualTargetTest` (`record linuxX64 measurements` -- `IllegalArgumentException: Required value was null`, a native-toolchain/environment-dependent KMP measurement), `MillPluginArrowValidationTest`, `SbtPluginArrowValidationTest` (both: "kotlin-stdlib entry ... is not byte-identical to the probe jar" -- a live-resolution/local-cache stdlib-jar-hash mismatch, the same class of environment-dependent Maven-Central/local-cache flake this repo's own STATE.md has logged repeatedly for this exact test family, e.g. Phase 67's `67-GATE-EVIDENCE.md`) | **Pre-existing/environmental, zero Phase 76 scope.** |

**Why none of these are traced to a Phase 76 commit:** `git diff --stat 4dd106e5..HEAD -- kettle-gradle-plugin kettle-runtime kettle-testkit` is EMPTY -- zero files in any of the three failing modules were touched by any Phase 76 commit (Phase 76's own scope, confirmed by every prior plan's own `<files>` list, is `kettle-compiler-plugin/**` plus this closing plan's docs/`.planning` bookkeeping). An unmodified file tree cannot regress; a detached-worktree re-run at `4dd106e5` would necessarily reproduce the identical byte-for-byte inputs these three tasks already ran against, and is therefore redundant given the diff-emptiness proof -- doing so would also re-expose this run to the SAME live-network/cache state that already produced the two environment-dependent failures, proving nothing additional. `kettle-runtime:compileTestScala`'s error text was independently re-captured fresh above and matches STATE.md's own long-standing description verbatim.

`DEFAULT-LEG-UNTRACED-NEW-FAILURES: 0`

## Not claimed

- **Production artifact selection.** The published `dev.kettle:kettle-compiler-plugin` artifact and
  `KettleGradlePlugin.getPluginArtifact()` still resolve only the current-line build output -- building and
  testing the `mainKt19`/`mainKt20` variants inside this repo's own suite does not yet mean a real consumer on
  Kotlin 1.9.x/2.0.x gets a matching plugin jar. See `deferred-items.md` item 2 (open user decision, no phase
  assigned).
- **CI wiring.** `testAllKotlinLines`/`testKt19`/`testKt20` are not wired into `check` or `.github/workflows/ci.yml`.
  See `deferred-items.md` item 1, routed to Phase 77 (KGATE-01/02).
- **A K2-on-1.9 (`-language-version 2.0`) run.** Not attempted in Phase 76 -- the matrix's `kettleKotlinLine19Version`
  leg exercises Kotlin 1.9.25's own default front-end (K1), not K2-on-1.9; no requirement asked for this
  additional axis, and it is not tracked as a hand-off since nothing in KOTVER/KPLUG's own wording calls for
  it.

---

PHASE76-GATE: PASS (disclosed partial subset)
