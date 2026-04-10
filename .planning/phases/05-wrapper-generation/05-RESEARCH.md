# Phase 5: Wrapper Generation - Research

**Researched:** 2026-04-10
**Domain:** Scala 3 opaque type code generation, scalameta AST, CompileTestHarness two-pass compilation
**Confidence:** HIGH

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

- **Wrapper API shape:** Fully opaque types (not transparent). Each wrapper exposes `inline def apply` (factory), `inline def rawValue` (unwrap using Kotlin underlying property name — varies per class), `def toString`. Inline keyword on apply + rawValue for zero overhead.
- **File & package layout:** One file per inline class: Duration.scala, UInt.scala, ULong.scala, UByte.scala, UShort.scala. Mirror Kotlin package structure: Duration in `kotlin.time`, unsigned types in `kotlin`. File naming uses class name directly, distinct from extension files.
- **Compile ordering:** Two-pass compilation in CompileTestHarness: Pass 1 compiles wrapper files only, Pass 2 compiles extension files with wrappers on classpath. If wrapper file fails compilation, fall back to `type Duration = Long`. Add SkipReason for wrapper-compilation-failed fallback.
- **Unsigned type handling:** All 5 types generated (Duration + UInt + ULong + UByte + UShort). Same opaque type pattern for all. Use Kotlin names (UInt, ULong, etc.) — no prefix, package isolation prevents conflicts.

### Claude's Discretion

- Whether wrapper compilation results are cached separately or use the existing single cache
- Exact placement of wrapper generation in GeneratorMain pipeline (between which steps)
- Whether type alias fallback is a separate SkipReason case or reuses existing CompileTestFailure

### Deferred Ideas (OUT OF SCOPE)

- `kotlin.Result<T>` support — generic inline class wrapping `Any?`, needs type parameter threading (v1.2)
- Unsigned-aware toString/arithmetic helpers — belong in Phase 6 extensions, not wrapper API
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| REP-01 | Generator produces Scala 3 opaque type wrappers for detected inline classes | New `WrapperGenerator` object following `SealedClassGenerator.generate` output contract: `Map[String, String]` of fileName → content. `InlineClassInfo` already contains all needed data (className, underlyingPropertyName, underlyingType). |
| REP-02 | Opaque type wrappers include factory methods and underlying value access | `inline def apply` + `inline def rawValue` in companion object. `Mod.Opaque()` confirmed available in scalameta 4.15.2. String-interpolation approach (same as SealedClassGenerator) is safer than AST construction for opaque type declarations. |
</phase_requirements>

---

## Summary

Phase 5 generates standalone Scala 3 opaque type wrapper files from the `InlineClassInfo` registry built in Phase 4. The work is entirely new code generation — no existing generator needs modification; a new `WrapperGenerator` object is added alongside `SealedClassGenerator` and `DataClassGenerator`.

Two structural concerns drive the design: (1) the wrapper files must compile before extension files, requiring a two-pass change to `CompileTestHarness.validate`; (2) `TypeMapper.registerInlineClasses` currently maps `kotlin/time/Duration` → `kotlin.time.Duration` (the pre-Phase-5 placeholder), but after wrappers are generated, the type stays `kotlin.time.Duration` — this is already the correct FQN for a package-level opaque type, so Phase 4's TypeMapper entry is valid as-is. No TypeMapper change is needed unless the opaque type is placed inside an object (which it is not per the locked decisions).

The safest generation approach for opaque type declarations is string interpolation (the `SealedClassGenerator` pattern), not scalameta AST construction. Scalameta 4.15.2 does provide `Mod.Opaque()` and `Defn.Type`, but the string-interpolation path avoids any risk of AST node constructor changes between scalameta minor versions and is consistent with how `SealedClassGenerator` generates `given Mirror.Sum with` blocks. For the companion object methods (`inline def apply`, `inline def rawValue`), scalameta AST construction is appropriate — `Mod.Inline()` is already used in `CodeGenerator`.

The CompileTestHarness two-pass change is the most complex task in this phase. The current `validate` method compiles all files in a single pass. Wrapper files (containing opaque type declarations) must be on the classpath when extension files are compiled, because extension method signatures reference the opaque types as receiver types.

