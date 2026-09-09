# Phase 30 — Corrupted Classfile: Root-Cause & Fix — Gate Evidence

**Measured:** 2026-09-09 · **Requirements:** CORRUPT-01, CORRUPT-02
**Matrix legs:** Scala 3.8.4 (default) and Scala 3.3.8 (LTS) — run **strictly sequentially**, never concurrently
**Tools:** Gradle 9.6.1, Java 21 (Homebrew), real `com.squareup.okhttp3:okhttp-jvm:5.5.0` +
`com.squareup.okio:okio-jvm:3.18.1` (Maven Central), real `org.scala-lang:scala3-compiler_3` 3.8.4 and 3.3.8

This is Phase 30's designated closing-plan gate (30-04), backing all four of ROADMAP.md "### Phase 30"'s
success criteria and the two — and only two — requirement ticks of this phase, **CORRUPT-01** and
**CORRUPT-02**. Every quoted number and line below comes from a committed file under
`.planning/phases/30-corrupted-classfile-root-cause-fix/evidence/` or a command output recorded there —
never a SUMMARY's paraphrase.

**Ground-truth before implementation.** The root cause was established *before* any code was written, by
`30-RESEARCH.md` (confidence HIGH): reproduced end-to-end from scratch against the real, unmodified,
published `com.squareup.okhttp3:okhttp-jvm:5.5.0` jar, traced to an exact byte offset (`WebSocketListener.tasty`
offset 498) and an exact Kettle source line (`TastyFileWriter.assemble`), cross-referenced against real dotc
compiler source on **both** matrix legs (`TreeUnpickler.scala:734` on 3.8.4, `:690` on 3.3.8), and the fix
mechanism empirically validated by hand-patching the derived `.tasty` bytes and re-running a real scalac
compile that then succeeded. This is the same "ground-truth plan before implementation" convention v1.1
Phase 11 / v1.2 Phase 19 / v1.3 Phase 26 followed. Waves 1–3 (`30-01`, `30-02`, `30-03`) then built the
regression bar RED and turned it GREEN; this gate re-measures on both legs and closes the phase.

---

## SC1 — Written root-cause diagnosis

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A written root-cause diagnosis documents exactly which byte-level
classfile-assembly step in the derived-jar assembler produces the corrupted `WebSocketListener.class`,
backed by real measured evidence (e.g. a binary/`javap` diff of the classfile before and after the
corrupting step), not speculation."

### WHERE — the byte-level assembly step

`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyFileWriter.kt`'s `assemble(...)`.
Before this phase it wrote **exactly one** TASTY section — `"ASTs"` — and nothing after it (enforced by a
hard `require(section.name == ASTS_SECTION_NAME) { "only the ASTs section is supported in this phase" }`).
The `.tasty` file ended at the last pickled-content byte, with no trailing section of any kind.

### WHAT makes that fatal

- `Scala3TreePickler.pickleClass` (`kettle-tasty-emitter/.../pickle/Scala3TreePickler.kt:153-168`) writes
  the class's `flags` **last** inside its `TYPEDEF` node, emitting `TastyFormat.ABSTRACT()` (tag value `9`)
  when `cls.isAbstract` — correctly, because real `okhttp3.WebSocketListener` genuinely is
  `public abstract class`. Its `annotations` block is empty for this class.
- `Scala3TreePickler.pickle(unit)` wraps that in `PACKAGE(prefix, classPart, objectPart)`;
  `WebSocketListener` has no companion object in its unit, so `objectPart` is empty.
- Net effect: the class's own `ABSTRACT` modifier byte (`0x09`) is the **literal last byte of the entire
  `.tasty` file**. Measured (`30-RESEARCH.md` step 6): a hex dump of the 499-byte derived
  `WebSocketListener.tasty` shows byte offset 498 == `0x09` == `dotty.tools.tasty.TastyFormat.ABSTRACT`.

### THE READER DEFECT it collides with

Real dotc's `TreeUnpickler.readModifiers`, `ABSTRACT` case (real source, fetched from
`scala3-compiler_3-3.8.4-sources.jar`, `TreeUnpickler.scala:734` on 3.8.4 / `:690` on 3.3.8):

```scala
case ABSTRACT =>
  readByte()
  nextByte match {                 // <-- unguarded lookahead; throws when this IS the file's last byte
    case OVERRIDE => addFlag(AbsOverride)
    case _ => flags |= Abstract
  }
```

