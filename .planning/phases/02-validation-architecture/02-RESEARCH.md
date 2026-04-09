# Phase 2: Validation + Architecture - Research

**Researched:** 2026-04-08
**Domain:** Scala 3 programmatic compilation, SkipReason reporting, allowedReceivers removal
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
- Compile-test runs **inside GeneratorMain** after generating .scala files — invoke Scala 3 compiler API before writing final output. Single pipeline, no separate sbt task.
- Use the **Scala compiler API** (dotty programmatic API), not shell-out to scalac. Needs scala3-compiler on the plugin classpath.
- **Enabled by default**, with a flag/env var to disable for fast iteration.
- If compile-test infrastructure fails (compiler crash, missing dependency): **continue with warning**, output unvalidated code.
- **Single pass** — compile once, remove failures, done. No re-pass.
- Print **stderr summary** at end: `"Skipped 42 methods: UnboundTypeParam: 15, DeprecatedOverload: 12, ..."`
- **Category counts only** — one line per SkipReason category with count.
- Add **SkipReason.CompileTestFailure** as a separate category.
- Methods that fail: **remove from output** and record as `SkipReason.CompileTestFailure`.
- **Write compile-failures.txt** alongside generated files for failing methods + error messages.
- **Just delete** `allowedReceivers` — it is not referenced in any filter chain.
- **Re-investigate `problematicReceivers`** (4 unsigned arrays) with compile-test.
- **Log new receiver type count** after whitelist removal.

### Claude's Discretion
- Scala 3 compiler API invocation details (which dotty classes to use, classpath setup)
- Compile-test bisection strategy (per-file, per-method, or all-at-once)
- compile-failures.txt format
- How to disable compile-test (flag name, env var name)

### Deferred Ideas (OUT OF SCOPE)
- None — discussion stayed within phase scope
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| VALID-01 | Post-generation compile-test catches any remaining errors | Driver.process() API confirmed; classpath strategy resolved (bundle compiler in assembly) |
| VALID-02 | Methods that fail compile-test are removed from output, not left broken | Per-def removal using scalameta re-parse of failing files; all-at-once strategy confirmed |
| VALID-03 | Generator reports count of skipped methods with reasons | `lastSkippedMethods` already populated; group by `getClass.getSimpleName`, print to stderr |
| ARCH-01 | No allowedReceivers whitelist — any receiver type passes if safe | `allowedReceivers` is declared but never used in any filter chain — safe clean deletion |
| ARCH-02 | Minimal problematicReceivers blacklist (only truly broken types) | Currently 4 unsigned array entries; compile-test determines whether any can be removed |
| ARCH-03 | All existing 526 tests keep passing | Tests are in `example/src/test/scala/`; no test references `allowedReceivers` |
</phase_requirements>

## Summary

Phase 2 has two independent work streams. The first (VALID-01/02/03) adds a post-generation compile-test harness using the Scala 3 `dotty.tools.dotc.Driver` API, wires the existing `lastSkippedMethods` infrastructure into a stderr category-count summary, and adds `SkipReason.CompileTestFailure`. The second (ARCH-01/02/03) removes the `allowedReceivers` whitelist (a declared but unused `val`) and optionally shrinks `problematicReceivers`.

The key technical challenge is making `scala3-compiler` available inside the forked JVM that runs GeneratorMain. The forked process currently has on its classpath: the plugin assembly fat jar + the Kotlin input jars. The assembly already contains `scala3-library` (via scalameta) but not the compiler. Adding `scala3-compiler` as a compile dependency to the plugin project and bundling it into the assembly is the correct approach: zero class conflicts between the compiler and current assembly contents were found (confirmed by jar diffing), and the assembly size grows from 25 MB to approximately 30–33 MB — acceptable.

The recommended compile-test strategy is all-at-once (single `Driver.process()` call over all generated files written to a temp dir), with per-definition fallback for any file that fails: use scalameta (already a project dependency) to parse the failing file, extract each extension def, compile each in isolation, record failures as `SkipReason.CompileTestFailure`, and reconstruct the cleaned file. This gives per-method granularity while keeping the number of compiler invocations small.