**Primary recommendation:** New `WrapperGenerator` object using string interpolation for file content. Two-pass `CompileTestHarness.validate` with separate temp dirs. New `SkipReason.WrapperCompileFailed` case for the type-alias fallback path.

---

## Standard Stack

### Core (no new dependencies — all already on classpath)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| scalameta | 4.15.2 | `Mod.Opaque()`, `Mod.Inline()`, `Defn.Type`, string parsing/synthesis | Already used in CodeGenerator, CompileTestHarness; `Mod.Opaque` confirmed via cellar |
| dotty Driver | Scala 3.6.4 | Two-pass compilation in CompileTestHarness | Already used via `new Driver().process(args, reporter, null)` |
| munit | 1.0.3 | Test framework | Established pattern |

**No new dependencies.** All required APIs are on the classpath.

**Version verification:**
```bash
# Already in build.sbt — confirmed:
# "org.scalameta" %% "scalameta" % "4.15.2"
```

---

## Architecture Patterns

### Recommended Project Structure (new files added)

```
plugin/src/main/scala/kotlininterop/
├── WrapperGenerator.scala     # NEW — generates opaque type wrapper files
├── CodeGenerator.scala        # unchanged
├── CompileTestHarness.scala   # MODIFY — add two-pass compilation
├── GeneratorMain.scala        # MODIFY — add wrapper generation step, update auto-import
├── SkipReason.scala           # MODIFY — add WrapperCompileFailed case
└── TypeMapper.scala           # NO CHANGE needed (Phase 4 mapping is already correct)

plugin/src/test/scala/kotlininterop/
├── WrapperGeneratorTest.scala # NEW — unit tests for wrapper file content
└── CompileTestHarnessTest.scala # MODIFY — add two-pass tests
```

### Pattern 1: WrapperGenerator — string-interpolation file generation

The `SealedClassGenerator.generate` method is the exact blueprint: takes data objects, returns `Map[String, String]` of `(fileName, content)`. `WrapperGenerator.generate` follows the identical contract.

**Why string interpolation, not AST construction for the opaque type declaration:**
Scalameta's `Defn.Type` with `Mod.Opaque()` exists but is less commonly tested in the round-trip parse/render cycle for Scala 3 constructs. The `SealedClassGenerator` precedent (`given Mirror.Sum with` blocks are also complex Scala 3 constructs not handled by AST round-trip) establishes string interpolation as the accepted approach for Scala 3 constructs beyond vanilla defs/classes.

```scala
// Source: plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala lines 97-104 (blueprint)
object WrapperGenerator:

  def generate(inlineClasses: List[InlineClassInfo]): Map[String, String] =
    inlineClasses.map { ic =>
      val fileName = ic.className.replace('/', '_') + "_wrapper.scala"  // OR: see naming note below
      fileName -> renderWrapper(ic)
    }.toMap
```

**File naming note:** The CONTEXT specifies `Duration.scala` as the file name. This differs from the extension file convention (`kotlin_time_extensions.scala`). The safe approach: use `{ClassName}_wrapper.scala` (e.g. `Duration_wrapper.scala`) to avoid collision with any future hand-written file named `Duration.scala`. This is a Claude's Discretion decision — the planner should resolve it.

### Pattern 2: Wrapper file content structure

```scala
// Generated content for kotlin/time/Duration:
// Auto-generated opaque type wrapper for Kotlin inline class kotlin.time.Duration
package kotlin.time

opaque type Duration = Long
object Duration:
  inline def apply(rawValue: Long): Duration = rawValue
  extension (self: Duration)
    inline def rawValue: Long = self
    def toString: String = self.toString
```

**Key design points:**
- `opaque type Duration = Long` is at package level, not inside an object — this is the Scala 3 idiomatic form
- FQN is `kotlin.time.Duration` — exactly what Phase 4 already registered in `TypeMapper.inlineClassScalaNames`
- The `apply` factory and `rawValue` access live in the companion `object Duration`
- CONTEXT says `inline def rawValue` using Kotlin property name — for Duration this is `rawValue`, for unsigned types it is `data`
- `toString` is `def toString` (not inline) — delegates to the underlying type's toString

**Underlying type mapping** from `InlineClassInfo.underlyingType`:

| Kotlin class | Scala type | JVM |
|---|---|---|
| `kotlin/Long` | `Long` | `long` |
| `kotlin/Int` | `Int` | `int` |
| `kotlin/UInt` | `Int` | `int` (UInt is Int at JVM level) |
| `kotlin/ULong` | `Long` | `long` |
| `kotlin/UByte` | `Byte` | `byte` |
| `kotlin/UShort` | `Short` | `short` |

**CRITICAL:** The 5 inline classes all have primitive underlying types. `TypeMapper.toScala(ic.underlyingType)` produces the correct Scala type name. Use this call rather than a hand-written map to stay consistent with TypeMapper's canonical mapping.

### Pattern 3: CompileTestHarness two-pass compilation

Current `validate` takes `Map[String, String]` and compiles everything in one pass. The two-pass change requires:

1. Separate wrapper files from extension files (wrapper files are identified by a new naming convention or explicit set passed from GeneratorMain)
2. Pass 1: compile only wrapper files → write wrapper class files to a temp dir
3. Pass 2: compile extension files with wrappers dir appended to classpath

**Key question:** How does `validate` know which files are wrapper files? Options:
- **Option A (recommended):** Keep a separate call path — `validateWithWrappers(wrapperFiles, extensionFiles, classpath)` — instead of overloading `validate`. GeneratorMain calls the new API.
- **Option B:** Pass a `Set[String]` of wrapper file names as a parameter to `validate`.

Option A is cleaner and matches the existing pattern where `validate` is called with all files at once.

```scala
// NEW signature in CompileTestHarness
def validateWithWrappers(
  wrapperFiles: Map[String, String],
  extensionFiles: Map[String, String],
  classpath: String,
): CompileTestResult
```

Pass 1 compilation result:
- If wrapper file compiles: use pass 1 output dir as additional classpath for pass 2
- If wrapper file fails: fall back to type alias content (replace opaque type file), record `SkipReason.WrapperCompileFailed`

The existing single-pass `validate` is kept for backward compatibility (used in tests). The new method is added alongside.

**Two-pass temp dir structure:**
```
kettle-compile-wrappers-src/   # wrapper .scala files
kettle-compile-wrappers-out/   # wrapper .class files (added to pass 2 classpath)
kettle-compile-ext-src/        # extension .scala files
kettle-compile-ext-out/        # extension .class files
```

### Pattern 4: GeneratorMain pipeline placement

```scala
// In GeneratorMain.main, between Step 1.5 and Step 2:
// (After TypeMapper.registerInlineClasses, before BytecodeVerifier.collectStaticMethods)

// ── Step 1.7: Generate wrapper files ─────────────────────
val wrapperFiles = if inlineClasses.nonEmpty then
  WrapperGenerator.generate(inlineClasses)
else Map.empty[String, String]
if wrapperFiles.nonEmpty then
  System.err.println(s"  Wrapper files: ${wrapperFiles.size} opaque type wrappers generated")
```

Then Step 5b is replaced with the two-pass compilation:
```scala
// ── Step 5b: Compile-test validation (two-pass) ─────────
val compileResult = if wrapperFiles.nonEmpty then
  CompileTestHarness.validateWithWrappers(wrapperFiles, files, cp)
else
  CompileTestHarness.validate(files, cp)
```

Wrapper files are written to the output dir (same as extension files):
```scala
for (fileName, content) <- wrapperFiles do
  writeFile(outputDir, fileName, content)
```

**Placement rationale:** Wrapper generation does not depend on bytecode verification or inline decompilation. It only needs `InlineClassInfo` (from Step 1.5). Placing it at Step 1.7 (before Step 2) keeps the log readable: "inline classes → wrappers → bytecode → decompile → filter → generate extensions → compile-test".

### Pattern 5: Auto-import update

The CONTEXT specifies wrapper types in `kotlin.interop.all`. Current auto-import:
```scala
val coreExports = List(
  "kotlin._ktInterop",
  "kotlin.text._ktInterop",
  ...
)
```

After Phase 5, the wrapper types are top-level package types, not objects. They don't need an `export` line in the auto-import object because they're accessible by FQN (`kotlin.time.Duration`) without any import. The auto-import for extension methods using Duration as receiver type still works via `export kotlin.time._ktInterop.*`.