After consuming the `ABSTRACT` tag it peeks **one more byte** (`nextByte`) to test for a following
`OVERRIDE`, with **no bounds check** — unlike every other modifier case in the same function, which use the
`addFlag` helper (`readByte()` only) and rely on the enclosing `while (currentAddr.index != end.index)`
loop for safety. Real dotc-produced `.tasty` files never hit this because they always carry trailing
`Positions`/`Comments` sections providing physical margin; Kettle's ASTs-only files provided none. The peek
reads past physical EOF and throws
`java.lang.ArrayIndexOutOfBoundsException: Index N out of bounds for length N`, where `N` is **exactly the
`.tasty` file's own byte length**.

### MEASURED EVIDENCE — the "Index N out of bounds for length N" signature

`30-RESEARCH.md` step 5 captured the raw innermost stack frame on both legs, verbatim:

```
java.lang.ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499
    at dotty.tools.tasty.TastyReader.nextByte(TastyReader.scala:51)
    at dotty.tools.dotc.core.tasty.TreeUnpickler$TreeReader.readModifiers(TreeUnpickler.scala:734)
    at dotty.tools.dotc.core.tasty.TreeUnpickler$TreeReader.createMemberSymbol(TreeUnpickler.scala:653)
```

499 is exactly `WebSocketListener.tasty`'s byte length — matching the original bug report
(`.../WebSocketListener.class is broken (version 52.0) ... Index 499 out of bounds for length 499`) verbatim.
Wave-0's synthetic reproduction (`evidence/30-01-fixture-consumer-scala-3.8.4.txt`, pre-fix) independently
hit the identical shape at its own file length: `ArrayIndexOutOfBoundsException: Index 214 out of bounds for
length 214` (the 214-byte derived `AbstractNoCompanion.tasty`).

### WHAT WAS RULED OUT, and how

- `CompanionClassWriter.addTastyAttributes` (the hand-rolled constant-pool patcher) and `ClassFileEditor`'s
  ASM passes: **`javap -v -p` parses the derived `WebSocketListener.class` cleanly** (`30-RESEARCH.md`
  step 3) — 4 well-formed class attributes (`SourceFile`, `RuntimeVisibleAnnotations`, `TASTY` [16 bytes],
  `Scala` [0 bytes]), well-formed constant pool, well-formed methods. The `.class` wrapper is a valid,
  loadable Java classfile; the corruption is entirely inside the embedded `.tasty` content.

### Why the error text said "class file ... is broken"

dotc's `ClassfileParser` wraps **any** `RuntimeException` thrown during `parseClass()` — including one
thrown deep inside a TASTY unpickle reached via `unpickleTASTY$1` — with the generic
`"class file ... is broken"` wording (`ClassfileParser.scala:307-315`), regardless of whether the real
failure was in `.class`-format parsing or `.tasty` unpickling. The exception *class*
(`ArrayIndexOutOfBoundsException`) is a TASTY-reader type, not a classfile-format type — the tell that the
real failure is downstream of `.class` parsing.

**Primary measured record:** `30-RESEARCH.md` § "Real Root-Cause Investigation Log" steps 3–8.

---

## SC2 — Synthetic fixture derives to a well-formed classfile

## Verdict: PASS

**ROADMAP criterion (verbatim):** "A regression-test fixture matching the triggering real bytecode shape
derives to a well-formed classfile, confirmed by loading it with a real classfile reader (scalac's own, or
an equivalent) with no crash."

**Fixture:** `kettle-testkit/src/corruptFixture/kotlin/kettle/corrupt/AbstractNoCompanion.kt` — a bare
`abstract class`, no companion object, no sibling top-level declaration, whose Kettle-derived pickled tree
ends on the `ABSTRACT` tag. **Guard test:** `dev.kettle.testkit.consumer.CorruptedClassfileFixtureTest`
(4 `@Test`), driving the real production `DerivedJarAssembler.assemble` + a real Scala-3 compile+execute via
`kettle-testkit`'s own `ScalaOracle` / `ConsumerJarOracle` (real scalac, per `30-RESEARCH.md` § "Don't
Hand-Roll" — "the only trustworthy oracle for 'is this fixed' is the real reader itself").

