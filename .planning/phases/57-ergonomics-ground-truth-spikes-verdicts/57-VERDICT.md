# Phase 57 — Ergonomics Ground-Truth Spikes — Verdict

**Measured:** 2026-09-28 · **Tools:** sbt 1.10.7, sbt-bloop 2.0.18, Mill 1.0.6, kotlinc 2.0.21 (installed)
and 2.4.0 (repo-pinned), Kotlin stdlib 2.4.0, JDK 21.0.10 (Homebrew), scala-cli 1.16.0 installed / 1.17.1
latest, Scala 3.9.0 (default leg fixtures). **Requirements:** METALS-01, DELIVER-02, SCALACLI-02 (+ the
shared bounds ground-truth spike feeding Phases 59-60).

A NO-GO in any section below is a complete, accepted outcome of this phase (precedent: TSPIKE-02 in
`26-SPIKE-VERDICT.md` §3, SPEED-06 in `46-VERDICT.md`) — nothing here was softened or upgraded past what
was actually measured.

## 1. METALS-01 — Is Kettle's substitution visible on each BSP export path?
## 2. DELIVER-02 — Zinc recompile set after a one-class bump
## 3. SCALACLI-02 — post-resolution extension point
## 4. Bounds erasure ground truth (feeds Phases 59-60)
## 5. What this phase did not build
## 6. Evidence index

---

## 1. METALS-01 — Is Kettle's substitution visible on each BSP export path?

Fixture: a real sbt-1.10.7/sbt-bloop-2.0.18/Mill-1.0.6 scratch consumer, each wired against the real
`kettle-sbt-plugin`/`kettle-mill-plugin`, resolving `com.example:kettle-dataenum-fixture:1.0` (a real
Kotlin data-enum fixture library) plus `org.jetbrains.kotlin:kotlin-stdlib:2.4.0`. Positive control on
every layer: `Compile / fullClasspath`/`compileClasspath`, which is independently confirmed to carry
Kettle's derived (substituted) jar, never the original — `BSP-SBT-CONTROL-COMPILE-CLASSPATH: VISIBLE`,
`BSP-MILL-CONTROL-COMPILE-CLASSPATH: VISIBLE` (`57-01-bsp-export-sbt.txt`, `57-01-bsp-export-mill.txt`).

### 1a. sbt native BSP

Observable used: `show Compile / bspBuildTargetScalacOptionsItem` (`BSP-SBT-NATIVE-OBSERVABLE`,
`57-01-bsp-export-sbt.txt`). Real output, quoted:

```
ScalacOptionsItem(BuildTargetIdentifier(...), Vector(),
  Vector(.../target/scala-3.9.0/classes/,
    .../scala3-library_3-3.9.0.jar,
    .../kettle-cache/f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.9.0.jar,
    .../kotlin-stdlib-2.4.0.jar, .../scala-library-3.9.0.jar, .../annotations-13.0.jar),
  Some(.../target/scala-3.9.0/classes/))
```

The classpath entry is `kettle-cache/f73cae8fe...-0.1.0-SNAPSHOT-3.9.0.jar` — Kettle's own
content-addressed **derived** jar (the same one `Compile / fullClasspath`'s positive control resolved,
per the earlier `Kettle: cache hit [compile] kettle-dataenum-fixture-1.0.jar ->
f73cae8fe...-0.1.0-SNAPSHOT-3.9.0.jar` log line), not the original `kettle-dataenum-fixture-1.0.jar`. The
`inspect tree Compile / bspBuildTargetScalacOptionsItem` evidence shows the task's own dependency chain
running through `Compile / managedClasspath`, i.e. the native BSP export path reads the SAME managed
classpath Kettle's classpath-task override already substitutes — no separate override point exists to
miss.

Classification line, quoted verbatim: `BSP-SBT-NATIVE: VISIBLE`
(`BSP-SBT-NATIVE-TREE-REACHES-MANAGEDCLASSPATH: yes`).

**Verdict (sbt native BSP): GO (already propagates, no code needed)**