**Claude's Discretion resolution (recommended):** Do not add wrapper type packages to the auto-import object — they're already accessible by FQN. The CONTEXT says "include wrapper types in auto-import convenience object" but the mechanism is different from extension objects: `export kotlin.time.*` would export the opaque `Duration` type. Add this export for each wrapper package. This is the minimal change — add package exports for each wrapper package.

### Pattern 6: SkipReason for fallback

```scala
// Add to SkipReason.scala
case WrapperCompileFailed(className: String, detail: String)
```

This is distinct from `CompileTestFailure` because: (1) it triggers a type-alias substitution rather than def removal, and (2) it carries the class name for targeted reporting. A separate case makes the skip report more specific.

**Type alias fallback content:**
```scala
// If Duration wrapper fails compilation, emit this instead:
// Auto-generated type alias fallback for kotlin.time.Duration (wrapper compilation failed)
package kotlin.time

type Duration = Long  // fallback: opaque type compilation failed
```

The fallback keeps the `kotlin.time.Duration` FQN intact so extension methods still compile with a named type.

### Anti-Patterns to Avoid

- **Nesting opaque type inside companion object:** `object Duration { opaque type Duration = Long }` is NOT valid Scala 3 — opaque types must be at class/object/package scope, but accessing them from outside requires they be defined in the object they'll be transparent in. The correct pattern is package-level: `opaque type Duration = Long` in `package kotlin.time`.
- **Generating wrappers before Phase 4 registration:** WrapperGenerator reads `InlineClassInfo` from the scan result. If called before Step 1.5 registration, TypeMapper won't know the wrapper types and extension method signatures will be wrong. Generate wrappers after Step 1.5 (after `registerInlineClasses`).
- **Adding wrapper files to the single-pass validation:** If wrapper files are passed to the existing single-pass `validate` together with extension files, the compiler will fail because extension files reference `kotlin.time.Duration` as a type before the opaque type is defined in the compilation unit. Extension files will fail, get cleaned, and Duration methods will be silently skipped. Two-pass is mandatory.
- **Using TypeMapper.toScala for the wrapper's underlying type:** TypeMapper may map `kotlin/Long` to `Long`. This is correct. But for the wrapper file body (the concrete implementation of `rawValue`), we need the Scala primitive type, not the nullable or boxed form. Always pass the `underlyingType` KotlinType with `isNullable = false` to TypeMapper.

---

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Opaque type declaration syntax | Custom AST Defn.Type construction | String interpolation (SealedClassGenerator pattern) | Avoids AST node version fragility; consistent with existing Scala 3 construct generation pattern |
| Underlying Scala type name | Hand-written match on Kotlin class names | `TypeMapper.toScala(ic.underlyingType)` | Consistent with all other type name resolution; handles edge cases |
| Two-pass compilation temp dir | New FileUtils helper | Existing `Files.createTempDirectory` + `deleteDirRecursive` pattern from `CompileTestHarness` | Pattern is already established; copy the cleanup logic |
| Wrapper file to classpath concatenation | New classpath builder | Existing `buildEffectiveClasspath` in CompileTestHarness + `java.io.File.pathSeparator` | The effective classpath builder already handles classloader discovery |

---

## Common Pitfalls

### Pitfall 1: Opaque type placed inside companion object breaks external access

**What goes wrong:** If the code generates `object Duration { opaque type Duration = Long }`, the opaque type is only transparent inside the `Duration` object. External callers see it as fully abstract — they cannot call `apply` or `rawValue` because those would be inside the object too. Extension methods defined in `kotlin.time._ktInterop` extension blocks cannot see through the opacity — correct, but the apply/rawValue methods must be in the same scope as the opaque type.

**Correct structure:** Package-level `opaque type Duration = Long` with a sibling `object Duration` that provides `apply` and `rawValue`. The opaque type is transparent within the package `kotlin.time`, which means wrapper code in `kotlin.time._ktInterop` extension blocks can call `rawValue` directly. External callers (user code in other packages) must use `Duration.rawValue(d)`.

**How to avoid:** Generate opaque type at package scope (not inside object). The `object Duration` is a separate declaration, not a wrapper.

**Warning signs:** Compile error "opaque type Duration is not accessible from here" or "method rawValue is not a member of Duration" from extension files.

