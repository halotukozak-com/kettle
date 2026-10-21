---
phase: 95
slug: kotlinx-serialization-json-json-default-name-collision-fix
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-10-21
---

# Phase 95 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 via Gradle. Scala consumers compiled by `ScalaOracle`/`ConsumerJarOracle.compileAgainst` (scalac 3.9.0, `-Werror` default) and run with `ConsumerJarOracle.run` |
| **Config file** | None dedicated; `kettle-testkit/build.gradle.kts:954-1098,1320` wires `kotlinxSerializationJsonProbe` → `-Dkettle.kotlinxSerializationJsonJvm.files` |
| **Quick run command** | `./gradlew :kettle-mapper:test --tests "*CompanionFactoryRelocation*"` (new) / `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --tests "*DefaultForwarderRuntimeBackingTest*"` |
| **Full suite command** | `./gradlew :kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-testkit:test --rerun --continue` |
| **Estimated runtime** | Not yet measured end-to-end; individual module runs are fast (mapper/emitter unit tests), the real-library proof test and compiler-plugin acceptance test dominate |

---

## Sampling Rate

- **After every task commit:** the module's quick command (mapper or emitter unit tests). For the real-library proof, the single test class with `--rerun`.
- **After every plan wave:** the full suite command above with `--continue` (never without it — a gate without `--continue` stops at the first pre-existing failure), with `~/.kettle/consumer-cache` cleared before any Gradle-plugin-based run.
- **Before `/gsd:verify-work`:** full suite green (or pre-existing failures attributed to the pre-phase base `79209c60`), a cache-cleared fresh derivation of `kotlinx-serialization-json-jvm-1.11.0`, `javap -c` showing `Json$.apply` bodies INVOKESTATIC `JsonKt.Json`/`JsonKt.Json$default`, and an end-to-end RED proof by checking out the fix files at `FIX_SHA~1`.
- **Max feedback latency:** full suite run, estimated well under 600s per module batch.

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 95-01-01 | 01 | 1 | SERFIX-01 (synthetic fixture, RED probes + GREEN controls) | compiler-plugin acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*CompanionFactoryRelocationAcceptanceTest*" --rerun` | ✅ created by this task | ✅ green |
| 95-01-02 | 01 | 1 | SERFIX-01 (SC1/SC2 RED, SC3 GREEN, JsonPrimitive generality, dead forbidden entry) | real-library integration | `./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` | ✅ file exists | ✅ green |
| 95-02-01 | 02 | 1 | SERFIX-01 (backing, RED) | unit | `./gradlew :kettle-tasty-emitter:test --tests "*RuntimeBackingSpecTest*" --tests "*DefaultForwarderRuntimeBackingTest*" --rerun` | ✅ files exist, new cases | ✅ green |
| 95-02-02 | 02 | 1 | SERFIX-01 (backing, GREEN: `DefaultForwarder.hostName` + sidecar round trip) | unit + real-pipeline guard | `./gradlew :kettle-tasty-emitter:test --rerun` ; `./gradlew :kettle-compiler-plugin:test --tests "*DefaultArgument*" --rerun` | ✅ | ✅ green |
| 95-03-01 | 03 | 2 | SERFIX-01 (mapper post-pass, RED) | unit | `./gradlew :kettle-mapper:test --tests "*CompanionFactoryRelocationTest*" --rerun` | ✅ created by this task | ✅ green |
| 95-03-02 | 03 | 2 | SERFIX-01 (mapper post-pass, GREEN) | unit | `./gradlew :kettle-mapper:test --rerun` | ✅ after 95-03-01 | ✅ green |
| 95-03-03 | 03 | 2 | SERFIX-01 (SC1-SC4 end to end GREEN, javap, member-access measurement) | real-library + acceptance | `rm -rf ~/.kettle/consumer-cache && ./gradlew :kettle-compiler-plugin:test --tests "*CompanionFactoryRelocationAcceptanceTest*" --rerun ; ./gradlew :kettle-testkit:test --tests "*KotlinxSerializationJsonRealLibraryConsumerProofTest*" --rerun` | ✅ after 95-01 | ✅ green |
| 95-04-01 | 04 | 3 | SERFIX-01 (RED proof at base, half-revert, regression surface incl. kotlinx-datetime pins, skip-line diffs) | real-library regression | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --rerun` (and one invocation each for `*CoroutinesDatetimeCollisionTest*`, `*AllLibrariesCollisionTest*`, `*JsonReflectiveLibrariesCollisionTest*`, `*Http4kConsumerProofTest*`, `*RequestBodyConsumerProofTest*`, `*KotlinxHtmlRealLibraryConsumerProofTest*`, `*DerivedStdlibSelfConsistencyTest*`) on HEAD and base `79209c60` | ✅ | ✅ green |
| 95-04-02 | 04 | 3 | SERFIX-01 (fresh module gate + attribution) | full suites | one module per invocation, `--rerun --continue`: `:kettle-mapper:test`, `:kettle-tasty-emitter:test`, `:kettle-consumer:test`, `:kettle-compiler-plugin:test`, `:kettle-testkit:test`, `:kettle-coroutines-runtime:test`, `:kettle-gradle-plugin:test`; `:kettle-runtime:compileTestScala` | ✅ | ✅ green (2 pre-existing-cluster plus 2 disclosed network-stall failures, all non-gating) |
| 95-04-03 | 04 | 3 | SERFIX-01 (disclosure + bookkeeping) | docs/grep | `grep -cF "[x] **SERFIX-01**" .planning/REQUIREMENTS.md` | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Premise note (planner, 2026-10-21, from a source read -- not yet measured)

95-RESEARCH.md's SC1 probe `Json.Default.configuration.classDiscriminator` assumes `Default: Json`, as in its
pure-Scala prototype. Kettle's companion handle (`KotlinToScala3Mapper.withCompanionHandle`) is a MEMBER-LESS
nested class extending `java.lang.Object`. After the fix, `Json.Default` should resolve, but its static type may
not expose `Json`'s members. The plans therefore assert SERFIX-01 reachability through `getClass`, identity
(`eq` against the real static `Json.Default` field) and `.asInstanceOf[Json].configuration`. The
member-access spelling is a separate test, and 95-03 Task 3 finalizes it from measurement: it stays a value
assertion if it compiles, and is pinned with the measured fragment if it does not. The handle's type is a
different mechanism and is out of scope here.

---

## Scope Decision (finalized by 95-04)

The mapper post-pass is general: it fires on any same-named facade function plus non-enum companion, never on
`Json` alone. SERFIX-01 is gated on `Json` only. The same-library `JsonPrimitive` probe is a committed
generality test. These adjacent items are out of scope, and every plan's scope guard forbade fixing them:
- Enum companions with a same-named top-level factory (kotlinx-datetime `DayOfWeek`/`Month`). They are excluded
  because the ENUM backing has no forwarders, and they stay as today with no new diagnostic. **Measured**
  (95-04): zero pin flips across all 9 `KotlinxDatetimeConsumerProofTest` methods and all 4 "Toplevel
  definition" markers, base vs head.
- Same-named extension functions, top-level properties, and suspend, context-parameter, operator-alias or
  value-class-mangled-default functions. These stay package-level and get a located `MEMBER_NAME_COLLISION`
  diagnostic.
- A top-level `object Foo` plus `fun Foo(...)`. This pairing is not covered.
- The cross-facade "Toplevel definition" package-merge limit with no companion (Arrow `flatMap`). This is a
  different mechanism.
- The companion handle's member-less type (see Premise note). **Measured** (95-03/95-04): both the synthetic
  fixture and the real jar's member-access probe fail for exactly this reason, pinned as a tripwire, not a
  regression of the name-collision fix itself.
- `kotlin.random.Random.Default` (stdlib) and `kotlinx.coroutines.Job.Key`. The general pass changes them, and
  95-04 measured both as generality evidence (both compile and run on a real JVM, returning the real
  singletons), but they are not gating. Gating (`DerivedStdlibSelfConsistencyTest`) stayed green.
- `JsonObject` Map-style access (a separate phase). That phase also edits
  `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`, so the two phases run one after the other, and the
  second one reads the file fresh.

### Residuals and deviations measured at closure (95-04)

- **`JsonPrimitive`'s 4 value-class-mangled factory overloads (`Byte`/`Short`/`Int`/`Long`) lose their runtime
  backing after relocation** (found by 95-03, confirmed still present and non-gating at closure): a
  `kettle-tasty-emitter` host-name-resolution gap, not a `kettle-mapper` defect, not exercised by any
  committed test. Disclosed in `docs/FEATURE_PARITY.md`.
- **New finding, same mechanism: http4k-core's `PriorityList`'s own vararg factory loses its runtime backing
  after relocation** (found by 95-04's own regression-surface sweep): the emitter's vararg Seq-to-array
  forwarding is scoped to module/package-facade hosts only, not a relocated companion-object host. Not
  exercised by any committed test. Disclosed in `docs/FEATURE_PARITY.md`.
- **Positive side effect, same mechanism in reverse: three http4k companion `@JvmName`-mismatched default
  forwarders (`Body`, `Request` x2, `Response`) that were previously silently skipped are now correctly
  backed**, because `DefaultForwarder.hostName` (95-02) now targets the real host method name instead of the
  wrong Kotlin-source name for these too. Measured, not required by SERFIX-01.
- **Environment-level network stall, not a regression:** `ScalaCliExportMillTest`/`ScalaCliExportSbtTest`
  (kettle-gradle-plugin) failed with a `TimeoutException` against an external host (`repo.scala-lang.org`)
  that a direct `curl` probe independently confirmed hangs at the TLS layer in this session, unrelated to any
  file this phase touches. See `95-GATE-EVIDENCE.md`'s "Investigating" subsection for the full root-cause
  trail.
- Zero kotlinx-datetime pin flips, zero unexplained (class-iii) regression-surface lines, zero change to any
  skip/diagnostic line not already explained by the relocation or the `DefaultForwarder.hostName` fix.

---

## Wave 0 Requirements

- [x] `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionFactoryRelocationTest.kt` (name at the planner's choice) — covers the post-pass contract: enum/no-companion/extension/erasure-collision/empty-facade cases, following `CompanionHandleMappingTest.kt`'s `KModule`-literal style
- [x] New `DefaultForwarder.hostName` cases in `RuntimeBackingSpecTest.kt` (render→parse round trip) and `DefaultForwarderRuntimeBackingTest.kt` (the `$default` INVOKESTATIC uses `hostName`)
- [x] `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt`: the synthetic fixture plus enum/no-companion negative controls
- [x] New SC2, SC3-explicit and `JsonPrimitive` probes in `KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`, the tripwire flip, and the dead `JsonKt$package$.Json` forbidden entry replaced with the real facade name (`Json$package$`)

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Validation Sign-Off

- [x] All tasks have `<automated>` verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references
- [x] No watch-mode flags
- [x] Feedback latency < 600s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-10-22