### 1b. sbt Bloop (`bloopInstall`)

Observable used: the generated `.bloop/project.json`'s own classpath array, extracted directly from the
file `bloopInstall` writes (`57-01-bsp-export-sbt.txt`, "(c) Bloop JSON file: project.json"):

```
.../scala3-library_3-3.9.0.jar
.../kettle-cache/f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48-0.1.0-SNAPSHOT-3.9.0.jar
.../kotlin-stdlib-2.4.0.jar
.../scala-library-3.9.0.jar
.../annotations-13.0.jar
```

Same derived-jar coordinate as 1a (`f73cae8fe...-0.1.0-SNAPSHOT-3.9.0.jar`), confirmed by the immediately
preceding `Kettle: cache hit [compile]`/`[runtime]` log lines from the same `bloopInstall` invocation.
`Compile / bloopGenerate`'s own `inspect tree` did not expand as far as `managedClasspath` at its default
depth (`BSP-SBT-BLOOP-TREE-REACHES-MANAGEDCLASSPATH: no`) — but the classpath actually written to disk,
not the task tree, is what this observable classifies, and it IS the derived jar.

Classification line, quoted verbatim: `BSP-SBT-BLOOP: VISIBLE`.

**Verdict (sbt Bloop): GO (already propagates, no code needed)**

### 1c. Mill BSP

Observable used: a real `--bsp` JSON-RPC session over stdio (`BspStdioSession`), the standard
`buildTarget/scalacOptions` request (`BSP-MILL-OBSERVABLE: json-rpc buildTarget/scalacOptions`,
`57-01-bsp-export-mill.txt`). Real response, quoted:

```
{"jsonrpc":"2.0","id":3,"result":{"items":[{"target":{"uri":".../probe"},"options":[],
  "classpath":[".../scala3-library_3-3.9.0.jar",
    ".../fixture-repo/com/example/kettle-dataenum-fixture/1.0/kettle-dataenum-fixture-1.0.jar",
    ".../kotlin-stdlib-2.4.0.jar", ".../scala-library-3.9.0.jar", ".../annotations-13.0.jar"],
  "classDirectory":".../out/mill-bsp-out/probe/compile.dest/classes"}]}}
```

The classpath entry is `fixture-repo/com/example/kettle-dataenum-fixture/1.0/kettle-dataenum-fixture-1.0.jar`
— the ORIGINAL, un-substituted jar straight from the fixture repo, not any Kettle-derived jar. `mill
resolve probe._` lists 78 real tasks (`57-01-bsp-export-mill.txt`, "(c) mill resolve probe._"); two are
BSP-named (`probe.bspBuildTargetCompileMerged`, `probe.bspCompiledClassesAndSemanticDbFiles`,
"(c) bsp-named task lines"), but neither is classpath-shaped — the "(c) bsp-shaped classpath task
cross-check" line reads `none-listed`. Mill's own BSP-mode stderr names the mechanism responsible for the
separate namespace (`Mill is running in BSP mode, using a separate output directory 'out/mill-bsp-out'.
... set the 'MILL_NO_SEPARATE_BSP_OUTPUT_DIR' environment variable.`), but that is a runtime env knob, not
a `KettleModule`-overridable task key, and this phase's frozen boundary forbids production-code changes
regardless of whether one existed.

Classification line, quoted verbatim: `BSP-MILL: NOT_VISIBLE` (`BSP-MILL-TASK: none-listed`).

**Verdict (Mill BSP): NO-GO** (NOT_VISIBLE, no tool-supported hook evidenced)

### METALS-01 overall

sbt native BSP: GO (already propagates). sbt Bloop: GO (already propagates). Mill BSP: NO-GO (no evidenced
hook). Two of three delivery layers already surface Kettle's substitution to Metals with zero code
changes; the third (Mill) does not, and no tool-supported override point was found to fix it — a
well-evidenced, accepted NO-GO on that one layer, not a forced implementation.

---

## 2. DELIVER-02 — Zinc recompile set after a one-class bump

