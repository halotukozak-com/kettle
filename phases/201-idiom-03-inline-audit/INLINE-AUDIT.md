# Phase 201 Plan 01: Inline Audit (list, size, measure)

Measured on `origin/main` at `dfa29a731` in a detached scratch worktree (no repo file changed). Jars built with `./gradlew --no-daemon :<module>:jar` (kettle-util, kettle-metadata-frontend, kettle-tasty-emitter, kettle-consumer, one module per invocation). Bytecode body size = last instruction offset + 1 from `javap -c -p` of the compiled method (exact, every method ends in a 1-byte return/throw).

## Census drift (important for 201-02)

The 199 census counted 36 `inline fun` (kettle-util 35, NonEmptyString 25). On current `origin/main` the same regex finds **13 declarations in `kettle-*/src/main`**: NonEmptyString has 1 (`replaceFirstChar`); main already contains a commit "Remove suppresses, needless inline and a dead function" that removed the other 24. So I1 (NonEmptyString family) is largely done. Cross-check, `grep -rn 'inline fun' kettle-*/src/main buildSrc`: 24 lines = 13 declarations + 10 hits inside comments/KDoc (Scala3Tree, KotlinDecls, ReifiedClassVariantRewriter, AnonymousClassCloner, DirectBoxBridgeRuntimeBacking, InlineBodyTransplantRuntimeBacking, ModuleFacadeRuntimeBacking x2 lines, RuntimeBackingSpec; none counted) + 1 in `buildSrc` (`KettleGradleHelpers.kt:178 findTypedProperty`, out of scope, not counted). Modules scanned: all `kettle-*/src/main`; `examples/` excluded (2 non-inline higher-order functions there, not audited).

## Inline functions (13)

Size = bytes of the compiled method body; call sites = textual matches in `kettle-*/src/main` (comments, `fun` declarations excluded), tests not counted (not measured). Added bytes if every site inlined is size x sites (arithmetic on the two measured columns).

| module | file:line | function | lambda param | size (B) | main call sites | size x sites (B) | verdict |
|---|---|---|---|---|---|---|---|
| util | Reason.kt:22 | assume | `() -> String` | 36 | 72 | 2592 | keep |
| util | Reason.kt:35 | abort | `() -> String` | 31 | 27 | 837 | keep |
| util | Reason.kt:48 | reason | `context(ReasonContext) () -> Unit` | 47 | 8 | 376 | keep |
| util | NonEmptyList.kt:14 | NonEmptyList.map | `(T) -> R` | 133 | not measured (inferred receiver type, no textual pairing found in main) | n/m | keep; if 201-02 finds 0 main sites, `inline` buys nothing but costs 133 B per site, candidate to remove |
| util | NonEmptyString.kt:96 | replaceFirstChar | `(Char) -> Char` | 99 | 6 | 594 | keep (small; revisit only with allocation evidence) |
| util | IO.kt:26 | IO.capture | `context(IO) () -> Unit` | 59 | 0 in main (test use only: ConsumerMainTest) | 0 | remove-candidate: no main call site, lambda used only by tests |
| util | Nullable.kt:43 | nullable | `context(BreakContext) () -> T` | 41 | 44 | 1804 | keep |
| util | Nullable.kt:58 | breakable | `context(BreakContext) () -> Unit` | 35 | 2 | 70 | keep |
| util | Nullable.kt:68 | mapNullable | `context(BreakContext) (T) -> R?` | 170 | 10 | 1700 | keep, largest util body; verdict needs the allocation delta in 201-02 |
| util | Nullable.kt:74 | holds | `context(BreakContext) () -> Boolean` | 60 | 3 | 180 | keep |
| util | Catching.kt:13 | catchToNull | `() -> T` | 27 | 20 | 540 | keep |
| metadata-frontend | MetadataReader.kt:67 | AnnotationNode.value | none (`reified T`) | 195 | 0 in main (5 in tests) | 0 | keep (`reified` requires inline); note 0 main callers, dead-in-main question for the owner of that file, not an inline question |
| tasty-emitter | pickle/ClassPickler.kt:119 | buffer | `TastyBuffer.() -> Unit` | 56 | 73 (Scala3TreePickler 72, ClassPickler) | 4088 | keep, hot pickling path, small body |

Verdict basis (CONTEXT rule): inline when a lambda sits on a hot or allocation-sensitive path or needs `reified`, small body. Sizes above are all under 200 B. Allocation effect per function was NOT measured individually (see baseline below, which is whole-derivation only).

## Non-inline functions with a function-type parameter (48 in `kettle-*/src/main`)

Found by a scratch scanner (`scan.py` in the session scratchpad) that parses each `fun` declaration and its top-level parameter list. Not covered: function-typed constructor parameters, function-typed properties, `typealias`ed function types. Grouped; sizes are measured only for the add-candidates.