**Post-fix, both legs — the shape guard still holds, the crash is gone:**

| leg | `evidence/30-01-fixture-consumer-scala-*.txt` | executed value |
|---|---|---|
| 3.8.4 | `derived ... byte length: 232` / `section names: [ASTs, KettlePadding]` | `RESULT: SUCCESS -- run() returned: concrete-impl` |
| 3.3.8 | `derived ... byte length: 232` / `section names: [ASTs, KettlePadding]` | `RESULT: SUCCESS -- run() returned: concrete-impl` |

The fixture's **ASTs section still ends on `0x09`** after the fix (the `... derived ASTs section ends on the
TASTY ABSTRACT tag` shape-guard `@Test` passes on both legs) — the fix removes the physical-EOF hazard, it
does **not** change the pickled tree. Pre-fix the same fixture crashed real scalac with
`Index 214 out of bounds for length 214`; post-fix the 232-byte file (214 + an 18-byte `KettlePadding`
frame) loads and the consumer executes to `"concrete-impl"` on both legs.

All 4 `CorruptedClassfileFixtureTest` methods executed and PASSED on **both** legs in this gate's engine
runs (`evidence/30-04-gate-scala-3.8.4.txt`, `evidence/30-04-gate-scala-3.3.8.txt`).

---

## SC3 — Real unmodified okhttp-jvm derives with no classfile-reader crash

## Verdict: PASS

**ROADMAP criterion (verbatim):** "Real, unmodified `com.squareup.okhttp3:okhttp-jvm` — specifically
referencing `OkHttpClient`/`OkHttpClient.Builder`/`WebSocketListener` — derives via Kettle with no
classfile-reader crash, confirmed by a real scalac compile that successfully loads the derived jar."

**Derivation (real production `DerivedJarAssembler` over the real published jar,
`evidence/30-02-okhttp-derivation-scala-*.txt`, both legs identical):**
`report.patched.size = 130`, `report.created.size = 0`, `report.alreadyAttributed.size = 14`,
`report.runtimeBacking.backed.size = 186`, `report.runtimeBacking.skipped.size = 261`,
`total .tasty entries in the derived jar = 144`. No crash at derivation time (the bug was always a
consumer-side scalac-load-time defect).

### Three-class load+execute probe (`evidence/30-02-okhttp-three-class-probe-scala-*.txt`)

Real scalac compile **plus real JVM execution** (`classOf[...].getName`, not a typecheck-only annotation) —
both legs:

```
result.success = true
result.errorCount = 0
```

executed value (joined, real JVM run):
`okhttp3.WebSocketListener|okhttp3.internal.concurrent.Task|okhttp3.internal.dns.MemoryCache`

### `OkHttpClient.Builder` probe — the ORIGINAL reported trigger
(`evidence/30-02-okhttp-builder-probe-scala-*.txt`)

Compiled source: `val client = new okhttp3.OkHttpClient.Builder().build()`. Both legs, the three
unconditional markers:

```
MARKER: ArrayIndexOutOfBoundsException -> ABSENT
MARKER: WebSocketListener              -> ABSENT
MARKER: is broken                      -> ABSENT
```

The reported `WebSocketListener.class is broken` / `Index 499 out of bounds for length 499` symptom is
**closed** — on both the 3.8.4 tasty-first loader path and the 3.3.8 classfile-first loader path (the one
that produced the original bug report's exact wording).

### Honest residual (own sub-section)

The recorded line for the full `OkHttpClient.Builder().build()` compile, both legs:

```
result.success = false
result.errorCount = 1   (3.8.4)  /  result.errorCount = 1   (3.3.8)
```

The build does **not** compile end-to-end. The one remaining error is a **separate, pre-existing** defect,
NOT CORRUPT-01/02's symptom: `scala.MatchError: 162 (of class java.lang.Integer)` — TASTY tag `APPLIEDtpt`
— while reading `okhttp3/Handshake` (reached via `okhttp3/Call` → `okhttp3/Response`). It is a **different
exception type** (`MatchError`, not `AIOOBE`) at a **different code path** (type-reading, not
modifier-reading). On 3.8.4 it routes through `Handshake.tasty`; on 3.3.8 through `Handshake.class` (the
two loaders, exactly as `30-RESEARCH.md` documents). It is already on PROJECT.md's deferred-to-v2 list
(the `APPLIEDtpt`/162 tag-selection family, and the v1.2 Phase 24 `class X : Interface<Concrete>` refusal).
**CORRUPT-01/02 name the `WebSocketListener` / AIOOBE-499 / "is broken" corruption class specifically —
that class is closed. The `APPLIEDtpt`/162 limitation is NOT silently absorbed — it is routed forward by
name in § "Out-of-scope findings routed forward" below.**

All 4 `OkHttpConsumerProofTest` methods executed and PASSED on **both** legs in this gate's engine runs.

---

## SC4 — Isolated or systemic

## Verdict: PASS — SYSTEMIC, BOUNDED, ALL THREE INSTANCES FIXED

**ROADMAP criterion (verbatim):** "The root-cause explanation states explicitly whether the same class of
corruption reproduces in any OTHER derived classfile in the same jar, or is confirmed isolated to this one
construct — documented either way, not silently assumed."

**Answer: SYSTEMIC but BOUNDED.** A real whole-jar sweep
(`evidence/30-02-okhttp-abstract-terminated-scala-*.txt`, both legs) over every derived `.tasty` entry:

```
total derived .tasty entries (SC4 denominator) = 144
ABSTRACT-terminated (.tasty whose ASTs section ends on 0x09 == TastyFormat.ABSTRACT):
count = 3
  okhttp3/WebSocketListener.tasty        -- 516 bytes (post-fix; 499 pre-fix)
  okhttp3/internal/concurrent/Task.tasty -- 330 bytes (post-fix; 313 pre-fix)
  okhttp3/internal/dns/MemoryCache.tasty -- 576 bytes (post-fix; 559 pre-fix)