**Primary recommendation:** Bundle `scala3-compiler` in the plugin assembly; use `dotty.tools.dotc.Driver().process(Array(...))` for compile-test; use `System.getProperty("java.class.path")` as the compile-test classpath (it includes the assembly + kotlin jars and thus everything the generated code needs).

## Standard Stack

### Core
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| scala3-compiler | 3.6.4 (matches `scala3Version`) | Programmatic Scala 3 compilation via `dotty.tools.dotc.Driver` | Only official way to compile Scala 3 from JVM code; same version as project |
| scalameta | 4.15.2 (already in project) | Re-parse generated file strings to extract/remove individual extension defs | Already a direct dependency; dialect already configured |
| munit | 1.0.3 (already in project) | Test framework for plugin unit tests and example integration tests | Already used project-wide |

### Supporting
| Library | Version | Purpose | When to Use |
|---------|---------|---------|-------------|
| scala3-interfaces | 3.6.4 (transitive) | `SimpleReporter` and `Diagnostic` Java interfaces for error capture | Included transitively with scala3-compiler |
| dotty.tools.io.VirtualFile | (part of scala3-compiler) | In-memory file creation for single-snippet compile tests | Per-def isolation tests where writing to disk is undesirable |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Bundle compiler in assembly | Pass compiler jar from KettlePlugin via forked classpath | More complex sbt plugin changes; requires users of sbt-kettle to have `scalaInstance` wired |
| All-at-once + per-def fallback | Per-def from the start | Per-def from the start means N compiler invocations even when most files pass; wasteful |
| `Driver.process(Array[String])` | Shell-out to `scalac` | Shell-out loses error structure; subprocess overhead; fragile PATH dependency |

**Installation (plugin/build.sbt):**
```scala
"org.scala-lang" %% "scala3-compiler" % scala3Version
```
Note: `%%` works because plugin uses `scalaVersion := scala3Version`. The jar contains `dotty.tools.dotc.*` classes with zero overlap with current assembly content.

**Version verification:**
```bash
# scala3Version is already pinned to "3.6.4" in build.sbt
# scala3-compiler must match this exactly to avoid binary incompatibility
npm view  # N/A — verify via:
cellar deps org.scala-lang:scala3-compiler_3:3.6.4  # 12 transitive deps, all resolved
```

## Architecture Patterns

### Recommended Project Structure
No new directories needed. New/changed files:
```
plugin/src/main/scala/kotlininterop/
├── SkipReason.scala          # Add CompileTestFailure case
├── CompileTestHarness.scala  # New: wraps Driver, returns (cleanFiles, failures)
├── CodeGenerator.scala       # Remove allowedReceivers val; no other changes needed
└── GeneratorMain.scala       # Wire step 5 (compile-test), skip report, receiver count log
```

### Pattern 1: Driver.process() for programmatic compilation
**What:** Invoke `dotty.tools.dotc.Driver` with args mimicking a `scalac` command line.
**When to use:** Any time generated `.scala` file strings need compile validation.
**Example:**
```scala
// Source: dotty.tools.dotc.Driver (verified via cellar get-external org.scala-lang:scala3-compiler_3:3.6.4)
import dotty.tools.dotc.Driver
import dotty.tools.dotc.interfaces.{SimpleReporter, Diagnostic}
import java.util.Optional

val errors = scala.collection.mutable.ListBuffer[Diagnostic]()
val reporter = new SimpleReporter:
  def report(d: Diagnostic): Unit =
    if d.level() == Diagnostic.ERROR then errors += d

val cp = System.getProperty("java.class.path")
val args = Array("-classpath", cp, "-d", tmpOutputDir.getAbsolutePath) ++ sourceFiles.map(_.getAbsolutePath)
val result = new Driver().process(args, reporter, null)
val hasErrors = result.hasErrors
```

### Pattern 2: Wrap compiler invocation in try-catch(Throwable)
**What:** The Scala 3 compiler can ICE (throw FatalError, TypeError, or arbitrary Throwable). Must catch all.
**When to use:** Every compile-test invocation.
**Example:**
```scala
// Compiler ICE handling — continue with warning per locked decision
try
  new Driver().process(args, reporter, null)
  // check errors below
catch case t: Throwable =>
  System.err.println(s"[kotlin-interop] compile-test infrastructure failure: ${t.getMessage}; skipping validation")
  return files  // return unvalidated output
```

