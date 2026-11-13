# Phase 47: JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04) - Research

**Researched:** 2026-09-22
**Domain:** Gradle 9.6.1 `Test` task execution economics, JUnit Platform 1.14.4 / Jupiter 5.14.4 parallel
execution configuration, JVM fork cost decomposition, Apple Silicon / Rosetta 2 JVM translation
**Confidence:** HIGH (every claim below is backed by a real measurement taken in this checkout today;
nothing is quoted from training data)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

*(CONTEXT.md records no locked decisions — the `<decisions>` block contains only a Claude's Discretion
section, reproduced below verbatim.)*

### Claude's Discretion

> All implementation choices are at Claude's discretion — pure infrastructure/measurement phase, matching
> Phase 44/45/46's own treatment. Every ROADMAP success criterion is a technical, mechanically-verifiable
> outcome (a real measured comparison, a named lever if one works, an honest negative finding if none does).
> No user-facing behavior. The exact second measurement methodology, and whether to pursue a fix at all once
> research clarifies the real ceiling, are technical judgment calls, not user preference — this phase is
> explicitly allowed to conclude "no genuine win is achievable" as a valid, complete outcome per its own SC3,
> mirroring Phase 46's NO-GO precedent.

### Deferred Ideas (OUT OF SCOPE)

> - Widening the three-module scope to include modules with heavier test suites — explicitly out of scope;
>   Phase 45/ROADMAP already locked this exact three-module boundary and widening it would be scope creep on
>   a gap-closure phase, not a genuine fix to the measured claim.

### Additional hard constraints carried in from CONTEXT.md `<code_context>`

