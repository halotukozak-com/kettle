# Phase 112: Kotlin 2.3.x Line - Research

> Superseded-in-part note (2026-11-04, plan-phase, by reading the source): (1) `KettleEmittedClasspath.fromFiles`
> does NOT already take `extraArgs` (only `from` does), and `KettleCompilation.compileFiles` has about twelve non-Arrow
> callers, so the flag goes through a new `extraArgs` parameter at the three vendored-Arrow call sites, not inside
> `compileFiles`. (2) `src/compatKt24/kotlin` is also added to the default `main` source set, not only to line 24's
> call, so the split must update both. The plans, not this file, are the source executors follow.

**Researched:** 2026-11-04
**Domain:** Gradle multi-version Kotlin-compiler-plugin test matrix (kctfork-driven), applying an
already-made opt-in-flag decision to a new line, plus one genuinely new compat-seam cliff this research
found by direct jar inspection (not predicted by any prior phase)
**Confidence:** HIGH for the pairing (`2.3.21` + kctfork `0.12.1`, verified live against Maven Central and
real POM fetch), HIGH for the compat-seam findings (verified by direct `javap`/jar-entry inspection of the
real `2.3.0`/`2.3.21`/`2.1.21`/`2.4.21` compiler jars, not extrapolated), HIGH for the context-parameters
flag-carry-forward decision (explicitly handed off by Phase 111, re-verified here), MEDIUM for the
`-Xallow-holdsin-contract` recommendation (strong circumstantial jar evidence, not yet confirmed by a
kotlinlang official-docs fetch or a real compile smoke test), MEDIUM for the exact final `kt23.txt`
exclusion count (a prediction until the real `testKt23 --rerun` is measured).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| KTMATRIX-04 | Kettle tests Kotlin 2.3.x as a new representative line (final patch `2.3.21`, kctfork `0.12.1`), applying KTMATRIX-03's opt-in-flag decision consistently rather than re-litigating it | Pairing re-verified live (`2.3.21` confirmed the real final 2.3.x patch via Maven Central `maven-metadata.xml`; kctfork `0.12.1`'s own POM confirmed to bundle `kotlin-compiler-embeddable:2.3.0`/`kotlin-stdlib:2.3.0`, a 3-patch override — the largest in this matrix, same `resolutionStrategy` mechanism already proven). The context-parameters decision is confirmed to carry forward unchanged (Preview at 2.3.x too, same flag, same mechanism — `contextParametersNeedFlag = true` on this line's call site). **New, load-bearing finding this research adds beyond the hand-off:** the compat-seam shape does NOT match 2.1.x/2.2.x's — `CompilerPluginRegistrar.getPluginId()` becomes an abstract member starting exactly at Kotlin `2.3.0` (confirmed absent at `2.2.21`, present at both `2.3.0` and `2.3.21`), which breaks `mainKt23`'s naive reuse of `compatPre22`'s `RegistrarCompat.kt` and requires a compat-seam directory split (Architecture Patterns, below) — this is exactly the "largest override gap, don't assume it matches 2.2.21" risk the roadmap flagged, now measured and confirmed real. |
</phase_requirements>

## Summary

This phase is NOT the purely mechanical confirmation Phase 111's own research predicted ("95% mechanical
repetition... applies KTMATRIX-03's decision for consistency"). Two things are confirmed mechanical and
carry forward exactly as handed off: the pairing (`2.3.21` is the real final 2.3.x patch; kctfork `0.12.1`
bundles `2.3.0`, a 3-patch override — the largest in this matrix, but the same `resolutionStrategy`
override mechanism already proven for a 2-patch gap on `1.9.23→1.9.25` and a 1-patch gap on `2.2.20→2.2.21`
needs zero new machinery) and the context-parameters decision (Preview at `2.3.x` too, confirmed by Phase
111's own research against kotlinlang's official docs and re-confirmed here by direct jar inspection that
the `-Xallow-holdsin-contract`-style flag family still exists at this line; `contextParametersNeedFlag =
true` on `line = "23"`'s call site, no new decision to make).

**The one thing that is NOT mechanical, and is this research's main finding:** direct `javap` inspection of
the real `kotlin-compiler-2.3.0.jar` and `kotlin-compiler-2.3.21.jar` (both, to confirm the finding holds
at the actual pinned patch, not just kctfork's bundled `.0`) shows `CompilerPluginRegistrar.getPluginId()`
is **absent** at `2.2.21` (confirmed again directly, matching Phase 111's finding) but **abstract and
present** starting at `2.3.0` — a compat-seam cliff that sits exactly at the 2.2→2.3 boundary this
milestone is now crossing for the first time. `mainKt23` needs the **override** form of
`KettleCompilerPluginRegistrarBase.pluginId`, which today exists only inside `compatKt24/kotlin/dev/kettle/
plugin/RegistrarCompat.kt` — a directory that also bundles two OTHER files (`MessageCollectorCompat.kt`,
gated `@MessageCollectorAccess` form; `ir/IrCompat.kt`, the new unified `IrFunction.parameters` shape) that
are confirmed STILL WRONG for 2.3.x: `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` is still present and
ungated at `2.3.21` (same as `2.0.x-2.2.x`, not `2.4.x`'s gated form), and `IrFunction` still carries the
same "dual API transitional window" Phase 110/111 found at `2.1.21`/`2.2.21` (both old accessors and
`getParameters()` exist) — so `mainKt23` should keep the OLD accessor `IrCompat.kt` shape, per this
project's own standing rule ("don't adopt new IR APIs on a line-add phase," `kettle-kotlin-compiler-line-
onboarding` step 4). **No existing compat-seam directory, alone or combined, expresses 2.3.x's actual
mix** (override-registrar + ungated-message-collector + old-accessor-IR) — reusing `compatPre22` wholesale
would fail to compile (the final concrete registrar subclass would still have an unimplemented abstract
member), and reusing `compatKt24` wholesale would pull in the wrong message-collector and IR shapes. This
is precisely the compat-seam-directory gap `ARCHITECTURE.md`'s milestone-level research and Phase 111's own
`111-GATE-EVIDENCE.md` Scope Decision both flagged as "deferred until the 2.3.x line shows which lines
actually share a seam" — now concretely resolved below (Architecture Pattern 1).

**A second, smaller finding, not yet a decision but flagged prominently per the deferred hand-off:** the
vendored Arrow fixture's `holdsIn`-contract gate (`kotlin/contracts/ContractBuilder.holdsIn' is not part of
the contracts DSL`, disclosed-not-fixed on `kt22.txt` as 33 `OTHER` entries) is **very likely to recur
identically on `kt23`**, confirmed by direct jar inspection: the `-Xallow-holdsin-contract`-backing field
(`CommonCompilerArguments.allowHoldsinContract`) is present at `2.2.21`/`2.3.21`/`2.4.21` but **absent at
`2.1.21`**, and — strong circumstantial evidence — `testKt24`'s already-green, zero-Arrow-exclusion result
(measured in Phase 109, unchanged since) proves the flag is NOT load-bearing at `2.4.21` even though
`compileFiles` never passes it there either. This is the exact same Preview(2.2–2.3)/Stable(2.4+) shape
`-Xcontext-parameters` has. Unlike the context-parameters decision, this is a genuinely open decision THIS
phase must make (not inherited) — see Open Questions and Pattern 2.

## Architecture Patterns

### Pattern 1 (THE load-bearing finding): the compat-seam directory split the 2.3.x line forces

**What the real jars show (all confirmed by direct `javap`/`unzip -l`, not extrapolation):**

| Compat concern | File | 2.1.21 | 2.2.21 | 2.3.0 | 2.3.21 | 2.4.21 |
|---|---|---|---|---|---|---|
| Registrar `pluginId` shape | `RegistrarCompat.kt` | non-override (absent) | non-override (absent) | **override (abstract, present)** | **override (abstract, present)** | override (abstract, present) |
| Message collector | `MessageCollectorCompat.kt` | ungated `CommonConfigurationKeys.MESSAGE_COLLECTOR_KEY` | ungated | ungated (confirmed) | ungated (confirmed) | gated `@MessageCollectorAccess` / `CompilerConfiguration.messageCollector` |
| `IrFunction` parameter shape | `ir/IrCompat.kt` | dual window (old accessors + `getParameters()`) | dual window | dual window (not independently re-checked at `.0`) | dual window (confirmed) | kt24 has already migrated to the new unified `parameters`/`IrParameterKind` shape (a deliberate adoption on that one line, not forced by the API itself) |
| `CompilerConfiguration.Internals` marker | n/a (opt-in only) | absent | absent | n/a | absent (confirmed) | present |
| `DeprecatedForRemovalCompilerApi` marker | n/a (opt-in only) | present (deprecation warning only) | present, escalated to opt-in-required error | n/a | present (confirmed) | present |

The registrar cliff is the one that actually MOVES at 2.3.x. Today's three compat-seam directories each
bundle this concern together with the OTHER two concerns, and no existing directory, alone or in any
combination permitted by `compatSeamDirs: List<String>` (whole directories only, no per-file mixing), can
express "override registrar + ungated message collector + old-accessor IR" without either a compile error
(reusing `compatPre22` wholesale: the non-override `pluginId` leaves the final concrete registrar subclass
with an unimplemented abstract member) or a wrong, likely-broken-at-runtime result (reusing `compatKt24`
wholesale: the gated message-collector form and the new IR shape, neither of which this line's real jar
supports).

**Recommended split** (pure file reorganization — same compiled content, no behavior change for the four
existing lines, confirmed by every claim above being a property of the REAL JAR, not of which directory a
file happens to live in):

1. Extract `RegistrarCompat.kt`'s **override** form out of `compatKt24` into a new, small, shared directory
   — e.g. `src/compatPluginIdOverride/kotlin/dev/kettle/plugin/RegistrarCompat.kt` — used by BOTH `line =
   "23"` and `line = "24"`. This also pays down a literal duplicate-in-waiting (a naive `compatKt23`-only
   copy of this file would otherwise duplicate `compatKt24`'s identical content, which this repo's own
   standing preference is to avoid — see `feedback_kettle_code_duplication`).
2. Leave `compatPre22`'s `RegistrarCompat.kt` (non-override form) in place, still used by lines
   `19`/`20`/`21`/`22` — its own header comment's range (`1.9.x-2.2.x`) is already correct and needs no
   change.
3. Leave `compatPre22`'s `ir/IrCompat.kt` (old-accessor form) in place, but it is now used by FIVE lines
   (`19`/`20`/`21`/`22`/`23`), not four — update its header comment's range from `1.9.x-2.2.x` to
   `1.9.x-2.3.x` (a real, measured range extension, not a guess).
4. `mainKt23`'s `compatSeamDirs = listOf("compatPre22", "compatKt20", "compatPluginIdOverride")` — the
   first two unchanged from `line = "22"`'s own set (still correct for message collector and IR shape), the
   third new, shared with `line = "24"`.
5. Update `compatKt24`'s own call site to `compatSeamDirs = listOf("compatKt20"???)` — **no**, `compatKt24`
   keeps its own `MessageCollectorCompat.kt` (the GATED form, different content from `compatKt20`'s) and
   `ir/IrCompat.kt` (the NEW unified form) — only `RegistrarCompat.kt` moves out. So `compatKt24` becomes
   `compatSeamDirs = listOf("compatKt24", "compatPluginIdOverride")` (it keeps its own directory for the
   two files that still differ, and gains the new shared one for the one file that is now identical to
   `line = "23"`'s).
6. Also update `compatKt24/kotlin/dev/kettle/plugin/RegistrarCompat.kt`'s own stale `// 2.2+:` comment (it
   should say `2.3+`, matching the newly-measured real cliff) — a small, disclosed prose correction, not a
   behavior change, while moving the file.

**Why this is the recommended shape over the cheaper alternative** (a standalone `compatKt23` directory
containing BOTH a copy of the override `RegistrarCompat.kt` AND a copy of `compatPre22`'s old-accessor
`IrCompat.kt`, changing nothing about `compatKt24`): the standalone-copy approach needs zero edits to
lines 19–22/24's existing call sites, which is lower-risk for a single phase, but permanently duplicates
`RegistrarCompat.kt`'s content between `compatKt23` and `compatKt24` — exactly the kind of drift risk
`PITFALLS.md`'s Pitfall 3 (hand-duplicated Gradle wiring) already warned about at the Gradle-block level and
this repo's own code-duplication preference flags at the file level. The split recommended above costs one
extra, low-risk, same-tree edit to `line = "24"`'s existing call site (verified via `--rerun` diff per the
onboarding skill's step 6 "refactor first, add second" discipline) in exchange for zero duplicated compat
files going forward. **Either shape works** — this is a real, disclosed implementation choice for the plan
to make explicitly, not an unresolved open question; this research recommends the split for the
duplication reason above, but the standalone-copy alternative is a legitimate lower-risk fallback if the
plan's own Wave 0 budget is tight.

**A third-smaller alternative not recommended:** do NOT try to retrofit `compatPre22`'s `RegistrarCompat.kt`
with an `override` modifier unconditionally — on `19`/`20`/`21`/`22`, the real jar has NO such abstract
member to override, so an `override` keyword there would fail to compile on those four lines (the inverse
of 2.3.x's problem). The two forms are genuinely incompatible with a single shared file; a split or a
parallel per-line file is required either way.

### Pattern 2: `-Xallow-holdsin-contract` — a second, genuinely open decision this phase must make (not inherited)

`deferred-items.md` from Phase 111 explicitly hands this to Phase 112: "That phase must make its own
explicit decision on this second flag — it is not covered by this phase's `-Xcontext-parameters` decision."
This research narrows the decision considerably:

- The gate is real and reproducible: the vendored `arrow/arrow/core/Either.kt`'s `holdsIn` contract
  construct fails to compile under `2.2.21`/`2.3.21` without the flag (confirmed on `kt22`; `2.3.21`'s own
  `CommonCompilerArguments.allowHoldsinContract` field is present, same as `2.2.21`'s, strongly suggesting
  the identical gate — not yet independently re-verified by a real `2.3.21` smoke compile, which should be
  this phase's own Wave-0 item, mirroring the "does `kotlinc` error/warn/silently accept" smoke check Phase
  111 ran for `-Xcontext-parameters`).
- Unlike the six-helper, string-literal-based context-parameters mechanism, the Arrow fixture is **real
  `.kt` files compiled from disk** (`src/test/resources/arrow/...`) through exactly TWO call sites, both
  already using the `KettleCompilation`/`KettleEmittedClasspath` family:
  1. `ArrowEmittedClasspath.kt`'s lazy `output` val, which calls `KettleEmittedClasspath.fromFiles(tmpRoot,
     ArrowSourceFixture.sources())` — the SINGLE shared call site five of the seven ledgered test classes
     route through (`ArrowEitherAcceptanceTest`, `ArrowExtensionFunctionAcceptanceTest`,
     `ArrowIorAcceptanceTest`, `ArrowOptionAcceptanceTest`, `ArrowModuleCompileSmokeTest`, plus
     `support.ArrowEmittedClasspathSmokeTest`).
  2. `ArrowSourceFixtureTest.kt`'s own two direct `KettleCompilation.compileFiles(...)` calls (its third
     method, `the vendored arrow subset is non-empty and pinned`, does no compilation at all and is
     unaffected).
  **This is a SMALLER threading surface than context-parameters' six helpers** — two call sites, not six.
- Neither `KettleEmittedClasspath.fromFiles` nor `KettleCompilation.compileFiles` currently accepts an
  `extraArgs` parameter (confirmed by reading both signatures directly) — `compileFiles` already builds its
  own internal `extraArgs` list unconditionally for three OTHER experimental flags
  (`-Xreturn-value-checker=check`, conditionally `-Xmulti-platform`/`-Xcommon-sources=...`); a fourth,
  conditionally-added entry to that SAME `buildList` is the natural, minimal-diff extension point — no new
  parameter needs to be threaded through `compileFiles`'s own signature at all, only a conditional `add(...)`
  inside its existing body, gated by the same kind of per-line system-property reader
  (`contextParametersFlagArgs()`'s sibling, e.g. `holdsInContractFlagArgs()`) Phase 111 already built and
  proved the pattern for. `fromFiles`/`from` on `KettleEmittedClasspath` DO already have a pass-through
  `extraArgs` parameter (confirmed), so only `ArrowEmittedClasspath.kt`'s own one call site needs a one-line
  edit to pass it, plus `ArrowSourceFixtureTest.kt`'s two direct `compileFiles` calls need nothing (they'd
  pick it up automatically if the flag is wired as unconditional-per-line inside `compileFiles` itself,
  avoiding a signature change there) — or, more consistently with Pattern 2's existing `extraArgs: List<String>`
  shape on `compile`, add the same parameter to `compileFiles`'s signature instead. Either shape is a small,
  bounded change; the plan should pick ONE for consistency with how `-Xcontext-parameters` was threaded.

**This research's recommendation:** thread `-Xallow-holdsin-contract` on `line = "23"` (same rationale
Phase 111 gave for `-Xcontext-parameters`: the module already builds under multiple preview flags, and not
threading it means ~33 testcases stay excluded for a flag this build already proves comfortable using
elsewhere). **Open sub-question for the plan, not resolved here:** whether to ALSO retroactively thread it
on the already-closed `kt22.txt`'s 33 `OTHER` entries, for consistency between the two lines treating the
IDENTICAL construct — KTMATRIX-04's own wording ("zero unexplained inconsistency between the two lines'
treatment of that construct category") was written about the context-parameters decision specifically, but
the same spirit plausibly extends to this second, newly-surfaced construct family. Flagged as Open Question
2, not pre-decided, since retrofitting a previously-closed, Validated phase's ledger is a bigger, more
disclosure-worthy move than a routine new-line addition.

### Pattern 3: Reuse `registerKotlinLineTestTask` unchanged — sixth call site, not a function change

Exactly Phase 111's own Pattern 1, one line later. `registerKotlinLineTestTask`'s signature needs zero new
parameters for this phase (the `contextParametersNeedFlag: Boolean = false` parameter it already has is all
`line = "23"` needs for that decision; if Pattern 2's recommendation is adopted, `-Xallow-holdsin-contract`
threads through `compileFiles`'s own internal gate, NOT through a new `registerKotlinLineTestTask` parameter
— unless the plan judges a parallel `holdsInContractNeedFlag` Boolean mirroring `contextParametersNeedFlag`
is clearer; either shape is legitimate, the plan should pick one and document why, mirroring Pattern 2 of
`111-RESEARCH.md`'s own reasoning for why a system property beats a compile-time constant here: the SAME
compiled `.kt` file runs across six-to-seven line compilations, so only a runtime signal differentiates
behavior per invocation).

```kotlin
// 2.3.x: registrar needs the override form (NEW cliff vs 2.2.x, confirmed via javap against the real
// 2.3.0/2.3.21 jars), but keeps 2.1.x/2.2.x's ungated message collector and pre-unification IR accessor
// shape (both independently re-confirmed against the real 2.3.21 jar, not assumed from the version number).
registerKotlinLineTestTask(
    line = "23",
    compatSeamDirs = listOf("compatPre22", "compatKt20", "compatPluginIdOverride"),
    mainOptIns = listOf(unsafeDuringIrConstructionOptIn, deprecatedForRemovalCompilerApiOptIn),
    testOptIns = listOf(unsafeDuringIrConstructionOptIn),
    // embeddableCompilerOnlyAtTestRuntime: verify per onboarding-skill step 7 on the FIRST real
    // testKt23 --rerun — the kctfork 0.12.1 jar still ships the same MainComponentRegistrar bridge class
    // the kt21 collision bug was rooted in (confirmed present via unzip -l), so the collision CAN recur,
    // but is not predictable from the version number alone; do not pre-set true without observing it.
    contextParametersNeedFlag = true,
)
// line = "24"'s own call site changes shape too (Pattern 1, step 5):
registerKotlinLineTestTask(
    line = "24",
    compatSeamDirs = listOf("compatKt24", "compatPluginIdOverride"),
    mainOptIns = listOf(unsafeDuringIrConstructionOptIn),
    testOptIns = listOf(unsafeDuringIrConstructionOptIn, compilerConfigurationInternalsOptIn),
)
```

`mainOptIns` for `line = "23"` includes `deprecatedForRemovalCompilerApiOptIn` by analogy with `line =
"22"` (the marker is confirmed present in the real `2.3.21` jar, same as `2.2.21`) — not independently
re-verified by compiling `compatPre22`'s `IrCompat.kt` against the real `2.3.21` jar in this research
(javap only confirms the ANNOTATION class exists, not that the specific members it was applied to in the
`2.3.21` source are the same ones already escalated at `2.2.21` — a one-line Wave-0 compile-and-observe
check is cheap insurance here, same spirit as every other claim in this document that rests on a jar
listing rather than a real compile).

## Don't Hand-Roll

| Problem | Don't build | Use instead | Why |
|---------|-------------|--------------|-----|
| Signaling "this line needs `-Xallow-holdsin-contract`" to the Arrow fixture helpers | A new Gradle-only mechanism, or hardcoding the flag unconditionally into `compileFiles` for every line | The same per-line system-property gate pattern (`contextParametersFlagArgs()`'s sibling) Phase 111 already built and proved | Proven mechanism, already configuration-cache-safe, already generalizes to a second flag with the same shape |
| Predicting `mainKt23`'s compat-seam shape from "it's close to 2.2.21" | Assuming `line = "22"`'s exact `compatSeamDirs`/`mainOptIns` carry forward unchanged | This research's direct jar inspection (Pattern 1) — the registrar cliff is real and specific to the 2.2→2.3 boundary | This is the exact trap the roadmap named for this phase ("don't assume it matches 2.2.21 just because they're adjacent minors") — now measured, not assumed, and the assumption WOULD have been wrong |
| Threading `-Xallow-holdsin-contract` via a brand-new Gradle-level `freeCompilerArgs` on `testKt23`'s own compile task | A per-source-set Gradle compiler-options change | `compileFiles`'s/`KettleEmittedClasspath`'s existing runtime `extraArgs` plumbing | The vendored Arrow source is compiled by kctfork AT TEST RUNTIME from real files on disk, not by Gradle's own compilation of `src/test/kotlin` — identical reasoning to Phase 111's own Don't-Hand-Roll entry for `-Xcontext-parameters` |

**Key insight:** the only genuinely new mechanism this phase might introduce is a second per-line flag gate
(mirroring the first); the compat-seam directory split is not a new mechanism either — it reuses the exact
same `compatSeamDirs: List<String>` wiring that already exists, just with a different, newly-measured
combination of existing/relocated files.

## Common Pitfalls

### Pitfall 1: Assuming the 2.3.x compat seam is identical to 2.2.x's — the central risk this research disproves

**What goes wrong:** Phase 111's own research explicitly predicted "2.3.x is mostly a confirmation phase"
and the milestone-level `SUMMARY.md` called Phase 112 low-novel-research-need. Taking that at face value
and wiring `line = "23"` with `compatSeamDirs = listOf("compatPre22", "compatKt20")` (identical to `line =
"22"`) would produce a compile error on `mainKt23`: the real `2.3.21` jar requires `pluginId` to be an
`override`, and `compatPre22`'s `RegistrarCompat.kt` declares it as a plain (non-override) property,
leaving `KettleCompilerPluginRegistrarBase`'s own concrete subclass with an unimplemented abstract member.

**Why it happens:** The milestone's own prior research never independently re-verified the compat-seam
shape past `2.2.21` by direct jar inspection — it predicted consistency from the context-parameters
decision's own consistency requirement, which is about a LANGUAGE-FEATURE flag, not about the unrelated
`CompilerPluginRegistrar` SPI shape.

**How to avoid:** This research already did the jar inspection (Pattern 1) — follow its recommended split.
Do not skip re-running the same `javap`/`unzip -l` checks at implementation time if this research is
consulted more than a few days after 2026-11-04 (Kotlin ships continuously); the specific claim here
(`getPluginId()` abstract from `2.3.0`) was checked against BOTH `2.3.0` (kctfork's own bundled version)
and `2.3.21` (the pinned patch), so re-verification should be cheap — one `javap` call, not a full
re-research.

**Warning signs:** A compile error on `mainKt23CompileKotlin` naming `pluginId`/`getPluginId` as an
unimplemented abstract member, or (if the override is added everywhere naively) a compile error on
`mainKt19`/`20`/`21`/`22` saying `pluginId` does not override anything.

### Pitfall 2: Reusing `compatKt24` wholesale for `line = "23"` "since it already has the override form"

**What goes wrong:** `compatKt24` DOES have the right registrar shape, but it also bundles a message-
collector file requiring `@MessageCollectorAccess` (confirmed ABSENT at `2.3.21` — this class does not exist
in the real jar at all) and an IR-accessor file using the NEW unified `parameters` API. Wiring `mainKt23`
with `compatSeamDirs = listOf("compatKt24")` would fail to compile on BOTH other files, not just the
registrar.

**Why it happens:** "It already has the fix I need" is a natural but incomplete read when a directory
bundles three independent concerns under one name.

**How to avoid:** Split the registrar file out (Pattern 1) rather than importing the whole directory.

### Pitfall 3: Copying `kt22.txt`'s `-Xallow-holdsin-contract` OTHER entries forward into `kt23.txt` without re-measuring

**What goes wrong:** Same standing rule as every prior line (`kettle-kotlin-compiler-line-onboarding` step
5) — even though this research gives strong jar-level reasons to expect the SAME 33 testcases to fail the
same way on `kt23` (before threading the flag) and recover the same way (after), the ledger must come from
a real `testKt23 --rerun`'s own JUnit XML, not a copy of `kt22.txt`.

**How to avoid:** Standard discipline, restated because the prediction here is unusually confident (more so
even than `kt22.txt`→predicted-`kt23.txt` was for context parameters) — confidence is not a substitute for
the real run.

### Pitfall 4: `kt23.txt` and the `kctfork-core-kt23` catalog alias must exist on disk before the sixth call site is added

**What goes wrong:** Same unconditional, configuration-time read/lookup risk as every prior line.
`readKotlinLineLedger("kt23")` and the `VersionCatalogsExtension.findLibrary("kctfork-core-kt23")` lookup
both fail Gradle CONFIGURATION outright if either is missing.

**How to avoid:** Create `kotlin-line-exclusions/kt23.txt` (header-only, carrying the SAME decision-block
wording `kt22.txt` carries for context parameters, per Phase 111's explicit hand-off, plus — once Pattern
2's decision is made — a parallel header line for `-Xallow-holdsin-contract`) and add `kettleKotlinLine23Version=2.3.21`
(`gradle.properties`) and `kctfork-core-kt23 = { module = "dev.zacsweers.kctfork:core", version = "0.12.1" }`
(`gradle/libs.versions.toml`) strictly before the sixth call site is added.

### Pitfall 5: The kt21-style classpath-collision bug (mass `AbstractMethodError`) may or may not recur on kt23 — verify, do not assume either way

**What goes wrong:** Same open question Phase 111 correctly left open for `line = "22"` (and which DID turn
out to recur there, fixed with `embeddableCompilerOnlyAtTestRuntime = true`). Confirmed via direct jar
inspection: kctfork `0.12.1`'s own jar still ships the `com.tschuchort.compiletesting.MainComponentRegistrar`
bridge class (the same class whose same-named-but-unshaded collision with plain `kotlin-compiler`'s
`ComponentRegistrar` caused the `kt21`/`kt22` bug) — so the COLLISION MECHANISM is still structurally
possible at `kt23`. One observed difference: kctfork `0.9.0`'s jar ships a
`META-INF/services/org.jetbrains.kotlin.compiler.plugin.ComponentRegistrar` service-registration file;
`0.12.1`'s jar does NOT ship that file at all (consistent with the archived `kettle-kctfork-version-pairing`
skill's note that later kctfork generations progressively drop K1-era SPI surface) — this MAY mean the
specific collision mechanism behaves differently at `0.12.1`, but this is not confirmed either way by a
real compile/run, only by a jar-listing diff.

**How to avoid:** Exactly the onboarding skill's own step 7 — wire `line = "23"` WITHOUT the knob first,
observe the first real `testKt23 --rerun`, and only set `embeddableCompilerOnlyAtTestRuntime = true` if mass
`AbstractMethodError` is actually observed. Do not pre-set it true from this research's "the bridge class
still exists" finding alone, and do not assume it is unnecessary from the "the services file is gone"
observation alone — both are circumstantial, not conclusive.

**Warning signs:** `testKt23 --rerun` showing `failures` near the total test count, all with the same
`AbstractMethodError` stack trace through kctfork's `MainComponentRegistrar`.

## Code Examples

### Jar-entry evidence this research's findings rest on (reproduced 2026-11-04)

```bash
# Confirm 2.3.21 is the real final 2.3.x patch
curl -s https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml \
  | grep -o '<version>2\.3\.[0-9]*</version>'
# -> 2.3.0, 2.3.10, 2.3.20, 2.3.21 (2.3.21 is the last)

# Confirm kctfork 0.12.1's real bundled compiler version (3-patch override, the largest in this matrix)
curl -s https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.12.1/core-0.12.1.pom \
  | grep -A2 kotlin-compiler-embeddable
# -> 2.3.0

# Confirm 0.14.0 is still the newest kctfork release (no newer pairing exists to reconsider)
curl -s https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/maven-metadata.xml | grep -o '<latest>[^<]*</latest>'
# -> <latest>0.14.0</latest>

# THE central new finding: CompilerPluginRegistrar.getPluginId() absent at 2.2.21, abstract+present from 2.3.0
for v in 2.2.21 2.3.0 2.3.21; do
  curl -s -o kotlin-compiler-$v.jar https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/$v/kotlin-compiler-$v.jar
  unzip -o -q kotlin-compiler-$v.jar org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.class -d extract-$v
  echo "=== $v ==="; javap -p extract-$v/org/jetbrains/kotlin/compiler/plugin/CompilerPluginRegistrar.class | grep -i pluginid
done
# -> 2.2.21: (no output -- absent)
# -> 2.3.0:  public abstract java.lang.String getPluginId();
# -> 2.3.21: public abstract java.lang.String getPluginId();

# MessageCollector / CompilerConfiguration.Internals still absent at 2.3.21 (same shape as 2.0.x-2.2.x, not 2.4.x)
unzip -l kotlin-compiler-2.3.21.jar | grep -i "CompilerConfiguration\$Internals\|MessageCollectorAccess"
# -> no matches for either

# -Xallow-holdsin-contract backing field: absent at 2.1.21, present from 2.2.21 through 2.4.21
for v in 2.1.21 2.2.21 2.3.21 2.4.21; do
  unzip -o -q kotlin-compiler-$v.jar org/jetbrains/kotlin/cli/common/arguments/CommonCompilerArguments.class -d extract-$v 2>/dev/null
  echo "=== $v ==="
  javap -p extract-$v/org/jetbrains/kotlin/cli/common/arguments/CommonCompilerArguments.class 2>/dev/null | grep -i holdsin || echo "absent"
done

# kctfork's MainComponentRegistrar bridge class: still present at 0.12.1 (collision mechanism still possible)
curl -s -o kctfork-core-0.12.1.jar https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.12.1/core-0.12.1.jar
unzip -l kctfork-core-0.12.1.jar | grep -i MainComponentRegistrar
```

### The two Arrow-fixture call sites Pattern 2's flag would thread through (existing, real)

```kotlin
// kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/ArrowEmittedClasspath.kt (existing)
val output: KettleEmittedOutput by lazy {
    KettleEmittedClasspath.fromFiles(tmpRoot, ArrowSourceFixture.sources())  // <- extraArgs param already exists on `from`/`fromFiles`, not yet threaded here
}

// kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt (existing)
fun compileFiles(files: List<Path>, workingDir: File? = null, outputDir: File? = null, onIrModule: (IrModuleFragment) -> Unit = {}): KettleCompilationResult {
    val extraArgs = buildList {
        add("-Xreturn-value-checker=check")
        if (platformSources.isNotEmpty()) { add("-Xmulti-platform"); add("-Xcommon-sources=" + /* ... */) }
        // Pattern 2's natural extension point: `if (holdsInContractFlagArgs-equivalent) add("-Xallow-holdsin-contract")`
    }
    // ...
}
```

## State of the Art

| Old approach | Current approach | When changed | Impact |
|---|---|---|---|
| Milestone-level prediction: "2.3.x applies 2.2.x's decision for consistency ... mostly a confirmation phase" | This research's direct jar inspection: the context-parameters decision DOES carry forward unchanged, but the compat-seam shape does NOT — a real, independent cliff at the 2.2→2.3 boundary, not predicted by the milestone's own `ARCHITECTURE.md`/`SUMMARY.md` | This research, 2026-11-04 | Phase 112 needs a compat-seam directory split (Pattern 1), not a pure confirmation run |
| `compatKt24`'s own `RegistrarCompat.kt` comment, "2.2+: ... pluginId is abstract" | Measured false: the real cliff is `2.3.0`, not `2.2.x` — `2.2.21`'s jar has no such abstract member at all | This research, 2026-11-04 (re-confirms Phase 111's own independent finding that `2.2.21`'s registrar shape matches `2.1.21`, not `2.4.x`) | `compatKt24`'s own comment should be corrected to `2.3+` when `RegistrarCompat.kt` moves to the new shared directory (Pattern 1 step 6) |

## Open Questions

1. **Compat-seam split: the recommended shared-directory refactor (Pattern 1) vs. a standalone `compatKt23`-only copy?**
   - What we know: both shapes compile correctly against the real jars; the shared-directory refactor
     touches `line = "24"`'s existing call site (needs a `--rerun` diff per the onboarding skill's step 6
     before trusting it unchanged) in exchange for avoiding a permanent duplicate file.
   - What's unclear: whether the plan's own risk budget prefers the zero-existing-line-touch standalone copy.
   - Recommendation: the shared-directory split (lower long-term duplication, consistent with this repo's
     own stated preference), but either is acceptable — the plan should state which it picked and why.

2. **`-Xallow-holdsin-contract`: thread on `kt23` only, or also retrofit `kt22.txt`'s already-Validated ledger?**
   - What we know: the gate is very likely identical on both lines (same vendored source, same backing
     field present on both real jars); threading is cheap on either line (Pattern 2).
   - What's unclear: whether retrofitting a previously-closed, Validated phase's ledger is in this phase's
     scope, or whether leaving `kt22.txt`'s 33 `OTHER` entries as a disclosed, accepted gap (while `kt23`
     gets the flag) is an acceptable, explicitly-noted inconsistency.
   - Recommendation: make an explicit decision and record it the same way Phase 111 recorded its own
     decision (a comment at the mechanism's definition site plus each affected ledger's header) — do not
     silently thread it on one line and leave the other looking inconsistent without a stated reason.

3. **Does `kotlinc 2.3.21` error, warn, or silently accept `-Xallow-holdsin-contract` the same way `2.4.21`/`2.5.0-Beta2` accepted a stray `-Xcontext-parameters` (Phase 111's own smoke measurement)?**
   - What we know: nothing yet — this is jar-structure evidence (the field exists), not a real compile
     measurement.
   - What's unclear: the exact diagnostic text, useful for the ledger's own reason wording if this phase
     decides NOT to thread the flag on some line.
   - Recommendation: one cheap smoke compile (two small fixtures, with and without the flag, on `2.3.21`
     and `2.4.21`) resolves this before it can surface as a confusing regression, mirroring Phase 111's own
     Pitfall 2 methodology exactly.

4. **Exact final `kt23.txt` shape once `testKt23 --rerun` is measured for real.**
   - What we know (prediction only): the 3 `K1-BEHAVIOURAL` ground-truth entries are expected to persist
     (pinned to the CURRENT compiler's own bytecode-emission detail, not a K1-vs-K2 split, unchanged
     reasoning from every prior line); the `-Xcontext-parameters`-gated family should fully recover except
     the one deliberately flag-free probe test (same shape as `kt22.txt`); the Arrow `holdsIn` family's fate
     depends on Open Question 2's decision.
   - What's unclear: whether the compat-seam split (Pattern 1) itself introduces any NEW failure mode not
     predictable from the jar inspection alone (e.g., a subtle IR-shape difference inside the old-accessor
     path that only a real compile would surface).
   - Recommendation: standard Wave-0/measured-ledger discipline applies unchanged.

## Validation Architecture

### Test Framework

| Property | Value |
|---|---|
| Framework | JUnit 5 (`org.junit.jupiter:junit-jupiter`), driven through Gradle's own `Test` task type |
| Config file | `kettle-compiler-plugin/build.gradle.kts` (no separate JUnit config file; `useJUnitPlatform()` via `configureKettlePluginTest()`, unchanged by this phase) |
| Quick run command | `./gradlew :kettle-compiler-plugin:testKt23 --tests 'ArrowSourceFixtureTest' --rerun` (once the task exists) |
| Full suite command | `./gradlew :kettle-compiler-plugin:testKt23 --rerun` (background + bounded poll, per `kettle-gradle-build-hygiene`) |

### Phase Requirements -> Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|---|---|---|---|---|
| KTMATRIX-04 | `testKt23` compiles and runs the full shared `src/test/kotlin` suite against Kotlin `2.3.21` paired with kctfork `0.12.1`, via the shared `registerKotlinLineTestTask` function and the new compat-seam split, with a real measured pass/exclude count | integration (whole-suite Gradle `Test` task, in-process kctfork compiler, real JVM) | `./gradlew :kettle-compiler-plugin:testKt23 --rerun` | ❌ Wave 0 — task, ledger, and the new `compatPluginIdOverride` directory do not exist yet |
| KTMATRIX-04 | The context-parameters decision is applied consistently (not re-litigated): `kt23.txt`'s header carries the same decision block `kt22.txt` carries, `contextParametersNeedFlag = true` on `line = "23"`'s call site | structural/doc review | `grep -n "contextParametersNeedFlag = true" kettle-compiler-plugin/build.gradle.kts` shows exactly two matches (lines 22, 23); `diff <(sed -n '/^# Context parameters/,/kettle.kctfork.contextParametersFlag=true/p' kt22.txt) <(same range in kt23.txt)` should be effectively identical prose | ❌ Wave 0 |
| KTMATRIX-04 | `line = "24"`'s existing, already-Validated result is unchanged after the compat-seam split (Pattern 1 step 5) | integration (whole-suite re-run, JUnit XML diffed against the established `testKt24` baseline: `tests=666 failures=0`) | `./gradlew :kettle-compiler-plugin:testKt24 --rerun` (compared against Phase 111's `gate-testKt24.txt`) | ✅ task already exists; this phase re-verifies after moving `RegistrarCompat.kt`, does not create |
| KTMATRIX-04 | No regression on `testKt19`/`20`/`21`/`22`/default `test` | integration (whole-suite re-run per line, JUnit XML diffed against each line's own established baseline) | `./gradlew :kettle-compiler-plugin:testKt19 --rerun`, `:testKt20 --rerun`, `:testKt21 --rerun`, `:testKt22 --rerun`, `:test --rerun` | ✅ tasks already exist |

### Sampling Rate

- **Per task commit (compat-seam split step):** After moving `RegistrarCompat.kt` out of `compatKt24` into
  the new shared directory and updating `line = "24"`'s call site, `./gradlew :kettle-compiler-plugin:testKt24
  --rerun` once, diffed against Phase 111's `gate-testKt24.txt` — must be byte-identical before `line = "23"`
  is even wired, per the onboarding skill's "refactor first, add second" discipline.
- **Per task commit (line wiring step):** After adding `line = "23"`'s call site, `./gradlew
  :kettle-compiler-plugin:testKt23 --rerun` once for the FIRST real signal (expect either a clean compile with
  real-failure classification work ahead, or — if Pitfall 1/2 were somehow still missed — a compat-seam
  compile error; expect possible mass `AbstractMethodError` per Pitfall 5, not a crash).
- **Per task commit (flag-threading step, both flags):** Re-run `testKt23` (both flags on, per whatever
  Pattern 2 decision is made) AND `testKt19`/`20`/`21`/`22`/`24`/default `test` (both flags off for all of
  these), diffing each of the latter six against its own pre-change baseline.
- **Per wave merge / phase gate:** Re-run all now-six lines (`19`/`20`/`21`/`22`/`23`/`24`) plus default
  `test` fresh, citing JUnit XML counts for all in the closing summary (per `kettle-gradle-build-hygiene`'s
  standing rule). Re-run the configuration-cache check on at least `testKt23`, `testKt24` (both touched by
  the compat-seam split), and one untouched line.
- **Phase gate:** `testKt23` green (or every exclusion in `kt23.txt` carrying a real, reviewed,
  non-Kettle-bug reason), all five pre-existing lines' and default `test`'s counts unchanged, both the
  inherited context-parameters decision and the new `-Xallow-holdsin-contract` decision documented in a
  durable, discoverable location — before `/gsd:verify-work`.

### Wave 0 Gaps

- [ ] `gradle.properties` — add `kettleKotlinLine23Version=2.3.21`
- [ ] `gradle/libs.versions.toml` — add `kctfork-core-kt23 = { module = "dev.zacsweers.kctfork:core", version = "0.12.1" }`
- [ ] `kettle-compiler-plugin/kotlin-line-exclusions/kt23.txt` — create, header-only, carrying the same
      context-parameters decision block `kt22.txt` carries, plus whatever `-Xallow-holdsin-contract`
      decision this phase makes (must exist before the sixth call site can reference it)
- [ ] `src/compatPluginIdOverride/kotlin/dev/kettle/plugin/RegistrarCompat.kt` (or the standalone-copy
      alternative, Open Question 1) — the override `pluginId` form, extracted/shared between `line = "23"`
      and `line = "24"`
- [ ] `compatPre22/kotlin/dev/kettle/plugin/ir/IrCompat.kt`'s header comment — range extended `1.9.x-2.2.x`
      → `1.9.x-2.3.x` (prose only, reflecting the now-measured-true extension)
- [ ] `kettle-compiler-plugin/build.gradle.kts` — add the `line = "23"` call site (Pattern 3); update
      `line = "24"`'s own `compatSeamDirs` (Pattern 1 step 5); re-run and diff `testKt24` BEFORE adding the
      new `line = "23"` call site
- [ ] `ArrowEmittedClasspath.kt`'s `output` val and `KettleCompilation.compileFiles`'s internal `extraArgs`
      buildList — thread the `-Xallow-holdsin-contract` decision (Pattern 2), once made
- [ ] A one-line smoke measurement (Open Question 3): does `kotlinc 2.3.21`/`2.4.21`/`2.5.0-Beta2` error,
      warn, or silently accept `-Xallow-holdsin-contract` — cheap, removes an open unknown before it can
      surface as a confusing regression, same methodology as Phase 111's Pitfall 2 smoke check

*(Framework itself — JUnit 5 via Gradle `Test` tasks — is already fully present; these gaps are all
phase-specific wiring/content, not framework installation.)*

## Sources

### Primary (HIGH confidence)
- `https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-compiler/maven-metadata.xml` (direct fetch,
  2026-11-04) — confirmed `2.3.21` is the real final 2.3.x patch
- `https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/0.12.1/core-0.12.1.pom` (direct fetch,
  2026-11-04) — confirmed bundles `kotlin-compiler-embeddable:2.3.0`/`kotlin-stdlib:2.3.0` (3-patch override
  to `2.3.21`)
- `https://repo1.maven.org/maven2/dev/zacsweers/kctfork/core/maven-metadata.xml` (direct fetch, 2026-11-04)
  — confirmed `0.14.0` remains the newest kctfork release; `0.12.1` remains the correct latest-pre-2.4.0-jump
  choice (`0.13.0` already moves to Kotlin `2.4.0`)
- `kotlin-compiler-2.2.21.jar`, `kotlin-compiler-2.3.0.jar`, `kotlin-compiler-2.3.21.jar`,
  `kotlin-compiler-2.1.21.jar`, `kotlin-compiler-2.4.21.jar` (all downloaded directly, 2026-11-04) —
  `unzip -l`/`javap -p` inspection of `CompilerPluginRegistrar`, `CommonConfigurationKeys`, `IrFunction`,
  `CommonCompilerArguments`, `DeprecatedForRemovalCompilerApi`; the central `getPluginId()` cliff was
  independently confirmed at BOTH `2.3.0` (kctfork's bundled version) and `2.3.21` (the pinned patch), and
  its ABSENCE independently re-confirmed at `2.2.21`
- `kctfork-core-0.12.1.jar`, `kctfork-core-0.9.0.jar` (downloaded directly, 2026-11-04) — confirmed
  `MainComponentRegistrar` bridge class present in both; noted `0.12.1` lacks the
  `META-INF/services/org.jetbrains.kotlin.compiler.plugin.ComponentRegistrar` file `0.9.0` still ships
- This repository's own files, read directly: `kettle-compiler-plugin/build.gradle.kts`,
  `gradle.properties`, `gradle/libs.versions.toml`, `kettle-compiler-plugin/kotlin-line-exclusions/kt22.txt`,
  `src/compatPre22/kotlin/dev/kettle/plugin/{RegistrarCompat.kt,ir/IrCompat.kt}`,
  `src/compatKt20/kotlin/dev/kettle/plugin/MessageCollectorCompat.kt`,
  `src/compatKt24/kotlin/dev/kettle/plugin/{RegistrarCompat.kt,MessageCollectorCompat.kt,ir/IrCompat.kt}`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/{KettleCompilation.kt,
  KettleEmittedClasspath.kt,ArrowSourceFixture.kt,ArrowEmittedClasspath.kt}`,
  `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ArrowSourceFixtureTest.kt`,
  `.planning/phases/111-kotlin-2-2-opt-in-flag-decision/{111-RESEARCH.md,111-02-SUMMARY.md,
  111-03-SUMMARY.md,111-GATE-EVIDENCE.md,deferred-items.md}`,
  `.claude/skills/kettle-kotlin-compiler-line-onboarding/SKILL.md`,
  `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `.planning/research/{STACK,ARCHITECTURE,PITFALLS,
  SUMMARY}.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`

### Secondary (MEDIUM confidence)
- Phase 111's own kotlinlang official-docs fetches (`whatsnew22.html`, `whatsnew23.html`) — not
  independently re-fetched by this research since they are dated the same day and their claim
  (context-parameters status unchanged through 2.3.x) is orthogonal to this research's own new findings; if
  this research is consulted materially later than 2026-11-04, re-verify directly per this project's
  standing discipline rather than trusting the citation alone

### Tertiary (LOW confidence)
- The `-Xallow-holdsin-contract` Preview(2.2-2.3)/Stable(2.4+) status is inferred from jar-structure evidence
  (field present/absent) plus `testKt24`'s already-green, zero-exclusion Arrow result — not yet confirmed by
  an official kotlinlang docs page or a real compile-and-observe smoke test. Treat as a strong hypothesis,
  not a verified fact, until Wave 0's own smoke measurement (Open Question 3) runs.

## Metadata

**Confidence breakdown:**
- Standard stack / pairing: HIGH — both `2.3.21` and kctfork `0.12.1`'s bundled compiler version confirmed
  by live Maven Central / POM fetch, 2026-11-04.
- Architecture (compat seam): HIGH — the central `getPluginId()` finding was independently confirmed at
  TWO real jar versions (`2.3.0` and `2.3.21`) plus a re-confirmed negative at `2.2.21`; the message-
  collector and IR-shape findings were each independently re-checked against the real `2.3.21` jar, not
  assumed from Phase 111's `2.2.21` findings.
- The context-parameters decision's carry-forward: HIGH — explicitly handed off by a closed, Validated
  phase (111), and independently re-confirmed here that the flag-backing mechanism (`-Xcontext-parameters`-
  adjacent compiler-argument surface) still exists structurally at `2.3.21`.
- The `-Xallow-holdsin-contract` recommendation: MEDIUM — real jar-structure evidence plus one strong
  circumstantial proof point (`testKt24`'s already-green result), but not yet an official-docs or
  real-compile confirmation; flagged explicitly as a Wave-0 item, not asserted as settled.
- Exact `kt23.txt` final contents: MEDIUM — a well-grounded prediction, not yet a measured fact.

**Research date:** 2026-11-04
**Valid until:** Kotlin ships continuously; re-verify the `2.3.21`/kctfork-`0.12.1` pairing and the
compat-seam cliff claims against live sources if this research is consulted more than ~30 days after the
date above, per this project's own standing "verify at implementation time" discipline — though the central
`getPluginId()` finding here was itself independently cross-checked at two separate real jar versions on
the same day, which is stronger evidence than a single-version check would have been.

---
*Research completed: 2026-11-04*
*Ready for planning: yes*