### Pattern 3: Per-def isolation using scalameta re-parse
**What:** When a file fails compilation, parse it with scalameta, extract each `Defn.Def`, compile each individually.
**When to use:** Any file where `Driver.process()` reports errors.
**Example:**
```scala
// Source: scalameta 4.15.2 (already in project, Scala3 dialect already configured)
import scala.meta.*
given Dialect = dialects.Scala3

val tree = content.parse[Source].get
// Extension defs are inside Defn.Object → Template → Defn.ExtensionGroup → Defn.Def
// Or at top level as Term.Apply("extension", ...) patterns
// Use .collect to find all Defn.Def by position; correlate with error line numbers
```

### Pattern 4: Category-count skip report
**What:** Group `lastSkippedMethods` by SkipReason category name, print to stderr.
**When to use:** End of every generation run.
**Example:**
```scala
// Source: existing CodeGenerator.lastSkippedMethods infrastructure
val counts = CodeGenerator.lastSkippedMethods
  .groupBy((_, reason) => reason.getClass.getSimpleName)
  .view.mapValues(_.size).toMap
val total = counts.values.sum
if total > 0 then
  val detail = counts.toList.sortBy(-_._2).map((k, v) => s"$k: $v").mkString(", ")
  System.err.println(s"[kotlin-interop] Skipped $total methods: $detail")
```

### Anti-Patterns to Avoid
- **Hardcoding compiler jar path:** Don't locate scala3-compiler via `Paths.get(home, ".ivy2", ...)`. The classpath discovery via `System.getProperty("java.class.path")` is more robust and works regardless of cache location.
- **Per-def compilation from the start:** Don't compile every def in isolation as the primary strategy; do all-at-once first to minimize compiler invocations.
- **Catching Exception only:** ICEs may throw `Error` subtypes. Use `catch case t: Throwable`.
- **Blocking generation on compile-test failure:** The locked decision says continue with warning if the compile-test infrastructure itself fails.
- **Compiling to output dir directly:** Always use a temp dir; only copy clean files to the real output dir after validation.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Scala 3 type checking | Custom type checker | `dotty.tools.dotc.Driver` | ICE patterns, type inference, complex edge cases — compiler handles all of this |
| Error position extraction | Regex on stderr text | `Diagnostic.position().get().startLine()` | Structured API; handles multi-line, macro expansion, etc. |
| Scala source parsing for def extraction | String manipulation | `scalameta` (already in project) | Handles Scala 3 syntax correctly; project already depends on it |
| Skip report formatting | Separate reporting class | `getClass.getSimpleName` on enum case | Scala 3 enum case classes already expose discriminator via reflection |

**Key insight:** The compiler is the ground truth. Any custom type-safety check is incomplete. The compile-test harness is precisely "don't hand-roll type checking."

## Common Pitfalls

### Pitfall 1: scala3-compiler version mismatch
**What goes wrong:** `dotty.tools.dotc.Driver` attempts to compile code but fails with binary incompatibility or missing class errors.
**Why it happens:** `scala3-compiler` version must exactly match `scala3Version` in `build.sbt` (currently "3.6.4"). A different version means the compiler is trying to run against a different `scala3-library`.
**How to avoid:** Use `%% "scala3-compiler" % scala3Version` — it binds to the project's own Scala version.
**Warning signs:** `java.lang.NoClassDefFoundError: dotty/tools/dotc/...` or `AbstractMethodError` at startup.

### Pitfall 2: Compile-test classpath missing Kotlin jars
**What goes wrong:** Compile-test succeeds but generated code references `TuplesKt`, `StringsKt`, etc. — those classes are not on the classpath during validation.
**Why it happens:** Generated code calls into Kotlin companion objects that only exist in the kotlin-stdlib/arrow/etc. jars.
**How to avoid:** Use `System.getProperty("java.class.path")` as the compile-test `-classpath`. The forked process has the plugin assembly + all kotlin jars on its classpath already.
**Warning signs:** `"Not found: TuplesKt"` errors in compile-test that don't appear at actual build time.

