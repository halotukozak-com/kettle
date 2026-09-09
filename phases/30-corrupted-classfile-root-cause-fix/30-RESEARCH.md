# Phase 30: Corrupted Classfile — Root-Cause & Fix - Research

**Researched:** 2026-09-09
**Domain:** TASTY binary pickling format (dotc's `dotty.tools.tasty`/`dotty.tools.dotc.core.tasty`), Kettle's own derived-jar assembly pipeline
**Confidence:** HIGH — the root cause was reproduced end-to-end from scratch against the real, unmodified, published `com.squareup.okhttp3:okhttp-jvm:5.5.0` jar in this session, traced to an exact byte offset and an exact line of Kettle's own emitter, cross-referenced against real dotc compiler source (both `scala3-compiler_3:3.3.8` and `3.8.4`, this project's own two matrix legs), and the fix DIRECTION was empirically validated by hand-patching the corrupted `.tasty` bytes and re-running a real scalac compile that then succeeded.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Phase Boundary (verbatim intent, condensed — see 30-CONTEXT.md for full text)
Ground truth: `project_kettle_engine_gaps_from_examples` memory (finding #5) and `examples/consumer-showcase/README.md`'s "What this found" §5 — both document the SAME real, measured failure found while building a real sbt project consuming real, unmodified `com.squareup.okhttp3:okhttp-jvm` via `kettle-sbt-plugin`.

**The exact measured symptom** (verbatim from the real scalac error):
```
error while loading WebSocketListener,
  class file okhttp3/WebSocketListener.class is broken (version 52.0),
  reading aborted with class java.lang.ArrayIndexOutOfBoundsException:
  Index 499 out of bounds for length 499
```
Triggered merely by referencing `okhttp3.OkHttpClient` (via `OkHttpClient.Builder`) — no explicit use of `WebSocketListener` needed. A genuine scalac classfile-reader crash, not a Kettle-level exception.

**What Phase 30 owes**, per ROADMAP's four success criteria:
1. A written root-cause diagnosis — WHICH byte-level classfile-assembly step produces the corrupted classfile — backed by real measured evidence, never speculation.
2. A regression-test fixture matching the triggering real bytecode shape derives to a well-formed classfile, confirmed by a real classfile reader with no crash.
3. Real, unmodified `com.squareup.okhttp3:okhttp-jvm` — `OkHttpClient`/`OkHttpClient.Builder`/`WebSocketListener` — derives via Kettle with no classfile-reader crash, confirmed by a real scalac compile that loads the derived jar.
4. States explicitly whether the same class of corruption reproduces in any OTHER derived classfile in the same jar, or is confirmed isolated — documented either way.

**FROZEN BOUNDARY LIFTED THIS PHASE** for exactly the module(s) investigation locates the bug in — `kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`, `kettle-metadata-frontend/src/main`. Investigate first, edit only what evidence points to. STILL frozen: every delivery-layer module (`kettle-consumer`'s own CLI contract, `kettle-gradle-plugin`, `kettle-consumer-support`, `kettle-sbt-plugin`, `kettle-mill-plugin`).

### Implementation Decisions (from CONTEXT.md)
- **Investigation-first, no premature fix commitment.** Wave 0 (no requirement ID) should reproduce the crash from scratch, `javap -v`/byte-diff the original vs. derived classfile, and trace which pass introduces the divergence BEFORE any fix is designed.
- **Regression fixture shape.** BOTH a synthetic/minimal fixture reproducing the byte-level triggering shape AND the real `com.squareup.okhttp3:okhttp-jvm` end-to-end re-run (CORRUPT-02) — mirrors this project's "synthetic fixture + real triggering library" pairing precedent.
- **Where the investigation runs.** Reuse `kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/` conventions only if a real subprocess build is needed. This phase does NOT need a new build-tool harness — it is an engine bug.
- **Scope of "OTHER derived classfiles" (SC4).** A real sweep across the WHOLE derived `okhttp-jvm` jar (not just `WebSocketListener`) to answer SC4 with real evidence.

### Deferred Ideas (OUT OF SCOPE)
- Fixing DATAOBJ-01/02, MULTIFILE-01/02, BYTEARRAY-01/02, ABSTRACT-01/02 — Phases 31/33/32 respectively. **This includes NOT fixing the abstract/concrete-flag correctness question** — this research found WebSocketListener's OWN class-level `ABSTRACT` flag is written CORRECTLY (the real class genuinely is `abstract`); this phase's corruption is a structural pickling-output-shape defect, unrelated to ABSTRACT-01's "wrongly-abstract METHOD flags" bug (see "Open Questions" below for the one legitimate cross-check the CONTEXT.md itself asked for, and its answer).
- `examples/consumer-showcase/` reverting to real OkHttp — Phase 34's concern.
- Any delivery-layer change — out of v1.4's whole scope.
- `kettle-runtime` — a v1.5+ candidate, unrelated.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| CORRUPT-01 | Kettle's derived-jar assembler never emits a classfile that crashes a downstream JVM classfile reader; root-cause and fix the specific `WebSocketListener.class`/AIOOBE-499 corruption. | Root cause fully traced to `kettle-tasty-emitter`'s `TastyFileWriter.assemble` (never emits any TASTY section after "ASTs") combined with a real, confirmed dotc `TreeUnpickler.readModifiers` one-byte-lookahead-past-EOF defect that fires specifically when a symbol's `ABSTRACT` modifier tag is the LITERAL LAST BYTE of the whole `.tasty` file. Fix direction (append one more, distinctly-named, zero-length trailing TASTY section) is empirically validated in this session — see "Architecture Patterns" and "Code Examples" below. |
| CORRUPT-02 | A real regression test against real `okhttp-jvm`'s `OkHttpClient`/`OkHttpClient.Builder`/`WebSocketListener` confirms the derived classfile is well-formed and loads correctly under real scalac. | A full, real, reproducible repro harness (classpath assembly, `DerivedJarAssembler.assemble` invocation, real `dotty.tools.dotc.Main` invocation against BOTH matrix legs — 3.3.8 and 3.8.4) is documented below and was executed successfully in this session; the harness generalizes directly into `kettle-testkit`'s existing `ArrowConsumerProofTest`-style pattern (see "Validation Architecture"). |
</phase_requirements>

## Summary

The corruption is **not** in `CompanionClassWriter`'s hand-rolled constant-pool patcher (the initial, natural suspect — it patches the `.class` file's constant pool to add `TASTY`/`Scala` attributes) and **not** in `ClassFileEditor`'s ASM-based augmentation passes. Both were directly tested in this session (`javap -v -p` parses the derived `WebSocketListener.class` cleanly, all 4 class-level attributes present and well-formed) and ruled out.

The real corruption is inside the **`.tasty` file's own binary content**, produced by `kettle-tasty-emitter`'s pickler (`Scala3TreePickler.pickleClass`) and finalized by `TastyFileWriter.assemble`. `TastyFileWriter` deliberately emits **only one TASTY section ("ASTs"), with nothing after it** (a decision recorded and justified in Phase 2's own ground-truth tests, `02-01`, as "Positions and Comments are optional and proven omittable"). For `WebSocketListener` specifically — and, as a real sweep confirmed, for at least 3 of the 144 classfiles derived from real `okhttp-jvm` — the pickled class's own `ABSTRACT` modifier flag byte ends up being the **literal last byte of the whole `.tasty` file**, because nothing (no companion object, no annotations, no further section) follows it. Real dotc's own `TreeUnpickler.readModifiers` has a genuine one-byte-lookahead bug at its `ABSTRACT` case (`TreeUnpickler.scala:734` on 3.8.4 / `:690` on 3.3.8): after consuming the `ABSTRACT` tag byte it unconditionally peeks one more byte (`nextByte`) to check for a following `OVERRIDE` tag, WITHOUT checking whether that next byte physically exists in the underlying array. Real, dotc-produced `.tasty` files never hit this because they always carry additional trailing sections (Positions/Comments) providing a safety margin; Kettle's ASTs-only files provide none. This throws `java.lang.ArrayIndexOutOfBoundsException: Index N out of bounds for length N` where `N` is EXACTLY the `.tasty` file's own byte length — which is precisely the "Index 499 out of bounds for length 499" in the original bug report (`WebSocketListener.tasty` is exactly 499 bytes).

This is confirmed to reproduce on BOTH of this project's own supported Scala matrix legs (3.3.8 and 3.8.4), through two DIFFERENT dotc code paths that produce two DIFFERENT (but textually near-identical) error messages depending on whether dotc resolves the symbol via its classfile-first loader (`ClassfileParser`, 3.3.8 — produces the EXACT original wording "class file ... is broken (version 52.0)") or its tasty-first loader (`SymbolLoaders.TastyLoader`, 3.8.4 — produces "file ... .tasty is broken"). Both wrap the SAME underlying `ArrayIndexOutOfBoundsException` at the SAME `TastyReader.nextByte` call site.

The fix direction was empirically validated (not just theorized): hand-patching the derived `WebSocketListener.tasty` and `Task.tasty` files with 2 extra trailing bytes encoding a well-formed, distinctly-named, zero-length trailing TASTY section (using `TastyBuffer.writeNat` semantics Kettle already depends on) made BOTH files load and compile cleanly under real scalac on BOTH matrix legs, with zero change to the files' own logical content.

**Primary recommendation:** Fix `TastyFileWriter.assemble` (and `NameTableWriter`) to always emit at least one additional, distinctly-named, zero-length trailing TASTY section after "ASTs" (mirroring what real dotc output always naturally has), removing the current `require(section.name == ASTS_SECTION_NAME)` single-section restriction. This closes the WHOLE CLASS of "a symbol's trailing modifier byte happens to be the last byte of the file" bugs, not just the one instance that happened to trigger on `WebSocketListener`.

## Real Root-Cause Investigation Log (what was actually run, this session)

All commands were executed for real in this working directory; nothing below is speculative.

1. **Downloaded the real, unmodified jar** from Maven Central: `com.squareup.okhttp3:okhttp-jvm:5.5.0` (`okhttp-jvm-5.5.0.jar`, SHA-256 verified reachable) plus its real `com.squareup.okio:okio-jvm:3.18.1` compile dependency (per the jar's own POM). Confirmed via `javap -v` that `okhttp3/WebSocketListener.class` inside the REAL jar is `major version: 52` (Java 8) — matching the original bug report's "(version 52.0)" verbatim.
2. **Ran Kettle's real production `ConsumerMain`/`DerivedJarAssembler`** (the actual compiled classes from `kettle-consumer/build/classes/kotlin/main`, wired with the real `kettle-metadata-frontend`/`kettle-mapper`/`kettle-tasty-emitter` classes and their real runtime deps resolved from the Gradle cache — no throwaway stand-in) over the real jar: `java -cp <real-module-classes+deps> dev.kettle.consumer.ConsumerMain okhttp-jvm-5.5.0.jar okhttp-derived.jar <stdlib.jar> <okio.jar>`. This succeeded (`patched=130 created=0 backed=186 skipped=261`) and produced a real derived jar — no crash at derivation time (the crash is a CONSUMER-side scalac-load-time defect, not a derivation-time one).
3. **`javap -v -p` on the derived `WebSocketListener.class`** parsed cleanly: 4 class-level attributes (`SourceFile`, `RuntimeVisibleAnnotations`, `TASTY` [16 bytes], `Scala` [0 bytes]), well-formed constant pool, well-formed methods. This RULES OUT `CompanionClassWriter.addTastyAttributes` (the hand-rolled constant-pool patcher) and `ClassFileEditor`'s ASM passes as the corruption source — the `.class` wrapper itself is a valid, loadable Java classfile.
4. **Real scalac compile** (`dotty.tools.dotc.Main`, both `scala3-compiler_3:3.8.4` and `:3.3.8`, resolved from this project's own Gradle cache, invoked exactly as `kettle-testkit`'s own `ScalaOracle` does — `-usejavacp` plus `-classpath <derived-jar>:<stdlib>:<okio>`) against a two-line Scala 3 source referencing `new okhttp3.OkHttpClient.Builder().build()` reproduced the EXACT original crash:
   - On 3.8.4: `file okhttp3/WebSocketListener.tasty is broken, reading aborted with class java.lang.ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499`
   - On 3.3.8 (`-Ydebug`, full stack captured): identical `ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499`, this time routed through `ClassfileParser.unpickleTASTY$1` → `ClassfileLoader.doComplete`, producing the message `class file okhttp3/WebSocketListener.class is broken (version 52.0), reading aborted with ...` — **this is the exact wording of the original bug report**, fully reconciling the two.
5. **`-Ydebug`-captured the raw stack trace** (bypassing dotc's own message-wrapping try/catch) on both legs. Both show the SAME innermost frame:
   ```
   java.lang.ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499
       at dotty.tools.tasty.TastyReader.nextByte(TastyReader.scala:51)
       at dotty.tools.dotc.core.tasty.TreeUnpickler$TreeReader.readModifiers(TreeUnpickler.scala:734)
       at dotty.tools.dotc.core.tasty.TreeUnpickler$TreeReader.createMemberSymbol(TreeUnpickler.scala:653)
       ...
       at dotty.tools.dotc.core.tasty.TreeUnpickler.enter(TreeUnpickler.scala:136)
   ```
6. **Extracted the derived `WebSocketListener.tasty`** (499 bytes) and hex-dumped it. The file's LAST byte (offset 498) is `0x09`. Cross-referenced against `dotty.tools.tasty.TastyFormat.ABSTRACT = 9` (confirmed by reading the real `tasty-core_3:3.8.4` decompiled/re-fetched source) — **the file's literal last byte is the TASTY `ABSTRACT` modifier tag**.
7. **Read `dotty.tools.dotc.core.tasty.TreeUnpickler.scala:720-737`** (`readModifiers`, real dotc 3.8.4 source, fetched from Maven Central `scala3-compiler_3-3.8.4-sources.jar`):
   ```scala
   case ABSTRACT =>
     readByte()
     nextByte match {
       case OVERRIDE => addFlag(AbsOverride)
       case _ => flags |= Abstract
     }
   ```
   This peeks ONE byte past the `ABSTRACT` tag it just consumed, WITHOUT first checking whether that position is within the physical array — unlike every OTHER modifier case in the same function (`PRIVATE`, `FINAL`, `OBJECT`, etc.), which call the simple `addFlag` helper (`readByte()` only, no extra peek) and rely entirely on the enclosing `while (currentAddr.index != end.index)` loop condition for termination safety.
8. **Traced Kettle's own emitter** to confirm WHERE and WHY this `ABSTRACT` byte becomes the file's terminal byte:
   - `Scala3TreePickler.pickleClass` (`kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt:126-174`) writes `TYPEDEF(name, TEMPLATE(members...), flags, annotations)`. `flags` (lines 153-168) writes `TastyFormat.ABSTRACT()` when `cls.isAbstract` — CORRECTLY, since real `WebSocketListener` genuinely is `public abstract class`. `annotations` is empty for this class (no `@Child`-style annotations apply). So the class's own `ABSTRACT` flag byte is the LAST byte of its `TYPEDEF` node.
   - `Scala3TreePickler.pickle(unit)` (lines 106-122) wraps this in `PACKAGE(prefix, classPart, objectPart)`. `WebSocketListener` has no companion object in this unit, so `objectPart` is empty — the class's `TYPEDEF` (and therefore its trailing `ABSTRACT` byte) is the LAST content of the `PACKAGE` node too.
   - `TastyFileWriter.assemble` (`kettle-tasty-emitter/.../pickle/TastyFileWriter.kt:50-97`) writes exactly ONE section ("ASTs", containing this whole pickled `PACKAGE` tree) and nothing after it — confirmed by its own KDoc: *"Kettle registers only 'ASTs' (Positions and Comments are optional and were proven omittable during planning — see 02-01's ground-truth tests)"* — and by a hard `require(section.name == ASTS_SECTION_NAME) { "only the ASTs section is supported in this phase" }` guard that currently forbids adding more.
   - Net effect: the class's own `ABSTRACT` modifier byte is the literal final byte of the ENTIRE `.tasty` file, with `bp` reaching exactly `bytes.length` right after `readByte()` consumes it — so the very next `nextByte` peek throws.
9. **Confirmed this is NOT isolated to `WebSocketListener`** (SC4): scanned all 144 `.tasty` files inside the real derived `okhttp-jvm` jar for their own last byte. 3 of 144 end on tag `9` (`ABSTRACT`): `okhttp3/WebSocketListener.tasty` (499 bytes), `okhttp3/internal/concurrent/Task.tasty` (313 bytes), `okhttp3/internal/dns/MemoryCache.tasty` (559 bytes). Independently reproduced the identical crash signature (`Index 313 out of bounds for length 313`, byte-for-byte matching pattern) by writing a real Scala probe referencing `okhttp3.internal.concurrent.Task` directly and compiling it with real scalac — **confirmed a second, independent real crash**, proving this is a systemic pickler-output-shape defect, not a one-off. (The third, `MemoryCache.tasty`, was not independently probed but shares the identical last-byte signature and file-length-matches-crash-index pattern as the other two — HIGH confidence it shares the same defect, not independently re-verified with its own scalac run in this session.)
10. **Discovered and RULED OUT `ABSTRACT-01`/Phase 32 as the same root cause** — the one specific cross-check CONTEXT.md's own "Specific Ideas" section asked for. `WebSocketListener`'s class-level `ABSTRACT` flag is emitted CORRECTLY (the class genuinely is abstract Kotlin bytecode). This bug is entirely about the PICKLER'S OUTPUT SHAPE (no trailing section after ASTs) combined with a genuine dotc reader edge case — completely orthogonal to ABSTRACT-01's "wrongly-abstract METHOD flags" defect (which is about individual open/default-bodied METHODS being incorrectly marked abstract, a `kettle-mapper`/`kettle-tasty-emitter` flag-COMPUTATION bug, not a file-STRUCTURE bug). Both are real, both are in-scope for v1.4, but they are independent defects with independent fixes, in different code (this phase's fix is in `TastyFileWriter`/`NameTableWriter`; Phase 32's fix will be wherever method-level abstractness is computed, which this research found is currently NOT even written for `DEFDEF`s at all — `Scala3TreePickler.defDef`'s own `flags` block, lines 539-544, writes ONLY `EXTENSION`, never `ABSTRACT`/`Deferred` for a method — worth flagging to Phase 32's own research as a concrete starting point, though out of THIS phase's scope to touch).
11. **Empirically validated the fix direction.** Hand-patched a copy of the derived jar's `WebSocketListener.tasty` (and, separately, `Task.tasty`) by appending exactly 2 bytes: a well-formed TASTY-nat-encoded `(nameRef, length=0)` pair pointing at an ALREADY-INTERNED, non-"ASTs" name-table index (i.e., NOT colliding with index 0) — `[0x81, 0x80]` (TASTY nat encoding: the terminal byte of a nat has its high bit SET, confirmed by reading `TastyReader.readLongNat`; `0x81` = nat value 1, `0x80` = nat value 0). Re-ran the real scalac compile against the patched jar on BOTH matrix legs (3.8.4 and 3.3.8): **`WebSocketListener` (and, separately, `Task`) now compiles and produces real `.class`/`.tasty` output with ZERO errors** — the only remaining error in the full end-to-end `OkHttpClient.Builder` probe is a completely unrelated, pre-existing `scala.MatchError: 162` (TASTY tag `APPLIEDtpt`) while reading `okhttp3/Handshake.tasty` — a DIFFERENT, real corruption class (see "Open Questions").
    - Two earlier, less-careful patch attempts (raw `0x00 0x00`, and `0x80 0x80` colliding with name-table index 0 = "ASTs") FAILED with slightly different AIOOBEs (`Index 501/length 501` in `TastyUnpickler.loadSections`/`readLongNat`, and in `TreeReader.isTopLevel`) — both informative negative results, both explained: TASTY's `nat` encoding has an INVERTED continuation-bit convention versus typical LEB128 (a byte with high bit CLEAR means "more bytes follow"; high bit SET means "this is the terminal byte" — confirmed by reading `TastyReader.readLongNat`'s real source), and reusing name-table index 0 silently overwrites the REAL "ASTs" section-reader map entry with an empty stand-in. Both failures reinforce that this is a precise, format-correct emission problem, not something safely patchable by blind padding — a real implementation should intern a genuinely new, distinctly-named section (e.g. `"Positions"`) via `NameTableWriter.utf8(...)`, exactly the mechanism `NameTableWriter` already uses for every other name, rather than reusing an existing index.

## Standard Stack

No new external libraries are needed for the fix. The fix uses ONLY primitives Kettle already depends on and already uses identically elsewhere in the same file:

| Component | Already used at | Purpose for this fix |
|---|---|---|
| `dotty.tools.tasty.TastyBuffer.writeNat(Int)` | `TastyFileWriter.assemble`, `NameTableWriter` (every `intern` call) | Correctly encodes the new trailing section's `(nameRef, length)` header — no hand-rolled byte encoding needed; this is the SAME call already used for the "ASTs" section's own header. |
| `NameTableWriter.utf8(String)` | Every name Kettle interns | Interns a new, genuinely distinct section name (e.g. `"Positions"`) at a fresh name-table index — mirrors exactly how `"ASTs"` itself is interned in `NameTableWriter.init { utf8(ASTS_SECTION_NAME) }`. |

No version changes, no new dependencies. This is a same-file, same-library, structural-output-shape fix.

## Architecture Patterns

### The real derived-jar assembly pipeline (confirmed by reading, not assumed)

```
kettle-consumer/DerivedJarAssembler.assemble()
  1. MetadataModuleExtractor.extractFrom(plainJar, classpath)     -- kettle-metadata-frontend
  2. explode plainJar into a fresh work dir (COPY-FIRST)
  3. KotlinToScala3Mapper().map(module)                            -- kettle-mapper (UNCHANGED)
  4. for each unit: Scala3TastyEmitter().writeTo(unit, work, ...)   -- kettle-tasty-emitter
       -> Scala3TreePickler.pickle(unit)                            <-- ROOT CAUSE lives here (shape)
       -> TastyFileWriter.assemble(nameTable, asts)                 <-- ROOT CAUSE lives here (only 1 section)
  5. TastyAttributionPass.run(work)                                 -- kettle-tasty-emitter (RULED OUT)
       a. RuntimeBackingPass.run(work)   (ASM-based augmentation, RULED OUT)
       b. CompanionClassWriter.addTastyAttributes(...)              (hand-rolled const-pool patch, RULED OUT)
  6. MultiReleaseJarSupport.patchVersionedCopies(work)
  7. re-jar deterministically
```

Real file paths confirmed by reading (not assumed, per CONTEXT.md's own instruction):
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyFileWriter.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/NameTableWriter.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionPass.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionClassWriter.kt`
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt`

### Pattern: TASTY multi-section file, matching real dotc's own shape

**What:** Real dotc-produced `.tasty` files always carry more than one section (at minimum `ASTs`, typically also `Positions`/`Comments`, even when logically empty). This provides physical trailing bytes that several of `TreeUnpickler`'s own lookahead reads (confirmed: the `ABSTRACT` case in `readModifiers`; also observed empirically: `TreeReader.isTopLevel`) implicitly depend on.

**When to use:** Every `.tasty` file Kettle emits — not just ones known to end on `ABSTRACT`. Since the ENTIRE pickled shape (which member is last, whether the last member's last modifier byte happens to be lookahead-sensitive) is a moving target across arbitrary real-world Kotlin classes, the safe, general fix is unconditional: always emit the extra trailing section, for every unit, regardless of what the ASTs content happens to end with.

**Example (fix shape, not yet implemented — this is what Wave 1+ should build toward):**
```kotlin
// NameTableWriter: intern one more, genuinely distinct name, exactly like ASTs itself:
companion object {
    const val ASTS_SECTION_NAME: String = "ASTs"
    const val POSITIONS_SECTION_NAME: String = "Positions"  // new
}
init {
    utf8(ASTS_SECTION_NAME)
    utf8(POSITIONS_SECTION_NAME)  // new: reserve a genuinely distinct name-table index
}
```
```kotlin
// TastyFileWriter.assemble: after writing the ASTs section, write one more, empty, distinctly-named section.
// This mirrors the EXACT bytes already written for ASTs (out.writeNat(nameIndex); out.writeNat(length); ...)
// -- just with length = 0 and a DIFFERENT nameIndex.
sections.forEach { section -> /* existing ASTs write, unchanged */ }
out.writeNat(positionsNameIndex)  // new
out.writeNat(0)                   // new: zero-length payload
```
This exact 2-extra-byte shape (a `(nameRef, length=0)` pair using an already-distinct name-table index) was hand-verified in this session to eliminate the crash for both `WebSocketListener.tasty` and `Task.tasty`, on both Scala matrix legs, with a real scalac compile producing real, loadable output.

### Anti-Patterns to Avoid
- **Reusing an existing name-table index (e.g. index 0 = "ASTs") for the new trailing section's name.** Confirmed in this session to silently overwrite the REAL section's reader-map entry, producing a DIFFERENT (but equally real) crash inside `TastyUnpickler.loadSections`/`readLongNat`. Always intern a genuinely NEW name via `NameTableWriter.utf8(...)`.
- **Hand-rolling the trailing section's bytes instead of using `TastyBuffer.writeNat`.** TASTY's `nat` continuation-bit convention is INVERTED from typical LEB128 (terminal byte has the high bit SET, not clear) — confirmed by reading `TastyReader.readLongNat`'s real source. `writeNat` already gets this right; don't reimplement it.
- **Assuming the crash is in `CompanionClassWriter` or `ClassFileEditor` because the error message says "class file ... is broken."** That wording is produced by dotc's `ClassfileParser`'s OWN generic exception-wrapping catch block (`ClassfileParser.scala:307-315`), which fires regardless of whether the underlying exception originated in `.class`-format parsing OR in TASTY-unpickling reached transitively through `unpickleTASTY$1`. Always trace to the INNERMOST "Caused by" frame (`-Ydebug`) before attributing blame to a specific pass.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---|---|---|---|
| TASTY `nat` (variable-length integer) encoding | A custom byte-encoder for the new section's header | `dotty.tools.tasty.TastyBuffer.writeNat(Int)` (already a Kettle dependency, already used throughout `NameTableWriter`/`TastyFileWriter`) | The encoding's continuation-bit convention is non-obvious (inverted vs. typical LEB128) and this session's own hand-encoding mistakes proved how easy it is to get wrong; `writeNat` is already correct and already in use one function away. |
| Detecting whether a `.tasty` file is well-formed enough for a real classfile reader | A custom lightweight TASTY validator | A real `dotty.tools.dotc.Driver.process(...)` invocation (`kettle-testkit`'s own `ScalaOracle.compile`) against a probe referencing the derived symbol | Only the REAL reader's own lookahead patterns matter; a hand-rolled validator would need to reimplement every one of `TreeUnpickler`'s ~33 `nextByte` call sites' exact safety assumptions to be trustworthy, which is far more code than just running the real compiler. |

**Key insight:** This bug class is fundamentally about matching an UNDOCUMENTED implicit assumption of a THIRD-PARTY binary reader (dotc's `TreeUnpickler`) — the only trustworthy oracle for "is this fixed" is the real reader itself, never a reimplementation.

## Common Pitfalls

### Pitfall 1: Misattributing the error to the `.class`-patching pass because of the error message wording
**What goes wrong:** The original bug report's exact wording, `"class file okhttp3/WebSocketListener.class is broken (version 52.0)"`, strongly suggests `.class`-format corruption (pointing investigation at `CompanionClassWriter`'s constant-pool patcher or `ClassFileEditor`'s ASM passes).
**Why it happens:** dotc's `ClassfileParser.run()` wraps ANY `RuntimeException` thrown during `parseClass()` — including one thrown deep inside a TASTY-unpickling call reached via `unpickleTASTY$1` — with the SAME generic "class file ... is broken" wording, regardless of whether the actual failure is in `.class`-format parsing or in the embedded/sibling `.tasty` content.
**How to avoid:** Always get the FULL, innermost stack trace (`-Ydebug` for the `ClassfileParser`/`ClassfileLoader` path since it checks `ctx.debug` before `printStackTrace()`; or the `handleUnpicklingExceptions` `SymbolLoaders.TastyLoader` path, which ALSO only prints given `-Ydebug` via `SymbolLoader.complete`'s own `signalError`) before attributing root cause to any specific pass.
**Warning signs:** The reported error text names a `.class` file but the exception CLASS is `ArrayIndexOutOfBoundsException`/`UnpickleException` — these are TASTY-reader exception types, not classfile-format exception types, a strong hint the REAL failure is downstream of `.class`-format parsing.

### Pitfall 2: Testing a byte-level TASTY fix by naive/blind padding
**What goes wrong:** Appending arbitrary trailing bytes to "give the reader more room" can silently produce a DIFFERENT, equally-real corruption (a colliding section name, or a nat-encoding continuation-bit mismatch) rather than fixing anything — and the resulting NEW crash can look superficially similar (same exception class, same "Index N / length N" phrasing) even though the underlying cause has shifted.
**Why it happens:** TASTY's `nat` format and its section-table format are both precise, self-referential binary formats; naive byte injection interacts with BOTH simultaneously.
**How to avoid:** Always re-run the REAL compiler (not just inspect bytes) after any patch attempt, and always re-derive the FULL "Caused by" stack trace (not just the top-level message) to confirm the failure moved to a genuinely DIFFERENT — or vanished — cause, not just a different-looking symptom of the SAME unfixed defect.
**Warning signs:** The "Index N / length N" pair in a new failure changes to match the file's NEW (patched) length rather than disappearing — a sign the patch moved the boundary but did not actually satisfy whatever invariant the reader depends on.

## Code Examples

### Reproducing the crash end-to-end (verified working, this session)
```bash
# 1. Real jar + real transitive dep, both from Maven Central, unmodified.
curl -sO https://repo1.maven.org/maven2/com/squareup/okhttp3/okhttp-jvm/5.5.0/okhttp-jvm-5.5.0.jar
curl -sO https://repo1.maven.org/maven2/com/squareup/okio/okio-jvm/3.18.1/okio-jvm-3.18.1.jar

# 2. Real production DerivedJarAssembler / ConsumerMain (already-built classes + resolved runtime deps).
java -cp "$KETTLE_CONSUMER_CP" dev.kettle.consumer.ConsumerMain \
  okhttp-jvm-5.5.0.jar okhttp-derived.jar "$KOTLIN_STDLIB_JAR" okio-jvm-3.18.1.jar

# 3. Real scalac (dotty.tools.dotc.Main), against BOTH matrix legs, -usejavacp resolves the
#    compiler's own runtime libs from java.class.path while -classpath resolves user code.
cat > Probe.scala <<'EOF'
object Probe {
  def run(): String = { val c = new okhttp3.OkHttpClient.Builder().build(); "ok" }
}
EOF
java -cp "$SCALA3_COMPILER_38_CP" dotty.tools.dotc.Main -usejavacp -Ydebug \
  -d out -classpath "okhttp-derived.jar:$KOTLIN_STDLIB_JAR:okio-jvm-3.18.1.jar" Probe.scala
# => error while loading WebSocketListener, .../WebSocketListener.tasty is broken,
#    ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499
```

### The exact crash site (real dotc 3.8.4 source, `TreeUnpickler.scala:720-737`)
```scala
def readModifiers(end: Addr)(using Context): (FlagSet, List[Symbol => Annotation], Symbol) = {
  ...
  while (currentAddr.index != end.index) {
    def addFlag(flag: FlagSet) = { flags |= flag; readByte() }
    nextByte match {
      ...
      case ABSTRACT =>
        readByte()
        nextByte match {                 // <-- unguarded lookahead; throws when this IS the file's last byte
          case OVERRIDE => addFlag(AbsOverride)
          case _ => flags |= Abstract
        }
      ...
    }
  }
  ...
}
```

### Kettle's own emission site that produces the risky trailing byte (`Scala3TreePickler.kt:153-174`)
```kotlin
val flags = buffer {
    if (cls.isCase) it.writeByte(TastyFormat.CASE())
    if (cls.isEnum) it.writeByte(TastyFormat.ENUM())
    if (cls.isSealed) it.writeByte(TastyFormat.SEALED())
    if (cls.isTrait) it.writeByte(TastyFormat.TRAIT())
    if (cls.isAbstract) it.writeByte(TastyFormat.ABSTRACT())   // <-- can legitimately be the class's LAST byte
}
val annotations = concat(cls.annotations.map { annotation(it, cls) })  // often empty
return lengthFramedPicked(
    TastyFormat.TYPEDEF(),
    concatPicked(listOf(plain(buffer { it.writeNat(nameRef) }), template, plain(flags), plain(annotations))),
)
```

### Kettle's own file-assembly site that fails to provide a safety margin (`TastyFileWriter.kt:61-97`)
```kotlin
fun assemble(nameTable: ByteArray, sections: List<TastySectionData>): ByteArray {
    require(sections.isNotEmpty()) { "a TASTY file needs at least one section" }
    val astsIndex = sections.indexOfFirst { it.name == NameTableWriter.ASTS_SECTION_NAME }
    require(astsIndex >= 0) { "the ASTs section is mandatory" }
    ...
    sections.forEach { section ->
        require(section.name == NameTableWriter.ASTS_SECTION_NAME) {
            "only the ASTs section is supported in this phase, got: ${section.name}"  // <-- blocks the fix today
        }
        out.writeNat(0)
        out.writeNat(section.bytes.size)
        out.writeBytes(section.bytes, section.bytes.size)
    }
    return out.bytes().copyOf(out.length())   // <-- file ends here; nothing guarantees trailing bytes
}
```

## State of the Art

| Old Approach (Kettle today) | Correct Approach (matching real dotc) | When Changed | Impact |
|---|---|---|---|
| `.tasty` file contains exactly one section ("ASTs"), file ends immediately after its last content byte | `.tasty` file always contains at least one additional (possibly empty) trailing section after "ASTs" | Not yet changed — this phase's own fix | Removes the physical-EOF hazard that `TreeUnpickler`'s several unguarded 1-byte lookaheads implicitly depend on never happening |

**Deprecated/outdated:** The `02-01`-era justification ("Positions and Comments are optional and proven omittable") remains TRUE for content-correctness (nothing reads their payload) but is INCOMPLETE for structural safety — the trailing section's mere PRESENCE (even empty) matters for `TreeUnpickler`'s lookahead safety margin, independent of whether its content is ever read.

## Open Questions

1. **Is the `ABSTRACT`-case lookahead in `readModifiers` the ONLY risky lookahead pattern, or are there others?**
   - What we know: `TreeUnpickler.scala` has 33 `nextByte` call sites; most are safely guarded by an enclosing loop's own `currentAddr != end` check. At least ONE other unguarded-looking pattern was HIT during this session's own (initially-flawed) patch experiments — `TreeReader.isTopLevel` (`TreeUnpickler.scala:1189`, `nextByte == IMPORT || nextByte == PACKAGE`) — though that specific failure was a SIDE EFFECT of a section-name collision bug in the test patch, not confirmed as an independent real-world trigger.
   - What's unclear: Whether any OTHER real Kotlin class shape (not ABSTRACT-ending) could independently end a `.tasty` file on a byte that some OTHER unguarded lookahead misreads.
   - Recommendation: The RECOMMENDED fix (always emit a trailing section, unconditionally, for EVERY unit) sidesteps this question entirely — it doesn't matter WHICH lookahead pattern might fire, because none of them will ever see physical EOF immediately after Kettle's own ASTs content again. Do not attempt to special-case only `ABSTRACT`-ending files; fix it universally.

2. **A second, unrelated corruption class was discovered in the same jar during this investigation: `okhttp3/Handshake.tasty` (`scala.MatchError: 162` — TASTY tag `APPLIEDtpt` — while reading a type).**
   - What we know: This is a DIFFERENT exception type (`MatchError`, not `AIOOBE`) at a DIFFERENT code path (type-reading, not modifier-reading), discovered only because it was the NEXT error surfaced once `WebSocketListener`'s crash was patched around. Real, reproducible, real, not part of CORRUPT-01/02's own named symptom.
   - What's unclear: Its own root cause was NOT investigated in this session (out of this phase's specific scope — CORRUPT-01/02 names the `WebSocketListener`/AIOOBE-499 symptom specifically).
   - Recommendation: Per this milestone's own "no speculative gap-hunting" rule, do NOT fold a fix for this into Phase 30. Flag it explicitly to whoever runs Phase 34 (`examples/consumer-showcase`'s real-OkHttp acceptance) and/or log it as a genuine SIXTH gap candidate for a future milestone — it will very likely surface again once `OkHttpClient`'s transitive closure is exercised for real, since `Handshake` sits directly in `OkHttpClient.Builder().build()`'s own reachable closure (confirmed: it appeared in this session's own real probe compile).

3. **Does the regression fixture need to be a REAL trimmed-down copy of `WebSocketListener`'s own shape, or can it be fully synthetic?**
   - What we know: CONTEXT.md asks for BOTH a synthetic/minimal fixture AND the real okhttp-jvm re-run. The MINIMAL triggering shape is now precisely known: any abstract Kotlin class, with no companion object, whose pickled tree's very last byte is the `ABSTRACT` modifier tag — concretely, a bare `abstract class Foo { }`-shaped Kotlin source (or an existing project fixture pattern) with no further trailing content should reproduce it synthetically, once verified.
   - What's unclear: Whether Kettle's EXISTING fixture-building conventions (`kettle-testkit/src/*Fixture/kotlin/...`) already have an abstract-class-with-no-companion shape that would trigger this, or whether a new minimal fixture source file needs to be authored.
   - Recommendation: Author a new minimal Kotlin fixture (e.g. `kettle-testkit/src/*Fixture/kotlin/.../AbstractNoCompanion.kt`: a bare `abstract class` with at least one abstract or open member, deliberately with NO companion/no further declarations in the same unit) alongside the real okhttp-jvm regression test — this is Wave 1+ implementation work, not something this research pass needs to pre-build.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter`), via Gradle `useJUnitPlatform()` |
| Config file | `kettle-testkit/build.gradle.kts` (test task wiring, `scalaOracle`/`arrowCoreProbe`-style resolved-file-list injection via `-D` system properties) |
| Quick run command | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"` (new file, Wave 0 gap — see below) |
| Full suite command | `./gradlew :kettle-testkit:test` (both matrix legs run sequentially per this project's own `-PscalaTestVersion` convention — see `26`/`27`/`28`'s own precedent for running both legs, never concurrently) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CORRUPT-01 | A synthetic minimal fixture (abstract class, no companion, ABSTRACT-tag-ending shape) derives to a well-formed `.tasty`/`.class`, loads with no crash under real scalac | integration (real `DerivedJarAssembler` + real `ScalaOracle.compile`) | `./gradlew :kettle-testkit:test --tests "*CorruptedClassfileFixtureTest*"` | ❌ Wave 0 — new file, new fixture source |
| CORRUPT-01 | The whole-jar sweep (SC4): every derived `.tasty` in a real jar loads with no crash, not just the named triggering class | integration (iterate + `ScalaOracle.compile` per class, or a batched probe) | `./gradlew :kettle-testkit:test --tests "*OkHttpConsumerProofTest*whole*jar*"` | ❌ Wave 0 — new test method |
| CORRUPT-02 | Real, unmodified `okhttp-jvm`'s `OkHttpClient`/`OkHttpClient.Builder`/`WebSocketListener` derives and loads under real scalac, both matrix legs | integration (mirrors `ArrowConsumerProofTest`'s own real-published-jar pattern) | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.OkHttpConsumerProofTest"` | ❌ Wave 0 — new file |

### Sampling Rate
- **Per task commit:** the specific new test method(s) added by that task, via `--tests`.
- **Per wave merge:** `./gradlew :kettle-testkit:test` (default matrix leg).
- **Phase gate:** BOTH matrix legs (`-PscalaTestVersion=3.3.8` and the default `3.8.4`) green, run strictly sequentially — never concurrently against the same non-worktree checkout, per this milestone's own cross-cutting rule — before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] `kettle-testkit/build.gradle.kts` — add an `okhttpProbe` resolvable configuration for `com.squareup.okhttp3:okhttp-jvm` (+ its real `com.squareup.okio:okio-jvm` transitive dep), mirroring the EXISTING `arrowCoreProbe` configuration (lines ~303-309, ~507) verbatim in shape — inject its resolved file list to the test task via a `-Dkettle.okhttpJvm.files=...` system property, exactly like `kettle.arrowCore.files`.
- [ ] `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/OkHttpConsumerProofTest.kt` — new file, mirroring `ArrowConsumerProofTest.kt`'s own shape: derive real `okhttp-jvm` via the real `DerivedJarAssembler`, assert `OkHttpClient.Builder().build()` compiles+executes via `ScalaOracle`/`ConsumerJarOracle`, PLUS a whole-jar sweep asserting every derived `.tasty` in the jar loads without a classfile-reader crash (answers SC4 as an ongoing regression guard, not just a point-in-time research finding).
- [ ] A new minimal Kotlin fixture source (exact location TBD by the planner — likely alongside `kettle-testkit`'s other `src/*Fixture/kotlin/` fixtures) reproducing the MINIMAL triggering shape (an abstract class, no companion, whose own pickled tree ends on the `ABSTRACT` tag) — for the synthetic-fixture half of CORRUPT-01's own regression bar, independent of the real okhttp-jvm re-run.
- [ ] The actual fix implementation itself (`TastyFileWriter.assemble` + `NameTableWriter`, relaxing the single-section `require` and adding a trailing zero-length distinctly-named section unconditionally for every emitted unit) — this research pass deliberately stopped at "fix direction empirically validated by hand-patching bytes," per CONTEXT.md's own "investigation-first, no premature fix commitment" instruction. Implementing it as real Kotlin code inside `kettle-tasty-emitter` is Wave 1+ work.

## Sources

### Primary (HIGH confidence — real, run in this session)
- Real, unmodified `com.squareup.okhttp3:okhttp-jvm:5.5.0` + `com.squareup.okio:okio-jvm:3.18.1`, resolved from Maven Central (`repo1.maven.org`) in this session.
- Real, already-compiled Kettle production classes (`kettle-consumer`, `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter` `build/classes/kotlin/main`), invoked directly via `dev.kettle.consumer.ConsumerMain` in this session.
- Real `org.scala-lang:scala3-compiler_3:3.8.4` and `:3.3.8` (both this project's own matrix legs), invoked via `dotty.tools.dotc.Main`/`Driver.process` in this session, resolved from this project's own Gradle dependency cache (`./gradlew :kettle-testkit:dependencies --configuration scalaOracle`).
- Real dotc compiler source, `org.scala-lang:scala3-compiler_3:3.8.4-sources.jar` and `org.scala-lang:tasty-core_3:3.8.4-sources.jar`, downloaded from Maven Central and read directly in this session (`TreeUnpickler.scala`, `TastyReader.scala`, `TastyUnpickler.scala`, `TastyFormat.scala`, `SymbolLoaders.scala`, `ClassfileParser.scala`).
- Kettle's own real source: `DerivedJarAssembler.kt`, `Scala3TreePickler.kt`, `TastyFileWriter.kt`, `NameTableWriter.kt`, `TastyAttributionPass.kt`, `CompanionClassWriter.kt`, `ClassFileEditor.kt`, `RuntimeBackingPass.kt` — all read in full in this session.
- `javap -v -p` output on both the original (inside the real jar) and Kettle-derived `WebSocketListener.class`, real hex dump (`xxd`) of the derived `WebSocketListener.tasty`.

### Secondary (MEDIUM confidence)
- `examples/consumer-showcase/README.md` § "What this found" #5, and `.planning/phases/30-.../30-CONTEXT.md`'s own citation of the `project_kettle_engine_gaps_from_examples` memory — the ORIGINAL discovery, now fully reconciled and reproduced independently in this session (not just trusted as-is).

### Tertiary (LOW confidence)
- None — every claim in this document is backed by a command actually run and output actually observed in this session, or by real source code actually read in this session.

## Metadata

**Confidence breakdown:**
- Root cause (SC1): HIGH — reproduced from scratch, traced to an exact byte offset and an exact Kettle source line, cross-referenced against real dotc source, reproduced on both matrix legs via two different (fully explained) dotc code paths.
- Fix direction: HIGH (mechanism) / MEDIUM (exact final API shape) — the "always emit one more distinctly-named trailing section" mechanism was empirically validated end-to-end; the EXACT Kotlin code shape for `TastyFileWriter`/`NameTableWriter` is a reasonable, low-risk extrapolation from Kettle's own existing patterns but was not itself compiled/tested as real Kotlin code in this session (deliberately, per CONTEXT.md's investigation-first instruction).
- SC4 (isolated or systemic): HIGH — a real sweep of all 144 derived `.tasty` files found 3 sharing the identical signature, 2 of 3 independently reproduced against real scalac; a genuinely SEPARATE corruption class was also discovered and explicitly flagged as out-of-scope-but-real.
- Validation architecture: MEDIUM — the test-file shape mirrors an existing, proven pattern (`ArrowConsumerProofTest`) almost exactly, but the new files themselves do not yet exist (Wave 0 gaps, expected for an investigation-first phase).

**Research date:** 2026-09-09
**Valid until:** Stable — this is root-caused against a fixed real jar version (`okhttp-jvm:5.5.0`) and fixed dotc versions (3.3.8/3.8.4, this project's own pinned matrix). Re-verify if either the okhttp-jvm target version or the Scala matrix legs change.