Fixture shape: a real 4-source sbt 1.10.7 consumer (`DirectUser` imports the changed class `Greeting`;
`LedgerUser` imports the unchanged-source class `Ledger`; `TransitiveUser` calls `DirectUser.describe` in
the same compilation unit with an unchanged public signature; `Independent` has no dependency at all),
built against a real two-version `kettle.zincbump` Kotlin fixture (`kettle-zincbump-fixture` 1.0 -> 1.1)
published via `LocalMavenRepoFixture`. In 1.1, `Greeting.kt`'s `render()` body changes and `shout()` is
added; `Ledger.kt`'s SOURCE is byte-identical across 1.0/1.1 (confirmed by `cmp`), but its COMPILED
`Ledger.class` bytes differ between the two published jars (V1 sha256 `2e291eaf...`, V2 sha256
`171c4180...`) — an artifact of building through two different Kotlin Gradle Plugin source sets
(`zincBumpFixtureV1`/`V2`), each stamping its own `@Metadata`/module name even for identical source text.
An identical-layout, no-Kettle control leg (plain Java interop, zero Kettle involvement) ran the same
baseline/no-op/bump sequence for comparison.

Both legs' recompile sets, quoted verbatim from `57-03-zinc-recompile-set.txt`:

```
ZINC-KETTLE-NOOP-RECOMPILED: (none)
ZINC-KETTLE-BUMP-RECOMPILED: DirectUser, LedgerUser
ZINC-CONTROL-BUMP-RECOMPILED: DirectUser, LedgerUser
ZINC-KETTLE-EXTRA-VS-CONTROL: (none)
```

The no-op false-positive control (re-`compile` at 1.0, no bump) recompiled nothing on the Kettle leg — the
mtime observable has no false positives. `TransitiveUser`/`Independent` recompiled on NEITHER leg on either
bump or no-op — Zinc's name-hashing correctly scoped invalidation to direct users of the changed binary.
The Zinc debug-log excerpt for the bump, both legs, shows a clean incremental-compile header immediately
recompiling exactly `DirectUser.scala`/`LedgerUser.scala` (2 Scala sources) with an empty SOURCE-level
`initialChanges` (no `.scala` file content changed):

```
[debug] [zinc] IncrementalCompile -----------
[debug] IncrementalCompile.incrementalCompile
[debug] previous = Stamps for: 8 products, 4 sources, 2 libraries
[debug] > initialChanges = InitialChanges(Changes(added = Set(), removed = Set(), changed = Set(),
  unmodified = ...),Set(),Set(),API Changes: Set())
[debug] No changes
[info] compiling 2 Scala sources to .../target/scala-3.9.0/classes ...
```

(`last Compile / compileIncremental`'s debug replay did not surface a separate per-class
"Modified binary dependencies" line in this exact sbt 1.10.7/Zinc combination — a disclosed limitation of
the SECONDARY, log-based observable only; the PRIMARY, required `.tasty`/`.class` mtime-diff observable
above is unaffected and fully conclusive.)

Derived-jar comparison (Kettle leg only, `57-03-zinc-recompile-set.txt`):

```
before: 8bf5c62ca3...-0.1.0-SNAPSHOT-3.9.0.jar
after:  1f61e806cc...-0.1.0-SNAPSHOT-3.9.0.jar
Ledger.tasty sha256 before:   bfa4944bb177c9de680cf2de7d1c9e85e519af03d621148b5a6f94a5ba2fe71f
Ledger.tasty sha256 after:    bfa4944bb177c9de680cf2de7d1c9e85e519af03d621148b5a6f94a5ba2fe71f
Greeting.tasty sha256 before: eac6762b1b01b061ebf8896cfb22708fffef4923c935e04a9fe4a1d5fd0fa104
Greeting.tasty sha256 after:  1dbba3046fe64bf458d35feb45d261427086c96b475cc30fa76ac10575eae38c
```

```
ZINC-KETTLE-DERIVED-JAR-PATH-CHANGED: yes
ZINC-KETTLE-DERIVED-LEDGER-TASTY-IDENTICAL: yes
```