### Pitfall 3: Assembly merge conflict with scala3-compiler
**What goes wrong:** `sbt assembly` fails with `DedupResult` conflict errors or produces a corrupt jar.
**Why it happens:** If scala3-compiler introduced new `META-INF/services` entries conflicting with existing ones.
**How to avoid:** The current merge strategy already handles this: `PathList("META-INF", "services", _*) => MergeStrategy.concat`. Verified: zero `.class` file conflicts between current assembly and scala3-compiler 3.6.4.
**Warning signs:** sbt assembly output showing unresolved `MergeStrategy` errors.

### Pitfall 4: Compiler output dir location
**What goes wrong:** Compile-test creates `.class` files that get picked up as real output, or fails because the output dir doesn't exist.
**Why it happens:** `Driver.process` requires `-d <dir>` and the dir must exist.
**How to avoid:** Use `java.io.File.createTempFile` to create a temp directory; delete it after compile-test. Do not use the same output dir as the final `.scala` file destination.
**Warning signs:** `.class` files appearing in the kotlin-interop source-managed directory.

### Pitfall 5: ICE causes JVM process exit
**What goes wrong:** Scala 3 compiler ICE crashes the forked GeneratorMain process entirely.
**Why it happens:** Some ICEs throw `java.lang.Error` (e.g., `AssertionError`) rather than `Exception`. The `try-catch(Throwable)` wrapper handles these, but if the ICE propagates through JVM shutdown hooks it could still crash.
**How to avoid:** Wrap each `Driver.process()` call in `try-catch(Throwable)`. The locked decision is "continue with warning" — don't let ICE block generation.
**Warning signs:** GeneratorMain exit code non-zero when compile-test is active; "Internal error" in dotc output.

### Pitfall 6: allowedReceivers public val
**What goes wrong:** After deleting `allowedReceivers`, the compiler reports "symbol not found" from tests or external code that imported `CodeGenerator.allowedReceivers`.
**Why it happens:** `allowedReceivers` is declared `val` (not `private val`) — technically public API.
**How to avoid:** Grep confirms no tests reference it. The sbt plugin does not reference it. Safe to delete. Verified: only one declaration site, zero usage sites in source.
**Warning signs:** Compilation error in any test file referencing `CodeGenerator.allowedReceivers`.

### Pitfall 7: Disable flag scope
**What goes wrong:** Compile-test skip flag is not visible to the forked process.
**Why it happens:** If set as an sbt setting, it won't propagate to the forked JVM automatically.
**How to avoid:** Use a system property passed via JVM args to the fork, or an environment variable. The pattern `-DKETTLE_COMPILE_TEST=false` is recommended (consistent with `kotlin.stdlib.jar` in TestUtils). Pass it by including it in `ForkOptions().withRunJVMOptions(Vector("-DKETTLE_COMPILE_TEST=false"))` if needed, or read it in GeneratorMain with `System.getProperty("kettle.compile.test", "true")`.
**Warning signs:** Disabling the flag has no effect.

## Code Examples

Verified patterns from official sources:

### Programmatic compilation entry point
```scala
// Source: cellar get-external org.scala-lang:scala3-compiler_3:3.6.4 dotty.tools.dotc.Driver
// Available method: process(args: Array[String], simple: SimpleReporter | Null, callback: CompilerCallback | Null): ReporterResult
import dotty.tools.dotc.Driver

val reporter = new dotty.tools.dotc.interfaces.SimpleReporter:
  def report(d: dotty.tools.dotc.interfaces.Diagnostic): Unit = ()  // collect errors here

val args = Array(
  "-classpath", System.getProperty("java.class.path"),
  "-d", tmpDir.getAbsolutePath,
  "path/to/file1.scala",
  "path/to/file2.scala"
)
val result: dotty.tools.dotc.interfaces.ReporterResult =
  new Driver().process(args, reporter, null)
val ok = !result.hasErrors
```