```

**3 of 144.** `30-RESEARCH.md` step 9 independently reproduced the identical crash signature against real
scalac for `WebSocketListener` (`Index 499/499`) and `Task` (`Index 313/313`); Wave 30-02's three-class
probe then reproduced **all three** independently (`Index 499/499`, `313/313`, `559/559` — each `N` == the
crashing file's own byte length), closing the one instance `30-RESEARCH.md` had only inferred.

This is **SYSTEMIC** — a general pickler-output-shape defect that could fire on *any* class whose pickled
tree happens to end on a lookahead-sensitive byte, not a `WebSocketListener`-specific quirk. Therefore the
shipped fix is **UNCONDITIONAL**: `TastyFileWriter.assemble` appends a zero-length `KettlePadding` section
after `ASTs` for **every emitted unit on both generation paths** (`Scala3TastyEmitter` consumer path and
`TastyEmitter` compiler-plugin path) — never a special case for `ABSTRACT`-ending files — per
`30-RESEARCH.md` Open Question 1's explicit recommendation ("Do not attempt to special-case only
`ABSTRACT`-ending files; fix it universally").

**Post-fix sweep result (both legs):** all **144** derived `.tasty` entries now carry
`[ASTs, KettlePadding]` with a zero-length trailing section; **0** end their file on `0x09`; all three
named classes load and execute (three-class probe `result.success = true`).

---

## Both-legs gate

Run **strictly sequentially** — the 3.3.8 leg started only after the 3.8.4 leg fully finished. Never two
Gradle invocations concurrently.

| leg | command | exit | result | classes | tests | failures | errors | skipped |
|---|---|---|---|---|---|---|---|---|
| **3.8.4** (default) | `:kettle-model:test … :kettle-compiler-plugin:test --rerun-tasks` | 0 | `BUILD SUCCESSFUL in 9m 48s`, 63 actionable / 63 executed | 210 | 1492 | 0 | 0 | 0 |
| **3.3.8** (LTS) | same + `-PscalaTestVersion=3.3.8` | 0 | `BUILD SUCCESSFUL in 11m 23s`, 63 actionable / 63 executed | 210 | 1492 | 0 | 0 | 3 |

Every one of the 8 gated `:test` tasks executed for real on **both** legs (verified: `grep -E "Task
:[a-z-]+:test " raw-*.log | grep -E "UP-TO-DATE|FROM-CACHE"` → no output). A first 3.8.4 attempt with
`--rerun` returned several `:test` tasks `UP-TO-DATE`/`FROM-CACHE` (the cached-no-op hazard
`29-GATE-EVIDENCE.md` § 5 documented); `--rerun-tasks` forced genuine fresh execution — see § "Deviations".