The Kettle-derived jar's own path/filename changes on every bump (content-addressed cache naming, by
design) — but the unchanged class's (`Ledger`) derived `.tasty` bytes stayed byte-identical across the
bump. `LedgerUser`'s real recompilation traces to Zinc's own binary-dependency handling of the genuinely
different `Ledger.class` bytes the bumped fixture jar carries (the source-identical/class-different finding
above), not to a spurious Kettle re-derivation — and since the no-Kettle control leg needed the identical
recompile set for the identical reason, none of `LedgerUser`'s recompilation is Kettle-attributable.

## Verdict: GO

The Kettle leg's recompile set is byte-identical to the no-Kettle control leg's, with zero
Kettle-attributable extra recompilation, at Zinc's own per-file incremental-compilation granularity (not
`DerivedJarCache`'s already-proven transform-cache granularity — a different, coarser layer this
measurement deliberately did not substitute for).

---

## 3. SCALACLI-02 — post-resolution extension point

Definition used (verbatim, `57-02-scalacli-release-check.txt`): a "post-resolution extension point" is a
supported scala-cli mechanism that lets third-party code observe and REPLACE already-resolved dependency
jars on the compile/run classpath after coursier resolution and before compilation, without the user
listing replacement jars by hand. NOT counted: `--extra-jars`/`//> using jar` (manual, pre-existing), scalac
compiler plugins (`--compiler-plugin`/`//> using plugin`; run after the classpath is fixed, the same closed
door as the consumer-side compiler plugin in `REQUIREMENTS.md`'s Out-of-Scope table), `export --sbt|--mill`
(already used by Phase 29's redirect), custom repositories (TSPIKE-02's own measured NO-GO).

Check date: 2026-09-28T10:51:59Z (matches this closing plan's own execution date — no re-check needed).
Installed `scala-cli version`: 1.16.0 (outdated). Latest release checked: v1.17.1, published
2026-09-17T10:19:08Z. Sources checked: local `scala-cli version`/`--help-full`; the GitHub releases API
(every release v1.12.2..v1.17.1 scanned by keyword, two false-positive matches, neither concerning
scala-cli's own resolver); the `cli-options` and `directives` reference docs (every option/directive
matching the keyword set examined individually and rejected against the definition) — all four sources
reachable, none unreachable.

The one new candidate since Phase 29's own TSPIKE-era check: `--sloth`/`--sloth-agent` (a JDK-26 lazy-val
bytecode patcher). Examined and rejected — quoted verbatim: "a single, fixed, scala-cli-internal bytecode
PATCH for one specific known JDK-26 lazy-val-bytecode incompatibility, applied automatically by scala-cli
itself — not a supported mechanism through which third-party code can observe and substitute ARBITRARY
resolved jars for its own purposes. There is no API surface for a third party to register its own
classpath-rewrite logic."

```
SCALACLI-POST-RESOLUTION-EXTENSION-POINT: none-found
SCALACLI-VERDICT: NO-GO (stays out of scope)
```

## Verdict: NO-GO (stays out of scope, checked 2026-09-28)

---

## 4. Bounds erasure ground truth (feeds Phases 59-60)

Real kotlinc-compiled, `javap`-dumped erasure for a purpose-built, ten-declaration two-interface-bound
fixture (`Bounds.kt`), accepted with zero diagnostics at both kotlinc 2.0.21 (installed) and kotlinc 2.4.0
(repo-pinned) — `BOUNDS-CROSS-VERSION-AGREEMENT: yes`, every descriptor and Signature value identical
across both versions.

| Shape | kotlinc descriptor | dotc reference |
|---|---|---|
| Method, bounds `<T : A, T : B>` (A-then-B, `MethodAB`) | `(LA;)LA;` | `(LA;)LA;` (`ScalaRefAB`) |
| Method, bounds `<T : B, T : A>` (B-then-A, `MethodBA`) | `(LB;)LB;` | `(LA;)LA;` (`ScalaRefBA` — **diverges**) |
| Class ctor/field/getter/echo, bounds A-then-B (`ClassAB`) | ctor `(LA;)V`, field `LA;`, get `()LA;`, echo `(LA;)LA;` | ctor `(LA;)V` (`ScalaRefClassAB`) |
| Class ctor/field/getter/echo, bounds B-then-A (`ClassBA`) | ctor `(LB;)V`, field `LB;`, get `()LB;`, echo `(LB;)LB;` | not separately probed |
| Method, mixed bounds, interface declared first (`MethodMixedInterfaceFirst`, `<T : A, T : Base>`, Base = class) | `(LBase;)LBase;` | not separately probed |
| Method, mixed bounds, class declared first (`MethodMixedClassFirst`, `<T : Base, T : A>`) | `(LBase;)LBase;` | not separately probed |
| Method, F-bound + interface (`MethodFBoundPlusInterface`, `<T : Comparable<T>, T : A>`) | `(Ljava/lang/Comparable;)Ljava/lang/Comparable;` | not separately probed |
| Control, unbounded | `(Ljava/lang/Object;)Ljava/lang/Object;` | not separately probed |
| Control, single bound | `(LA;)LA;` | not separately probed |

Measured rule, quoted verbatim (`BOUNDS-ERASURE-RULE`, `57-02-kotlinc-javap-bounds-erasure.txt`):

> kotlinc's real classfile Signature attribute always structurally reorders a type parameter's bound list to
> put any CLASS bound first, followed by interface bounds in their ORIGINAL source declaration order; the
> single erased (non-generic) descriptor always equals the erasure of whichever bound sits in that reordered
> FIRST slot — the class bound's own raw erasure when present, else the FIRST-DECLARED interface bound's raw
> erasure when all bounds are interfaces. Declaration order is decisive among interface-only bounds but
> irrelevant once a class bound is present.

Match against Kettle's current design (`BOUNDS-MATCHES-KETTLE-FIRST-BOUND-DESIGN: partial`): Kettle's
mapper (`KotlinToScala3Mapper.kt`, read-only reference this session, byte-unchanged) derives
`typeParamBounds` from the literal FIRST-DECLARED source bound
(`def.typeParams.associate { it.name to it.upperBound }`), with no class-bound-precedence check. This
matches kotlinc exactly for `MethodAB`/`MethodBA` (pure-interface, first-declared wins both ways) and for
`MethodMixedClassFirst` (class bound happens to be first-declared there too) — but would DIVERGE for
`MethodMixedInterfaceFirst`'s shape (an interface bound declared before a class bound): Kettle's
literal-first-declared design would pick the interface's erasure while kotlinc's real bytecode picks the
class's. This risk is not triggered by any current code path (existing mapper guards already refuse the
shapes most likely to combine with it), but Phase 59/60 MUST check bound KIND (class vs. interface), not
just declaration position, before trusting `upperBound` alone for any mixed-bound shape.