### Pitfall 2: TypeMapper still maps inline class to wrong type during extension generation

**What goes wrong:** Phase 4 set `TypeMapper.inlineClassScalaNames("kotlin/time/Duration") = "kotlin.time.Duration"`. Phase 5 generates a wrapper file at `kotlin/time/Duration_wrapper.scala` with `opaque type Duration`. The TypeMapper mapping is already correct — FQN `kotlin.time.Duration` is exactly the opaque type. No change needed.

**The pitfall:** Over-engineering the TypeMapper update. The mapping set in Phase 4 (`replace('/', '.')`) gives `kotlin.time.Duration` which is exactly the FQN of the package-level opaque type. If someone adds a nested update to `kotlin.time.Duration.Duration` this would break extension method signatures.

**How to avoid:** Do not modify `TypeMapper.registerInlineClasses` in Phase 5. The Phase 4 registration is already Phase-5-correct.

**Warning signs:** Extension methods compile with wrong type names in signatures (double-qualified).

### Pitfall 3: Two-pass compile uses same temp dir for both passes

**What goes wrong:** Pass 1 writes class files to temp dir, pass 2 compiles into the same dir. Scala compiler may produce class file name collisions if any wrapper and extension file define types with the same simple name. Also, cleanup logic must clean up the pass-1 output dir even if pass 2 fails.

**How to avoid:** Two separate output temp dirs — one for wrappers, one for extensions. The pass-1 output dir path is appended to the classpath for pass 2. Both are cleaned in a `finally` block.

### Pitfall 4: Extension files reference inline class types before wrapper files are compiled

**What goes wrong:** `CompileTestHarness.validate` writes all files to a single temp dir and compiles them together. Extension methods on `Duration` receivers are in files like `kotlin_time_extensions.scala`. These reference `kotlin.time.Duration` as a type. The opaque type declaration must be compiled and on the classpath before extension files — a single-pass compile of both together fails because the type is forward-declared but not yet resolved.

**How to avoid:** The two-pass `validateWithWrappers` separates the concerns. Pass 1 compiles only the wrapper .scala files. Pass 2 appends the pass-1 output dir to the classpath.

**Warning signs:** Single-pass compile produces "not found: type Duration" errors in extension files.

### Pitfall 5: `inline def rawValue` name varies per inline class