**Per-module counts (both legs, from `<module>/build/test-results/test/*.xml`):** kettle-model 6/122,
kettle-mapper 17/181, kettle-tasty-emitter 52/424, kettle-metadata-frontend 13/79, kettle-consumer 6/33,
kettle-consumer-support 2/19, kettle-testkit 37/183, kettle-compiler-plugin 77/451. Zero failures, zero
errors on both legs.

The 3 skipped on the 3.3.8 leg are all in `dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest`
(kettle-compiler-plugin) — pre-existing Scala-version-gated acceptance tests (`@Enabled` only on the 3.8.x
line, where extension-ambiguity resolution differs from the 3.3.x LTS); they run GREEN on the 3.8.4 leg
(0 skipped there). Unrelated to Phase 30.

**LTS-leg significance.** `evidence/30-04-gate-scala-3.3.8.txt` records the `CorruptedClassfileFixtureTest`
stdout `... sections=[ASTs, KettlePadding] on Scala 3.3.8` — confirming the LTS dotc was genuinely used.
On 3.3.8 dotc resolves the okhttp symbols via its classfile-first loader (`ClassfileParser` /
`ClassfileLoader`), the path that produced the original bug report's exact wording; its green is the one
that literally closes the reported symptom.

**Gradle-transform regression subset** (`evidence/30-04-gradle-plugin-regression.txt`, default leg only):
`./gradlew :kettle-gradle-plugin:test --rerun --tests "…"` (10 real-GradleRunner classes),
**exit 0**, `BUILD SUCCESSFUL in 7m 58s`, **10 classes / 30 tests / 0 failures / 0 errors / 0 skipped**.
The `dev.kettle.gradle.spike.*` package (sbt/Mill/scala-cli subprocess suite, ~hours of runtime + the
known Phase-26-owned `ExternalLauncher.launch()` hang, `27-GATE-EVIDENCE.md` § 6) was **deliberately
excluded** — `kettle-gradle-plugin/src/main` is byte-frozen this phase (below), so the spike suite cannot
regress from a `kettle-tasty-emitter` change; running it would add hang risk for zero signal. See
§ "Deviations".

---

## Frozen boundary

This phase's fix touches **only `kettle-tasty-emitter/src/main`**. Proven byte-unchanged against a
**git-log-derived** anchor (never a hardcoded SHA), full detail in `evidence/30-04-frozen-boundary.txt`.

**Anchor derivation:**

```
$ git log --format=%H --reverse -- .planning/phases/30-corrupted-classfile-root-cause-fix/ | head -1
7a602ef5f2ece0d3472666c50555fcb54e5026a7   ("docs(30): phase context -- Corrupted Classfile Root-Cause & Fix")
$ git rev-parse 7a602ef5f2ece0d3472666c50555fcb54e5026a7^
543e355527bbe6a4192bbb885de5c49b8c116756   ("docs: create milestone v1.4 roadmap (5 phases)")
```

**Anchor: `543e355527bbe6a4192bbb885de5c49b8c116756`** — the parent of Phase 30's own first commit.

**CHECK 1 — the eight frozen `src/main` paths must show an empty diff:**

```
$ git diff --stat 543e355..HEAD -- \
    kettle-model/src/main kettle-mapper/src/main kettle-metadata-frontend/src/main \
    kettle-consumer/src/main kettle-consumer-support/src/main kettle-gradle-plugin/src/main \
    kettle-sbt-plugin/src/main kettle-mill-plugin/src/main
(no output)
```

`kettle-model` / `kettle-mapper` / `kettle-metadata-frontend` (unfrozen this phase but the evidence did not
point at them) and all five delivery-layer modules — byte-identical to the pre-phase anchor.

**CHECK 2 — `kettle-tasty-emitter/src/main` lists EXACTLY four files:**

```
$ git diff --stat 543e355..HEAD -- kettle-tasty-emitter/src/main
 .../dev/kettle/emitter/Scala3TastyEmitter.kt       |  8 ++-
 .../main/kotlin/dev/kettle/emitter/TastyEmitter.kt |  8 ++-
 .../dev/kettle/emitter/pickle/NameTableWriter.kt   | 18 ++++++
 .../dev/kettle/emitter/pickle/TastyFileWriter.kt   | 71 ++++++++++++++++------
 4 files changed, 82 insertions(+), 23 deletions(-)
```