dotc reference, quoted verbatim (`DOTC-DIVERGES-FROM-KOTLINC: yes`):

> `ScalaRefBA` (source order `T <: B & A`, mirroring kotlinc's real `MethodBA`) erases via dotc's
> `erasedGlb` to `(LA;)LA;`, while kotlinc's real `MethodBA` bytecode erases to `(LB;)LB;` for the identical
> bound order — dotc's erasure is order-independent (lexicographic: A before B), kotlinc's is
> order-dependent (first-declared bound wins). Confirms PITFALLS.md Pitfall 5 with real compiled bytecode on
> both sides.

Zero BOUNDS-shaped mapper/emitter code was written to produce this — `JvmErasure.kt`, `JvmDescriptors.kt`,
`KotlinToScala3Mapper.kt` and `Scala3TreePickler.kt` were read-only references, confirmed byte-unchanged
(`git diff --stat HEAD -- kettle-mapper kettle-tasty-emitter kettle-compiler-plugin` prints nothing, per
`57-02-SUMMARY.md`'s own self-check).

## Verdict: RECORDED

### What Phases 59-60 must match

A method- or class-level forwarder for a multi-bound type parameter must target: (a) when a CLASS bound is
present anywhere in the bound list, the class bound's own raw erased descriptor, regardless of its
declaration position; (b) when all bounds are interfaces, the FIRST-DECLARED interface bound's raw erased
descriptor, in original Kotlin source order — never dotc's own `erasedGlb` (lexicographic-first-by-name),
which measurably diverges from kotlinc for the `MethodBA`/`ScalaRefBA` shape above. Concretely: the fix must
inspect each bound's KIND (class vs. interface) before falling back to declaration order, since Kettle's
current `it.upperBound`-literal-first design only coincidentally matches kotlinc for the shapes exercised in
this milestone's fixtures so far.

---

## 5. What this phase did not build

- **No BSP-layer fix**, even where METALS-01 measured GO — GO here means "already propagates, no code
  needed" for both sbt layers; the one NO-GO layer (Mill) has no evidenced hook to build against. Any future
  Mill BSP work would need its own spike into `MILL_NO_SEPARATE_BSP_OUTPUT_DIR` or an upstream Mill
  BSP-classpath override point, neither measured here.
- **No Zinc/sbt-plugin change** — DELIVER-02's GO verdict means the existing mechanism already behaves
  correctly; no follow-up work is implied.
- **No scala-cli integration** — SCALACLI-02's NO-GO means the item stays out of scope; if a future scala-cli
  release adds a genuine post-resolution extension point, that would need its own re-check and, if found, an
  explicit escalation to the user per this phase's own frozen boundary (none was found here).
- **No mapper/emitter/pickler code** for the bounds erasure ground truth — section 4's table and rule are
  measurement only, consumed by Phase 59 (`BOUNDS-01`, method-level) and Phase 60 (`BOUNDS-02`, class-level
  F-bound pickler fix), neither of which is implemented in this phase.

---

## 6. Evidence index

| Claim | Section | Test class / script | Evidence file | Plan SUMMARY |
|---|---|---|---|---|
| sbt native BSP `bspBuildTargetScalacOptionsItem` resolves the Kettle-derived jar | 1a | `SbtBspExportProbeTest` | `evidence/57-01-bsp-export-sbt.txt` | `57-01-SUMMARY.md` |
| sbt Bloop `.bloop/project.json` classpath resolves the Kettle-derived jar | 1b | `SbtBspExportProbeTest` | `evidence/57-01-bsp-export-sbt.txt` | `57-01-SUMMARY.md` |
| Mill real `--bsp` JSON-RPC `buildTarget/scalacOptions` resolves the ORIGINAL, un-substituted jar | 1c | `MillBspExportProbeTest` | `evidence/57-01-bsp-export-mill.txt` | `57-01-SUMMARY.md` |
| Zinc Kettle leg: recompile set after a one-class bump, `.tasty`/`.class` mtime diff + debug replay | 2 | `SbtZincRecompileSetProbeTest` | `evidence/57-03-zinc-recompile-set.txt` | `57-03-SUMMARY.md` |
| Zinc no-Kettle control leg: identical recompile set, identical layout | 2 | `SbtZincRecompileSetProbeTest` | `evidence/57-03-zinc-recompile-set.txt` | `57-03-SUMMARY.md` |
| Two-interface-bound + mixed + F-bound kotlinc/javap transcript, both kotlinc versions | 4 | (kotlinc + javap script) | `evidence/57-02-kotlinc-javap-bounds-erasure.txt` | `57-02-SUMMARY.md` |
| dotc reference erasure for the same bound shapes, showing the order-dependence divergence | 4 | (scala-cli/dotc compile script) | `evidence/57-02-kotlinc-javap-bounds-erasure.txt` | `57-02-SUMMARY.md` |
| scala-cli dated release/docs check for a post-resolution extension point | 3 | (release/docs check script) | `evidence/57-02-scalacli-release-check.txt` | `57-02-SUMMARY.md` |

---
*Phase: 57-ergonomics-ground-truth-spikes-verdicts*
*Verdict recorded: 2026-09-28*