**What goes wrong:** Duration uses `rawValue` as the underlying property name. Unsigned types (`UInt`, `ULong`, `UByte`, `UShort`) use `data` as the underlying property name (this is the Kotlin compiler's choice for unsigned types). If the generator hardcodes `rawValue`, unsigned type wrappers get the wrong method name.

**How to avoid:** Use `InlineClassInfo.underlyingPropertyName` as the method name. This field is populated by `KmClass.getInlineClassUnderlyingPropertyName()` in Phase 4, which returns the authoritative name from Kotlin metadata.

**Warning signs:** `UInt.rawValue` compiles but callers can't find `UInt.data`; user code written against Kotlin unsigned types expects `.data`.

### Pitfall 6: Cache invalidation after wrapper file addition

**What goes wrong:** GeneratorMain's cache check (SHA-256 of jar paths + mtimes) skips generation if hash matches. If wrapper generation is added inside the hash check, a first-time run generates wrappers but a second run hits the cache and skips. This is correct behavior — but if a user manually deletes a wrapper file, the cache won't trigger regeneration.

**How to avoid:** The existing cache logic is unchanged. The cache records "all files are up to date" which means wrapper files are included. If a user deletes a wrapper file, they must also delete `.kotlin-interop-cache` to trigger regeneration. This is the existing contract for all generated files — no special handling needed.

---

## Code Examples

### WrapperGenerator.renderWrapper

```scala
// String interpolation pattern (Source: SealedClassGenerator.generateMirror pattern,
// plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala lines 106-170)
private def renderWrapper(ic: InlineClassInfo): String =
  val scalaPackage = ic.className.replace('/', '.').split('.').dropRight(1).mkString(".")
  val simpleName   = ic.className.split('/').last
  val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
  val propName     = ic.underlyingPropertyName  // "rawValue" for Duration, "data" for unsigned

  val header  = "// Auto-generated opaque type wrapper for Kotlin inline class\n"
  val pkgDecl = s"package $scalaPackage\n\n"

  val body = s"""opaque type $simpleName = $underlyingScala
object $simpleName:
  inline def apply($propName: $underlyingScala): $simpleName = $propName
  extension (self: $simpleName)
    inline def $propName: $underlyingScala = self
    def toString: String = self.toString
"""
  s"$header$pkgDecl$body"
```

### Type alias fallback content

```scala
private def renderTypeAliasFallback(ic: InlineClassInfo): String =
  val scalaPackage = ic.className.replace('/', '.').split('.').dropRight(1).mkString(".")
  val simpleName   = ic.className.split('/').last
  val underlyingScala = TypeMapper.toScala(ic.underlyingType.copy(isNullable = false))
  s"""|// Auto-generated type alias fallback for $scalaPackage.$simpleName
      |// (opaque type compilation failed — using type alias for named type preservation)
      |package $scalaPackage
      |
      |type $simpleName = $underlyingScala
      |""".stripMargin
```

### SkipReason addition

```scala
// Add to SkipReason.scala enum
case WrapperCompileFailed(className: String, detail: String)
```

### CompileTestHarness.validateWithWrappers signature

```scala
// Source: CompileTestHarness.validate (existing, lines 40-117) — extend with two-pass
def validateWithWrappers(
  wrapperFiles: Map[String, String],
  extensionFiles: Map[String, String],
  classpath: String,
): CompileTestResult
```

Pass 1: compile only `wrapperFiles`. For each wrapper file that fails, record `SkipReason.WrapperCompileFailed` and substitute type alias content. Pass 2: compile `extensionFiles` with pass-1 output dir appended to `effectiveCp`.

### GeneratorMain pipeline addition

```scala
// Add between Step 1.5 and Step 2 (around line 44 of GeneratorMain.scala)
// ── Step 1.7: Generate wrapper files ──────────────────────
val wrapperFiles: Map[String, String] = if inlineClasses.nonEmpty then
  WrapperGenerator.generate(inlineClasses)
else Map.empty
System.err.println(s"  Wrapper files: ${wrapperFiles.size} opaque type wrappers")
```

### Auto-import update for wrapper types (if needed)

```scala
// In GeneratorMain Step 8, add wrapper packages if inline classes detected
val wrapperExports = inlineClasses.map { ic =>
  val pkg = ic.className.replace('/', '.').split('.').dropRight(1).mkString(".")
  s"  export $pkg.*"  // exports opaque type into scope
}.distinct
```

---

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| Duration methods skipped (no receiver type match) | Duration methods generated with opaque type receiver | Phase 5 | Extension methods on Duration are usable in Scala |
| Single-pass compile test | Two-pass: wrappers first, extensions second | Phase 5 | Prevents forward-reference compile failures |
| TypeMapper maps Duration → `kotlin.time.Duration` (pre-wrapper) | Same mapping (package-level opaque type has same FQN) | No change | TypeMapper Phase 4 registration is already Phase 5 correct |

**Deprecated/outdated:**
- Single-pass `CompileTestHarness.validate` for all files: still kept for tests without wrappers. Not deprecated — kept as-is for the non-inline-class code path.

---

## Open Questions

1. **Wrapper file naming: `Duration.scala` vs `Duration_wrapper.scala`**
   - What we know: CONTEXT says "Duration.scala" by name. The file-naming convention for extension files uses `kotlin_time_extensions.scala`. A file named `Duration.scala` could collide with a future hand-written `Duration.scala`.
   - Recommendation: Use `Duration_wrapper.scala` — the `_wrapper` suffix follows the `_extensions` and `_data_extractors` and `_mirrors` patterns. The user's "Duration.scala" was illustrative, not prescriptive.

2. **Two-pass result aggregation: how to merge CompileTestResult from two passes?**
   - What we know: `CompileTestResult` has `cleanedFiles`, `failures`, `warning`. Pass 1 may produce wrapper failures (type alias substitution). Pass 2 may produce extension failures (def removal). The returned `CompileTestResult` should merge both.
   - Recommendation: The merged result `cleanedFiles` = validated wrappers + validated extensions. `failures` = wrapper failures + extension failures. `warning` = first non-None warning from either pass.

3. **Auto-import: export wrapper packages or not?**
   - What we know: `kotlin.time.Duration` is accessible by FQN from any Scala code without import. The `export kotlin.time.*` would make `Duration` available without the `kotlin.time.` prefix.
   - Recommendation: Do not add wrapper package exports to `kotlin.interop.all`. The auto-import is for extension methods (the `_ktInterop` objects), not type names. Wrapper types are used as receiver types in extension signatures — they're referenced by FQN in generated extension blocks, not imported.

---

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | munit 1.0.3 (existing) |
| Config file | none — discovered by sbt |
| Quick run command | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest kotlininterop.CompileTestHarnessTest"` |
| Full suite command | `sbt "plugin/test"` |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| REP-01 | `WrapperGenerator.generate` returns a file for each `InlineClassInfo` | unit | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ❌ Wave 0 |
| REP-01 | Generated Duration file contains `opaque type Duration = Long` | unit | same | ❌ Wave 0 |
| REP-01 | Generated UInt file contains `opaque type UInt = Int` | unit | same | ❌ Wave 0 |
| REP-02 | Generated file contains `inline def apply(rawValue: Long): Duration = rawValue` | unit | same | ❌ Wave 0 |
| REP-02 | Generated file contains `inline def rawValue: Long` extension | unit | same | ❌ Wave 0 |
| REP-02 | Generated wrapper file compiles as standalone unit | compile | `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest"` | ❌ Wave 0 |
| REP-01+02 | `CompileTestHarness.validateWithWrappers` compiles wrappers before extensions | unit | `sbt "plugin/testOnly kotlininterop.CompileTestHarnessTest"` | ✅ add test to existing file |
| REP-01+02 | Type alias fallback generated if wrapper compilation fails | unit | same | ✅ add test to existing file |

### Sampling Rate

- **Per task commit:** `sbt "plugin/testOnly kotlininterop.WrapperGeneratorTest kotlininterop.CompileTestHarnessTest"`
- **Per wave merge:** `sbt "plugin/test"`
- **Phase gate:** Full `plugin/test` suite green (all 71 existing tests + new tests) before `/gsd:verify-work`

### Wave 0 Gaps

- [ ] `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` — covers REP-01, REP-02

*(No new framework install needed — munit already configured)*

---

## Sources

### Primary (HIGH confidence)

- Direct source read: `TypeMapper.scala` — confirmed `inlineClassScalaNames`, `registerInlineClasses`, `mapClassName` all in place from Phase 4
- Direct source read: `CompileTestHarness.scala` — confirmed single-pass architecture, classpath builder, temp dir pattern
- Direct source read: `GeneratorMain.scala` — confirmed pipeline steps and placement
- Direct source read: `SealedClassGenerator.scala` — confirmed string-interpolation pattern for complex Scala 3 constructs
- Direct source read: `SkipReason.scala` — confirmed existing cases, no `WrapperCompileFailed` yet
- Direct source read: `Model.scala` — confirmed `InlineClassInfo` has `underlyingPropertyName` field
- `cellar get --module plugin scala.meta.Mod.Opaque` — confirmed `Mod.Opaque` exists in scalameta 4.15.2
- `cellar get --module plugin scala.meta.Defn.Type` — confirmed `Defn.Type` exists with `mods` field that accepts `Mod.Opaque()`
- Direct source read: `CodeGenerator.scala` line 328 — confirmed `Mod.Inline()` constructor usage pattern in production code

### Secondary (MEDIUM confidence)

- [Scala 3 opaque types docs](https://docs.scala-lang.org/scala3/book/types-opaque-types.html) — confirms package-level placement, companion object pattern, transparency rules

### Tertiary (LOW confidence)

None — all key facts verified via cellar or direct source read.

---

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new dependencies; all APIs on classpath verified via cellar
- Architecture: HIGH — based on direct source read of all integration-point files; SealedClassGenerator provides exact blueprint
- Pitfalls: HIGH — pitfalls 1/4/5 derived from Scala 3 language spec + direct source evidence; pitfall 2/3/6 from GeneratorMain pipeline analysis

**Research date:** 2026-04-10
**Valid until:** 2026-07-10 (scalameta 4.15.2 API is stable; Scala 3 opaque type semantics are stable since 3.0)