- Class-bytes lookup forwarders, `hostClassBytes` / `externalClassBytes` / `classpathClassBytes` / `classBytes` / `hostBytes` (27 functions: CaseClassModuleForwarders, CaseClassRuntimeBacking, ModuleFacadeRuntimeBacking, PlainAccessorRuntimeBacking, InlineBodyTransplantRuntimeBacking, TastyAttributionPass, RuntimeBackingPass, ReifiedClassVariantRewriter, DefaultForwarderRuntimeBacking, AsmClassFacts, MetadataMemberExtractor, DerivedJarAssembler): the parameter is passed through several frames, has `= { null }` defaults, is stored or forwarded, and is called per class (not per instruction). Verdict: keep non-inline (a forwarded value parameter cannot be inlined past the first frame without `noinline`).
- Mapper predicates (`childIsEmittable`, `childMappingFailureReason`, `describeSkipped`; ClassDefMapping x3, SealedHierarchySynthesis, CompanionSynthesis): forwarded through private helpers. Keep.
- Builder lambdas stored in lists or passed to ASM (`ClassFileEditor.method/appendToClinit/emitClinit/augment/moduleClass`, `DirectBoxBridgeRuntimeBacking.emitTransplantedBody`, `ReifiedClassVariantRewriter.add`, `InlineBodyTransplantRuntimeBacking.track`, `NameTableWriter.intern`, `ClassReader.visit`): stored or large body. Keep.
- Add-candidates (lambda invoked directly, not stored, small body), call sites in main from grep, size from `javap`:

| function | file | size (B) | main call sites | lambda |
|---|---|---|---|---|
| ReifiedMarkerOps.isCheck | reified/ReifiedMarkerOps.kt:25 | 55 | 2 | `MethodVisitor.() -> Unit` |
| ReifiedMarkerOps.cast | reified/ReifiedMarkerOps.kt:32 | 82 | 2 | `MethodVisitor.() -> Unit` |
| resolveBacked | classfile/ValueClassErasureBridgeRuntimeBacking.kt:182 | 33 plus 89 for the `mapNotNull` lambda body | 2 | `(T) -> BackingResult<R>` |
| filterVerified | classfile/DirectBoxBridgeRuntimeBacking.kt:487 | 139 | 1 | `(T) -> String?` |

  Verdict: add-candidate, unproven. Each is called a handful of times per class on the derivation path, not per instruction; the expected saving is one lambda object per call and the allocation effect was not measured per function. 201-02 must measure the allocation delta of each against the baseline below and drop any whose delta is within the run-to-run spread.

Remove-candidates by "no lambda parameter": none of the 13 (the only lambda-free inline function, `AnnotationNode.value`, is `reified`).

## Allocation baseline (before any change)

- Harness: scratch Java program (`AllocHarness`, scratchpad `h/`), outside the repo. It calls `ConsumerMain.main(String[])` (headless entry for `DerivedJarAssembler.assemble`) on the calling thread and reports `com.sun.management.ThreadMXBean.getThreadAllocatedBytes` deltas per run.
- Input: the `kettle-util` plain jar built from `dfa29a731` (patched=6 created=0 backed=21 skipped=4 in the derivation output); classpath roots kotlin-stdlib and annotations jars. JDK 21.0.11, default GC and heap, no tuning.
- Warm-up 5 runs discarded, N = 15 measured runs in one JVM.
- Result (bytes allocated by the derivation thread per run): **median 20,324,184 (about 20.3 MB)**, min 20,071,696, max 20,376,832; spread (max - min) 305,136 B = 1.5 percent of the median. Raw run lines are in the scratchpad file `h/alloc.err`.
- Limits: only the calling thread is counted, so any work moved to other threads is not seen; one fixture jar only; the number is whole-derivation, not attributed to a single inline function. A change smaller than about 300 KB per derivation is inside the spread and cannot be called a measured win on this harness.
- Re-run command for 201-02 (after rebuilding the four jars at the change): `java -cp <runtime classpath jars>:kettle-consumer.jar:<harness classes> AllocHarness 5 15 <kettle-util jar> <kotlin-stdlib:annotations>`; classpath came from a scratch Gradle init script that prints `:kettle-consumer` `runtimeClasspath`.

## Not measured

- Call sites in test sources for every function; call sites of `NonEmptyList.map` in main (receiver type not greppable).
- Per-function allocation delta of any inline or add-candidate (needs a changed build; plan 201-02).
- `javap` size is of the standalone method, not the per-site inlined size (that depends on the call site and is not measured).
- Multi-thread allocation and any fixture other than kettle-util.
- `examples/` and `buildSrc` higher-order and inline functions.