The four files `30-RESEARCH.md` predicted: `pickle/NameTableWriter.kt`, `pickle/TastyFileWriter.kt`,
`Scala3TastyEmitter.kt`, `TastyEmitter.kt`. **Only `kettle-tasty-emitter/src/main` changed among all nine
modules' `src/main`.**

---

## Out-of-scope findings routed forward

### 1. `okhttp3/Handshake.tasty` — `scala.MatchError: 162` (`APPLIEDtpt`) — NAMED, ROUTED, NOT FIXED

- **What it is:** a `scala.MatchError: 162 (of class java.lang.Integer)` — TASTY tag `APPLIEDtpt` — thrown
  while dotc reads a *type* in `okhttp3/Handshake`, reached from `okhttp3/Call` → `okhttp3/Response`.
- **Where observed:** the `OkHttpClient.Builder().build()` probe on **both** matrix legs
  (`evidence/30-02-okhttp-builder-probe-scala-3.8.4.txt` line "MARKER: scala.MatchError: 162 / Handshake ->
  PRESENT -- PRE-EXISTING, OUT OF PHASE-30 SCOPE"; same in the 3.3.8 file). Surfaced only because it is the
  *next* error after `WebSocketListener`'s AIOOBE was fixed.
- **Why it is NOT Phase 30's:** different exception type (`MatchError`, not `AIOOBE`), different code path
  (type-reading, not modifier-reading), named by neither CORRUPT-01 nor CORRUPT-02, and already on
  PROJECT.md's deferred-to-v2 list (`30-RESEARCH.md` Open Question 2).
- **Routed to:** **Phase 34** (`examples/consumer-showcase`'s real-OkHttp acceptance will hit it —
  `Handshake` sits directly in `OkHttpClient.Builder().build()`'s reachable closure) **and a v1.5
  candidate**. v1.4's own "no speculative gap-hunting" rule (ROADMAP.md cross-cutting rules): a sixth engine
  gap surfacing during v1.4 becomes a v1.5 candidate, not folded into this milestone.

### 2. Incidental Phase-32 input — `Scala3TreePickler.defDef` never writes `ABSTRACT`

`30-RESEARCH.md` step 10 recorded, while cross-checking ABSTRACT-01: `Scala3TreePickler.defDef`'s own
`flags` block (`Scala3TreePickler.kt:539-544`) writes **only `EXTENSION`**, never `ABSTRACT`/`Deferred` for
a method. This is a concrete starting point for Phase 32's ABSTRACT-01 work (method-level abstractness),
deliberately **untouched** here — Phase 30's fix is purely a file-structure change, orthogonal to
ABSTRACT-01's flag-computation bug.

---

## Deviations from plan

1. **The trailing section is named `KettlePadding`, NOT `"Positions"`** (as `30-RESEARCH.md`'s example
   snippet had suggested). **Reason:** dotc registers a real `PositionsSectionUnpickler` for the name
   `"Positions"` — naming the zero-length section that would hand dotc's positions reader an empty reader
   and *move* the crash rather than remove it. dotc's `TastyUnpickler.loadSections` records every section
   by name but only parses one when a `SectionUnpickler` asks for it, so an unrecognised name
   (`"KettlePadding"`) is stored and skipped, never parsed — exactly the desired "physical margin, no
   semantics" behaviour. (`NameTableWriter.PADDING_SECTION_NAME` KDoc; `30-03-SUMMARY.md` key-decisions.)

2. **The gate's Gradle-plugin subset excluded `dev.kettle.gradle.spike.*`.** **Reason:** those are the
   sbt/Mill/scala-cli real-subprocess tests (~hours of runtime, plus the known Phase-26-owned
   `ExternalLauncher.launch()` stream-read-before-`waitFor` hang, `27-GATE-EVIDENCE.md` § 6).
   `kettle-gradle-plugin/src/main` is byte-frozen this phase (frozen-boundary check above), so a
   `kettle-tasty-emitter` change cannot regress the spike suite; the ten included real-GradleRunner
   derived-jar/transform classes are the genuine regression surface for a `.tasty`-framing change.

3. **Gate leg 1 (3.8.4) was re-run with `--rerun-tasks` after a `--rerun` attempt produced cached no-ops.**
   The plan's literal command used `--rerun`; the first run reported `:kettle-model:test`,
   `:kettle-mapper:test`, `:kettle-metadata-frontend:test`, `:kettle-consumer-support:test` `UP-TO-DATE` and
   `:kettle-tasty-emitter:test` `FROM-CACHE` — no fresh execution, unverifiable as rung-3 evidence (the same
   hazard `29-GATE-EVIDENCE.md` § 5 hit and fixed the same way). Re-run with `--rerun-tasks`:
   `63 actionable tasks: 63 executed`, zero cached. No code, test, or harness file was touched — a gate
   execution-command correction only. The 3.3.8 leg and the Gradle-plugin subset used the forcing flag from
   the start.

4. **Phase 30's own evidence files were regenerated by this gate's test runs and KEPT** (not reverted).
   The Wave-0/Wave-3 tests write measured `.txt` files into `evidence/`; this gate's real runs refreshed
   the four `30-01`/`30-02` `scala-3.8.4` files (cosmetic `@TempDir` path churn only — every measured value
   stable: `232` bytes, `[ASTs, KettlePadding]`, `3 of 144`, `516`/`330`/`576`, `concrete-impl`, all three
   ABSENT markers) and created the four new `scala-3.3.8` counterparts (genuine second-leg evidence). These
   are this phase's own legitimately-regenerated records, not a prior phase's frozen evidence — per the
   `29-GATE-EVIDENCE.md` precedent for a closing plan's own evidence, they are kept.

Carried-forward deviations from Waves 1–3 (test-only, no `src/main` scope creep, documented in the
SUMMARYs): 30-01 — `ConcreteImpl` gained one constructor `val` so the corruptFixture jar emits a
`*.kettle-backing` sidecar (`AbstractNoCompanion.kt`, the actual reproduction, byte-untouched); 30-03 —
`TastyEmitterTest`'s section-list assertion updated to `[ASTs, KettlePadding]`, and
`OkHttpConsumerProofTest`'s three-class probe `classOf` now uses `MemoryCache[?, ?]` (generic class — a
latent probe bug unmasked once the AIOOBE crash was fixed).

---

## Evidence index

| Evidence file | Wave | What it proves |
|---|---|---|
| `evidence/30-01-fixture-consumer-scala-3.8.4.txt` | 30-01→30-04 | synthetic `AbstractNoCompanion` fixture: 232-byte derived `.tasty`, `[ASTs, KettlePadding]`, consumer executes to `concrete-impl` (SC2, 3.8.4) |
| `evidence/30-01-fixture-consumer-scala-3.3.8.txt` | 30-04 | same, LTS leg (SC2, 3.3.8) |
| `evidence/30-02-okhttp-derivation-scala-3.8.4.txt` | 30-02→30-04 | real okhttp-jvm derivation report — `patched=130 backed=186 skipped=261`, `144` `.tasty` entries (SC3, 3.8.4) |
| `evidence/30-02-okhttp-derivation-scala-3.3.8.txt` | 30-04 | same, LTS leg (SC3, 3.3.8) |
| `evidence/30-02-okhttp-abstract-terminated-scala-3.8.4.txt` | 30-02→30-04 | SC4 whole-jar sweep — `3 of 144`, the three named `.tasty` with byte lengths (SC4, 3.8.4) |
| `evidence/30-02-okhttp-abstract-terminated-scala-3.3.8.txt` | 30-04 | same, LTS leg (SC4, 3.3.8) |
| `evidence/30-02-okhttp-three-class-probe-scala-3.8.4.txt` | 30-02→30-04 | real scalac compile + real JVM run of all three ABSTRACT-terminated classes — `success=true errorCount=0` (SC3/SC4, 3.8.4) |
| `evidence/30-02-okhttp-three-class-probe-scala-3.3.8.txt` | 30-04 | same, LTS leg (SC3/SC4, 3.3.8) |
| `evidence/30-02-okhttp-builder-probe-scala-3.8.4.txt` | 30-02→30-04 | the ORIGINAL reported trigger — `ArrayIndexOutOfBoundsException`/`WebSocketListener`/`is broken` all ABSENT; the separate `MatchError: 162` residual recorded (SC3, 3.8.4) |
| `evidence/30-02-okhttp-builder-probe-scala-3.3.8.txt` | 30-04 | same, LTS leg — residual routes through `Handshake.class` (classfile-first loader) (SC3, 3.3.8) |
| `evidence/30-04-gate-scala-3.8.4.txt` | 30-04 | full engine gate, default leg — exit 0, 210 classes / 1492 tests / 0 failures, per-module counts, `CorruptedClassfileFixtureTest` + `OkHttpConsumerProofTest` PASSED |
| `evidence/30-04-gate-scala-3.3.8.txt` | 30-04 | full engine gate, LTS leg — exit 0, 210 / 1492 / 0 failures / 3 skipped (version-gated), same two Phase-30 suites PASSED |
| `evidence/30-04-gradle-plugin-regression.txt` | 30-04 | Gradle-transform subset — exit 0, 10 classes / 30 tests / 0 failures; `spike.*` exclusion + reason |
| `evidence/30-04-frozen-boundary.txt` | 30-04 | git-log-derived anchor `543e355`; eight frozen `src/main` paths empty diff; `kettle-tasty-emitter/src/main` = exactly 4 files |

Every file under `.planning/phases/30-corrupted-classfile-root-cause-fix/evidence/` appears above.

---

## Summary

- **SC1 — written root-cause diagnosis — PASS.** `TastyFileWriter.assemble` emitted an ASTs-only `.tasty`
  with no trailing section; a `WebSocketListener`-shaped abstract-class pickle ends on the `ABSTRACT` byte
  (`0x09`) at physical EOF; dotc's `TreeUnpickler.readModifiers` `ABSTRACT` case
  (`TreeUnpickler.scala:734` / `:690`) peeks one unguarded byte past it and throws
  `ArrayIndexOutOfBoundsException: Index 499 out of bounds for length 499` (N == the file's own length).
  `CompanionClassWriter`/`ClassFileEditor` ruled out by clean `javap -v -p`; the "class file … is broken"
  wording is dotc's own generic `ClassfileParser` exception wrapper. Cites `30-RESEARCH.md` steps 3–8.
- **SC2 — synthetic fixture — PASS.** `AbstractNoCompanion` derives to a 232-byte `[ASTs, KettlePadding]`
  `.tasty`, its ASTs section still ends on `0x09`, and a real scalac consumer executes it to
  `"concrete-impl"` on both legs.
- **SC3 — real okhttp-jvm — PASS.** Real derivation (`144` `.tasty`, `patched=130`); three-class real-JVM
  probe `success=true`; the `OkHttpClient.Builder` probe shows `ArrayIndexOutOfBoundsException` /
  `WebSocketListener` / `is broken` all ABSENT on both legs. Honest residual: the separate pre-existing
  `APPLIEDtpt`/162 `Handshake` `MatchError` — named and routed forward, not absorbed.
- **SC4 — PASS, SYSTEMIC / BOUNDED / ALL THREE FIXED.** `3 of 144` derived `.tasty` shared the signature
  (`WebSocketListener` 499→516, `Task` 313→330, `MemoryCache` 559→576); all three independently reproduced
  against real scalac pre-fix; the fix is unconditional (trailing `KettlePadding` on every emitted unit,
  both paths); post-fix all 144 carry `[ASTs, KettlePadding]`, none ends on `0x09`, all three execute.
- **Both-legs gate — green.** 3.8.4: exit 0, `9m 48s`, 210 classes / 1492 tests / 0 failures / 0 errors.
  3.3.8: exit 0, `11m 23s`, 210 / 1492 / 0 / 0 / 3 skipped (pre-existing version-gated). Run strictly
  sequentially, every `:test` task forced fresh (`--rerun-tasks`). Gradle-transform subset: exit 0, 30/30.
- **Frozen boundary — held.** Only `kettle-tasty-emitter/src/main` changed (4 files:
  `NameTableWriter.kt`, `TastyFileWriter.kt`, `Scala3TastyEmitter.kt`, `TastyEmitter.kt`), proven against
  git-log-derived anchor `543e355` (parent of Phase 30's first commit); eight other `src/main` paths empty
  diff.
- **CORRUPT-01 and CORRUPT-02 are the ONLY requirement IDs Phase 30 ticks** — see the `REQUIREMENTS.md`
  edit in 30-04's Task 3. Declaring/shipping the v1.4 milestone is the ship-milestone workflow's job, not
  this phase's.