- `kettle-gradle-plugin/build.gradle.kts:301`'s `systemProperty("junit.jupiter.execution.parallel.enabled",
  "false")` is untouchable (SC4). **Verified today: still line 301, still `"false"`, byte-unchanged.**
- Phase 45's escalation (`mode.default=concurrent`, method-level parallelism) is already eliminated —
  do not retry. This research did not retry it.
- Configuration cache is flag-only; do not assume `--configuration-cache` works for a full `check`.

</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description (from REQUIREMENTS.md:51) | Research Support |
|----|---------------------------------------|------------------|
| SPEED-04 | "JUnit5 parallel test execution is enabled for `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`, with `kettle-gradle-plugin` and `kettle-testkit`/`kettle-compiler-plugin` explicitly excluded per their own documented reasons" — currently Pending because SC2's `PARALLEL-SPEEDUP-RATIO: 0.95` is a ~5% slowdown | §Summary + §Measurement Results establish that the *committed configuration is already correct and already delivers a genuine reduction*; the 0.95 is an artifact of the JVM Phase 45 measured on. §Recommended Approach gives the exact second measurement that closes SC1/SC2, and §Don't Hand-Roll names the four candidate levers that were measured and rejected. |

### ROADMAP Phase 47 goal and success criteria (quoted verbatim, `.planning/ROADMAP.md:425-450`)

> ### Phase 47: JUnit5 Parallel Wall-Clock Gap Closure (SPEED-04)
> **Goal**: A real, measured wall-clock reduction is achieved for `kettle-model`/`kettle-mapper`/
> `kettle-metadata-frontend`'s test execution — either by finding a genuine lever that makes JUnit5
> class-level parallelism actually pay off at these three modules' current test-suite sizes, or by
> conclusively determining (via a second, independently-designed measurement) that no such lever exists at
> today's suite sizes, and recording that honestly rather than leaving SC2 unresolved. Does not expand the
> three-module scope Phase 45 locked in, and does not touch `kettle-gradle-plugin`'s sequential exclusion.
> **Depends on**: Phase 45 (inherits its JUnit5-parallel configuration and `45-GATE-EVIDENCE.md`'s SC2
> measurement — `PARALLEL-SPEEDUP-RATIO: 0.95` on the Test-task-own-duration metric, order-balanced,
> warmed, single-JVM methodology).
> **Requirements**: SPEED-04
> **Success Criteria** (what must be TRUE):
>   1. A real, measured wall-clock comparison (following or improving on 45-02's own order-balanced/warmed
>      methodology) shows either a genuine reduction for the three target modules' test execution, or
>      definitively rules one out via a second, materially different measurement approach (not just a
>      re-run of the same method hoping for a different number).
>   2. If a genuine reduction is found: the specific lever (worker count, `forkEvery`, JVM args, or similar)
>      is named, implemented, and re-verified with N=5 repeat-execution showing zero new flakes, matching
>      Phase 45's own flake-safety bar.
>   3. If no genuine reduction is achievable: this is recorded as an honest, well-evidenced finding (not a
>      forced tick), with the specific reason (workload too small for thread-pool overhead to pay off, or
>      whatever the real measurement shows) — "measured, not forced" applies to a NO result here exactly as
>      it did to Phase 46's NO-GO.
>   4. `kettle-gradle-plugin`'s sequential exclusion (`build.gradle.kts:301`,
>      `systemProperty("junit.jupiter.execution.parallel.enabled", "false")`) remains byte-unchanged.

</phase_requirements>

## Summary

**The 0.95 slowdown Phase 45 measured is real, is reproducible, and is an artifact of the JVM it was
measured on — not of the JUnit5 configuration.** Gradle's toolchain auto-detection on this machine resolves
`jvmToolchain(21)` to `/usr/local/Cellar/openjdk@21/21.0.10` — a **Homebrew x86_64 JDK running under
Rosetta 2 translation on an Apple M2 Pro** (confirmed by `./gradlew javaToolchains`, which prints
`Architecture: x86_64 · Detected by: Current JVM` for the only detected JDK 21, on a host where
`sysctl hw.optional.arm64 = 1`). A native aarch64 JDK 21.0.11 is installed at
`/opt/homebrew/Cellar/openjdk@21/21.0.11` but is **not** registered in `/Library/Java/JavaVirtualMachines`,
so neither `/usr/libexec/java_home` nor Gradle's auto-detection sees it.

Running the *identical, byte-unchanged committed configuration* on that native JDK flips the result
decisively. Across 18 order-balanced, warmed runs (9 sequential / 9 parallel) on the native JVM, the sum of
the three modules' own `Test`-task durations was **1.582 s sequential vs 1.370 s parallel — a ratio of
1.155, with zero overlap between the two sample ranges** (sequential 1.552–1.615, parallel 1.350–1.407).
The in-JVM test span compressed from 0.501 s to 0.255 s — parallelism does roughly 2x of real work
compression. On the Rosetta JVM the same 18-run comparison compresses the span by 0% (2.220 s → 2.316 s)
and the ratio is 0.93; under Phase 45's exact invocation settings it is 0.88–0.91, reproducing (and
slightly exceeding) their 0.95.

Corroboration that architecture is the cause, not JDK patch level: the Rosetta JDK 21.0.10 is **3.3x slower
on bare `java -version` startup** (0.080 s vs 0.024 s median of 5) and **3.5x slower on a JIT-heavy compute
loop** (73 ms vs 20 ms) than the native JDK 21.0.11 on the same host. That 3.3–3.5x factor is exactly the
gap seen in the Test-task numbers (6.57 s vs 1.58 s for the same 481 tests). Rosetta 2's cost profile —
re-translation of JIT-emitted code plus x86-TSO memory-ordering emulation, which penalises multi-threaded
code specifically — is precisely the shape that turns a thread-pool win into a thread-pool loss.

Separately, and independently useful: a fixed-cost decomposition proves how little headroom exists on
*either* JVM. Running exactly **one** test class per module (JVM still forked, JUnit Platform discovery
still full) costs **5.03 s** of Test-task time on the Rosetta JVM against **6.57 s** for all 45 classes /
481 tests — so **~76% of the Test-task duration is fixed fork + discovery + teardown cost that no
parallelism can touch**. `forkEvery = 1` (45 JVMs) costs **85.8 s**, a 13x slowdown, pinning the marginal
cost of an extra test JVM at ~2.2 s. Every candidate lever that *adds* JVMs is therefore structurally
doomed; the only compressible component is the ~1.5 s (Rosetta) / ~0.50 s (native) of real in-JVM test span.

**Primary recommendation:** Do **not** change the JUnit5 configuration — it is already at the measured
optimum. Close SC1/SC2 by re-running 45-02's methodology on a native-architecture JDK, recording the test
JVM's `os.arch` as an explicit, verified precondition of the measurement, and publishing the Rosetta finding
as the named root cause of the 0.95. The "lever" is `org.gradle.java.installations.paths` / `JAVA_HOME`
pointing at a native JDK — a JVM-selection lever, squarely inside SC2's "JVM args, or similar".

## Measurement Environment

| Property | Value |
|----------|-------|
| Host | Apple M2 Pro, 10 logical CPUs (`hw.perflevel0.logicalcpu` = 6 P-cores, `hw.perflevel1.logicalcpu` = 4 E-cores), macOS 27.0 (`hw.optional.arm64` = 1) |
| Gradle | 9.6.1 (`org.gradle.parallel=true`, `org.gradle.caching=true`, configuration cache NOT enabled) |
| JUnit | Jupiter 5.14.4 / Platform 1.14.4 (`gradle/libs.versions.toml:40-41`) |
| Toolchain request | `kotlin { jvmToolchain(21) }` in all three target modules |
| JDK actually selected (**Rosetta leg**) | `/usr/local/Cellar/openjdk@21/21.0.10/...` — `os.arch=x86_64`, `Detected by: Current JVM` |
| JDK used for the native leg | `/opt/homebrew/Cellar/openjdk@21/21.0.11/...` — `os.arch=aarch64`, **not auto-detected**; selected via `JAVA_HOME=` for the whole invocation, confirmed reaching the `Test` task (`javaLauncher.metadata.installationPath` probe printed the `/opt/homebrew` path) |
| Git HEAD during all runs | `a61d176c97f77c614aa70d3f182cee5872bc64b4`, working tree clean of source changes throughout |
| Primary metric | Sum of `:kettle-model:test` + `:kettle-mapper:test` + `:kettle-metadata-frontend:test` own durations, read from each run's own `build/reports/profile/profile-*.html` "Task Execution" table — **the same primary metric Phase 45 used** |
| Secondary metric | `span` = (max `<testsuite>` end) − (min `<testsuite>` start) per module from the real JUnit XML — the true in-JVM wall-clock of test execution, valid under both sequential and concurrent execution (unlike summed `time=`, which double-counts under concurrency; this is the control Phase 45 saw inflate 6.8x) |
| Invocation | `./gradlew :kettle-model:test --rerun :kettle-mapper:test --rerun :kettle-metadata-frontend:test --rerun --profile [--no-parallel]` — `--rerun` (per-task) instead of `--rerun-tasks` so upstream compile/jar noise is excluded; only the 3 Test tasks execute (`30 actionable tasks: 3 executed, 27 up-to-date`) |
| Test counts, every run | 7 + 23 + 15 = 45 classes, 139 + 254 + 88 = 481 tests — verified per run from XML, identical on every leg |
| Runs performed | 89 real Gradle invocations, all `BUILD SUCCESSFUL` / exit 0 |

**Zero source files were modified.** All configuration variants were applied through Gradle **init scripts**
(`-I`), which overlay `Test` task system properties without touching any `build.gradle.kts`. The init-script
pattern that actually works is given in §Code Examples — the naive one silently does nothing.

## Measurement Results

### A. Rosetta x86_64 JVM, isolated (`--no-parallel`) — sum of the 3 Test-task durations

| Config | N | Median (s) | min–max | span median (s) | Ratio vs SEQ |
|--------|---|-----------|---------|-----------------|--------------|
| **SEQ** (`parallel.enabled=false`) | 6 | **6.566** | 6.421–6.742 | 2.220 | 1.00 |
| **DYN** (committed: `strategy=dynamic`) | 6 | 7.085 | 6.829–7.790 | 2.316 | **0.93** |
| F2 (`strategy=fixed`, `fixed.parallelism=2`) | 5 | 6.472 | 6.432–6.779 | 2.065 | 1.015 |
| F4 | 5 | 6.869 | 6.616–7.053 | 2.174 | 0.96 |
| F6 | 5 | 6.916 | 6.767–7.334 | 2.236 | 0.95 |
| F8 | 5 | 6.903 | 6.840–6.999 | 2.241 | 0.95 |
| MPF2 (JUnit parallel off, `maxParallelForks=2`) | 2 | 6.28 / 6.74 | — | — | ~0.99 |
| MPF4 (JUnit parallel off, `maxParallelForks=4`) | 2 | 6.74 / 7.41 | — | — | ~0.93 |
| **ONECLASS** (1 class/module, JVM still forked) | 3 | **5.027** | 5.024–5.202 | 0.149 | — |
| **forkEvery=1** (45 JVMs) | 1 | **85.820** | — | 81.1 | **0.077** |

### B. Rosetta x86_64 JVM, Phase 45's exact conditions (default `org.gradle.parallel=true`)

| Config | N | Median (s) | min–max | Ratio vs SEQ |
|--------|---|-----------|---------|--------------|
| SEQ | 5 | 7.736 | 7.585–8.363 | 1.00 |
| SEQ (independent second block) | 5 | 7.608 | 7.532–7.938 | 1.00 |
| **DYN (committed)** | 5 | 8.506 | 8.368–9.251 | **0.91** |
| DYN (independent second block) | 5 | 8.634 | 8.433–9.556 | **0.88** |
| F2 | 5 | 7.880 | 7.759–7.945 | 0.98 |
| F4 | 5 | 8.711 | 8.187–9.714 | 0.89 |

**This block reproduces Phase 45's finding independently** (they got 0.95; this got 0.88–0.91). Note that
**no** configuration reaches 1.00 here — on the Rosetta JVM under Gradle-parallel conditions, the best
parallel setting (F2) is still a 2% loss.

### C. Native aarch64 JVM, isolated (`--no-parallel`) — the decisive comparison

| Config | N | Median (s) | min–max | span median (s) | Ratio vs SEQ |
|--------|---|-----------|---------|-----------------|--------------|
| **SEQ** | 9 | **1.582** | 1.552–1.615 | 0.501 | 1.00 |
| **DYN (committed, unchanged)** | 9 | **1.370** | 1.350–1.407 | 0.255 | **1.155** |
| F8 | 4 | 1.348 | 1.340–1.372 | 0.264 | 1.173 |
| F16 | 4 | 1.379 | 1.363–1.388 | 0.258 | 1.147 |
| F5 | 4 | 1.379 | 1.346–1.402 | 0.275 | 1.147 |
| F6 | 4 | 1.384 | 1.376–1.387 | 0.270 | 1.143 |
| F3 | 4 | 1.388 | 1.372–1.470 | 0.295 | 1.140 |
| F4 | 5 | 1.403 | — | — | 1.128 |
| F2 | 5 | 1.419 | — | — | 1.115 |

**Every** parallel configuration's entire sample range lies below **every** sequential sample. The committed
`dynamic` strategy sits at the optimum plateau (1.370; F8's 1.348 is inside noise). Per-module span
compression, SEQ → DYN: model 0.078 → 0.046, mapper 0.153 → 0.093, metadata-frontend 0.270 → 0.114.

### D. Native aarch64 JVM, Phase 45's exact conditions (default `org.gradle.parallel=true`)

| Config | N | Median (s) | min–max | Ratio vs SEQ |
|--------|---|-----------|---------|--------------|
| SEQ | 5 | 2.219 | 2.176–2.259 | 1.00 |
| **DYN (committed)** | 5 | **2.111** | 2.046–2.183 | **1.05** |

The win shrinks from 1.155 to 1.05 because under `org.gradle.parallel=true` the three modules' test JVMs
already run **concurrently** (measured: their first `<testsuite>` timestamps land within 72 ms of each
other — 14:49:41.477 / .493 / .549) and contend for the same 10 cores, which inflates each module's own span
(0.080 / 0.172 / 0.202 vs 0.046 / 0.093 / 0.114 isolated). Gradle-level and JUnit-level parallelism compete
for the same CPUs; they do not stack.

### E. Architecture microbenchmark (same host, both JDK 21s, no Gradle involved)

| JDK | `java -version` startup, 5 samples (s) | JIT/GC compute loop, 3 samples (ms) |
|-----|---------------------------------------|-------------------------------------|
| `/usr/local/...openjdk@21/21.0.10` (x86_64, Rosetta) | 0.064 0.080 0.080 0.080 0.064 | 76 / 74 / 70 |
| `/opt/homebrew/...openjdk@21/21.0.11` (aarch64, native) | 0.025 0.024 0.023 0.024 0.024 | 20 / 20 / 20 |

3.3x on startup, 3.5x on compute — matching the 3.5–4.6x observed across the Gradle Test tasks, and ruling
out "it's just a newer patch release" as the explanation.

## Architecture Patterns

### Where the ~8 seconds actually goes (answers research question 2)

Two independent decompositions agree:

**Span-based** (Rosetta leg, isolated): Test-task total 6.566 s, of which the real in-JVM test span is
2.220 s → **4.35 s (66%) is fixed cost outside test execution**.

**One-class control** (Rosetta leg, isolated): running a single test class per module — JVM forked, full
JUnit Platform discovery, result XML written — costs 5.027 s, i.e. **~1.68 s per module of pure
fork + classpath + discovery + teardown**, against 6.566 s for the whole suite → **76% fixed**.

**Marginal per-JVM cost** (`forkEvery=1`, Rosetta leg): `:kettle-mapper:test` went from 1.79 s (one fork) to
53.04 s (23 forks) → **≈ 2.33 s per additional test JVM**.

On the native JVM the same structure holds with everything scaled down ~4x: Test-task total 1.582 s,
in-JVM span 0.501 s → ~1.08 s (68%) fixed.

**Amdahl ceiling.** The best conceivable outcome on the Rosetta leg is `fixed_cost + max(per-class time)`
per module ≈ 5.03 + (0.122 + 0.177 + 0.204) ≈ 5.53 s, i.e. a hard ceiling of **1.19x** even with infinite,
perfect parallelism. On the native leg the measured 1.155x is already close to that same structural ceiling.
**Anyone planning this phase should expect ~0.2 s of absolute improvement, not seconds.**

### Why parallelism compresses nothing on the Rosetta leg but ~2x on the native leg

Per-class times are small and evenly spread — no single class dominates (Rosetta leg, sequential):

| Module | classes | serial total | largest class | largest as % |
|--------|---------|--------------|---------------|--------------|
| kettle-model | 7 | 0.357 s | `Scala3TreeTest` 0.122 s | 34% |
| kettle-mapper | 23 | 0.725 s | `Scala3TypeMappingTest` 0.177 s | 24% |
| kettle-metadata-frontend | 15 | 1.084 s | `DataEnumSealedExtractionTest` 0.204 s | 19% |

So the work *is* structurally parallelisable (no critical-path class). On native aarch64 it duly compresses
0.501 s → 0.255 s (≈2x on a 6-P-core machine — good for 45 short tasks). On Rosetta it compresses **0%**
(2.220 s → 2.316 s), which is the signature of translation overhead on synchronisation and JIT-emitted code
swamping the parallel gain. This is the mechanism behind the 0.95.

### Recommended project structure

No structural change. The three `build.gradle.kts` `tasks.test { }` blocks are already correct and already
optimal; the only thing that should change in this phase is the *measurement*, plus optionally a
recurrence guard.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Maybe `fixed` beats `dynamic`" | A `strategy=fixed` + `fixed.parallelism=N` retune | Leave `dynamic` | Measured across N = 2,3,4,5,6,8,16 on **both** JVMs. On native, `dynamic` is on the optimum plateau (1.370 vs best-alternative F8 1.348, inside noise). On Rosetta *nothing* reaches 1.00 under Phase-45 conditions. |
| "Maybe more JVMs help" | `maxParallelForks = N` | Leave unset (=1) | Measured: MPF2 6.28/6.74 s, MPF4 6.74/7.41 s vs SEQ 6.566 s. Each extra fork costs ≈2.33 s and buys at most ~0.7 s of compressible work. Structurally impossible to win. |
| "Maybe `forkEvery` is the lever SC2 hints at" | `forkEvery = 1` (or any small value) | Never | Measured 85.82 s vs 6.566 s — a **13x slowdown**. `forkEvery` only ever *adds* the dominant cost. Its sole legitimate use here was as an instrument to price a JVM fork. |
| "Maybe `--max-workers` / Gradle project parallelism is the win" | Tuning `--max-workers` | Nothing — already saturated | Only 3 Test tasks exist; `org.gradle.parallel=true` is already on and already overlaps all three (measured: starts within 72 ms). `--max-workers` defaults to 10 here and is not the binding constraint. |
| Re-deriving where the time goes | A custom JFR/agent harness | The one-class control + `forkEvery=1` + XML span | Three cheap, already-executed Gradle invocations give the whole decomposition with no new code. |
| Summing `<testcase>`/`<testsuite>` `time=` as a "total test time" | — | The **span** metric (max end − min start) | Summed `time=` double-counts under concurrency (Phase 45 saw it inflate 6.8x and correctly refused to read it as regression). Span is valid on both legs. |

**Key insight:** at this suite size the Test task is a *fork-cost* problem, not a *concurrency* problem.
Every lever that changes how many JVMs are started moves the dominant term the wrong way; the only lever
that ever moved the needle was changing *which* JVM is started.

## Common Pitfalls

### Pitfall 1: Init-script overrides that silently do nothing
**What goes wrong:** `allprojects { tasks.withType<Test>().configureEach { systemProperty(...) } }` at the
top level of an init script appears to work — the build succeeds, the numbers look plausible — but the
project's own `tasks.test { }` block runs *afterwards* and overwrites the property. The first
"sequential baseline" taken this way was silently a *parallel* run.
**How to detect:** on a genuine sequential run the XML invariant `suite_sum ≈ span` must hold. The bogus run
had `suite_sum = 15.640` against `span = 2.313` (6.8x inflation = classes overlapping); the real one had
`suite_sum = 2.166` against `span = 2.231`. **Every sequential leg must be validated with this check before
its number is used.**
**Fix:** register the override from `gradle.projectsEvaluated { }` (see §Code Examples).

### Pitfall 2: Assuming the toolchain JDK is native
**What goes wrong:** `jvmToolchain(21)` resolves through Gradle's auto-detection, which on this machine finds
exactly one JDK 21 — the x86_64 Homebrew one, via the "Current JVM" supplier. The native aarch64 JDK 21 in
`/opt/homebrew` is invisible to both `/usr/libexec/java_home` and Gradle because it is not symlinked into
`/Library/Java/JavaVirtualMachines`. Nothing in the build output warns about this.
**How to detect:** `./gradlew javaToolchains` prints an `Architecture:` line per installation. Or print
`javaLauncher.get().metadata.installationPath` from a `Test` `doFirst`. Or read `os.arch` inside a test.
**Why it matters here:** it is the entire explanation for `PARALLEL-SPEEDUP-RATIO: 0.95`.

### Pitfall 3: Measuring with `--rerun-tasks` and reading total wall clock
**What goes wrong:** `--rerun-tasks` re-executes 8 `kettle-testkit` fixture compile+jar pairs and 5
`compileKotlin`/`compileTestKotlin` tasks on every invocation, so total wall clock is dominated by the
compile graph. Phase 45 already caught this (their secondary number read 1.13 in the *opposite* direction
from the primary and would have manufactured a false PASS).
**Fix:** use per-task `--rerun` on only the three Test tasks (`30 actionable tasks: 3 executed, 27
up-to-date`), and keep Test-task-own-duration as primary.

### Pitfall 4: Comparing legs measured under different Gradle parallelism
**What goes wrong:** with `org.gradle.parallel=true` the three test JVMs overlap and contend, inflating each
task's own duration (Rosetta SEQ: 6.566 s isolated → 7.736 s under Gradle-parallel) and shrinking the
measurable intra-JVM effect (native: 1.155 → 1.05). Mixing the two invalidates the comparison.
**Fix:** pick one and hold it fixed across both legs. Recommendation: report **both**, with `--no-parallel`
as the primary (it isolates the mechanism SC2 is actually about) and default-parallel as the
Phase-45-comparable secondary.

### Pitfall 5: A cold Gradle daemon poisoning one leg
Phase 45 disclosed a cold-daemon outlier in its escalation leg. Any change of `JAVA_HOME` **forks a new
daemon** (`Starting a Gradle Daemon, 1 incompatible Daemon could not be reused`). Budget ≥2 discarded warmup
runs after every JVM switch, and record `./gradlew --status` before each timed block.

### Pitfall 6: Stray artifacts in the repo from measurement scripting
A first-draft harness using a relative path created an untracked `results/` directory in the repo root.
It was removed; `git status --porcelain` at the end of this research shows only the four pre-existing
untracked `.planning/phases/{38,39,40,40.1}-*/` directories. Keep all harness output under the scratchpad
and run `git status --porcelain` after every timed block, as Phase 45 did.

## Code Examples

### Init-script overlay that actually overrides a project's `tasks.test { }`
```kotlin
// Source: measured working pattern (89 real invocations today). Applied with `./gradlew -I <file>`.
// Zero source files touched. The naive `allprojects { }` form runs BEFORE the build script and is silently
// overwritten — see Pitfall 1.
val targets = setOf("kettle-model", "kettle-mapper", "kettle-metadata-frontend")
gradle.projectsEvaluated {
    gradle.rootProject.subprojects.filter { it.name in targets }.forEach { p ->
        p.tasks.withType(Test::class.java).configureEach {
            systemProperty("junit.jupiter.execution.parallel.enabled", "false")   // sequential leg
        }
    }
}
```

### Proving which JDK the test JVM actually used
```kotlin
// Source: verified — printed "/opt/homebrew/Cellar/openjdk@21/21.0.11/libexec/openjdk.jdk/Contents/Home"
p.tasks.withType(Test::class.java).configureEach {
    doFirst {
        println("PROBE ${p.name} launcher=" +
            javaLauncher.orNull?.metadata?.installationPath?.asFile?.absolutePath)
    }
}
```

### The span metric and the sequential-validity invariant
```python
# Source: this research's parser. `span` is valid under BOTH sequential and concurrent execution;
# summed `time=` is not (it double-counts concurrent seconds).
import glob, xml.etree.ElementTree as ET
from datetime import datetime, timezone
starts, ends, suite_sum = [], [], 0.0
for f in glob.glob(f'{module}/build/test-results/test/TEST-*.xml'):
    r = ET.parse(f).getroot()
    t = float(r.get('time'))
    dt = datetime.strptime(r.get('timestamp'), '%Y-%m-%dT%H:%M:%S.%fZ').replace(tzinfo=timezone.utc)
    starts.append(dt.timestamp()); ends.append(dt.timestamp() + t); suite_sum += t
