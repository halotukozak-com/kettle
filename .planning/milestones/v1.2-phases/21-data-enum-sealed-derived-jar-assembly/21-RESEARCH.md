# Phase 21: Data / Enum / Sealed + Derived-Jar Assembly - Research

**Researched:** 2026-09-05
**Domain:** Promoting a throwaway derived-jar assembler to a production Kettle module (`kettle-consumer`); extending `kettle-metadata-frontend`'s extraction to data classes, enums, and sealed hierarchies; cross-class sealed classification; deterministic re-jarring.
**Confidence:** HIGH — every claim below is either a direct read of shipped Kettle source (cited by file:line) or a measured fact already recorded in a prior phase's SUMMARY/VERDICT/GATE-EVIDENCE document. No new library research was needed; this phase composes existing, already-proven Kettle primitives.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**`kettle-consumer` module shape (DJAR-01)**
- New module, name locked by REQUIREMENTS.md's own DJAR-01 text: `kettle-consumer`. Depends on
  `kettle-metadata-frontend` (Phase 20, unchanged) + `kettle-mapper` + `kettle-tasty-emitter`
  (both unchanged — reused, never edited) + ASM (already pinned).
- Orchestration order (mirrors what the throwaway assembler already proved in 19-02/20-06, now as
  production code): (1) enumerate the dependency jar, (2) run `MetadataModuleExtractor` to get a
  `KModule`, (3) run the unchanged `KotlinToScala3Mapper` + `Scala3TastyEmitter`, (4) copy every
  sidecar-referenced real `.class` into a Kettle-owned work dir (never point any pass at the
  resolved jar's own directory), (5) run the unchanged `RuntimeBackingPass` then
  `TastyAttributionPass` over that work dir, (6) re-jar deterministically.
- Ships a `main()` entry point (headless, no Gradle dependency yet — the Gradle wiring is Phase
  23's job per `TastyAttributionMain.kt`'s "needs a v1.2 caller" open item). This phase does NOT
  wire a Gradle plugin.
- The measured `TastyAttributionPass.Report` shape for a `@JvmMultifileClass` facade (STATE.md
  "Phase 20 close" hazard #2, verbatim) is the shape this real assembler must reproduce: the facade
  host class itself is never patched or backed, only the per-file synthetic `$package` module
  classes are.

**Fixture constructs (success criterion 2)**
- **Data class:** a plain-published `data class` with ≥2 properties, consumed via `apply` /
  `unapply` (pattern match) / `copy` — real JVM execution asserted via `ConsumerJarOracle`.
- **Enum:** a plain-published `enum class` with ≥3 entries, **at least one entry with a body
  override** — deliberately exercises the `KEnumEntry.hasBodyOverride` ASM `InnerClasses` fallback
  measured in Phase 19 (`Color$GREEN`) and consumes `AsmClassFacts.innerClassNamesOf`, not just
  `values`/`fromOrdinal`.
- **Sealed hierarchy:** genuinely **multi-file AND nested** — at least 2 `.kt` files, at least 2
  levels deep (a sealed subclass that is itself sealed with further subclasses). Cross-class sealed
  classification (criterion 3) must be provably exercised: a subclass whose jar entry is
  (deliberately, negative-control) missing must produce a located refuse-to-seal diagnostic, never
  a dangling `@Child`.
- **`Mirror` derivation:** `derives Mirror.Product` / `derives Mirror.Sum` on the Scala 3 consumer
  side for the data class and the sealed hierarchy respectively — zero Kettle-authored code.
- These fixtures live in a NEW fixture set, parallel to Phase 20's `coreFixture` (not editing it) —
  same Gradle source-set mechanism.

**`EXTRACT-02`'s `PermittedSubclasses` partial (carried forward, not this phase's requirement)**
- Phase 20 captured `AsmClassFacts.permittedSubclassesOf` (never consumed). Consuming it as a
  cross-check against `KmClass.sealedSubclasses` is a welcome bonus, not required.

**Cross-class sealed classification (success criterion 3)**
- The resolver (Phase 20's `ClasspathIndex`) must, for a sealed class's `sealedSubclasses` list,
  load EACH subclass's own `@Metadata` to classify it (`isObject`/`isTopLevel`). A missing subclass
  jar entry is a **located refuse-to-seal** diagnostic (via the existing `UnsupportedFeature`/
  `UnsupportedConstruct` registry, never a crash, never a dangling `@Child`) — needs a dedicated
  negative-control test.

**Determinism + substitution (success criterion 1 & 4)**
- The derived jar must be byte-identical for byte-identical inputs (DJAR-03).
- The resolved Gradle/Coursier cache artifact must be byte-unchanged after derived-jar generation —
  verify with a checksum/hash comparison, not "it looks the same."
- Substitution (never prepending) is already measured and justified; this phase's tests reconfirm
  it holds with the real assembler.

**The 3.8.4-only bare-`.tasty` hazard (carried forward)**
- The real assembler must NEVER leave an un-backed `.tasty` file reachable on a consumer's
  classpath without its matching TASTY-attributed sibling `.class` — a negative-control test for
  this belongs in this phase's closing verification, on the 3.8.4 leg specifically.

**Bookkeeping discipline (tracked past bug — carried forward)**
- Phase 21 requirement IDs: DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03. Non-closing plans
  carry `requirements: []`; only the designated closing plan ticks all five, only after all 4
  ROADMAP.md success criteria hold with evidence.
- Hand-verify `REQUIREMENTS.md` / `ROADMAP.md` / `STATE.md` after every `gsd-tools` call.
- Sequential plan execution (concurrent-Gradle-build hazard).
- Both matrix legs (3.3.8 + 3.8.4) for every rung-3 measurement.

### Claude's Discretion
- Plan decomposition (how many plans; how the `kettle-consumer` module scaffold, the
  data/enum/sealed extraction extensions, the real assembler logic, the fixture set, and the rung-3
  proof are grouped).
- Exact fixture source code beyond the shapes locked above.
- Whether existing Phase 19/20 tests that use the throwaway `DerivedJarAssembler` get refactored to
  call the real `kettle-consumer` assembler, or are left as historical regression tests.
- Internal design of the deterministic re-jarring (entry ordering, timestamp normalization, etc.).
- Whether `MetadataClassExtractor`'s data/enum/sealed additions are new files or extensions of the
  existing file.

### Deferred Ideas (OUT OF SCOPE)
- Extension functions / context parameters / `Mirror`-for-other-shapes / signed-jar & MRJAR hygiene
  / the `readLenient` diagnostic policy — Phase 22.
- Gradle artifact-transform wiring for `kettle-consumer` — Phase 23 (this phase ships `main()`
  only).
- Value classes / unsigned primitives / the rest of the v1.1 fidelity surface — Phase 24.
- Arrow-as-plain-jar validation — Phase 24.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DJAR-01 | Kettle emits a derived jar for a plain Kotlin dependency (original `.class` + `TASTY` attribute + `.tasty` + runtime-backing classes) that a real `scalac` loads with full fidelity, both legs. | "Promoting `DerivedJarAssembler` to `kettle-consumer`" + "Architecture Patterns" §1 below give the exact 1:1 step mapping and module dependency graph; `TastyAttributionPass.Report` shape for the whole core fixture (20-06) is the exact shape to reproduce. |
| DJAR-02 | Runtime-backing forwarders present in the derived jar (real-class replacement copies OR Kettle-authored companion/extension members), `runtimeBacking.skipped` empty for every shipped construct. | "CaseClassRuntimeBacking / EnumRuntimeBacking contract" section documents the exact `apply()` API, descriptor-safety rule, and what must be true of the fixture's real `.class` shape for `skipped` to stay empty. |
| DJAR-03 | Derived jar deterministic — byte-identical for byte-identical inputs. | "Deterministic re-jarring" section: the throwaway assembler's `writeJarDeterministically` already satisfies this; promote verbatim, add the explicit checksum-comparison test criterion 1 & 4 require. |
| CPARITY-02 | Kotlin data classes and enums from a plain published jar work as Scala 3 case classes/enums (`apply`/`unapply`/`copy`, `values`) — real JVM execution, both legs. | "Data-class/enum synthesized-member filtering — the one genuine NEW extraction gap" section (the load-bearing finding of this research) + "MemberKind.SYNTHESIZED probe" recommendation. |
| CPARITY-03 | Kotlin sealed hierarchies (multi-file, nested) exhaustiveness-checked in Scala 3 `match` at every level, both legs. | "Cross-class sealed classification is ALREADY mostly built" section — documents that `MetadataClassExtractor.toKSealedSubclass` (Phase 20) and the mapper's pre-existing `sealedChildMappingFailureReason` refusal (v1.0-era, unchanged) already compose to produce the required refuse-to-seal behavior; only a negative-control test is new. |

</phase_requirements>

## Summary

Phase 21 is less "build new extraction logic" than it looks from the roadmap description. Phase 20's
`MetadataClassExtractor` (built one phase early, apparently in anticipation) **already** populates
`KClassDecl.isData`, `.enumEntries`, `.isSealed`, and `.sealedSubclasses` — including cross-class
resolution of each sealed subclass's own `@Metadata` via `ClasspathIndex` to compute `isObject`/
`isTopLevel` (`MetadataClassExtractor.kt:186-191,247-261`). Kettle's pre-existing (v1.0-era,
completely unchanged) mapper logic for case classes, enums, and sealed hierarchies
(`CaseClassSynthesis`, `EnumSynthesis`, `SealedHierarchySynthesis`, and
`KotlinToScala3Mapper.sealedChildMappingFailureReason`) is producer-agnostic and already proven
end-to-end via the IR path. Because the mapper's own sealed-refusal check
(`sealedChildMappingFailureReason`, `KotlinToScala3Mapper.kt:857-884`) looks a subclass up by name in
the extracted module's own top-level declarations, a subclass whose jar entry never made it into the
`KModule` at all (because its `.class` file is missing) is **already, for free, refused** with the
existing `UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE` diagnostic — no new refusal mechanism
needs to be built for the cross-class negative control; a fixture + test proves it.

The one genuinely new, load-bearing extraction gap is **`MetadataMemberExtractor`'s missing
data-class/enum synthesized-member filter** — explicitly and deliberately deferred by 20-03
(`MetadataMemberExtractor.kt:34-38`, "20-RESEARCH.md's Open Question 1 — DEFERRED to Phase 21").
Right now `MetadataClassExtractor.extractClass` maps **every** `KmClass.functions` entry into
`KClassDecl.functions` unfiltered (`MetadataClassExtractor.kt:226`) — for a `data class`, metadata's
`KmClass.functions` lists all six of `copy`/`component1`/`component2`/`equals`/`hashCode`/`toString`
(measured, Phase 19 probe 1) — these would collide with `CaseClassSynthesis`'s own generated members
and/or leak as spurious ordinary methods. This filter (name-heuristic, mirroring
`IrModuleExtractor.isSynthesizedDataClassMember`/`isSynthesizedEnumMember` verbatim, OR the
metadata-native `MemberKind.SYNTHESIZED` flag — its KDoc literally cites `component1()` of a data
class as its own worked example) is this phase's real new extraction work, and must be built before
any data-class/enum fixture can round-trip.

The rest of the phase is disciplined promotion and proof, not new design: the throwaway
`DerivedJarAssembler` (`kettle-testkit/src/test/.../DerivedJarAssembler.kt`, 115 lines) already IS
the composition `kettle-consumer` ships as production code — copy it near-verbatim into a new module,
replace the hand-built `ToyKModule`/direct-`KModule`-injection call sites with
`MetadataModuleExtractor.extractFrom(...)`, and give it a `main()`. The "which real classes must be
copied into the work dir" open question ARCHITECTURE.md flagged is **moot for this phase's scope**:
both the throwaway assembler and Phase 20's `CoreSurfaceProofTest` already copy the WHOLE dependency
jar's `.class` entries (not a computed transitive subset) into the work dir, and this is measured to
work correctly even for cross-referencing shapes (the `@JvmMultifileClass` facade's two parts sharing
one host, a companion's outer-class field). Since a sealed hierarchy's parent/subclasses/companion
objects all live in the SAME dependency jar (v1.2's committed direct-deps-only scope, no transitive
supertype emission), copying the whole jar already guarantees every `Forwarder.hostInternalName` /
`parentInternalName` referenced class is present — no new enumeration logic is needed.

**Primary recommendation:** Spend the first plan on the `MetadataMemberExtractor` synthesized-member
filter (measure `MemberKind.SYNTHESIZED` against a real data-class/enum fixture first — it is a
strictly better signal than the IR path's own name-heuristic, if the probe confirms it holds), spend
the second on promoting `DerivedJarAssembler` into `kettle-consumer` verbatim, and spend the
remaining plans on the fixture set + both-legs rung-3 proof — the cross-class-sealed-refusal
mechanism and the deterministic-rejar mechanism are both already correct and need only a proving
test, not new code.

## Standard Stack

### Core (all already pinned; no new dependency for this phase)

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `kotlin-metadata-jvm` | 2.4.0 (pinned, `MetadataReaderCeiling.LATEST_STABLE_SUPPORTED`) | `KmClass.isData`/`.kmEnumEntries`/`.sealedSubclasses`/`.functions[].kind` | Already Phase 20's dependency; no version change needed for this phase |
| `org.ow2.asm:asm` + `asm-tree` | already pinned (`kettle-tasty-emitter`/`kettle-metadata-frontend` deps) | `AsmClassFacts.innerClassNamesOf` (enum body-override fallback), the whole `classfile/` runtime-backing package | Already Kettle dependencies |
| JUnit 5 (`libs.junit.jupiter`) | already pinned | test framework across every Kettle module | Established convention |

**Version verification:** No new external package is added by this phase — `kettle-consumer`'s
`build.gradle.kts` only needs in-repo `project(...)` dependencies (`kettle-metadata-frontend`,
`kettle-mapper`, `kettle-tasty-emitter`) plus ASM, all already resolved elsewhere in the build. No
`npm view`-style external version check applies to a Gradle/Kotlin monorepo phase.

### New module

| Module | Depends on | Purpose |
|--------|-----------|---------|
| `kettle-consumer` (NEW, register in `settings.gradle.kts`) | `kettle-metadata-frontend`, `kettle-mapper`, `kettle-tasty-emitter`, ASM | The real derived-jar assembler; ships a `main()` |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| `MemberKind.SYNTHESIZED` flag filter | Pure name-heuristic (verbatim IR-path port: `copy`/`component[0-9]+`/`equals`/`hashCode`/`toString` when `isData`; `values`/`valueOf`/`entries` when enum) | The flag is cleaner and metadata-native (its own KDoc literally names `component1()` as the worked example) but its exact behavior for `equals`/`hashCode`/`toString` overrides is UNMEASURED against a real Kotlin 2.4.0-compiled data class — probe first (`MetadataSurfaceProbeTest`-style), fall back to the name-heuristic (already measured-safe by 12+ years of the IR path's own precedent) if the flag doesn't hold cleanly |
| Copying the whole dependency jar into the work dir | Enumerating only sidecar-referenced classes (`rootInternalName` + `Forwarder.hostInternalName` + `parentInternalName`) | Whole-jar copy is simpler, already measured correct (19-02, 20-06), and unaffected by v1.2's direct-deps-only scope; per-reference enumeration would only matter for a future transitive/cross-jar scenario, explicitly out of scope |

**Installation:** none — no new external dependency.

## Architecture Patterns

### Recommended Project Structure

```
kettle-consumer/                                  ◄── NEW MODULE
├── build.gradle.kts                              (project deps only, no new external lib)
├── src/main/kotlin/dev/kettle/consumer/
│   ├── DerivedJarAssembler.kt                     (promoted from kettle-testkit/src/test, near-verbatim)
│   └── ConsumerMain.kt                            (mirrors TastyAttributionMain.kt's @JvmStatic shape)
└── src/test/kotlin/dev/kettle/consumer/
    └── DerivedJarAssemblerTest.kt                 (structural tests, mirrors DerivedJarAssemblyTest.kt)

kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/
├── MetadataClassExtractor.kt                      (EXTEND: enumEntries.hasBodyOverride fix)
└── MetadataMemberExtractor.kt                     (EXTEND: the new synthesized-member filter — THE gap)

kettle-testkit/src/{dataEnumSealedFixture}/kotlin/  (NEW source set, parallel to coreFixture — not editing it)
└── kettle/dataenum/                                (a NEW, distinct package, per Phase 19/20's own-package-per-fixture convention)
    ├── Money.kt          (data class, 2 fixtures per CONTEXT.md)
    ├── Color.kt          (enum, ≥3 entries, ≥1 bodied entry — mirrors Phase 19's own Color$GREEN probe shape)
    ├── Shape.kt           (sealed root, file 1)
    └── ShapeExtras.kt     (nested sealed subclass + its own leaves, file 2 — "multi-file AND nested")
```

### Pattern 1: Promote the throwaway assembler 1:1 (this IS DJAR-01's implementation)

**What:** `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt` (115
lines, read in full) already performs every step DJAR-01/CONTEXT.md's locked orchestration order
names:

| Throwaway step (line refs) | Locked production step | Change needed for `kettle-consumer` |
|---|---|---|
| `assemble`/`assembleReporting` params `(plainJar, module: KModule, workRoot, outJar)` (`:29-46`) | (2) run `MetadataModuleExtractor` to get a `KModule` | Caller-side change ONLY: the real assembler's own entry point takes `plainJar` + a classpath (e.g. `kotlin-stdlib` for supertype resolution) and calls `MetadataModuleExtractor.extractFrom(plainJar, classpath)` itself to PRODUCE the `module` this function already accepts — the function signature itself needs no change |
| Step 2, `ZipFile(plainJar).use { ... Files.copy ... }` (`:52-60`) | (1) enumerate the dependency jar; (4) copy every real `.class` into a work dir | **Verbatim.** Copies the WHOLE jar — see "Don't Hand-Roll" row on sidecar-referenced classes below for why this needs no narrowing |
| Step 3, `KotlinToScala3Mapper().map(module)` (`:63-64`) | (3) run the unchanged mapper | Verbatim |
| Step 4, `Scala3TastyEmitter().writeTo(...)` per unit (`:68-74`) | (3) run the unchanged emitter | Verbatim |
| Step 5, sidecar-write guard (`:76-80`) | (implicit correctness check) | Verbatim — cheap, keep it |
| Step 6, `TastyAttributionPass.run(work)` (`:84`) | (5) run `RuntimeBackingPass` then `TastyAttributionPass` | Verbatim — `TastyAttributionPass.run` already calls `RuntimeBackingPass.run` internally first (`TastyAttributionPass.kt`, confirmed by 19-02/20-06 measurements) |
| Step 7, `writeJarDeterministically(work, outJar)` (`:87,92-114`) | (6) re-jar deterministically | Verbatim — see "Deterministic re-jarring" below; already satisfies DJAR-03 |

**When to use:** exactly this phase — this is the ENTIRE implementation of DJAR-01's orchestration
requirement. No new byte-level logic is needed anywhere in this pattern.

**Trade-offs:** none identified — every primitive this composes (`KotlinToScala3Mapper`,
`Scala3TastyEmitter`, `TastyAttributionPass`, `RuntimeBackingPass`) is explicitly "reused unchanged"
per CONTEXT.md and already measured working over an exploded published jar on both matrix legs
(19-02, 20-06). The only genuinely new code is: (a) the `MetadataModuleExtractor` call site
(replacing the hand-built `ToyKModule`/direct-injection), (b) a `main()`, (c) moving the file from
`kettle-testkit/src/test` to `kettle-consumer/src/main` (a different module, so imports and the
build-file dependency change, but the logic does not).

### Pattern 2: `main()` entry point — mirror `TastyAttributionMain.kt`'s shape

**What:** `kettle-tasty-emitter/.../classfile/TastyAttributionMain.kt` (28 lines, read in full) is
the exact precedent CONTEXT.md points to ("`TastyAttributionMain.kt`'s 'needs a v1.2 caller' open
item"). It is a plain `object` with `@JvmStatic fun main(args: Array<String>)`, `require`-validates
args, calls the one primitive it wraps, and `println`s a human-readable report. `kettle-consumer`'s
own `main()` should follow the identical shape: take the plain jar path + output jar path + a
classpath (for supertype resolution, e.g. `kotlin-stdlib`) as args, call the promoted assembler, and
print the same kind of `backed=.../skipped=.../patched=...` summary `TastyAttributionMain` already
prints (reuse its exact wording convention for consistency across Kettle's CLIs).

**When to use:** DJAR-01's "ships a `main()` entry point (headless, no Gradle dependency yet)"
requirement.

**Example:**
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionMain.kt (read in full)
object TastyAttributionMain {
    @JvmStatic
    fun main(args: Array<String>) {
        require(args.isNotEmpty()) { "usage: TastyAttributionMain <classesDir> [<classesDir> ...]" }
        args.forEach { arg ->
            val report = TastyAttributionPass.run(Path.of(arg))
            println("Kettle: attributed $arg — backed=${report.runtimeBacking.backed.size} " +
                "skipped=${report.runtimeBacking.skipped.size} ...")
            report.runtimeBacking.skipped.forEach { println("Kettle: $it") }
        }
    }
}
```

### Pattern 3: Cross-class sealed classification — ALREADY composes correctly; only needs a proving test

**What:** Two independent, already-shipped mechanisms compose to satisfy CONTEXT.md's "refuse-to-seal,
never a dangling `@Child`" requirement, with ZERO new refusal logic needed:

1. **`MetadataClassExtractor.toKSealedSubclass`** (`MetadataClassExtractor.kt:247-261`, Phase 20,
   already shipped): for each `kmClass.sealedSubclasses` entry, calls
   `index.resolve(className.toAsmInternalName())`. If unresolved, emits a `MetadataDiagnostics.skip`
   (front-end's own diagnostic channel — informational, never fatal) and degrades to
   `isObject=false, isTopLevel=true` defaults, but STILL appends a `KSealedSubclass` entry to
   `sealedSubclasses` (it does not drop it). This is deliberately non-fatal at the extraction layer
   ("skip with warning, never abort" — the whole module must still extract).
2. **`KotlinToScala3Mapper.sealedChildMappingFailureReason`** (`KotlinToScala3Mapper.kt:857-884`,
   v1.0-era, completely UNCHANGED): for each `KSealedSubclass` where `isTopLevel == true`, looks the
   subclass up by its full dotted name in `topLevelDeclsByFullName` — a map built from
   **`module.files.flatMap { it.classes }`**, i.e. the SAME `KModule` the front-end produced. If the
   subclass's `.class` entry was never resolved (case 1 above), its declaration was **never extracted
   into the module at all** (the front-end never even walked a `.class` file that does not exist on
   the classpath) — so this lookup returns `null`, and `sealedChildMappingFailureReason` returns
   `"no public top-level declaration named ... was found in this module"`. This flows straight into
   `SealedHierarchySynthesis.unrepresentableReason` →
   `refuse(UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE, ..., sealedReason, decl.location)`
   (`KotlinToScala3Mapper.kt:816-824`) — **the existing `UnsupportedFeature`/`UnsupportedConstruct`
   registry CONTEXT.md names**, already wired, already tested (SEALED-01, v1.0).

**When to use:** exactly the negative control CONTEXT.md requires. **No new production code is
needed for the refusal itself** — write a fixture where one sealed subclass's `.class` file is
deliberately absent from the jar handed to `MetadataModuleExtractor.extractFrom` (e.g. build the
whole fixture jar normally, then have the test copy every entry EXCEPT one subclass's `.class` into
the work dir/plain jar used for that one test), and assert: (a) the front-end emits exactly one
`MetadataDiagnostics` entry naming the missing subclass, (b) the mapper's `MappedModule.unsupported`
contains exactly one `UnsupportedFeature(construct = SEALED_HIERARCHY_NOT_EMITTABLE, ...)` entry, (c)
no `@Child` annotation naming the missing subclass appears in the emitted TASTY for the sealed
parent (the parent is emitted as `isSealed = false` per `emitSealed = decl.isSealed && sealedReason
== null`, `KotlinToScala3Mapper.kt:825`), (d) the whole module still compiles/extracts (no abort).

**Trade-offs / one residual gap worth a plan-time decision:** `toKSealedSubclass` only emits a
diagnostic when `index.resolve(...)` returns `null` (jar entry entirely absent). If the entry
resolves but as `ResolvedClassifier.JavaOrMetadataless` (stripped `@Metadata`, not `null` metadata)
— `kmSub` is `null` in that branch too, but NO diagnostic is emitted there (`MetadataClassExtractor.kt:256-257`
silently defaults `isObject = false`). This is a distinct, narrower case (a metadata-stripped
subclass, not a missing jar entry) explicitly named DJAR-04/Phase-22 territory (jar hygiene) per
CONTEXT.md's own boundary — do not fix it in this phase, but do NOT accidentally build the negative
control around this case either; use a genuinely MISSING `.class` entry for the test, not a
metadata-stripped one.

### Pattern 4: Deterministic re-jarring — already satisfies DJAR-03; add a checksum assertion, not new mechanism

**What:** `DerivedJarAssembler.writeJarDeterministically` (`:92-114`, read in full):
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt:92-114
private fun writeJarDeterministically(work: Path, outJar: Path) {
    val entries = Files.walk(work).use { stream ->
        stream.filter { Files.isRegularFile(it) }
            .map { work.relativize(it).toString().replace('\\', '/') }
            .sorted()          // <- deterministic entry ORDER
            .toList()
    }
    ZipOutputStream(BufferedOutputStream(outJar.outputStream())).use { zos ->
        for (name in entries) {
            val entry = ZipEntry(name)
            entry.time = 0L    // <- deterministic TIMESTAMP (zeroed, not "now")
            zos.putNextEntry(entry)
            Files.copy(work.resolve(name), zos)
            zos.closeEntry()
        }
    }
}
```
This already handles the two classic non-determinism sources for `java.util.zip.ZipOutputStream`
(entry ordering via filesystem walk order, and per-entry timestamps, which default to "now" unless
explicitly zeroed) — `entry.time = 0L` and `.sorted()` are the standard, sufficient fix; no
third-party deterministic-zip library is needed. **Confirm no ZIP64/compression-level source of
non-determinism applies** (`ZipOutputStream`'s default compression level is deterministic given
identical input bytes and Java version — not measured across JDK versions by this phase, but Kettle
already pins its own JDK toolchain (`jvmToolchain(21)` on every module), so this is a non-issue
within Kettle's own CI).

**When to use:** promote verbatim into `kettle-consumer`. DJAR-03's NEW work is the TEST, not the
mechanism: assemble the SAME plain jar twice (fresh work dirs each time) and assert
`Files.readAllBytes(outJar1) contentEquals Files.readAllBytes(outJar2)` (or a SHA-256 comparison) —
plus criterion 1's "resolved Gradle/Coursier cache artifact is byte-unchanged afterward" check: hash
the ORIGINAL plain jar before and after running the assembler against it, assert equality (proves
copy-first, never-mutate-in-place, which `DerivedJarAssembler`'s own KDoc already asserts as
"COPY-FIRST is mandatory").

### Anti-Patterns to Avoid
- **Enumerating "which real classes a sidecar references" and copying only those:** ARCHITECTURE.md
  flagged this as an open "Gap to resolve." Don't build it — copy the WHOLE dependency jar's `.class`
  entries into the work dir (as both the throwaway assembler and `CoreSurfaceProofTest` already do).
  This is simpler, already measured correct for every existing cross-referencing shape (multifile
  facade parts sharing a host, companion outer-class fields), and v1.2's committed scope (direct
  deps only, no transitive supertype emission) means every referenced class is always in the same
  jar anyway.
- **Building a NEW refusal mechanism for the missing-sealed-subclass negative control:** the mapper's
  `sealedChildMappingFailureReason` already refuses for free (Pattern 3 above) — writing a
  special-case check inside `MetadataClassExtractor`/`toKSealedSubclass` to "detect and refuse" would
  duplicate logic that already fires downstream, and risks the two mechanisms disagreeing.
- **Skipping the `MemberKind.SYNTHESIZED` probe and guessing the filter shape:** 20-RESEARCH.md
  explicitly left this as an open question with LOW-MEDIUM confidence specifically because it was
  UNMEASURED — this project's own "measured, not assumed" discipline (violated once already produces
  the class of bug 20-05 found three of) applies here directly.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Case-class runtime protocol (`apply`/`unapply`/`copy`/`Product`) | New ASM-emitting code in `kettle-consumer` | `CaseClassRuntimeBacking.apply(spec, rootClassBytes, hostClassBytes)` (`kettle-tasty-emitter/.../classfile/CaseClassRuntimeBacking.kt`, unchanged) | Already fully measured against real scalac 3.3.8 output (04-11); the descriptor-safety rule (never trusts the sidecar over the real `.class`) already protects against a fixture/model mismatch |
| Enum runtime protocol (`values`/`fromOrdinal`/`Mirror.Sum`) | New ASM-emitting code | `EnumRuntimeBacking.apply(spec, rootClassBytes)` (unchanged) | Same — measured against real scalac 3.3.8 (04-12); explicitly scoped to PARAMETERLESS enums only (documented in the file's own KDoc — Phase 21's fixture, per CONTEXT.md, is parameterless, so no gap here) |
| Sealed-hierarchy `@Child` annotation synthesis + refusal | New refusal logic in the metadata front-end | `SealedHierarchySynthesis` + `KotlinToScala3Mapper.sealedChildMappingFailureReason` (unchanged, v1.0-era) | See Pattern 3 above — already producer-agnostic and already composes correctly with a metadata-sourced `KModule` |
| `scala.deriving.Mirror.Product`/`Mirror.Sum` derivation surface | New Mirror-support code | `CaseClassSynthesis`'s `mirrorParent`/`mirrorTypeAlias`/`mirrorMembers` + `EnumSynthesis`'s `Mirror.Sum` scaffolding (unchanged, already proven via `ClassFileFactsTest.kt`'s `summon[scala.deriving.Mirror.ProductOf[Point]]`) | The mapper is producer-agnostic; CPARITY-05-shaped proof is essentially inherited for free once `isData`/`isSealed`/`sealedSubclasses`/`enumEntries` are correctly populated (already true per Phase 20) |
| Deterministic jar writing | A third-party deterministic-zip library | `ZipOutputStream` + `entry.time = 0L` + sorted entry names (already in `DerivedJarAssembler`) | Sufficient and already measured; no Kettle precedent elsewhere in the repo needed beyond this file |

**Key insight:** almost nothing in this phase's runtime-protocol or sealed-refusal space is new
code — the v1.0/v1.1-era mapper and tasty-emitter are producer-agnostic BY DESIGN (this is the
entire premise of v1.2, verified in Phase 19's Q1/§7 audits: "not even the pre-blessed
`KSourceLocation.UNKNOWN` tolerance is needed"). The only new production code this phase needs is:
(1) the synthesized-member filter in `MetadataMemberExtractor`, (2) `KEnumEntry.hasBodyOverride`'s
ASM fallback in `MetadataClassExtractor`, (3) the module promotion/wiring itself.

## Common Pitfalls

### Pitfall 1: Unfiltered `KmClass.functions` silently breaks every data class / enum fixture
**What goes wrong:** `MetadataClassExtractor.extractClass`'s `functions = kmClass.functions.mapNotNull { ... }`
(`:226`) currently has ZERO synthesized-member filtering. For a `data class`, metadata's
`KmClass.functions` lists `copy`/`component1`/`component2`/`equals`/`hashCode`/`toString` — measured
FACT, Phase 19 probe 1, `19-03-SUMMARY.md`. These become ordinary `KFunctionDecl`s in
`KClassDecl.functions`, which the mapper maps as ordinary user-declared methods — but
`CaseClassSynthesis.classMembers` (`KotlinToScala3Mapper.kt:797`) ALSO synthesizes its own
`copy`/`_1`/`_2`/etc for the SAME class, based purely on `decl.isData` + `mappedCtorParams`. The
result is either a Scala 3 member-name collision (two `copy` methods with different signatures, or
Kettle's own `resolveDefaultOverloadCollisions`/name-collision machinery silently discarding one) or
a spurious extra method the mapper cannot represent cleanly.
**Why it happens:** `IrModuleExtractor`'s IR path filters these at `isEligibleMember()`
(`isSynthesizedDataClassMember`/`isSynthesizedEnumMember`, IR-only concept) — metadata has no
directly equivalent IR-flavored filter yet; 20-03 explicitly deferred writing one because Phase 20
had no data-class/enum fixture to measure against (`MetadataMemberExtractor.kt:34-38`).
**How to avoid:** before writing ANY data-class/enum fixture test, add the filter. Recommended
approach: probe `KmFunction.kind` against a REAL Kotlin-2.4.0-compiled `data class`/`enum class` (a
`MetadataSurfaceProbeTest`-style measurement) to confirm whether `MemberKind.SYNTHESIZED` cleanly
distinguishes `copy`/`componentN`/`values`/`valueOf`/`entries` from user-declared members; if
confirmed, filter on `fn.kind == MemberKind.SYNTHESIZED` (cleaner, metadata-native — see the exact
KDoc citation in "State of the Art" below). If NOT cleanly distinguishing (e.g. it turns out
`DECLARATION` is used for these too on the pinned 2.4.0 metadata writer), fall back to the verbatim
IR-path name-heuristic: `COMPONENT_N = Regex("^component[0-9]+$")`,
`DATA_CLASS_OVERRIDABLE = setOf("equals", "hashCode", "toString")`,
`ENUM_SYNTHETIC_NAMES = setOf("values", "valueOf", "entries")` — unconditional name-match (no
`origin` field exists on the metadata path to distinguish a user override, but per ARCHITECTURE.md
Q2, "dropping a user override is harmless — Kettle re-synthesizes the Scala shape, and bodies are
out of scope").
**Warning signs:** a data-class/enum fixture round-trip test fails with a duplicate-member/name-
collision diagnostic, or the derived jar's module class carries an unexpected extra `copy`/`values`
overload with the wrong descriptor.

### Pitfall 2: `KEnumEntry.hasBodyOverride` currently ALWAYS `false` — the bodied-entry fixture requirement will silently under-test unless fixed
**What goes wrong:** `MetadataClassExtractor.kt:193-201`'s current `enumEntries` mapping is
`kmClass.kmEnumEntries.map { KEnumEntry(name = it.name) }` — `hasBodyOverride` defaults to `false`
for every entry (`KEnumEntry`'s own default), regardless of whether the real entry has a body. The
file's own comment (`:195-197`) names the fix explicitly: "Phase 21's fallback is
`AsmClassFacts.innerClassNamesOf`, which reports a bodied entry as its own `<Owner>$<EntryName>`
InnerClasses record (MEASURED probe 6, 19-03-SUMMARY.md)."
**Why it happens:** `@Metadata` alone cannot distinguish a bodied enum entry from a plain one — ONLY
the ASM `InnerClasses` attribute lists the synthetic `Owner$EntryName` inner class a bodied entry
compiles to (measured, Phase 19: `Color.kmEnumEntries` lists `[RED, GREEN]` with nothing at the
`@Metadata` level distinguishing bodied `GREEN` from plain `RED`).
**How to avoid:** for each `KEnumEntry`, check whether `"${classInternalName}\$${entry.name}"`
appears in `AsmClassFacts.innerClassNamesOf(classFile.node)` (this file's own `classFile.node` is
already available — no extra ASM read needed, same `ClassNode` `MetadataReader.read` already parsed).
CONTEXT.md's own fixture requirement — "at least one entry with a body override" — is written
SPECIFICALLY to exercise this path; without the fix, the fixture will compile/execute (per Phase 19's
own finding this is "diagnostic-cosmetic only," never construct-breaking) but the negative-control
half of DJAR-02's `runtimeBacking.skipped` proof would be weaker (a false `hasBodyOverride=false`
degrades identically to a plain companion `val`, per `KotlinDecls.kt`'s own pre-anticipated KDoc — so
it will NOT fail loudly; it will just under-exercise the construct CONTEXT.md explicitly asked for).
**Warning signs:** a test asserting `hasBodyOverride == true` for the bodied entry fails, or (more
insidiously) no test asserts on it at all and the fixture "passes" without ever having exercised the
ASM `InnerClasses` fallback path.

### Pitfall 3: Copying the whole plain jar's non-`.class` resources into the work dir before re-jarring
**What goes wrong:** `DerivedJarAssembler`'s step 2 copies EVERY non-directory entry (`:53`,
`filterNot { it.isDirectory }` — no `.class`-only filter). This is almost certainly correct (the
derived jar should be a strict superset of the original jar's content, `META-INF/` and all), but
confirm no `META-INF/MANIFEST.MF` signature-related entry (e.g. a `.SF`/`.RSA` signing file) is
present in the Phase 21 fixture — a signed dependency jar is explicitly DJAR-04/Phase-22 territory,
and the fixture must be built as a genuinely PLAIN, unsigned jar (same discipline
`CoreFixtureHygieneTest`/`ToyFixtureHygieneTest` already mechanically enforce for Phase 19/20's
fixtures) so this phase's negative-control tests aren't accidentally exercising the DJAR-04 boundary
early.
**Why it happens:** an ordinary Gradle-built jar for a fixture with no signing config will not carry
signature entries by default — this is a LOW-risk pitfall, listed for completeness / test-hygiene
discipline, not because it is likely to occur.
**How to avoid:** add a fixture-hygiene test mirroring `CoreFixtureHygieneTest`'s pattern (checks for
`dev.kettle`-freedom and `TASTY`-freedom) — extend it (or add a sibling) asserting no
`META-INF/*.SF`/`*.RSA`/`*.DSA` entry exists in the new fixture jar.
**Warning signs:** none expected; this is a preventive hygiene check, not a reactive one.

### Pitfall 4: Forgetting `RuntimeBackingPass`'s CASE_CLASS branch needs the companion's own real host bytes for FIDELITY-09 forwarder verification
**What goes wrong:** `RuntimeBackingPass.kt:59-62`'s `CaseClassRuntimeBacking.apply(spec,
rootClassBytes) { host -> rootDir.resolve("$host.class")... }` passes a `hostClassBytes` reader
closure that resolves relative to `rootDir` (the SAME work dir). If a data class's own companion
declares extra methods beyond synthesized `apply`/`unapply` (FIDELITY-09), and the work dir does not
contain that companion's real host `.class`, `CaseClassRuntimeBacking.moduleClass`'s forwarder
verification will silently skip that forwarder (`skippedForwarders`) rather than crash — this
DIRECTLY affects `DJAR-02`'s "`runtimeBacking.skipped` empty for every shipped construct" bar if the
fixture's data class has such a companion method and the work dir is incomplete.
**Why it happens:** N/A for THIS phase if the whole-jar-copy approach (Pattern 1/"Don't Hand-Roll")
is followed correctly — flagged here only as a regression risk if a future refactor narrows the
copy-set.
**How to avoid:** keep the whole-jar copy; do not narrow it. If CONTEXT.md's fixture set does not
require a companion-with-extra-methods data class, this pitfall is dormant for Phase 21, but the
whole-jar-copy discipline still future-proofs Phase 24 (Arrow) against it.
**Warning signs:** `runtimeBacking.skipped` non-empty naming a companion forwarder host as "not
found."

## Code Examples

### The exact orchestration to promote (verbatim composition)
```kotlin
// Source: kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt (full file, read 2026-09-05)
object DerivedJarAssembler {
    fun assembleReporting(
        plainJar: Path, module: KModule, workRoot: Path, outJar: Path,
    ): Pair<DerivedJarResult, TastyAttributionPass.Report> {
        val work = Files.createDirectories(workRoot.resolve("derived-work"))
        // 2. COPY-FIRST: explode plainJar into work — never point a pass at the resolved jar's own dir.
        ZipFile(plainJar.toFile()).use { zip ->
            zip.entries().asSequence().filterNot { it.isDirectory }.forEach { entry ->
                val target = work.resolve(entry.name)
                Files.createDirectories(target.parent)
                zip.getInputStream(entry).use { input -> Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING) }
            }
        }
        val mapped = KotlinToScala3Mapper().map(module)
        check(mapped.unsupported.isEmpty()) { mapped.diagnostics.joinToString("\n") }
        for (unit in mapped.units) {
            Scala3TastyEmitter().writeTo(unit.unit, work,
                createRootClassFile = unit.kettleMustCreateRootClassFile && Files.notExists(work.resolve(unit.unit.classPath)))
        }
        check(Files.walk(work).use { s -> s.anyMatch { it.toString().endsWith(".kettle-backing") } }) { "..." }
        val report = TastyAttributionPass.run(work)   // runs RuntimeBackingPass.run(work) first, internally
        writeJarDeterministically(work, outJar)
        return DerivedJarResult(outJar, report.runtimeBacking.skipped) to report
    }
}
```
The ONLY change for `kettle-consumer`: replace the `module: KModule` PARAMETER (caller-supplied) with
an internal call `MetadataModuleExtractor.extractFrom(plainJar, classpath).module` inside the real
assembler's own top-level entry function, and move the file into
`kettle-consumer/src/main/kotlin/dev/kettle/consumer/`.

### The synthesized-member filter to add (name-heuristic fallback shape, verbatim IR precedent)
```kotlin
// Source: kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt:108-110,542-557 (read in full)
private val COMPONENT_N = Regex("^component[0-9]+$")
private val DATA_CLASS_OVERRIDABLE = setOf("equals", "hashCode", "toString")
private val ENUM_SYNTHETIC_NAMES = setOf("values", "valueOf", "entries")

// metadata-path adaptation (no `origin` flag exists — unconditional name-match is the accepted
// approximation per ARCHITECTURE.md Q2: "dropping a user override is harmless"):
private fun isSynthesizedDataClassMember(fnName: String, ownerIsData: Boolean): Boolean =
    ownerIsData && (fnName == "copy" || COMPONENT_N.matches(fnName) || fnName in DATA_CLASS_OVERRIDABLE)

private fun isSynthesizedEnumMember(fnName: String, ownerKind: KDeclKind): Boolean =
    ownerKind == KDeclKind.ENUM_CLASS && fnName in ENUM_SYNTHETIC_NAMES
```
**Preferred first**, pending the probe: `fn.kind == MemberKind.SYNTHESIZED` — see "State of the Art."

### The enum body-override ASM fallback to wire up
```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmClassFacts.kt:39 (signature, read in full)
fun innerClassNamesOf(node: ClassNode): List<String> = (node.innerClasses ?: emptyList()).map { it.name }

// Wire-up inside MetadataClassExtractor.extractClass, replacing the current unconditional `false`:
val innerNames = AsmClassFacts.innerClassNamesOf(classFile.node)
val enumEntries = if (kind == KDeclKind.ENUM_CLASS) {
    kmClass.kmEnumEntries.map { entry ->
        KEnumEntry(name = entry.name, hasBodyOverride = "$classInternalName\$${entry.name}" in innerNames)
    }
} else emptyList()
```

### The MemberKind.SYNTHESIZED signal to probe first
```
// Source: kotlin-metadata-jvm-2.4.0-sources.jar, kotlin/metadata/Modifiers.kt:159-188 (decompiled sources, read in full)
public enum class MemberKind(kind: Int) {
    DECLARATION(...),    // explicitly declared in the containing class
    FAKE_OVERRIDE(...),  // "not written by the Kotlin compiler and normally cannot be encountered in binary metadata"
    DELEGATION(...),     // produced by interface delegation
    SYNTHESIZED(...),    // "synthesized by the compiler or compiler plugin and has no declaration in the source
                          //  code. An example of such a function can be `component1()` of a data class."
}
```
This is HIGH confidence for the field's EXISTENCE and documented INTENT (official Kotlin source,
read directly), but MEDIUM-LOW confidence for whether `equals`/`hashCode`/`toString` (only
SOMETIMES synthesized, per-declaration) also carry `SYNTHESIZED` when Kotlin generates them — this
is exactly what a probe test must measure before relying on it as the sole filter.

## State of the Art

| Old Approach (IR path, v1.0/v1.1) | Current/New Approach (metadata path, v1.2) | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `isSynthesizedDataClassMember`/`isSynthesizedEnumMember` via IR's `origin` flag (`GENERATED_DATA_CLASS_MEMBER`) + unconditional name-match for copy/componentN | Either the SAME name-match (no `origin` equivalent on the metadata path) OR `KmFunction.kind == MemberKind.SYNTHESIZED` (metadata-native, needs a probe to confirm behavior) | This phase | Determines whether a data class's/enum's synthesized members collide with Kettle's own synthesized Scala members |
| `hasBodyOverride` unavailable in this codebase before Phase 19's spike | ASM `InnerClasses` scan (`Color$GREEN` pattern), MEASURED in 19-03, wired up THIS phase | Phase 19 (measured) → Phase 21 (wired) | Closes the one remaining `false`-default gap in `MetadataClassExtractor`'s enum handling |
| Sealed subclass discovery via `IrClass.sealedSubclasses` (whole-module IR analysis) | `KmClass.sealedSubclasses` — "baked into metadata by the Kotlin frontend, IDENTICAL to `IrClass.sealedSubclasses`" (measured, 19-SPIKE-VERDICT.md §4) | Phase 20 (already done) | No behavior change; same source-of-truth guarantee as the IR path |

**Deprecated/outdated:** none — this phase does not deprecate anything; it completes an
already-started extension of the still-current metadata-front-end architecture.

## Open Questions

1. **Does `MemberKind.SYNTHESIZED` cleanly distinguish Kotlin's synthesized data-class/enum members
   from user-declared ones on the pinned `kotlin-metadata-jvm 2.4.0` / Kotlin 2.4.0 kotlinc?**
   - What we know: the flag exists, is documented to apply to exactly this case (its own KDoc names
     `component1()` of a data class as the worked example), and 20-RESEARCH.md already flagged this
     as LOW-MEDIUM confidence, explicitly deferred to a phase with a real fixture to measure against
     (this phase).
   - What's unclear: whether `equals`/`hashCode`/`toString` (Kotlin auto-generates these for a data
     class but a user CAN override them) reliably read as `DECLARATION` when overridden vs.
     `SYNTHESIZED` when auto-generated — this is the one behavior the IR path's own `origin` check
     specifically existed to get right.
   - Recommendation: write a `MetadataSurfaceProbeTest`-style measurement FIRST (mirrors Phase 19's
     own probes) against the new data-class fixture, with a variant that overrides `toString`, before
     committing to either filter shape. If ambiguous or unreliable, fall back to the verbatim
     name-heuristic (safe, IR-precedent, works regardless of whether the fixture's data class
     overrides anything, since "dropping a user override is harmless" per ARCHITECTURE.md Q2).

2. **Does the sealed-hierarchy fixture actually need a JVM-nested (dot-notation) sealed-subclass
   reference, and if so, does `MetadataTypeMapper.classifierRef`'s residual dot-vs-`$` gap
   (20-03-SUMMARY.md/20-04-SUMMARY.md, explicitly carried forward to Phase 21) need fixing?**
   - What we know: the gap only fires when a supertype OR sealed-subclass TYPE REFERENCE names a
     nested class (e.g. `Outer.Inner`) — `MetadataClassExtractor`'s OWN resolution (used for
     class-vs-interface partitioning and `isObject`/`isTopLevel` classification) already normalizes
     via `toAsmInternalName()` and is unaffected; only `MetadataTypeMapper.toKTypeRef`'s downstream
     `KTypeRef` construction (via `classifierRef`, a DIFFERENT, frozen 20-03 file) would still emit a
     spurious "unresolved classifier" diagnostic for such a reference.
   - What's unclear: CONTEXT.md's fixture spec requires "multi-file AND nested... 2 levels deep" for
     the sealed HIERARCHY structure (an intermediate sealed subclass with its own further subclasses)
     — this does not necessarily require Kotlin's OWN "nested class" keyword (a class declared
     INSIDE another class's braces, dot-notation `Outer.Inner`); a multi-file sealed hierarchy can be
     built entirely from TOP-LEVEL classes across 2 files, sidestepping this gap entirely.
   - Recommendation: **design the fixture with top-level sealed subclasses across 2 files** (avoiding
     Kotlin's nested-class keyword for the hierarchy itself) UNLESS a plan explicitly decides to
     exercise-and-fix the `classifierRef` gap as a bonus. This keeps Phase 21's scope tight and
     avoids conflating two independent risks (sealed cross-class classification vs. a pre-existing,
     narrow, already-documented nested-name-resolution gap) in one fixture. If the planner prefers to
     close the gap now (good opportunistic timing — Phase 21 is "the first phase with a fixture that
     could" per 20-04-SUMMARY.md's own framing), it is a small, isolated fix: apply the SAME
     `toAsmInternalName()`-style normalization `MetadataClassExtractor.kt` already uses, inside
     `MetadataTypeMapper.classifierRef` (20-03, `kettle-metadata-frontend/.../MetadataTypeMapper.kt`)
     before its own `ClasspathIndex.resolve` call.

3. **Does `AsmClassFacts.permittedSubclassesOf` add real cross-check value for this phase's fixture,
   or should it stay captured-but-unconsumed?**
   - What we know: CONTEXT.md explicitly frames consuming it as "a welcome bonus... not a reason to
     reopen Phase 20's already-closed requirement" — genuinely optional.
   - What's unclear: whether the pinned kotlinc target (JVM 21 toolchain, confirmed by every module's
     `jvmToolchain(21)`) actually emits a `PermittedSubclasses` attribute for the fixture's sealed
     classes (this attribute is a JVM 17+/`sealed`-class-adjacent bytecode feature Kotlin may or may
     not emit depending on target bytecode version — UNVERIFIED against Kettle's own pinned kotlinc
     target for a `sealed class`, as opposed to a Java `sealed` keyword).
   - Recommendation: treat as optional; do not block the phase on it. If a plan chooses to consume
     it as a cross-check against `KmClass.sealedSubclasses`, first confirm (via a quick `javap -v` or
     ASM dump of the fixture's compiled sealed root) that the attribute is actually present at
     Kettle's pinned kotlinc target before writing consumption logic for it.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`libs.junit.jupiter`), consistent across every Kettle module |
| Config file | each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`) — no central config |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "*<NewTestClass>*"` (single module, single class) |
| Full suite command | `./gradlew build --continue -PscalaTestVersion=3.3.8` then `-PscalaTestVersion=3.8.4` (both legs, strictly sequential — established v1.2 convention, never concurrent) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DJAR-01 | Real `kettle-consumer` assembler produces a loadable derived jar from a plain jar, both legs | integration (rung-3) | `./gradlew :kettle-consumer:test --tests "*ConsumerAssemblerProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ Wave 0 — new module + new test class |
| DJAR-02 | `runtimeBacking.skipped` empty for data class/enum/sealed constructs, real JVM execution | integration (rung-3) | same test class as above, additional assertions | ❌ Wave 0 |
| DJAR-03 | Derived jar byte-identical for byte-identical inputs; original jar byte-unchanged after generation | unit/structural | `./gradlew :kettle-consumer:test --tests "*DeterministicAssemblyTest*"` | ❌ Wave 0 |
| CPARITY-02 | `apply`/`unapply`/`copy` (data class), `values`/`fromOrdinal` (enum) execute via real Scala 3 consumer, both legs | integration (rung-3) | `./gradlew :kettle-testkit:test --tests "*DataEnumSealedProofTest*" -PscalaTestVersion={3.3.8,3.8.4}` | ❌ Wave 0 |
| CPARITY-03 | Exhaustive `match` at every level of a multi-file nested sealed hierarchy; missing-subclass negative control refuses-to-seal | integration (rung-3) + unit (negative control) | same test class + `./gradlew :kettle-metadata-frontend:test --tests "*SealedRefusalTest*"` | ❌ Wave 0 |

### Sampling Rate
- **Per task commit:** the single-class `./gradlew :<module>:test --tests "*<Class>*"` quick-run
  command for whatever test class that task's own acceptance criteria name.
- **Per wave merge:** the full both-legs `./gradlew build --continue -PscalaTestVersion={3.3.8,3.8.4}`
  gate, strictly sequential (never concurrent Gradle daemons — the v1.2 cross-cutting rule every
  phase so far has followed).
- **Phase gate:** full suite green on BOTH legs before `/gsd:verify-work`, plus the checksum/determinism
  assertions (DJAR-03) and the `git status --porcelain` byte-unchanged proof for
  `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` (this phase's own established
  discipline — these three modules must stay byte-unchanged, same as Phase 19/20).

### Wave 0 Gaps
- [ ] `kettle-consumer/` module itself (build.gradle.kts, settings.gradle.kts registration, `src/main`
      package) — does not exist yet.
- [ ] A new `kettle-testkit` fixture source set (parallel to `coreFixture`) for the data
      class/enum/sealed fixtures — does not exist yet.
- [ ] `MetadataSurfaceProbeTest`-style probe for `MemberKind.SYNTHESIZED` (Open Question 1) — must
      run BEFORE committing to the synthesized-member filter's final shape.
- [ ] The negative-control fixture variant (one sealed subclass's `.class` entry deliberately
      missing) — needs its own small jar-assembly helper in the test, not a new production
      mechanism.

*(No pre-existing test infrastructure in this phase's target modules covers ANY of DJAR-01/02/03 or
CPARITY-02/03 yet — all Wave 0 for this phase specifically, though the HARNESS primitives
(`ConsumerJarOracle`, `ScalaOracle`, `DifferentialEquivalenceTest`'s `KModuleNormalizer` pattern) are
all already shipped and reusable unchanged from Phase 19/20.)*

## Sources

### Primary (HIGH confidence — direct source reads, this session)
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt` (full file, 115 lines)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt` (full file)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` (partial, KDoc + filter-relevant sections)
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/ClasspathIndex.kt` (full file)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (lines 1-903 of 1205)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` (full file)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CaseClassRuntimeBacking.kt` (full file)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/EnumRuntimeBacking.kt` (full file)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/TastyAttributionMain.kt` (full file)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines 590-940, sealed/case-class handling)
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` (registry shape, `SEALED_HIERARCHY_NOT_EMITTABLE`)
- `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (lines 505-580, the IR-path filter this phase must mirror or supersede)
- `kotlin-metadata-jvm-2.4.0-sources.jar` → `kotlin/metadata/Modifiers.kt:159-191` (`MemberKind` enum, decompiled sources, read directly)
- `settings.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`, `kettle-testkit/build.gradle.kts` (module registration + fixture source-set patterns)
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md` (full document)
- `.planning/phases/19-consumer-side-feasibility-spike/19-02-SUMMARY.md` (full document)
- `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-04-SUMMARY.md`, `20-06-SUMMARY.md`, `20-07-SUMMARY.md`, `20-GATE-EVIDENCE.md` (full documents)
- `.planning/STATE.md` (lines 1-510, Phase 20 close + prior phase history)
- `.planning/REQUIREMENTS.md` (lines 70-210, DJAR/CPARITY full text + traceability)
- `.planning/research/ARCHITECTURE.md` (full document)
- `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-CONTEXT.md` (full document)
- `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-RESEARCH.md` (line 762, Open Question 1 confirmation)

### Secondary (MEDIUM confidence)
- None — every claim above traces to a primary source in this session's own reads.

### Tertiary (LOW confidence)
- None used.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new external dependency; every library already pinned and in use.
- Architecture (promotion pattern, cross-class sealed refusal composition): HIGH — read the exact
  composing source files directly; the refusal-composes-for-free finding is a direct trace through
  two files' real code, not an inference.
- Pitfalls (synthesized-member filter gap, `hasBodyOverride` default): HIGH — both are explicitly
  self-documented as deferred/incomplete in the existing source's own KDoc comments, not discovered
  by speculation.
- The `MemberKind.SYNTHESIZED` recommendation: MEDIUM — the flag's existence and stated intent are
  HIGH confidence (official Kotlin source read directly), but its exact behavior for user-overridden
  `equals`/`hashCode`/`toString` is UNMEASURED — flagged explicitly as Open Question 1 requiring a
  probe test before the planner commits a plan to it.

**Research date:** 2026-09-05
**Valid until:** ~30 days (stable, pinned dependencies; re-verify only if `kotlin-metadata-jvm`/
kotlinc/Kotlin version bumps in `gradle.properties`/`gradle/libs.versions.toml`, or if Phase 20's
`MetadataClassExtractor`/`MetadataMemberExtractor` are touched by an intervening plan before this
phase starts).

---
*Phase: 21-data-enum-sealed-derived-jar-assembly*
*Researched: 2026-09-05*
