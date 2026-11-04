# Phase 111: Kotlin 2.2.x Line + Opt-In-Flag Decision - Research

**Researched:** 2026-11-04
**Domain:** Gradle multi-version Kotlin-compiler-plugin test matrix (kctfork-driven), plus one real
preview-language-feature compiler-flag threading decision (`-Xcontext-parameters`)
**Confidence:** HIGH for the Gradle-wiring mechanism, the kctfork/Kotlin pairing, and the compat-seam shape
(all directly verified by real POM fetch and real jar/`javap` inspection during this research); HIGH for the
`-Xcontext-parameters` flag's existence, exact spelling, and stability history (verified against kotlinlang's
own official "What's new" pages, not training-data recall); MEDIUM for the exact final `kt22.txt` exclusion
count (a prediction until the real `testKt22 --rerun` is measured).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KTMATRIX-03 | Kettle tests Kotlin 2.2.x as a new representative line (final patch `2.2.21`, kctfork `0.9.0`), with an explicit, documented decision on whether to thread the `-Xcontext-parameters` opt-in flag (context parameters are Preview, not Stable, on this line) versus leaving the gated construct categories excluded — recorded as a decision, not silently defaulted | Pairing re-verified live against Maven Central (`2.2.21` confirmed the real final 2.2.x patch; kctfork `0.9.0`'s own POM confirmed bundles `kotlin-compiler-embeddable:2.2.20`, a 1-patch override, same shape as the already-proven `2.4.20`→`2.4.21` override). The compat-seam/opt-in question is resolved below by direct jar/`javap` inspection of the real `2.2.21` compiler jar (not assumption): identical shape to `2.1.21`/`2.0.21` — `mainKt22` needs no new compat-seam code. The flag-threading decision itself is resolved below with a concrete recommendation, an exact file/call-site inventory, and a verified mechanism (reusing the already-existing `extraArgs` plumbing in `KettleCompilation`/`KettleEmittedClasspath`), backed by kotlinlang's own official docs on the flag's real stability history (Preview since `2.2.0`, Stable only from `2.4.0`). |
</phase_requirements>

## Summary

This phase is 95% mechanical repetition of Phase 110's own just-proven pattern, and 5% one genuinely new
engineering decision that this research resolves with a concrete recommendation. The mechanical part: `2.2.21`
is confirmed (live Maven Central fetch) as the real final 2.2.x patch, kctfork `0.9.0` is confirmed (live POM
fetch) to bundle `kotlin-compiler-embeddable:2.2.20` (a 1-patch override — the same small gap already proven
safe for `2.4.20`→`2.4.21`), and a direct `javap`/jar-entry inspection of the real `2.2.21` compiler jar (same
methodology Phase 110 used for `2.1.21`) shows its compat-seam and opt-in shape is **byte-identical to
`2.1.21`/`2.0.21`**: `CompilerPluginRegistrar.getPluginId()` is still absent entirely (reuse `compatPre22`'s
`RegistrarCompat.kt`), `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` is still present and ungated (reuse
`compatKt20`'s `MessageCollectorCompat.kt`, same as `mainKt21` already does), `CompilerConfiguration.Internals`
is still absent, and `UnsafeDuringIrConstructionAPI` is still present (same narrower opt-in set as `kt20`/`kt21`,
not `kt24`'s wider set). **`mainKt22` should be wired with the exact same `compatSeamDirs =
listOf("compatPre22", "compatKt20")` and the exact same opt-in lists as `line = "21"`'s call site — zero new
compat-seam code, zero new opt-in markers.** `IrFunction` at `2.2.21` also still carries the same "dual API
transitional window" Phase 110 discovered at `2.1.21` (both the old per-kind accessors AND the new
`getParameters()` property exist) — confirming that finding extends at least one more line, and that `mainKt22`
should keep using the proven old-accessor shape for the exact same reason Phase 110 gave (the construct the new
API exists to serve, `context(...)` parameters, is still gated behind an explicit flag on this line).

The one real decision: whether `testKt22` threads `-Xcontext-parameters` so the ~20 context-parameter-gated
test methods in the shared suite can actually run and pass, or leaves them `CONSTRUCT-ABSENT` the same way
`kt21.txt` does today. This research verified, against kotlinlang's own official docs (not training-data
recall, which turned out to disagree with `kt21.txt`'s own ledger text on this exact point — see Pitfall 1),
that context parameters shipped as explicit **Preview** in Kotlin `2.2.0`, requiring `-Xcontext-parameters` on
the command line or in `compilerOptions.freeCompilerArgs`, and were only promoted to **Stable** (no flag
needed) in Kotlin `2.4.0` — with `2.3.x`'s own "What's new" page naming no change to that status. So `2.2.x`
*and* `2.3.x` (Phase 112, KTMATRIX-04) are both genuinely in the identical Preview state; whatever this phase
decides must carry forward unchanged, exactly as the roadmap already says.

**Primary recommendation: thread the flag.** Every context-parameter fixture in the shared test suite is
compiled through one of six existing, already-generic private helper functions (`extract()`,
`captureIrModule()`, `fixture()`/`memberFixture()`, and three single-call-site helpers in the Suspend/Result
test classes) that already route through `KettleCompilation.compile`/`KettleEmittedClasspath.from`, both of
which **already accept an `extraArgs: List<String>` parameter today** (used right now, unconditionally, for
Arrow's real-source fixture needs: `-Xreturn-value-checker=check`, `-Xmulti-platform`,
`-Xcommon-sources=...`). Threading `-Xcontext-parameters` is additive use of an existing mechanism, not new
engineering — six files, one small edit each. Kettle's own production modules (`kettle-mapper`,
`kettle-runtime`, `kettle-compiler-plugin` itself, seven others) already opt into other Preview/Experimental
compiler flags unconditionally (`-Xcollection-literals`, Experimental since `2.4.0`; `-Xreturn-value-checker=full`,
Experimental since `2.3.0`), so there is no repo-wide policy against Preview flags to honor by declining. Not
threading the flag means `kt22.txt` (and, per KTMATRIX-04, `kt23.txt`) carry roughly 20 excluded testcases
purely because of a flag Kettle's own build already proves comfortable using elsewhere — undercutting the
actual, real claim this test suite exists to make (that Kettle's context-parameter mapping works end to end).
The real cost of threading is small and bounded (see Architecture/Code Examples below for the exact mechanism
and file list) but is NOT zero: it needs a per-line gate (a new system property, mirroring the existing
`kettle.kctfork.stdlibJar` pattern) so the SAME shared helper does not pass an unrecognized/obsolete flag to
lines where the feature is already Stable (current/`kt24`) or where the feature doesn't exist as a flag at
all (`kt19`/`kt20`/`kt21`, where these tests are excluded anyway). This gate's exact mechanics — and whether
`kotlinc` even errors or just warns on an unrecognized `-X` flag — is this phase's own Wave-0 verification
item, not yet measured (see Open Questions).

## Architecture Patterns

### Pattern 1: Reuse `registerKotlinLineTestTask` unchanged — this is call-site five, not a function change

`kettle-compiler-plugin/build.gradle.kts`'s shared `registerKotlinLineTestTask(line, compatSeamDirs,
mainOptIns, testOptIns, embeddableCompilerOnlyAtTestRuntime)` function (built by Phase 110, already serving
four lines) needs **zero signature changes** for the compat-seam/opt-in part of this phase. The fifth call
site is a straight parallel of `line = "21"`'s:

```kotlin
// 2.2.x: same compat-seam/opt-in shape as 2.1.x and 2.0.x, verified via javap against the real 2.2.21 jar
// (CompilerPluginRegistrar.getPluginId() absent, CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY ungated,
// CompilerConfiguration.Internals absent, UnsafeDuringIrConstructionAPI present).
registerKotlinLineTestTask(
    line = "22",
    compatSeamDirs = listOf("compatPre22", "compatKt20"),
    mainOptIns = listOf(unsafeDuringIrConstructionOptIn),
    testOptIns = listOf(unsafeDuringIrConstructionOptIn),
    // embeddableCompilerOnlyAtTestRuntime: verify per kettle-kotlin-compiler-line-onboarding step 7 (see
    // Pitfall 3) before assuming false is correct — do not assume kt22 is exempt from the kt21 classpath bug
    // just because kt20/kt24 were.
)
```

Whether `embeddableCompilerOnlyAtTestRuntime` needs to be `true` for `line = "22"` is **not** resolved by this
research (it requires a real first `testKt22 --rerun` to observe, per the skill's own step 7 — the bug is a
classpath-ORDER accident, not something `javap` on one jar predicts). Flag it for the plan's own Wave 0.

### Pattern 2: Thread `-Xcontext-parameters` through the EXISTING `extraArgs` plumbing, gated by a new per-line system property — not a new Gradle mechanism

Two facts, both verified by reading the real source files in this repository, combine into the recommended
mechanism:

1. `KettleCompilation.compile(...)` and `KettleCompilation.compileFiles(...)` (`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`) already accept `extraArgs: List<String>`,
   appended to `kotlincArguments` unconditionally when non-empty (lines 42, 89–95, 116, 137). `compileFiles`
   already uses this today for Arrow's own real-source multiplatform/return-value-checker needs.
   `KettleEmittedClasspath.from`/`fromFiles` (`KettleEmittedClasspath.kt`) already forward their own
   `extraArgs` parameter straight through to `KettleCompilation.compile`.
2. Every per-line `Test` task already sets line-scoped `-D` system properties via
   `jvmArgumentProviders.add(CommandLineArgumentProvider { ... })` inside `registerKotlinLineTestTask`
   (`-Dkettle.kctfork.stdlibJar`, `-Dkettle.kctfork.reflectJar` today) — a proven, configuration-cache-safe
   per-line signaling channel already exists.

The recommended shape: add one more conditional `-D` line (e.g. `-Dkettle.kctfork.contextParametersFlag=true`)
emitted only from the `line = "22"` (and, per KTMATRIX-04, `line = "23"`) call sites — a new optional Boolean
parameter on `registerKotlinLineTestTask`, defaulted `false`, mirroring exactly how
`embeddableCompilerOnlyAtTestRuntime` was added in Phase 110. Each of the six context-parameter-fixture helper
functions reads `System.getProperty("kettle.kctfork.contextParametersFlag") == "true"` and conditionally
includes `-Xcontext-parameters` in the `extraArgs` list it already builds. This is the same "defaulted Boolean
parameter, opted into only by the new line's call site, proven additive via a before/after diff of the other
lines' resolved classpaths/results" shape Phase 110 already validated once for
`embeddableCompilerOnlyAtTestRuntime` — reuse the pattern, not just the plumbing.

**Why a system property, not a compile-time constant:** the SAME `src/test/kotlin` source compiles into
`testKt19`/`testKt20`/`testKt21`/`testKt22`/`testKt23`/`testKt24`/default `test` — six-to-seven different
source-set compilations of literally the same `.kt` files. A compile-time constant cannot differ per
compilation of the same file; only a runtime signal (system property, exactly like the existing stdlib-jar
override) can make the same compiled test class behave differently depending on which line's `Test` task
executes it.

### Pattern 3: The exact file/call-site inventory for threading the flag (verified by direct read, not estimated)

Every literal `context(...)`-syntax fixture in `kettle-compiler-plugin/src/test/kotlin` routes through exactly
one of these six existing single-call-site (or, for `IrModuleExtractorTest`, single-shared-helper) functions —
confirmed by reading each file directly, not estimated from the ledger alone:

| Test class | Shared helper already used by every context fixture in the file | Underlying call |
|---|---|---|
| `ContextParameterAcceptanceTest` | `fixture(tmp)` / `memberFixture(tmp)` | `KettleEmittedClasspath.from(tmp, "Ctx.kt" to CTX_FIXTURE, ...)` |
| `ContextParameterIrProbeTest` | `captureIrModule(fileName, source)` | `KettleCompilation.compile(fileName to source, onIrModule = ...)` |
| `IrModuleExtractorTest` (6 of its context-parameter tests, lines 772-828, all share one `CONTEXT_SOURCE` constant) | `extract(fileName, source)` | `KettleCompilation.compile(fileName to source)` |
| `SuspendAbiConstructionAcceptanceTest` | one shared private helper (line 111) | `KettleEmittedClasspath.from(tmp, "Suspend.kt" to source.trimIndent())` |
| `SuspendExtensionRuntimeRoundTripTest` | one shared private helper (line 111) | `KettleEmittedClasspath.from(tmp, "SuspendExtension.kt" to source.trimIndent())` |
| `ResultValueClassRuntimeRoundTripTest` | one shared private helper (line 66) | `KettleEmittedClasspath.from(tmp, "OrdinaryResult.kt" to source.trimIndent())` |

Each of these six helpers needs exactly one small edit (add/pass `extraArgs` conditioned on the new system
property). `IrModuleExtractorTest.extract()` is the one helper used by **hundreds** of non-context-parameter
tests in the same file too — its own new `extraArgs` parameter must default to empty so every other call site
in that file is unaffected; only the six context-parameter tests (lines 772-828) pass the conditional flag.
Re-verify this inventory with `grep -n "context(" kettle-compiler-plugin/src/test/kotlin/**/*.kt` at
implementation time in case a test file was added between this research and the plan (this research's own
grep found exactly these six files on 2026-11-04).

### Pattern 4: Arrow's `ExperimentalExtendedContracts` entries are UNRELATED to this decision

`kt21.txt`'s 8 `ArrowEitherAcceptanceTest`/`ArrowExtensionFunctionAcceptanceTest`/etc. entries (the vendored
Arrow `Either.kt`'s `kotlin.contracts.ExperimentalExtendedContracts` usage) are excluded because that
**stdlib API** does not exist at all before Kotlin `2.2` — not because of a compiler flag. Once `kotlin-stdlib`
is forced to `2.2.21` (already required for `mainKt22`/`testKt22` regardless of this phase's own decision), the
API exists and Arrow's own real vendored source (which already carries its own `@OptIn` annotation, being real
published library source) is expected to compile and the corresponding ~8 testcases to pass **unconditionally,
independent of the `-Xcontext-parameters` decision**. Do not conflate these two CONSTRUCT-ABSENT families when
predicting `kt22.txt`'s shape: of `kt21.txt`'s 28 `CONSTRUCT-ABSENT` entries, 8 (Arrow) are expected to
disappear from `kt22.txt` regardless of the flag decision, and ~20 (`context(...)` syntax) are the ones this
phase's decision actually controls.

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|--------------|-----|
| Signaling "this line needs `-Xcontext-parameters`" to shared `src/test/kotlin` code | A new Gradle-only mechanism (e.g. a resource file, a generated Kotlin constant) | A new conditional `-D` system property set from `registerKotlinLineTestTask`'s existing `jvmArgumentProviders`, read via `System.getProperty(...)` in the six helper functions — the exact mechanism already used for `kettle.kctfork.stdlibJar`/`kettle.kctfork.reflectJar` | The SAME compiled test class runs against six-to-seven different lines; only a runtime signal differentiates behavior per invocation, and one already exists and is proven configuration-cache-safe |
| Passing extra compiler args into kctfork's in-process compile | Modifying `kotlincArguments` inside `registerKotlinLineTestTask` (a Gradle-level, per-source-set compiler-options change) | `KettleCompilation.compile`/`compileFiles`'s already-existing `extraArgs: List<String>` parameter | The literal `context(...)` syntax lives inside Kotlin STRING LITERALS compiled by kctfork at TEST RUNTIME, not as real Gradle-compiled `.kt` syntax in `src/test/kotlin` itself — confirmed by reading every one of the six files; a Gradle `compilerOptions.freeCompilerArgs` change on `testKt22`'s own compile task would be a no-op for this purpose (it does not affect what kctfork does inside a running test method) |
| Predicting `mainKt22`'s compat-seam shape from the version number alone | Assuming `2.2.x` needs its own new `compatKt22/` directory because it is numerically between `2.1` and `2.4` | The real jar inspection in this research (Pattern 1): `2.2.21`'s compat-seam/opt-in shape is byte-identical to `2.1.21`'s | Phase 110 already found the "parameters unification happened at 2.2" assumption false once (the dual-API window opened earlier, at `2.1.21`); this research re-verified directly rather than extrapolating a second time |

**Key insight:** The only genuinely new Gradle/code mechanism this phase introduces is the conditional
system-property gate for `-Xcontext-parameters` — everything else (the `registerKotlinLineTestTask` call site,
the `extraArgs` plumbing, the compat-seam choice) is a straight, already-proven pattern applied a fifth time.

## Common Pitfalls

### Pitfall 1: `kt21.txt`'s own ledger text about when context parameters become "stable with no flag" is wrong — do not copy its reasoning forward

**What goes wrong:** `kt21.txt`'s own `CONSTRUCT-ABSENT` entries say the feature is "stable with no flag only
from Kotlin 2.2" (e.g. `ContextParameterAcceptanceTest`'s entry). This research verified directly against
kotlinlang's own official "What's new in Kotlin 2.2" and "What's new in Kotlin 2.3" pages (not training-data
recall) that this is **factually wrong**: context parameters shipped in `2.2.0` as explicit **Preview**,
requiring `-Xcontext-parameters`; `2.3.0`'s own "What's new" page does not mention any change to that status;
only `2.4.0`'s official page states the feature is promoted to **Stable**. `ContextParameterIrProbeTest.kt`'s
own KDoc (measured against the pinned current-line `2.4.0` compiler) independently corroborates this — it
explicitly says "Kotlin 2.4.0 ships context PARAMETERS ... no compiler flag required," consistent with the
verified official timeline, and inconsistent with `kt21.txt`'s "stable ... from Kotlin 2.2" phrasing.

**Why it happens:** `kt21.txt`'s entries were written by inference from the stdlib/IR evidence Phase 110 could
observe directly (the `IrFunction.getParameters()` property existing at `2.1.21`), not from kotlinlang's own
docs — a reasonable-looking but ultimately incorrect extrapolation.

**How to avoid:** When this phase (or Phase 112) writes `kt22.txt`/`kt23.txt` entries for any STILL-excluded
context-parameter testcase (i.e., if the recommendation below is not adopted, or adopted only partially), word
the reason as "Preview since Kotlin 2.2.0, requires the explicit `-Xcontext-parameters` flag; promoted to
Stable only in Kotlin 2.4.0" — not "stable ... from 2.2." Consider fixing `kt21.txt`'s own existing entries'
wording in the same phase, since this phase's own research disproves them directly (a small, disclosed
documentation correction, not a behavior change — the entries' CATEGORY and EXCLUSION are still correct, only
the prose reason is wrong).

**Warning signs:** Any new ledger entry or doc sentence claiming context parameters are "stable from 2.2" —
contradicts the verified official timeline.

### Pitfall 2: Passing `-Xcontext-parameters` unconditionally (not gated per line) risks breaking lines where the flag is unknown or the feature is already Stable

**What goes wrong:** If the flag-threading implementation adds `-Xcontext-parameters` to the six helpers'
`extraArgs` unconditionally (not gated by the new system property), every line that compiles `src/test/kotlin`
would receive it — including `kt24`/default (where the feature is already Stable and the flag's current
behavior at that version is UNVERIFIED: it may be silently accepted as a no-op, may emit a deprecation
warning, or may hard-error as an unrecognized argument) and `kt19`/`kt20`/`kt21` (where these specific tests
are excluded from running at all today, so a flag passed into an `extraArgs` list that is never reached is
harmless — but a careless refactor that also threads it into some OTHER, non-excluded test on those older
lines would not be).

**Why it happens:** It is tempting to simplify the mechanism by skipping the per-line gate ("just always pass
it, it's probably harmless").

**How to avoid:** Implement the per-line system-property gate (Pattern 2) and, as a Wave-0 verification step,
measure directly whether `kotlinc 2.4.21` (and the default `2.5.0-Beta2` line) errors, warns, or silently
accepts `-Xcontext-parameters` once passed — do not assume either outcome. A one-line smoke test (compile a
trivial fixture with and without the flag on the current line, diff the exit code and `messages`) resolves
this cheaply before it can surface as a confusing `testKt24`/default-`test` regression blamed on an unrelated
cause.

**Warning signs:** A `testKt24` or default `test` regression appearing in the SAME commit that threads the
flag for `kt22`, with no other explanation.

### Pitfall 3: The kt21 classpath-collision bug (mass `AbstractMethodError`) may or may not recur on kt22 — verify, do not assume either way

**What goes wrong:** Phase 110 found (and the `kettle-kotlin-compiler-line-onboarding` skill now documents as
step 7) that `testKt21`'s first run failed almost every test with `AbstractMethodError`, root-caused to a
classpath-ORDER accident (the plain `kotlin-compiler` jar's same-named `ComponentRegistrar` winning over
`kotlin-compiler-embeddable`'s, unique to that one line's resolved dependency graph) — fixed via the
`embeddableCompilerOnlyAtTestRuntime` opt-in parameter. Assuming `kt22` either definitely needs the same fix
(because it is "close to" `kt21`) or definitely does not need it (because `kt20`/`kt24` did not) are both
unverified guesses.

**Why it happens:** The bug is a resolved-classpath-order accident specific to exactly which artifacts a given
line's dependency graph happens to pull in — not predictable from the Kotlin version number or from reading
`build.gradle.kts` alone.

**How to avoid:** Per the skill's own step 7: on `testKt22`'s first real `--rerun`, if most tests fail with
`AbstractMethodError`, treat it as this exact classpath-collision class of bug (not a new line-specific
ledger-worthy finding), diagnose via the same `testRuntimeClasspath` ordering check Phase 110 used, and apply
`embeddableCompilerOnlyAtTestRuntime = true` only if the diagnostic confirms it — do not pre-emptively set it
`true` without first observing the failure, and do not skip checking just because `kt20`'s pairing (kctfork
`0.6.0`) didn't need it.

**Warning signs:** `testKt22 --rerun` showing `failures` near the total test count, all with the same
`AbstractMethodError` stack trace through kctfork's `MainComponentRegistrar`.

### Pitfall 4: Never seed `kt22.txt` from a copy of `kt21.txt`, even though the predicted shape is very close

**What goes wrong:** `kt21.txt` and the predicted `kt22.txt` share almost the same shape (same
`K1-BEHAVIOURAL` ground-truth trio minus the multiplatform-merge entries that never applied past `1.9.x`
anyway; the Arrow `CONSTRUCT-ABSENT` entries are expected to disappear; the `context(...)` entries are
expected to either disappear [if the flag is threaded] or persist with corrected wording [if not]) — making it
tempting to copy `kt21.txt` and edit it down, rather than starting empty.

**Why it happens:** The prediction is unusually accurate this time (more so than `kt20.txt`→`kt21.txt` was),
which can create false confidence that copying is safe.

**How to avoid:** Same standing rule as every prior line (`kettle-kotlin-compiler-line-onboarding` step 5,
Pitfalls 4/5 in the milestone-level `PITFALLS.md`): start `kt22.txt` header-only, run `testKt22 --rerun` for
real, and populate every entry from an actually-observed failure's own exception/assertion text — the
prediction above is a planning aid, not a substitute for the real run.

**Warning signs:** `kt22.txt`'s reason text matching `kt21.txt`'s wording verbatim (including the now-known-
incorrect "stable ... from Kotlin 2.2" phrasing from Pitfall 1) without having been re-derived from a fresh
run's own output.

### Pitfall 5: `kotlin-line-exclusions/kt22.txt` and the `kctfork-core-kt22` catalog alias must both exist on disk before the fifth call site is added

**What goes wrong:** Same unconditional, configuration-time read/lookup risk as every prior line (Phase
109/110's own Pitfall 2/4): `readKotlinLineLedger("kt22")` and the `VersionCatalogsExtension.findLibrary`
lookup both fail the Gradle CONFIGURATION phase outright (not a test failure) if either is missing when
`registerKotlinLineTestTask(line = "22", ...)` is added.

**How to avoid:** Create `kotlin-line-exclusions/kt22.txt` (header-only, identical header format to every
existing ledger) and add `kctfork-core-kt22 = { module = "dev.zacsweers.kctfork:core", version = "0.9.0" }` to
`gradle/libs.versions.toml`, plus `kettleKotlinLine22Version=2.2.21` to `gradle.properties`, strictly before
the fifth call site is added to `build.gradle.kts` — same ordering discipline as every prior line.

## Code Examples

### Jar-entry evidence this research's compat-seam/opt-in findings rest on (reproduced 2026-11-04)

```bash
# Confirm 2.2.21 is the real final 2.2.x patch
curl -s https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml \
  | grep -o '<version>2\.2\.[0-9]*</version>'
# -> 2.2.0, 2.2.10, 2.2.20, 2.2.21 (2.2.21 is the last)

# Confirm kctfork 0.9.0's real bundled compiler version
curl -s https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.9.0/core-0.9.0.pom \
  | grep -A2 kotlin-compiler-embeddable
# -> 2.2.20 (a 1-patch override to 2.2.21, same shape as the proven 2.4.20->2.4.21 override)

# Download the real jar and check opt-in markers
curl -s -o kotlin-compiler-2.2.21.jar \
  https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/2.2.21/kotlin-compiler-2.2.21.jar
unzip -l kotlin-compiler-2.2.21.jar | grep -i "CompilerConfiguration\$Internals\|UnsafeDuringIrConstructionAPI\|MessageCollectorAccess"
# -> UnsafeDuringIrConstructionAPI present; CompilerConfiguration$Internals and MessageCollectorAccess both ABSENT

# Check pluginId / message collector / parameter-accessor shapes via javap
unzip -o -q kotlin-compiler-2.2.21.jar \
  org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.class \
  org/jetbrains/kotlin/config/CommonConfigurationKeys.class \
  org/jetbrains/kotlin/ir/declarations/IrFunction.class
javap -p org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.class   # no pluginId member at all
javap -p org/jetbrains/kotlin/config/CommonConfigurationKeys.class | grep -i message  # MESSAGE_COLLECTOR_KEY present
javap -p org/jetbrains/kotlin/ir/declarations/IrFunction.class | grep -i parameter    # BOTH old + new getParameters()
```

### The existing `extraArgs` mechanism this phase's recommendation reuses (already in production, unchanged)

```kotlin
// kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt (existing, real)
fun compile(
    vararg sources: Pair<String, String>,
    workingDir: File? = null,
    outputDir: File? = null,
    onIrModule: (IrModuleFragment) -> Unit = {},
    jvmTarget: String? = null,
    extraArgs: List<String> = [],   // <- already exists; this phase's flag rides this parameter
): KettleCompilationResult = ...
```

### Recommended per-helper change shape (one of six, illustrative — not yet made)

```kotlin
// ContextParameterIrProbeTest.kt's captureIrModule, illustrative shape:
private fun captureIrModule(fileName: String, source: String): IrModuleFragment {
    val extraArgs = if (System.getProperty("kettle.kctfork.contextParametersFlag") == "true") {
        listOf("-Xcontext-parameters")
    } else {
        emptyList()
    }
    var captured: IrModuleFragment? = null
    val result = KettleCompilation.compile(fileName to source, onIrModule = { captured = it }, extraArgs = extraArgs)
    check(result.success) { "reference compile failed:\n" + result.messages }
    return captured ?: error("onIrModule never fired for fixture $fileName")
}
```

## State of the Art

| Old approach | Current approach | When changed | Impact |
|---------------|-------------------|---------------|--------|
| Milestone-level assumption: "parameters unification...introduced in Kotlin 2.2" treated as the single hard cliff where `context(...)` becomes usable | Phase 110 found the IR-API dual window opens earlier (`2.1.21`); this phase's own jar evidence confirms the SAME dual window still exists at `2.2.21` too — the real language-level gate (Preview, needs `-Xcontext-parameters`) is independent of when the underlying IR shape exists | This research, 2026-11-04 (building on Phase 110's 2026-11-04 finding) | `mainKt22` needs no new compat-seam work; the only real `2.2.x`-specific decision is the flag, not the IR shape |
| `kt21.txt`'s own stated belief that context parameters are "stable ... from Kotlin 2.2" | Verified false against kotlinlang's own official docs: Preview from `2.2.0`, Stable only from `2.4.0`, unchanged through `2.3.x` | Discovered this research session (2026-11-04), via WebFetch of `kotlinlang.org/docs/whatsnew22.html`/`whatsnew23.html`/`whatsnew24.html` | `kt22.txt`/`kt23.txt` (and ideally a correction to `kt21.txt`) must not repeat this specific factual error in their own reason text |

## Open Questions

1. **Does `testKt22` need `embeddableCompilerOnlyAtTestRuntime = true`?**
   - What we know: the `kt21` classpath-collision bug was a resolved-dependency-graph accident, not
     predictable from the Kotlin version number (Pitfall 3).
   - What's unclear: whether `kt22`'s own dependency graph (kctfork `0.9.0` + forced `kotlin-compiler:2.2.21`)
     collides the same way.
   - Recommendation: default `false` at the call site; watch the FIRST real `testKt22 --rerun` for mass
     `AbstractMethodError`; apply the fix only if observed, per the skill's own step 7.

2. **Does `kotlinc` on the current/`kt24` line error, warn, or silently accept an unrecognized/obsolete
   `-Xcontext-parameters` flag, now that the feature is Stable there?**
   - What we know: nothing — this specific behavior is unverified by any source read during this research.
   - What's unclear: whether the per-line system-property gate (Pattern 2) is strictly load-bearing (i.e.,
     whether omitting it would actually break `kt24`/default) or merely defensive.
   - Recommendation: implement the gate regardless (cheap, and removes the question entirely), but also run
     the one-line smoke measurement described in Pitfall 2 so the plan's own evidence file states the real
     answer rather than leaving it assumed.

3. **Should `kt21.txt`'s existing, now-known-incorrect "stable ... from Kotlin 2.2" wording be corrected in
   this phase, or left as Phase 110's own artifact?**
   - What we know: the CATEGORY and EXCLUSION in those entries are still correct; only the prose reason's
     stated stabilization version is wrong.
   - What's unclear: whether touching a prior phase's closed ledger file is in scope for this phase or should
     be a separate, disclosed correction.
   - Recommendation: correct it in this phase as a small, explicitly disclosed documentation fix (not a
     behavior change) — the alternative (leaving a known-wrong fact in a load-bearing ledger file that Phase
     112 will read next) is worse than a one-phase-early fix.

4. **Exact final `kt22.txt` shape once `testKt22 --rerun` is measured for real.**
   - What we know (prediction only): the 8 Arrow `ExperimentalExtendedContracts` entries should disappear
     unconditionally (Pattern 4); the ~20 `context(...)` entries either disappear (if the flag is threaded) or
     persist with corrected wording (if not, per Pitfall 1); the 3 `K1-BEHAVIOURAL` ground-truth entries are
     expected to persist (they are pinned to the CURRENT compiler's own bytecode-emission detail, not a K1-vs-K2
     split, per the milestone-level `PITFALLS.md` Pitfall 4).
   - What's unclear: whether anything else differs — this is only knowable from the real run.
   - Recommendation: standard Wave-0/measured-ledger discipline applies unchanged; this is not a gap to
     resolve before planning, just a reminder not to treat the prediction as the deliverable.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file; `useJUnitPlatform()` via `configureKettlePluginTest()`, unchanged by this phase) |
| Quick run command | `./gradlew :kettle-compiler-plugin:testKt22 --tests 'ContextParameterAcceptanceTest' --rerun` (once the task exists) |
| Full suite command | `./gradlew :kettle-compiler-plugin:testKt22 --rerun` (background + bounded poll, per `kettle-gradle-build-hygiene`) |

### Phase Requirements -> Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| KTMATRIX-03 | `testKt22` compiles and runs the full shared `src/test/kotlin` suite against Kotlin `2.2.21` paired with kctfork `0.9.0`, via the shared `registerKotlinLineTestTask` function, with a real measured pass/exclude count | integration (whole-suite Gradle `Test` task, in-process kctfork compiler, real JVM) | `./gradlew :kettle-compiler-plugin:testKt22 --rerun` | ❌ Wave 0 — the task itself does not exist yet |
| KTMATRIX-03 | The six context-parameter-fixture helpers correctly gate `-Xcontext-parameters` per line (present only when `kettle.kctfork.contextParametersFlag=true`, absent otherwise), proven by a diff of `testKt19`/`testKt20`/`testKt21`/`testKt24`/default `test` results before and after this phase's change | integration (whole-suite re-run, JUnit XML diffed against each line's own established baseline) | `./gradlew :kettle-compiler-plugin:testKt19 --rerun`, `:testKt20 --rerun`, `:testKt21 --rerun`, `:testKt24 --rerun`, `:test --rerun` (each, compared against its own pre-this-phase baseline) | ✅ tasks already exist; this phase re-verifies, does not create |
| KTMATRIX-03 | `kotlin-line-exclusions/kt22.txt` exists as its own empirically-populated ledger (not copied from `kt21.txt`), and the opt-in-flag decision is recorded in a durable location (a code comment at the new Boolean parameter's own definition site, plus `kt22.txt`'s own header or a `docs/COMPATIBILITY.md` note) | structural/doc review | `grep -n "contextParametersFlag\|Xcontext-parameters" kettle-compiler-plugin/build.gradle.kts kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/*.kt` should show the decision recorded at the mechanism's own definition site, not only inferred from ledger contents | ❌ Wave 0 — the ledger and the decision's own documentation do not exist yet |

### Sampling Rate

- **Per task commit (line wiring step):** After adding the `line = "22"` call site, `./gradlew
  :kettle-compiler-plugin:testKt22 --rerun` once to get the FIRST real signal (expect mass `AbstractMethodError`
  as a possibility per Pitfall 3, not a crash).
- **Per task commit (flag-threading step):** After implementing the system-property gate and the six helper
  edits, re-run `testKt22` (flag on) AND `testKt19`/`testKt20`/`testKt21`/`testKt24`/default `test` (flag off
  for all of these), diffing each of the latter five against its own pre-change baseline — the flag must be a
  no-op for every line except `kt22`.
- **Per wave merge / phase gate:** Re-run all now-five lines (`19`/`20`/`21`/`22`/`24`) plus default `test`
  fresh, citing JUnit XML counts for all in the closing summary (per `kettle-gradle-build-hygiene`'s standing
  rule — confirm from `build/test-results`, not console output). Re-run the configuration-cache check on at
  least `testKt22` and one other line, since the new Boolean parameter and `jvmArgumentProviders` edit are
  exactly the kind of change that rule singles out.
- **Phase gate:** `testKt22` green (or every exclusion in `kt22.txt` carrying a real, reviewed,
  non-Kettle-bug reason), the four pre-existing lines' and default `test`'s counts unchanged, and the
  opt-in-flag decision documented in a durable, discoverable location — before `/gsd:verify-work`.

### Wave 0 Gaps

- [ ] `gradle.properties` — add `kettleKotlinLine22Version=2.2.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt22 = { module = "dev.zacsweers.kctfork:core", version = "0.9.0" }`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt` — create, header-only, zero entries (must exist
      before the fifth call site can reference it)
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add the `line = "22"` call site (Pattern 1); add the new
      defaulted `threadContextParametersFlag: Boolean = false`-shaped parameter (or equivalent) plus its
      `-D` emission (Pattern 2), opted into only by `line = "22"`
- [ ] Six test-helper files — thread the conditional `extraArgs` (Pattern 3): `ContextParameterAcceptanceTest.kt`,
      `ContextParameterIrProbeTest.kt`, `IrModuleExtractorTest.kt` (its `extract()` helper only), `SuspendAbiConstructionAcceptanceTest.kt`, `SuspendExtensionRuntimeRoundTripTest.kt`, `ResultValueClassRuntimeRoundTripTest.kt`
- [ ] A one-line smoke measurement answering Open Question 2 (does `kotlinc` on `kt24`/default error/warn/
      accept `-Xcontext-parameters` silently) — cheap, removes an open unknown before it can surface as a
      confusing regression

*(Framework itself — JUnit 5 via Gradle `Test` tasks — is already fully present; these gaps are all phase-specific wiring/content, not framework installation.)*

## Sources

### Primary (HIGH confidence)
- `https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml` (direct fetch,
  2026-11-04) — confirmed `2.2.21` is the real final 2.2.x patch
- `https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.9.0/core-0.9.0.pom` (direct fetch, 2026-11-04) —
  confirmed bundles `kotlin-compiler-embeddable:2.2.20`/`kotlin-stdlib:2.2.20`
- `https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/maven-metadata.xml` (direct fetch, 2026-11-04) —
  confirmed `0.14.0` remains the newest kctfork release; no `0.9.x` successor exists between `0.9.0` and
  `0.10.0`
- `kotlin-compiler-2.2.21.jar` (downloaded directly, 2026-11-04) — `unzip -l`/`javap -p` inspection of
  `CompilerPluginRegistrar`, `CommonConfigurationKeys`, `IrFunction`; confirmed byte-identical compat-seam/
  opt-in shape to `2.1.21`
- `https://kotlinlang.org/docs/whatsnew22.html` (WebFetch, 2026-11-04) — confirmed the exact
  `-Xcontext-parameters` flag spelling, its Gradle `freeCompilerArgs` form, and its "Preview" (not Stable)
  status in Kotlin `2.2.0`, including the note that combining it with `-Xcontext-receivers` is an error
- `https://kotlinlang.org/docs/whatsnew23.html` (WebFetch, 2026-11-04) — confirmed no mention of context
  parameters changing status in `2.3.0` (the only related entry is the unrelated "context-sensitive
  resolution" feature, still Experimental)
- This repository's own files, read directly: `kettle-compiler-plugin/build.gradle.kts`,
  `gradle.properties`, `gradle/libs.versions.toml`, `kettle-compiler-plugin/kotlin-line-exclusions/kt21.txt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleEmittedClasspath.kt`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/{ContextParameterAcceptanceTest,
  ContextParameterIrProbeTest, IrModuleExtractorTest, SuspendAbiConstructionAcceptanceTest,
  SuspendExtensionRuntimeRoundTripTest, ResultValueClassRuntimeRoundTripTest}.kt`,
  `.planning/phases/110-kotlin-2-1-gradle-wiring-parametrization/110-RESEARCH.md`,
  `110-02-SUMMARY.md`, `110-04-SUMMARY.md`, `110-GATE-EVIDENCE.md`,
  `.claude/skills/kettle-kotlin-compiler-line-onboarding/SKILL.md`,
  `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `docs/COMPATIBILITY.md`

### Secondary (MEDIUM confidence)
- `https://alternativeto.net/news/2026/6/kotlin-2-4-lands-with-stable-context-parameters-...` and
  `https://t.me/s/TheDailyKotlin/543` (WebSearch results, 2026-11-04) — corroborating but non-official
  sources on the Preview→Stable timeline; used only to triangulate, not as the primary claim (the official
  kotlinlang WebFetch results above are the primary evidence)

### Tertiary (LOW confidence)
- None relied upon for any load-bearing claim in this document.

## Metadata

**Confidence breakdown:**
- Standard stack / pairing: HIGH — both `2.2.21` and kctfork `0.9.0`'s bundled compiler version were
  confirmed by live Maven Central / POM fetch, not changelog prose.
- Architecture (compat seam, opt-in set): HIGH — confirmed by direct `javap`/jar-entry inspection of the real
  `2.2.21` jar, not extrapolated from the version number.
- The flag-threading decision's factual basis (Preview vs. Stable timeline): HIGH — confirmed against
  kotlinlang's own official docs, which also DISPROVED one claim in this repo's own `kt21.txt` ledger text.
- The flag-threading decision's mechanism (system-property gate, six-file inventory): HIGH for the file
  inventory (read directly) and the existing `extraArgs` plumbing (read directly); MEDIUM for whether the
  per-line gate is strictly necessary vs. merely defensive (Open Question 2, not yet measured).
- Exact `kt22.txt` final contents: MEDIUM — a well-grounded prediction, not yet a measured fact.

**Research date:** 2026-11-04
**Valid until:** Kotlin ships continuously; re-verify the `2.2.21`/kctfork-`0.9.0` pairing and the
`-Xcontext-parameters` stability claim against live sources if this research is consulted more than ~30 days
after the date above, per this project's own standing "verify at implementation time" discipline.

---
*Research completed: 2026-11-04*
*Ready for planning: yes*