span = max(ends) - min(starts)
# INVARIANT for a leg claiming to be sequential:  suite_sum <= span * 1.15
```

### Reading Test-task own durations out of the profile report
```python
# Source: this research's parser, matching Phase 45's primary metric.
import re
s = open(profile_html).read()
for m in re.finditer(r'<td[^>]*>(:[A-Za-z0-9:_\-]+)</td>\s*\n?<td class="numeric">([0-9.]+)(m?s)</td>', s):
    name, val, unit = m.group(1), float(m.group(2)), m.group(3)
    if unit == 'ms': val /= 1000.0
```

### Selecting the native JDK for a whole invocation (no source change)
```bash
# Source: measured. Forks a separate daemon; discard >=2 warmup runs after switching.
JAVA_HOME=/opt/homebrew/Cellar/openjdk@21/21.0.11/libexec/openjdk.jdk/Contents/Home \
  ./gradlew :kettle-model:test --rerun :kettle-mapper:test --rerun \
            :kettle-metadata-frontend:test --rerun --profile --no-parallel
```

## Recommended Approach for the Plan

This is a judgement call the plan owns, but the evidence points one way. In priority order:

1. **Do not change `kettle-model`/`kettle-mapper`/`kettle-metadata-frontend`'s `tasks.test { }` blocks.**
   The committed `dynamic` strategy is measured to be on the optimum plateau on a native JVM, and no
   alternative reaches 1.00 on the Rosetta JVM. Changing it would trade a real win for a non-win.
   (This also makes SC4 trivially satisfied — zero `.gradle.kts` diff at all.)
2. **Take the second, materially different measurement SC1 demands: the same order-balanced/warmed
   methodology, run on a native-architecture JDK**, with `os.arch` captured and published as part of the
   evidence. Report both the isolated (`--no-parallel`, ratio ≈1.155) and Phase-45-comparable
   (default-parallel, ratio ≈1.05) numbers. Reuse the span invariant (Pitfall 1) to prove the sequential leg
   is genuinely sequential — a check Phase 45 did not have.
3. **Name the lever explicitly**: *test-JVM architecture / JDK selection* (`JAVA_HOME` or
   `org.gradle.java.installations.paths` pointing at a native-arch JDK 21). This is inside SC2's
   "JVM args, or similar". Re-verify with N=5 repeat-execution on that JVM (10 green runs on the native JDK
   were already observed incidentally during this research, all exit 0, 45 classes / 481 tests each).
4. **Publish the fixed-cost decomposition as the honest ceiling statement**, so the phase does not
   over-claim: ~66–76% of Test-task time is un-parallelisable fork/discovery cost, the structural ceiling is
   ~1.19x, and the realised absolute saving is ~0.2 s. SC2 asks for "a real measured wall-clock reduction",
   not a large one — but the record should be explicit that it is small and why.
5. **Optional, cheap, portable recurrence guard** (plan's discretion; genuinely implementable and inside the
   phase boundary): a `doFirst`/assertion on the three Test tasks that logs or warns when the test JVM's
   `os.arch` does not match the host architecture. This converts an invisible 3.5x measurement trap into a
   visible one. It is *not* required by any success criterion — treat it as a nice-to-have, and skip it if
   it risks scope creep.
6. **Do not** pin the daemon JVM via `gradle/gradle-daemon-jvm.properties` as the fix. It is technically
   viable (Gradle's Daemon JVM criteria file does encode per-OS/architecture toolchain download URLs, e.g.
   `toolchainUrl.MAC_OS.AARCH64=`), but it changes the daemon JVM for every developer and every CI run,
   can trigger a JDK download on CI, and buys nothing on CI (which is already native). Named here so the
   plan can reject it on the record rather than rediscover it.

### Honest answer to research question 3 (the Gradle-project-level axis)

SC2's wording is specifically *"JUnit5 parallel test execution ... a real measured wall-clock reduction for
the parallelized modules"*. A `--no-parallel` vs default-`org.gradle.parallel=true` comparison measures a
**different mechanism** (Gradle's own worker-level task scheduling across separate JVMs), and — decisively —
`org.gradle.parallel=true` has been enabled in `gradle.properties` since long before Phase 45. Presenting
its benefit as SPEED-04's win would be claiming credit for an unchanged setting, which is exactly the
"manufactured PASS" Phase 45 refused. **Recommendation: do not use it as the gating metric.** It is worth
*reporting* as context, because it is measured and it explains why the intra-JVM win shrinks under
Phase-45 conditions: native total build time 1.88 s isolated → 1.18 s with Gradle parallelism (≈1.6x), and
the two parallelism levels compete for the same 10 cores rather than stacking.

## State of the Art

| Old (Phase 45) reading | Current (measured today) reading | Impact |
|------------------------|----------------------------------|--------|
| "Suites too small for thread-pool overhead to pay off" | Half right: ~66–76% of Test-task time is fixed fork/discovery cost, so headroom is genuinely tiny — **but the remaining work does compress ~2x on a native JVM**, giving a real 1.155x | SC3's "no achievable win" is *not* the correct conclusion; SC1/SC2's "genuine reduction" is |
| `PARALLEL-SPEEDUP-RATIO: 0.95` is a property of the configuration | It is a property of the **JVM** — reproduced at 0.88–0.93 on Rosetta, inverted to 1.05–1.155 on native, same config, same host, same day | The committed configuration needs no change |
| `mode.default=concurrent` escalation measured worse (0.88) | Not retried (CONTEXT forbids); the mechanism is now explained — method-level parallelism adds more synchronisation to a translation-penalised JVM | Stays reverted |

**Deprecated/outdated within this project's own notes:**
- The assumption that `Test`-task duration ≈ test execution time. It is ≈ 24–34% test execution time here.
- Treating summed XML `time=` as a work metric under concurrency. Use span.

## Open Questions

1. **Does the native-vs-translated effect reproduce on CI (native Linux x86_64)?**
   - What we know: CI is `ubuntu-latest` + `actions/setup-java@v4` `distribution: temurin`,
     `java-version: '21'` (`.github/workflows/ci.yml:39,48-51`) — a **native** JVM, so CI has never been
     running the translated configuration.
   - What's unclear: the *magnitude* of the parallel win on a 4-core GitHub runner with a different CPU
     topology. It could be smaller than 1.155 (fewer cores) or larger (no contention from a desktop).
   - Recommendation: do not claim a CI number without measuring one. The phase's claim should be scoped to
     "measured on a native JDK on the development host", exactly as Phase 45 scoped its own.

2. **Is a `TESTING.md`/`docs/` note the right home for the native-JDK requirement?**
   - What we know: this is a developer-environment fact, not a repo setting; the repo cannot portably encode
     a machine-local JDK path.
   - Recommendation: the plan decides. A short note plus the SC2 evidence file is probably sufficient;
     anything larger is scope creep on a gap-closure phase.

3. **Would registering the native JDK (symlink into `/Library/Java/JavaVirtualMachines`) change future
   measurements silently?**
   - Yes — it would make Gradle auto-detect it, and subsequent runs would pick... still the Current JVM
     (x86_64) unless `JAVA_HOME`/PATH also changes. Recommendation: always capture `os.arch` in evidence so
     any future number is self-describing.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 5.14.4 / JUnit Platform 1.14.4, driven by Gradle 9.6.1 `Test` tasks (`useJUnitPlatform()`) |
| Config file | Per-module `tasks.test { }` in `kettle-model`, `kettle-mapper`, `kettle-metadata-frontend` `build.gradle.kts`; no `junit-platform.properties` anywhere (system properties would win over it anyway) |
| Quick run command | `./gradlew :kettle-model:test --rerun :kettle-mapper:test --rerun :kettle-metadata-frontend:test --rerun` (~1.9 s native / ~8.7 s Rosetta) |
| Full suite command | `./gradlew check` (or `scripts/blanket-gate.sh` for the both-legs gate) |

### Phase Requirements → Test Map

Phase 47 is a measurement phase: its assertions are about *numbers in evidence files*, not about product
behaviour, so its "tests" are reproducible shell/Gradle invocations rather than new JUnit classes. No new
`*Test.kt` should be written for SPEED-04.

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|--------------|
| SPEED-04 / SC1 | A second, materially different measurement exists and is order-balanced + warmed | measurement | `JAVA_HOME=<native jdk> ./gradlew :kettle-model:test --rerun :kettle-mapper:test --rerun :kettle-metadata-frontend:test --rerun --profile --no-parallel` × N, medians from `build/reports/profile/profile-*.html` | ❌ evidence file to be produced by the plan |
| SPEED-04 / SC1 | The sequential leg is genuinely sequential | invariant check | XML `suite_sum <= span * 1.15` per module (see §Code Examples) | ❌ Wave 0 (parser snippet supplied above) |
| SPEED-04 / SC2 | Named lever re-verified, zero new flakes over N=5 | repeat-execution | same command × 5, verdict from Gradle exit status captured directly (**not** through a pipe — Phase 45 hit a `zsh` pipeline masking exit status), failures read from `*/build/test-results/test/TEST-*.xml` | ❌ evidence file |
| SPEED-04 / SC2 | 45 classes / 481 tests on every run | count check | count `TEST-*.xml` files and sum `tests=` attributes | ❌ Wave 0 |
| SPEED-04 / SC3 | Ceiling stated honestly if the win is small | measurement | one-class control (`filter { includeTestsMatching(...) }` via init script) + `forkEvery=1` run | ❌ evidence file |
| SPEED-04 / SC4 | `kettle-gradle-plugin/build.gradle.kts:301` byte-unchanged | static check | `git diff --name-only <base> HEAD -- '*.gradle.kts'` returns nothing, and `grep -n 'junit.jupiter.execution.parallel.enabled' kettle-gradle-plugin/build.gradle.kts` still reports `301: ... "false"` | ✅ verified intact today |
| Regression safety | The three modules' suites still pass | existing suite | `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test` | ✅ existing |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test`
- **Per wave merge:** `./gradlew check`
- **Phase gate:** full suite green before `/gsd:verify-work`; `git status --porcelain` clean after every
  timed measurement block (Phase 45's own hygiene rule).

### Wave 0 Gaps
- [ ] Measurement harness (init scripts + profile/XML parser) — all four pieces are supplied verbatim in
      §Code Examples; they need to be materialised under the phase's own scratch/evidence area, **not**
      committed as build logic.
- [ ] No test-framework install or config work is needed. No new JUnit test files are needed.

## Sources

### Primary (HIGH confidence)
- **89 real Gradle 9.6.1 invocations in this checkout, 2026-09-22**, at HEAD `a61d176c`, all
  `BUILD SUCCESSFUL` — the entire §Measurement Results section. Raw per-run profile HTML and JUnit XML were
  parsed programmatically, not read by eye.
- `./gradlew javaToolchains` (this checkout, today) — the `Architecture:` / `Detected by:` lines proving the
  x86_64 JDK 21 is the only detected JDK 21 and is the Current JVM.
- `sysctl hw.optional.arm64 / hw.perflevel0.logicalcpu / hw.perflevel1.logicalcpu`, `java
  -XshowSettings:properties` on both JDKs — host and JVM architecture facts.
- `.planning/phases/45-.../evidence/45-02-parallel-measurement.txt` — Phase 45's methodology and numbers.
- `.planning/ROADMAP.md:425-450`, `.planning/REQUIREMENTS.md:51-56` — quoted verbatim above.
- `kettle-gradle-plugin/build.gradle.kts:301`, `.github/workflows/ci.yml:39,48-51`,
  `gradle/libs.versions.toml:40-41`, `gradle.properties` — read directly today.
- Context7 `/websites/junit_current` — `junit.jupiter.execution.parallel.config.{strategy,fixed.parallelism,
  fixed.max-pool-size,dynamic.factor}` property names and availability (`fixed.max-pool-size` is
  `@API(MAINTAINED, since="5.13.3")`; this project is on 5.14.4, so all were valid).
- Context7 `/websites/gradle_current_userguide` — `Test.maxParallelForks` / `Test.forkEvery` semantics
  (docs.gradle.org performance.html, java_testing.html) and Daemon JVM criteria /
  `gradle/gradle-daemon-jvm.properties` per-OS/architecture `toolchainUrl.*` entries
  (docs.gradle.org gradle_daemon.html).

### Secondary (MEDIUM confidence)
- gradle/gradle issue #23569 and gradle/foojay-toolchains issue #17 — confirm that Gradle's
  `JavaToolchainSpec` has **no** architecture criterion and that x86_64-JDK-under-Rosetta selection on
  Apple Silicon is a known, unresolved gap. Used only to support the "there is no portable arch-aware
  toolchain selector" claim, which the local `javaToolchains` output independently corroborates.

### Tertiary (LOW confidence)
- The *mechanism* attributed to Rosetta 2 (JIT re-translation cost plus x86-TSO memory-ordering emulation
  penalising multi-threaded code specifically) is a standard explanation, not something measured here. What
  **is** measured is the effect: 3.3x startup, 3.5x compute, 0% vs ~2x span compression. The plan should
  state the effect and treat the mechanism as commentary.

## Metadata

**Confidence breakdown:**
- Where the time goes (fork/discovery ≈66–76% fixed): **HIGH** — two independent decompositions agree, plus
  a direct per-fork price from `forkEvery=1`.
- `fixed` / `maxParallelForks` / `forkEvery` / `--max-workers` are not the lever: **HIGH** — full sweep
  measured on both JVMs, N≥4 per cell for the fixed-strategy sweep.
- Native JVM delivers a genuine 1.155x (isolated) / 1.05x (Phase-45 conditions): **HIGH** — 18 runs,
  zero sample overlap on the isolated comparison, reproduced across two independently-ordered blocks.
- Root cause is JVM architecture/translation rather than JDK patch level: **HIGH** — microbenchmark on both
  JDKs with no Gradle involved shows the same 3.3–3.5x factor.
- Magnitude of the win on CI hardware: **LOW** — not measured, and explicitly flagged as an open question.

**Research date:** 2026-09-22
**Valid until:** ~2026-10-22 (30 days; stable toolchain — Gradle 9.6.1, JUnit 5.14.4, JDK 21 all pinned.
Invalidated earlier by any change to the host's JDK 21 installations, since that is the decisive variable.)