### Check compilation result
```scala
// Reporter.hasErrors is available on both Reporter and ReporterResult
// Source: cellar get-external ... dotty.tools.dotc.reporting.Reporter
// result.hasErrors — Boolean
// Alternatively collect errors via SimpleReporter.report(d) where d.level() == Diagnostic.ERROR
```

### Diagnostic error level constants
```scala
// Source: cellar get-external org.scala-lang:scala3-compiler_3:3.6.4 dotty.tools.dotc.interfaces.Diagnostic
// Diagnostic.ERROR == 2
// Diagnostic.WARNING == 1
// Diagnostic.INFO == 0
// d.message() — String error text
// d.position() — Optional[SourcePosition]; .get().startLine() gives 0-based line number
```

### VirtualFile for single-snippet tests (if needed)
```scala
// Source: cellar get-external ... dotty.tools.io.VirtualFile
// new VirtualFile(name: String, path: String) — represents an in-memory file
// new VirtualFile(path: String, content: Array[Byte]) — with byte content
// Used when you want to skip writing to temp dir for isolated single-def tests
```

### SkipReason category extraction
```scala
// In Scala 3, enum case classes expose discriminator via getClass.getSimpleName
val categoryName: String = someSkipReason.getClass.getSimpleName
// UnboundTypeParam("foo").getClass.getSimpleName == "UnboundTypeParam"
// CompileTestFailure("x").getClass.getSimpleName == "CompileTestFailure"
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `allowedReceivers` whitelist — manual 40-type list | No whitelist — any receiver passes heuristics | Phase 2 | Universal jar support without manual config updates |
| Skip reasons tracked but unreported | Category-count summary printed to stderr | Phase 2 | Operational visibility into generator behavior |
| No compile validation | Post-generation `Driver.process()` validates all output | Phase 2 | Zero compilation errors guarantee with safety net |
| 4-entry `problematicReceivers` (after Phase 1 reduced from 5) | Potentially 0-4 entries depending on compile-test results | Phase 2 | More generated methods if unsigned arrays prove safe |

**Deprecated/outdated:**
- `allowedReceivers` val in `CodeGenerator.scala`: remove entirely — it is not used in any filter and was superseded by dynamic detection in Phase 1.

## Open Questions

1. **Can unsigned arrays (UByteArray etc.) generate valid Scala extensions?**
   - What we know: They are currently in `problematicReceivers`. They are inline classes on JVM backed by primitive arrays.
   - What's unclear: Whether the generated Scala extension methods for them produce compile errors or not when allowedReceivers is removed. Phase 1 removed `kotlin/Array` from this list after discovering it was safe.
   - Recommendation: Remove them from `problematicReceivers` in plan 02-02, run compile-test, let it determine whether they fail. If they fail, add `SkipReason.CompileTestFailure` entries and document why. Do not pre-emptively re-add them to the blacklist without compile evidence.

2. **Compile-test temp dir cleanup**
   - What we know: `Driver.process(-d tmpDir ...)` writes `.class` files to tmpDir.
   - What's unclear: Whether these need cleanup to prevent disk accumulation in CI environments.
   - Recommendation: Delete tmpDir with `Files.walk + delete` in a `finally` block after compile-test completes.

3. **Cross-file extension dependencies**
   - What we know: The 32 generated files are mostly independent. Only `kotlin_interop_all.scala` re-exports from other files.
   - What's unclear: Whether compiling each extension file in isolation (without the others) will succeed — some types might reference each other across packages.
   - Recommendation: Compile ALL generated files together in the initial pass. For per-def fallback on a failing file, still compile the isolated def snippet against the full classpath (not against other generated files). Generated code only calls into Kotlin companion objects, not into other generated extension objects.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 |
| Config file | `build.sbt` — `testFrameworks += new TestFramework("munit.Framework")` in `plugin` and `example` projects |
| Quick run command (unit) | `sbt plugin/test` |
| Full suite command | `sbt plugin/test && sbt example/test` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| VALID-01 | Compile-test runs and catches errors | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ CodeGeneratorTest.scala |
| VALID-01 | CompileTestHarness invokes Driver correctly | unit | `sbt "plugin/testOnly *CompileTestHarnessTest"` | ❌ Wave 0 |
| VALID-02 | Methods failing compile-test are removed | unit | `sbt "plugin/testOnly *CompileTestHarnessTest"` | ❌ Wave 0 |
| VALID-02 | compile-failures.txt written correctly | unit | `sbt "plugin/testOnly *CompileTestHarnessTest"` | ❌ Wave 0 |
| VALID-03 | Skip report prints category counts to stderr | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ (needs new test) |
| ARCH-01 | allowedReceivers does not exist | unit | `sbt plugin/compile` | ✅ compile-time check |
| ARCH-02 | problematicReceivers has ≤ 4 entries | unit | `sbt "plugin/testOnly *CodeGeneratorTest"` | ✅ (needs new test) |
| ARCH-03 | All 526 example tests pass after changes | integration | `sbt example/test` | ✅ 526 tests exist |

### Sampling Rate
- **Per task commit:** `sbt plugin/test`
- **Per wave merge:** `sbt plugin/test && sbt example/test`
- **Phase gate:** Full suite green before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] `plugin/src/test/scala/kotlininterop/CompileTestHarnessTest.scala` — covers VALID-01 and VALID-02 (unit tests for the new harness: given bad Scala code → returns CompileTestFailure entries; given good code → returns clean; given ICE-inducing code → returns unvalidated with warning)
- [ ] `plugin/src/test/scala/kotlininterop/SkipReportTest.scala` — covers VALID-03 (unit test for skip report format: given lastSkippedMethods with known categories → stderr matches expected summary format)

## Sources

### Primary (HIGH confidence)
- `cellar get-external org.scala-lang:scala3-compiler_3:3.6.4 dotty.tools.dotc.Driver` — process() method signatures, setup(), all overloads
- `cellar get-external org.scala-lang:scala3-compiler_3:3.6.4 dotty.tools.dotc.reporting.Reporter` — hasErrors, allErrors, errorCount
- `cellar get-external org.scala-lang:scala3-compiler_3:3.6.4 dotty.tools.dotc.interfaces.SimpleReporter` — report(Diagnostic) interface
- `cellar get-external org.scala-lang:scala3-compiler_3:3.6.4 dotty.tools.dotc.interfaces.Diagnostic` — level(), message(), position(), ERROR/WARNING/INFO constants
- `cellar get-external org.scala-lang:scala3-compiler_3:3.6.4 dotty.tools.io.VirtualFile` — constructors for in-memory file representation
- `cellar deps org.scala-lang:scala3-compiler_3:3.6.4` — 12 transitive deps confirmed; no problematic conflicts
- Jar diff of current assembly vs scala3-compiler_3-3.6.4.jar — zero `.class` file conflicts, 4960 new classes
- Source code review: `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — `allowedReceivers` declared at line 49, no usages in filter chain; confirmed via grep
- Source code review: `plugin/src/main/scala/kotlininterop/GeneratorMain.scala` — 8-step pipeline, compile-test slots as step 5b (after generateFilesFull, before writeFile loop)
- Source code review: `plugin/src/main/scala/kotlininterop/SkipReason.scala` — 13 existing cases; `CompileTestFailure` to be added

### Secondary (MEDIUM confidence)
- [Driver.scala source](https://github.com/scala/scala3/blob/main/compiler/src/dotty/tools/dotc/Driver.scala) — confirmed process() overloads, exception handling in doCompile()
- [Diagnostic.java interface](https://github.com/scala/scala3/blob/main/interfaces/src/dotty/tools/dotc/interfaces/Diagnostic.java) — ERROR=2, WARNING=1, INFO=0 constants

### Tertiary (LOW confidence)
- WebSearch: `scalaInstance.compilerJar` as alternative approach for KettlePlugin — not investigated deeply; bundling in assembly is sufficient and simpler

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — cellar-verified API signatures, jar diff confirmed no conflicts
- Architecture: HIGH — existing code read directly; pipeline integration points confirmed
- Pitfalls: HIGH for classpath/assembly issues (empirically verified); MEDIUM for ICE behavior (based on Driver source reading + project documentation)

**Research date:** 2026-04-08
**Valid until:** 2026-05-08 (stable library; scala3-compiler API is stable within minor versions)
