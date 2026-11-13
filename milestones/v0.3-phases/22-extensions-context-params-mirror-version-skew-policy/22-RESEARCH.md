# Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy - Research

**Researched:** 2026-09-05
**Domain:** Kotlin `@Metadata`/`.class` extension-function + context-parameter consumption, metadata-version-skew
diagnostic emission, signed/multi-release jar hygiene, in Kettle's v0.3 consumer-side pipeline
**Confidence:** HIGH (every finding below is either a direct code read with file:line citations, or a live
measurement performed against the pinned Kotlin 2.4.0 toolchain during this research pass)

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions

**Extension functions + operator aliases (success criterion 1)**
- Fixture: at least one Kotlin extension function on a plain type (`fun Point.doubled(): Point` style),
  called via Scala 3 dot-syntax (`point.doubled()`), rung-3 executed both legs.
- **Operator aliases route through Kettle-authored Scala-3 `extension` members — the dependency jar's own
  classes are NEVER mutated for them** (ROADMAP criterion 1, explicit). This mirrors the v0.1/v0.2
  architecture already shipped (`OperatorAliasRuntimeBacking.kt`, classified "reusable as-is" by Phase 19's
  Audit 3 but never yet exercised by a real v0.3 construct — this phase is its first real exercise on the
  consumer path). Fixture needs an `operator fun plus`/similar on a plain-published class.
- `KmFunction.receiverParameterType` → `extensionReceiver` is already a "full" (Audit 1) field — this is
  population, not a new extraction capability.

**Context parameters (success criterion 1 & 4) — genuine open question, not pre-decided**
- ROADMAP criterion 4 says the front-end must read BOTH `contextParameters` (named, Kotlin 2.2+) AND legacy
  `contextReceiverTypes` (unnamed). However, Phase 20's `20-03-SUMMARY.md` already found that the pinned
  `kotlin-metadata-jvm` 2.4.0 no longer populates `contextReceiverTypes` at all — it documented a decision
  NOT to implement that fallback for exactly this reason.
- This is a real tension to resolve by research/measurement, not to pre-decide. Two possibilities: (a) the
  pinned kotlinc genuinely cannot even PRODUCE the legacy shape any more (in which case "reads both" is
  vacuously satisfied), or (b) an OLDER kotlinc can still produce `contextReceiverTypes`-shaped metadata.
  Research must measure which.
- Fixture (for the primary, `contextParameters` path): a Kotlin `context(logger: Logger)` function, consumed
  on the Scala 3 side via `given`/explicit `using`, rung-3 executed both legs.

**`Mirror` formal validation (success criterion 2)**
- CPARITY-05's OWN dedicated test — do not just re-cite Phase 21's opportunistic proof. Reuse the SAME
  fixture shapes is fine, but this phase's closing plan must run its own `Mirror.ProductOf`/`Mirror.SumOf`
  test and tick CPARITY-05 from ITS OWN evidence.

**Metadata-version-skew diagnostic policy (success criterion 3, EXTRACT-04)**
- Build ON `MetadataReader.kt`'s existing single `readLenient` call site (Phase 20) — do not add a second
  call site.
- Policy, restated from `19-SPIKE-VERDICT.md` §2 (already measured, now to be WIRED as production diagnostic
  emission, not re-measured): a too-new `mv` reads leniently, successfully, with a usable model, and emits
  exactly ONE module-level diagnostic (not one per class); extraction never aborts for the whole module. A
  `readLenient` throw for one class is a located refusal for that one class only. A `@Metadata`-less class is
  detected and refused with a clear message.
- "Unrecognized construct" realistically means a metadata field/kind the front-end doesn't yet model — don't
  invent a fake unrecognized-construct scenario.
- Fixture: reuse Phase 19's proven skew points (already permanent in `MetadataVersionGroundTruthTest`) — this
  phase's NEW work is the diagnostic-emission wiring, tested end-to-end through the real `kettle-consumer`
  pipeline.

**Signed + MRJAR hygiene (success criterion 4, DJAR-04)**
- Signed jar: strip `*.SF`/`*.RSA`/`*.DSA` signature files, neutralize `Sealed:` manifest entries, regenerate
  the manifest — new `kettle-consumer` assembler logic. Fixture: a self-signed toy jar, assembled
  successfully into a derived jar, rung-3 executed both legs.
- MRJAR: every `META-INF/versions/N/` copy of a patched class must ALSO be patched (matching TASTY attribute
  etc.), versioned entries preserved, base + all version directories consistent. Fixture: a toy MRJAR with at
  least one `META-INF/versions/9/` (or higher) variant class alongside the base version.
- Refuse-with-diagnostic is an acceptable outcome for either shape if full support proves too complex — name
  exactly why. Not a license to skip the attempt; only a documented fallback if the real construct proves
  structurally harder than assumed.

**Carried-forward partials from Phase 21**
- EXTRACT-02's `PermittedSubclasses` partial is STILL open — captured but unconsumed. Not this phase's
  requirement; no action needed unless a context-param/extension-function fixture happens to need it.
- `MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap is STILL unexercised — Phase 21
  deliberately used top-level classes to sidestep it. If this phase's fixtures reference a nested classifier,
  this gap WILL surface — test carefully, fix if it does.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy for a missing sealed
  subclass is a known, non-blocking, pre-existing verbosity issue — available for cleanup, not required.

**Bookkeeping discipline**
- Requirement IDs: EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05. Non-closing plans carry `requirements: []`;
  only the designated closing plan ticks all four, only after all 4 ROADMAP.md success criteria hold with
  evidence.
- Hand-verify `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` after every `gsd-tools` call.
- Sequential plan execution (concurrent-Gradle-build hazard). Both matrix legs for every rung-3 measurement.

### Claude's Discretion
- Plan decomposition (how many plans; how extension/context-param extraction, the skew-diagnostic wiring,
  the signed/MRJAR assembler work, and the Mirror formal-validation tick are grouped).
- The exact research approach for resolving the `contextReceiverTypes` tension (older-kotlinc probe vs.
  documenting it as vacuously satisfied) — **this research chose: direct measurement against the pinned
  kotlinc 2.4.0 itself, see Finding 1 below.**
- Exact fixture source code beyond the shapes locked above.
- Internal design of the signed-jar/MRJAR handling mechanism (the constraint is correctness + clear refusal,
  not a specific implementation).

### Deferred Ideas (OUT OF SCOPE)
- Gradle artifact-transform delivery — Phase 23.
- Arrow-as-plain-jar validation + v0.2 fidelity reach (value classes, typealiases, inner classes, etc.) —
  Phase 24.
- The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy cleanup — noted, not
  required.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| EXTRACT-04 | Lenient read across kotlinc version skew: recognized constructs emit, unrecognized skipped with located diagnostic + one module-level metadata-version warning, never abort; `@Metadata`-less class detected and refused. | Finding 4 (`MetadataReader.kt`/`MetadataModuleExtractor.kt` current state, exact wiring gap and fix location); the `@Metadata`-less-class half is **already shipped** (line-cited); `JvmMetadataVersion.LATEST_STABLE_SUPPORTED` is `Comparable`, giving a precise, minimal-diff implementation path. |
| DJAR-04 | Signed or multi-release dependency jar handled correctly (signature stripped/re-derived, MRJAR entries preserved) or refused with a diagnostic. | Finding 5 (signed-jar mechanics + precedent), Finding 6 (MRJAR mechanics + exact gap in `TastyAttributionPass`/`RuntimeBackingPass`'s path-matching, confirmed by direct code read). |
| CPARITY-04 | Extension functions + context parameters consumed from a plain jar resolve via dot-syntax/`given`/`using` and execute, both legs. | Finding 2 (context parameters: mapper support already shipped end-to-end, metadata front-end already populates the field — this is a fixture/proof task, not new extraction code) + Finding 3 (extension-function operator aliases: a **real, code-verified gap** requiring new `kettle-mapper`/`kettle-tasty-emitter` work, not just a new fixture). |
| CPARITY-05 | `scala.deriving.Mirror` derivation works for types consumed from a plain jar, both legs, with its own dedicated evidence. | Existing pattern from `21-04-SUMMARY.md`'s opportunistic proof (`DataEnumSealedProofTest`) — reusable as a direct template; Validation Architecture section below maps this to a concrete new test. |
</phase_requirements>

## Summary

Phase 22 closes four requirement areas that ride on infrastructure Phases 20/21 already built. Two of the
four areas (context parameters, EXTRACT-04's stripped-class detection) are **substantially already
implemented** — this research found the front-end (`MetadataMemberExtractor.extractFunction`) already
populates `KFunctionDecl.contextParameters`/`extensionReceiver` fully, and the mapper
(`KotlinToScala3Mapper.mapFunction`, lines 1169–1230) already turns Kotlin context parameters into a leading
Scala 3 `using` clause and extension receivers into a Scala 3 `extension` receiver clause — this is Phase
10/v0.1 code, completely unmodified, that the metadata front-end already feeds correctly. Phase 22's job for
those two areas is a proof task (build the fixture, run it rung-3 both legs), not new extraction/mapping
code. Likewise, EXTRACT-04's "`@Metadata`-less class refused with a clear message" half is **already wired**
(`MetadataModuleExtractor.kt:132`).

Two other areas need genuinely new work, and this research found the exact scope by reading code, not by
inference. **First**, the too-new-`mv` "exactly one module-level diagnostic" policy (the other half of
EXTRACT-04) is NOT wired: `MetadataReader.readMetadataLenient` never inspects `KotlinClassMetadata.version`
against `MetadataReaderCeiling.LATEST_STABLE_SUPPORTED`. `JvmMetadataVersion` is `Comparable`, so the fix is a
small, precisely-scoped addition in `MetadataModuleExtractor`'s extraction loop (a one-time-flag `diagnostics.skip`
call), not a new call site. **Second**, this research found that today's shipped `OperatorAliasRuntimeBacking`
mechanism (`RuntimeBackingKind.OPERATOR_ALIAS`) ONLY ever targets a Kotlin class-MEMBER operator by patching
the real class directly (`ALOAD_THIS` + `INVOKEVIRTUAL` on the same class) — every existing v0.1/v0.2
operator fixture (`OperatorOverloadAcceptanceTest`) is a class-member operator, never a top-level extension
operator. Worse: `KotlinToScala3Mapper.mapFunction`'s own early-return (line 1314,
`if (fn.isAbstract || receiverParam != null || contextParams.isNotEmpty()) { return listOf(primary) }`) means
the operator-alias-building code (line 1358+) is **never reached at all** for any function with an extension
receiver — so a Kotlin `operator fun Point.plus(other: Point): Point` (extension operator) is mapped today
WITHOUT its `+` alias; only dot-syntax `p1.plus(p2)` would work, not `p1 + p2`. ROADMAP criterion 1's
"operator aliases route through Kettle-authored Scala-3 extension members so the dependency jar's own classes
are never mutated" is **only achievable for a top-level extension operator**, and achieving it requires new
`kettle-mapper` logic (relaxing that early-return for the operator-alias path) plus new/extended
`kettle-tasty-emitter` runtime-backing composition (the extension function's real bytecode is already a
static method with the receiver as parameter 0 — the operator alias needs a thin, differently-named
INVOKESTATIC forwarder on the SAME Kettle-authored facade class already used for ordinary top-level
functions, not the root-class-patching `OPERATOR_ALIAS` kind). This is real, non-trivial, previously-untested
scope — 22-CONTEXT.md's framing ("mirrors the v0.1/v0.2 architecture already shipped... first real exercise")
understates this; it is closer to "a new composition of two already-shipped mechanisms plus one small mapper
change," not a zero-code fixture exercise.

**Third**, this research directly and conclusively measured the `contextReceiverTypes` tension by compiling
against the pinned Kotlin 2.4.0 toolchain: **the legacy shape is categorically unreachable on this toolchain.**
`kotlinc 2.4.0` hard-rejects the old `-Xcontext-receivers` flag at the command line
("`experimental context receivers are superseded by context parameters. Remove the '-Xcontext-receivers'
compiler argument and migrate to the new syntax.`") — there is no way to even attempt compiling the legacy
`context(Type)` unnamed-receiver source shape. Compiling the NEW `context(logger: Logger)` syntax and reading
the real produced `.class`'s `@Metadata` confirms `KmFunction.contextParameters = ["logger"]` (populated) and
`KmFunction.contextReceiverTypes = []` (empty) even though a context parameter genuinely exists. Requirement
text "reads both" is **vacuously satisfied** — there is no artifact this project's pinned toolchain can ever
produce that populates the legacy field, so the front-end correctly does nothing extra, and this should be
documented (not silently dropped) in the closing plan's evidence.

**Fourth**, DJAR-04's signed-jar and MRJAR mechanics are genuinely new territory for `kettle-consumer`. The
`DerivedJarAssembler.assemble()` pipeline (read at `kettle-consumer/.../DerivedJarAssembler.kt`) explodes the
jar into a work dir, maps/emits/attributes/re-jars — it currently has ZERO signed-jar-stripping or
MRJAR-versioned-entry logic. `TastyAttributionPass.run`/`RuntimeBackingPass.run` locate a `.tasty`'s sibling
`.class` by **directory-relative path only** (`tasty.resolveSibling(...)`) — a `META-INF/versions/9/foo/Bar.class`
is a structurally distinct path from `foo/Bar.class` and would never be visited or patched by the existing
walk. New assembler-level code is required for both signed-jar stripping (at explode time) and MRJAR
versioned-copy patching (as a new post-processing step after the base copy is attributed).

**Primary recommendation:** Treat this phase as two proof/fixture plans (context parameters, `Mirror`
formal validation — near-zero new production code) plus three genuinely new-code plans (extension-operator
mapper/emitter work, EXTRACT-04 diagnostic-emission wiring, signed+MRJAR assembler hygiene). Do not assume
"reusable as-is" for the operator-alias construct — measure/re-verify the early-return gap directly before
committing plan scope.

## Standard Stack

This phase adds no new external dependency — it wires/extends Kettle's own already-pinned stack.

### Core (already pinned, unchanged)
| Library | Version | Purpose | Why Standard |
|---------|---------|---------|---------------|
| `kotlin-metadata-jvm` | 2.4.0 (`gradle/libs.versions.toml`) | `@Metadata` reader; `JvmMetadataVersion` ceiling comparison | Already the project's pinned reader; `JvmMetadataVersion` is `Comparable<JvmMetadataVersion>` — no new API needed for EXTRACT-04's version check |
| `asm`/`asm-tree` | 9.10.1 | `.class` byte editing for signed-jar/MRJAR handling | Already `kettle-tasty-emitter`'s pinned bytecode toolkit; `ClassFileEditor`/`CompanionClassWriter` are directly reusable |
| Kotlin (kotlinc) | 2.4.0 (`kettleKotlinVersion`, `gradle.properties`) | Compiles all fixtures | The SAME version is both Kettle's own build compiler AND the version the `-Xcontext-receivers` measurement (Finding 1) was run against — no version drift between "what Kettle is pinned to" and "what was measured" |
| JUnit Jupiter | 5.14.4 | Test framework | Already the project's only test framework |

### Supporting (JDK-native, no new Gradle dependency)
| Tool | Version | Purpose | When to Use |
|------|---------|---------|-------------|
| `jarsigner`/`keytool` | JDK 21 toolchain (`kettle-consumer` is `jvmToolchain(21)`) | Produce a real self-signed toy jar fixture for DJAR-04's signed-jar test | Invoke via `ProcessBuilder` from a Gradle test-fixture task or `@BeforeAll`, using `${System.getProperty("java.home")}/bin/jarsigner` — no precedent in this codebase yet (grepped, none found), but both tools ship in every JDK, no extra dependency |

### Alternatives Considered
| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Hand-constructing a signed jar (manual `.SF`/`.RSA` byte layout) | Real `jarsigner` + a `keytool`-generated self-signed keystore | `jarsigner` produces a byte-for-byte authentic signed jar (real digest/signature semantics); hand-construction risks testing an unrealistic shape. Use real `jarsigner`. |
| A hand-built MRJAR toy | `javac --release` cross-compiling a version-9 variant class into `META-INF/versions/9/` | Either works; a `javac -source/-target 9`-compiled variant of the SAME class (kept API-identical, differing only in a trivial internal detail) sidesteps needing genuinely different JDK-9-only APIs in the fixture |

**Version verification:** `kotlin-metadata-jvm` 2.4.0 and Kotlin 2.4.0 were directly confirmed present and in
use during this research (`gradle/libs.versions.toml`, `gradle.properties`); no bump is needed or recommended
for this phase.

## Architecture Patterns

### Recommended Plan Decomposition (Claude's Discretion, informed by the findings above)
Given the very different risk/scope profile of each area, prefer separating "proof of already-shipped
machinery" plans from "genuinely new code" plans, so a proof-plan failing (e.g. the operator-alias gap
turning out larger than expected) doesn't block the independent context-parameter/Mirror proof work:

1. **Context parameters + plain extension function (dot-syntax) rung-3 proof** — near-zero new production
   code (Finding 2). Build the fixture, run `ConsumerJarOracle.assertRoundTrips` both legs. Also formally
   document the `contextReceiverTypes` vacuous-satisfaction finding (Finding 1) here, since it's the same
   fixture family.
2. **Extension-operator alias support** — genuinely new `kettle-mapper` + `kettle-tasty-emitter` work
   (Finding 3). Isolate this because it is the highest-uncertainty item in the phase.
3. **EXTRACT-04 diagnostic-emission wiring** — new code in `MetadataModuleExtractor`'s extraction loop
   (Finding 4), plus an end-to-end test through the real `kettle-consumer` pipeline per 22-CONTEXT.md's own
   instruction ("tested end-to-end... not just the raw reader in isolation").
4. **Signed jar + MRJAR hygiene** — new `kettle-consumer` assembler code (Findings 5/6), independent of the
   above three.
5. **Closing plan**: `Mirror`'s own dedicated CPARITY-05 test (reuse Phase 21's fixture shapes, its OWN test
   class per 22-CONTEXT.md) + the both-legs phase gate + all four requirement ticks.

### Pattern 1: Context parameter → Scala 3 `using` clause (already shipped, Phase 10/v0.1)
**What:** `KFunctionDecl.contextParameters: List<KValueParam>` maps 1:1 to a leading `Scala3Param` list on
`Scala3DefDef.contextParams`, gated by the SAME representability checks (`PLAIN_IDENTIFIER`, `unrepresentableReason`)
every other parameter gets.
**When to use:** Applies unchanged to metadata-sourced `KFunctionDecl`s — no mapper change needed.
**Example:**
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1176-1200
val contextParams = mutableListOf<Scala3Param>()
for (cp in fn.contextParameters) {
    if (!Scala3TypeMapping.PLAIN_IDENTIFIER.matches(cp.name)) { /* refuse */ }
    val reason = Scala3TypeMapping.unrepresentableReason(cp.type)
    if (reason != null) { /* refuse */ }
    contextParams += Scala3Param(cp.name, Scala3TypeMapping.toScala3(cp.type))
}
```
**Metadata-side population** (also already shipped, Phase 20):
```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt:113-120
// NAMED, Kotlin 2.2+ metadata (KmFunction.contextParameters) -- these ARE named at the metadata level
// already, matching IR's own behavior exactly, so no synthesis is needed here.
contextParameters = fn.contextParameters.map { types.toKValueParam(it, methodScope, location) },
```

### Pattern 2: Extension function → Scala 3 `extension` receiver clause (already shipped, Phase 6/v0.1)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1202-1230
var receiverParam: Scala3Param? = null
val receiver = fn.extensionReceiver
if (receiver != null) {
    // representability + name-collision checks, then:
    receiverParam = Scala3Param(receiver.name, Scala3TypeMapping.toScala3(receiver.type))
}
```
A genuine top-level Kotlin extension function's REAL compiled bytecode is already a static method whose
first parameter IS the receiver (`fun Point.doubled(): Point` compiles to
`public static final Point doubled(Point $this)`), which is the IDENTICAL shape Scala 3 uses for a compiled
`extension` method — meaning a plain (non-operator) extension function needs **no runtime-backing forwarder
at all**: TASTY can reference the real, unmodified method directly. This is measured/established Phase 6/v0.1
behavior, not new for Phase 22 — confirm this holds for a metadata-sourced fixture (should, since nothing
about the JVM shape differs based on which front-end read it), but do not assume it needs new runtime-backing
code without first testing the plain (non-operator) extension case in isolation.

### Pattern 3 (GAP — new work required): Operator alias for an extension function
**What goes wrong today:** `KotlinToScala3Mapper.mapFunction` returns before building any operator alias when
`receiverParam != null`:
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1314
if (fn.isAbstract || receiverParam != null || contextParams.isNotEmpty()) {
    return listOf(primary)
}
// ... operator-alias-building code at line 1358+ is UNREACHABLE for any extension function
```
Every existing operator fixture (`kettle-compiler-plugin/src/test/.../OperatorOverloadAcceptanceTest.kt`) is
a class-MEMBER operator (`class Vec { operator fun plus(...) }`), never a top-level extension operator — this
combination has **zero prior test coverage** anywhere in the codebase (confirmed by grep).

**What "route through Kettle-authored Scala-3 extension members... never mutated" requires:** for a
class-member operator (the ONLY kind currently supported), the alias is built by `buildOperatorAlias` and
lands via `RuntimeBackingKind.OPERATOR_ALIAS`, which patches the (copied, in-work-dir) ROOT class directly —
adding a brand-new bytecode method to the SAME class that also holds the real `plus` method
(`kettle-tasty-emitter/.../RuntimeBackingSpec.kt:469-485`, `OperatorAliasRuntimeBacking.kt` — `ALOAD_THIS` +
`INVOKEVIRTUAL` on `rootInternalName`). This is a real mutation of the dependency's own compiled class (even
though it is a COPY inside the derived jar, never the original resolved artifact — see Finding 3 for the
precise reading of "never mutated"). A TOP-LEVEL extension operator instead needs its alias to live entirely
on a Kettle-authored FACADE/module class (the same class ordinary top-level function forwarders already use,
`ModuleFacadeRuntimeBacking.kt`), calling the real, already-compiled static method via `INVOKESTATIC` — no
change to the dependency's own class file at all. `DefaultReceiverSource` today has no "receiver is an
explicit leading parameter, call statically" variant (only `NONE`/`ALOAD_THIS`/`GETSTATIC_INSTANCE`/
`GETSTATIC_COMPANION_FIELD`) — this is genuinely missing.

**Recommendation for the planner:** scope a dedicated plan for this. Two viable designs, deliberately left to
implementation-time discretion:
(a) relax `mapFunction`'s early-return specifically for the operator-alias block so it also runs when
`receiverParam != null` (but still skip default-argument-forwarder logic, which has its own, unrelated,
narrower scope reasons to stay gated) — this preserves the OperatorAlias/Forwarder data-model split but needs
a new receiver-source variant; or
(b) reuse `RuntimeBackingSpec.Forwarder` (which ALREADY supports "Scala-visible `name` differs from real JVM
`hostName`", used today for property-getter forwarding, `Forwarder.hostName` KDoc,
`RuntimeBackingSpec.kt:261-270`) with a NameTransformer-encoded symbolic `name`, since a `Forwarder` already
targets a facade host via `INVOKESTATIC`/`INVOKEVIRTUAL` depending on `hostIsStatic` — this may need less new
enum surface than (a).
Either way, budget this as new `kettle-mapper` + `kettle-tasty-emitter` work, not a zero-code fixture
exercise.

### Pattern 4 (GAP — new work required): MRJAR versioned-copy patching
`TastyAttributionPass.run` locates a `.tasty`'s sibling class by directory-relative path
(`tasty.resolveSibling(tasty.nameWithoutExtension + ".class")`,
`kettle-tasty-emitter/.../TastyAttributionPass.kt:74`) — it walks for `.tasty` files, and the emitter only
ever writes `.tasty` at a class's BASE package path. A `META-INF/versions/9/kettle/sample/Point.class` has no
`META-INF/versions/9/kettle/sample/Point.tasty` sibling and is therefore **never visited** by the existing
pass. New `kettle-consumer` code is required: after the base pass completes, for every
`META-INF/versions/N/<relpath>.class` entry in the exploded work dir whose base `<relpath>.class` appears in
`report.patched`/`report.created`/`already-attributed`, read the SAME base `<relpath>.tasty`'s UUID
(`TastyAttributionPass.uuidOf`) and apply `CompanionClassWriter.addTastyAttributes(versionedClassBytes, uuid)`
to the versioned entry too, writing it back to its own versioned path. If the base class also received
runtime-backing bytecode (new synthesized methods), the SAME verify-then-emit safety rule
(`OperatorAliasRuntimeBacking`'s "DESCRIPTOR SAFETY RULE") applies to the versioned copy independently — do
not assume the versioned class's byte layout is identical to the base.

### Recommended fixture design (MRJAR) to keep scope bounded
Build the toy MRJAR's `META-INF/versions/9/` variant as an **API-identical recompilation** of the same
source (e.g. via `javac --release 9` on the SAME already-lowered Kotlin-compiled `.class`, or a trivial
source-level `if (Runtime.version()...)` branch that doesn't change the public member set) — this sidesteps
needing the runtime-backing pass to synthesize DIFFERENT forwarders per JDK-version-directory, since the
member set to verify-and-forward is identical; only the TASTY-attribute patch (same UUID) needs replicating.

### Anti-Patterns to Avoid
- **Assuming "0 new code" for operator aliases** because 22-CONTEXT.md says "reusable as-is" — this research
  found the opposite; verify Pattern 3's gap yourself before committing plan scope to a pure-fixture task.
- **Re-measuring the `contextReceiverTypes` skew matrix** — already conclusively measured (Finding 1); do not
  re-run Phase 19-style version-skew probes for this specific field, only cite/document the result.
- **Adding a second `readLenient` call site for EXTRACT-04** — the policy explicitly forbids this; extend the
  existing extraction loop instead (Finding 4).
- **Trusting a computed MRJAR-versioned-class descriptor over its real bytes** — apply the same
  "read the real host class, verify-before-emit, skip with reason otherwise" discipline already established
  project-wide (`OperatorAliasRuntimeBacking`'s own KDoc "DESCRIPTOR SAFETY RULE").

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Producing a real signed jar fixture | Hand-crafted `.SF`/`.RSA` byte layout | JDK's own `jarsigner` + `keytool` (self-signed keystore), invoked via `ProcessBuilder` | Produces byte-authentic signature semantics; a hand-rolled signature risks testing a shape real signed jars never have |
| Comparing metadata versions | A custom int-array comparison of `mv` | `JvmMetadataVersion` (already `Comparable<JvmMetadataVersion>`, already used by `MetadataReaderCeiling`) | The library already ships the exact comparison Kettle needs; avoids re-deriving 2-int-vs-3-int `mv` arity handling |
| Detecting a stripped/obfuscated class | A new heuristic | Already-shipped `MetadataModuleExtractor.kt:132`'s `diagnostics.skip(..., "no @kotlin.Metadata -- stripped, obfuscated or not Kotlin", ...)` | This half of EXTRACT-04 is DONE; do not duplicate it |
| Multi-release JVM version selection semantics | A custom "pick the right version dir" resolver inside Kettle | Rely on the JVM's own MRJAR loading (JEP 238) at the CONSUMER'S runtime — Kettle's job is only to ensure EVERY version-dir copy carries a correct, matching TASTY attribute, never to pick one | Kettle does not control which version the consumer's JVM loads; patch all reachable copies, don't try to be clever about which one "matters" |

**Key insight:** this phase's genuinely new problems (operator-alias-for-extension composition, MRJAR
versioned-copy patching, signed-jar manifest regeneration) all have a correct, narrow, already-established
project idiom to extend (verify-before-emit, one-call-site diagnostics, copy-first work dirs) — the risk is
skipping the verification-by-reading-code step and assuming "reusable as-is" applies more broadly than it
does.

## Common Pitfalls

### Pitfall 1: Assuming the operator-alias mechanism is unconditionally reusable
**What goes wrong:** A plan is scoped as "wire the existing `OperatorAliasRuntimeBacking` machinery to a new
fixture," discovers mid-execution that `mapFunction`'s early-return blocks it entirely for extension
functions, and has to redesign mid-plan.
**Why it happens:** 22-CONTEXT.md's own text says this file is "classified 'reusable as-is'... this phase is
its first real exercise" — true for the BYTE-EMISSION core, false for the CALLER-SIDE composition needed for
an extension-shaped operator.
**How to avoid:** Read `KotlinToScala3Mapper.mapFunction` lines 1296–1396 and `RuntimeBackingSpec.kt` lines
469–485 BEFORE writing the plan's task list (this research already did — see Pattern 3).
**Warning signs:** A fixture with `operator fun Point.plus(...)` compiles and dot-syntax `p1.plus(p2)` works,
but `p1 + p2` fails to resolve — confirms the gap.

### Pitfall 2: Treating `contextReceiverTypes` as "needs an older-kotlinc probe"
**What goes wrong:** A plan spends time setting up a second, older kotlinc toolchain (mirroring Phase 19's
`-Xmetadata-version` route) to try to produce the legacy shape, when the COMPILER FLAG that would produce it
(`-Xcontext-receivers`) is hard-rejected by the pinned 2.4.0 compiler itself — no older/newer flag trick
changes this, since it's a frontend-level flag rejection, not a metadata-version issue.
**How to avoid:** Cite this research's Finding 1 directly (measured with the pinned kotlinc, see Sources) —
no further probing needed. Document "vacuously satisfied" in the closing plan's evidence with the exact
compiler error text as proof.

### Pitfall 3: Building a second `readLenient` call site for the version-diagnostic
**What goes wrong:** The version check gets added at a NEW call site (e.g. inside `MetadataClassExtractor`)
instead of extending the existing single-call-site design in `MetadataModuleExtractor`'s loop (which already
owns the "loop over every class" position needed for a MODULE-level, exactly-once flag).
**How to avoid:** `KotlinClassFile.metadata: KotlinClassMetadata?` (from `MetadataReader.read`) already
carries the parsed metadata object with its own `.version` property — the version check belongs in whichever
function already iterates every `KotlinClassFile` for the module (currently `MetadataModuleExtractor.extractFrom`,
confirmed by the `diagnostics.skip(internalName, "no @kotlin.Metadata...")` call already living there at line
132). Add a local `var tooNewWarned = false` in that same loop.

### Pitfall 4: MRJAR fixture with genuinely divergent version-9 behavior
**What goes wrong:** Building the `META-INF/versions/9/` variant with a DIFFERENT public member set than the
base (to exercise "real" JDK-9-specific behavior) forces the runtime-backing pass to synthesize independent
forwarders per version directory — a much larger scope than DJAR-04 requires.
**How to avoid:** Keep the version-9 variant API-identical (see Architecture Patterns' MRJAR fixture
recommendation) unless the planner deliberately wants to test the harder case.

### Pitfall 5: Regenerating the manifest and accidentally dropping `Multi-Release: true`
**What goes wrong:** Signed-jar hygiene work regenerates `META-INF/MANIFEST.MF` (to strip digests/`Sealed:`)
using a fresh `Manifest()` object, silently dropping the `Multi-Release: true` main attribute a jar under
test also needs (if a fixture is both signed AND multi-release, or if the manifest-regeneration code path is
shared).
**How to avoid:** When regenerating, copy forward `java.util.jar.Attributes.Name.MULTI_RELEASE` explicitly if
present in the original manifest; strip only `Sealed:`, `*-Digest` per-entry attributes, and remove the
signature files themselves.

## Code Examples

### EXTRACT-04: precise diagnostic-wiring location (verified against the real `kotlin-metadata-jvm` 2.4.0 API)
```kotlin
// kotlin-metadata-jvm 2.4.0 (verified via sources jar):
// public sealed class KotlinClassMetadata {
//     public abstract var version: JvmMetadataVersion
//     ...
// }
// public class JvmMetadataVersion(major, minor, patch) : Comparable<JvmMetadataVersion> {
//     companion object {
//         val LATEST_STABLE_SUPPORTED: JvmMetadataVersion = ...
//     }
// }
//
// -> MetadataReaderCeiling.LATEST_STABLE_SUPPORTED already exposes an IntArray mirror of this same
//    constant; prefer JvmMetadataVersion.LATEST_STABLE_SUPPORTED directly for the comparison to use
//    Comparable rather than re-deriving int-array comparison.

// Existing call site (kettle-metadata-frontend/.../MetadataReader.kt:48):
fun readMetadataLenient(node: ClassNode): KotlinClassMetadata? { /* unchanged */ }

// New: in MetadataModuleExtractor's per-class loop (mirrors the ALREADY-SHIPPED stripped-class check
// at MetadataModuleExtractor.kt:132), add ONCE per extractFrom() call:
var tooNewMvWarned = false
// ... inside the per-class loop, after a successful (non-null) classFile.metadata:
val version = classFile.metadata?.version
if (version != null && version > JvmMetadataVersion.LATEST_STABLE_SUPPORTED && !tooNewMvWarned) {
    diagnostics.skip(
        "<module>", // module-level, not a specific class -- exactly ONE emission per extractFrom() call
        "compiled with a Kotlin metadata version ($version) newer than Kettle's pinned reader " +
            "(${JvmMetadataVersion.LATEST_STABLE_SUPPORTED}); some declarations may be incomplete",
        KSourceLocation.UNKNOWN,
    )
    tooNewMvWarned = true
}
// Never skip the class itself for this reason alone -- readLenient already produced a usable model.
```

### Measured: `contextReceiverTypes` vacuous-satisfaction proof (this research's own run, pinned kotlinc 2.4.0)
```
$ java -cp kotlin-compiler-embeddable-2.4.0.jar:... org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Xcontext-receivers -d out src/Probe.kt
error: experimental context receivers are superseded by context parameters.
Remove the '-Xcontext-receivers' compiler argument and migrate to the new syntax.

# Compiling the NEW syntax (context(logger: Logger) fun ...) and reading the real produced @Metadata:
km class = class kotlin.metadata.jvm.KotlinClassMetadata$FileFacade
version = 2.4.0
fn=doStuffNamed
  contextParameters=[logger]
  contextReceiverTypes=[]
```

### Signed jar structure (for the DJAR-04 fixture and the stripping logic)
```
META-INF/MANIFEST.MF        # may carry global "Sealed: true", or per-entry "Name: <pkg>/" + "Sealed: true";
                             # per-entry sections also carry "SHA-256-Digest: <base64>" when signed
META-INF/<ALIAS>.SF         # signature file: digests of the manifest's own main + per-entry sections
META-INF/<ALIAS>.RSA        # (or .DSA/.EC) the PKCS#7 signature block over the .SF file
```
Minimal correct stripping (established precedent — Shadow/Shade-plugin community practice, e.g. excluding
`META-INF/*.RSA`/`META-INF/*.DSA`/`META-INF/*.SF` wholesale when repackaging a signed jar — see Sources):
delete every `META-INF/*.SF`/`*.RSA`/`*.DSA`/`*.EC` entry, and regenerate `MANIFEST.MF` retaining only
non-signature attributes (`Manifest-Version`, `Multi-Release` if present) — dropping ALL per-entry digest
sections and any `Sealed:` attribute (main or per-package).

### MRJAR structure (JEP 238, confirmed via search — see Sources)
```
META-INF/MANIFEST.MF          # Multi-Release: true   (java.util.jar.Attributes.Name.MULTI_RELEASE)
kettle/sample/Point.class     # base version, loaded by JDK 8 and any JDK without a higher versioned match
META-INF/versions/9/kettle/sample/Point.class   # loaded instead on JDK >= 9
```
The highest `META-INF/versions/N/` whose `N <= java.specification.version` wins; the base copy is the floor.

## State of the Art

| Old Approach (assumed by 22-CONTEXT.md's framing) | What This Research Measured | Impact |
|--------------|------------------|--------|
| "Operator aliases reuse `OperatorAliasRuntimeBacking` as-is" | Only true for the byte-emission core; the CALLER composition (`mapFunction`'s early-return, `RuntimeBackingSpec`'s spec-building) has never supported an extension-shaped operator and structurally cannot today | Budget a real mapper/emitter plan, not a pure-fixture plan |
| "`contextReceiverTypes` needs an older-kotlinc probe to resolve" | The relevant compiler FLAG (`-Xcontext-receivers`) is hard-rejected by the pinned 2.4.0 compiler; no toolchain trick reaches the legacy shape | Document vacuous satisfaction; skip building a second toolchain |
| "EXTRACT-04 is all new work" | The `@Metadata`-less-class detection half is already shipped (`MetadataModuleExtractor.kt:132`); only the too-new-`mv` module-level diagnostic is missing | Smaller EXTRACT-04 scope than the ROADMAP text alone suggests |
| "MRJAR/signed-jar handling might reuse `TastyAttributionPass`/`RuntimeBackingPass` unchanged" | Both passes match `.tasty`↔`.class` by directory-relative path only — a versioned copy is invisible to them | New `kettle-consumer`-level post-processing step required, confirmed by direct code read |

## Open Questions

1. **Exact bytecode shape for the extension-operator alias forwarder**
   - What we know: the real extension function compiles to a static method with the receiver as parameter 0;
     the alias needs a differently (symbolically) named sibling calling the SAME real method; `Forwarder`
     already supports a differing Scala-visible-name-vs-real-host-name split for a similar reason
     (FIDELITY-10 getters).
   - What's unclear: whether to extend `Forwarder` with NameTransformer encoding, or add a new
     `DefaultReceiverSource` variant to `OperatorAlias` for "receiver is parameter 0, call statically on a
     DIFFERENT (facade) host."
   - Recommendation: prototype both against a real toy fixture in the isolated plan (Pattern 3's plan);
     whichever needs less new enum/data-class surface wins; either way, verify-before-emit against the real
     compiled facade bytes, per the project's established DESCRIPTOR SAFETY RULE.

2. **Whether MRJAR handling needs to replicate runtime-backing bytecode, or only the TASTY attribute**
   - What we know: `TastyAttributionPass.run` patches classes it finds `.tasty` siblings for; runtime backing
     (case-class/enum/plain-accessor synthesis) is a SEPARATE, prior pass (`RuntimeBackingPass`) that also
     only touches base-path classes.
   - What's unclear: for a fixture whose base class ALSO received synthesized runtime-backing methods (e.g. a
     data class or enum with a version-9 MRJAR variant), does the version-9 copy need the SAME synthesized
     methods, or is a plain-class (no runtime backing needed) MRJAR fixture sufficient to satisfy DJAR-04's
     bar?
   - Recommendation: keep the MRJAR fixture to a PLAIN class (no case-class/enum backing needed) to bound
     scope to "patch the TASTY attribute on every version copy" — matches the ROADMAP's literal wording
     ("matching TASTY attribute etc.") without requiring runtime-backing replication logic in the first
     pass; escalate only if the closing-plan gate finds a gap.

3. **Whether the MRJAR/signed-jar "refuse more, ship less" fallback should be pre-emptively scoped, or only
   invoked if the above prove too complex**
   - What we know: 22-CONTEXT.md explicitly pre-blesses refusal as an acceptable close for either shape.
   - What's unclear: whether the closing plan's gate should attempt full support first (current
     recommendation, given this research found no obvious structural blocker beyond "new code needed," not
     "impossible") or scope a time-box.
   - Recommendation: attempt full support (this research found no dead end, only "needs new code" — a
     materially different risk profile than a genuine technical wall); keep refusal as the documented
     fallback per 22-CONTEXT.md, not the default plan.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter 5.14.4 (`gradle/libs.versions.toml`), run via Gradle |
| Config file | Per-module `build.gradle.kts` (`useJUnitPlatform()`); no central JUnit config file |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.<ClassName>"` (per-module unit) |
| Full suite command | `./gradlew build --continue` (both Scala matrix legs, strictly sequential — `-PscalaTestVersion=3.3.8` then default 3.8.4, per this project's own concurrent-Gradle-build hazard discipline) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| EXTRACT-04 (too-new mv) | Exactly one module-level diagnostic on a too-new `mv`, module still extracts | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractor*"` (or a new dedicated test class) | ❌ Wave 0 — new test class needed |
| EXTRACT-04 (too-new mv, end-to-end) | Same policy surfaces correctly through the real `kettle-consumer` pipeline | integration | `./gradlew :kettle-consumer:test --tests "*"` (new test) | ❌ Wave 0 |
| EXTRACT-04 (`@Metadata`-less) | Already passes — regression only | unit | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractor*"` | ✅ existing coverage (`MetadataModuleExtractor.kt:132` already exercised) |
| CPARITY-04 (extension fn, dot-syntax) | Real Scala 3 consumer resolves `point.doubled()`, executes | e2e (rung-3), both legs | `./gradlew :kettle-testkit:test --tests "*ExtensionContextParamProofTest*" -PscalaTestVersion=3.3.8` then default | ❌ Wave 0 — new fixture + test class |
| CPARITY-04 (context param, given/using) | Real Scala 3 consumer resolves `given`/explicit `using`, executes | e2e (rung-3), both legs | same test class as above | ❌ Wave 0 |
| CPARITY-04 (operator alias via extension) | `p1 + p2` resolves and executes via a Kettle-authored extension member, no dependency-class mutation | e2e (rung-3), both legs | same test class, or a dedicated `OperatorAliasExtensionProofTest` given the new-code risk (Pattern 3) | ❌ Wave 0 |
| CPARITY-05 (Mirror, dedicated) | `Mirror.ProductOf`/`Mirror.SumOf` derives and executes, own evidence | e2e (rung-3), both legs | `./gradlew :kettle-testkit:test --tests "*MirrorFormalValidationTest*"` | ❌ Wave 0 — new test class (do not just re-cite `DataEnumSealedProofTest`) |
| DJAR-04 (signed jar) | Assembled successfully into a derived jar, rung-3 executed | e2e (rung-3), both legs | `./gradlew :kettle-consumer:test --tests "*SignedJarAssemblerTest*"` | ❌ Wave 0 — new fixture (real `jarsigner`) + test class |
| DJAR-04 (MRJAR) | Every version-dir copy patched, base+versions consistent, or refused with a diagnostic | integration (+ e2e if scope allows) | `./gradlew :kettle-consumer:test --tests "*MultiReleaseJarAssemblerTest*"` | ❌ Wave 0 — new fixture + test class |

### Sampling Rate
- **Per task commit:** the relevant single-module `--tests` command above.
- **Per wave merge:** the owning module's full test suite (`./gradlew :<module>:test`).
- **Phase gate:** full `./gradlew build --continue` green on BOTH Scala matrix legs, strictly sequential
  (this project's established, non-negotiable v0.3 cross-cutting rule).

### Wave 0 Gaps
- [ ] A new `MetadataModuleExtractor`-level test (or extend an existing one) asserting exactly-one
      module-level diagnostic on a too-new synthetic `mv`, reusing Phase 19's ASM `mv`-patch technique
      (`MetadataFixtures.kt`, test scope) — covers EXTRACT-04.
- [ ] A `kettle-consumer`-level end-to-end test driving the real pipeline over a too-new-`mv` fixture jar —
      covers EXTRACT-04's "wired through the real pipeline" bar.
- [ ] A new fixture Kotlin source set (mirrors `coreFixture`/`dataEnumSealedFixture`) with: a plain extension
      function, a `context(logger: Logger)` function, and an extension `operator fun` — covers CPARITY-04.
- [ ] A rung-3 proof test class for the above fixture, both legs, via `ConsumerJarOracle` — covers CPARITY-04.
- [ ] A dedicated `Mirror`-derivation test class with its OWN fixture/evidence (not a re-cite of
      `DataEnumSealedProofTest`) — covers CPARITY-05.
- [ ] A real self-signed toy jar fixture (via `jarsigner`/`keytool`, `ProcessBuilder`-invoked from a Gradle
      test-fixture step) — covers DJAR-04's signed-jar half.
- [ ] A toy MRJAR fixture (base + `META-INF/versions/9/` API-identical variant) — covers DJAR-04's MRJAR half.
- [ ] New assembler logic in `kettle-consumer/.../DerivedJarAssembler.kt` (or a new sibling file) for
      signature-file stripping + manifest regeneration, and for MRJAR versioned-copy TASTY-attribute
      patching — no test file exists yet because the production code doesn't exist yet.

## Sources

### Primary (HIGH confidence — direct code reads, this research pass)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:1130-1396` — context-parameter
  mapping (already shipped), extension-receiver mapping (already shipped), the operator-alias early-return
  gap (line 1314) and the operator-alias-building block (line 1358+), `OPERATOR_ALIAS_MAP` (line 101).
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataMemberExtractor.kt` — confirms
  `extensionReceiver`/`contextParameters` are FULLY populated today, including the documented, measured
  decision to skip the dead `contextReceiverTypes` fallback.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt`,
  `MetadataReaderCeiling.kt`, `MetadataDiagnostics.kt` — the exact `readLenient` call site and the missing
  version-check wiring point.
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt:132` — the
  ALREADY-SHIPPED `@Metadata`-less-class refusal (EXTRACT-04's second half).
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt` — the refusal-diagnostic
  registry shape.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/OperatorAliasRuntimeBacking.kt`,
  `RuntimeBackingSpec.kt` (lines 1-50, 228-298, 440-537), `TastyAttributionPass.kt`,
  `ModuleFacadeRuntimeBacking.kt` — the root-patch-vs-facade mechanism split, the `Forwarder`/`OperatorAlias`
  data shapes, and the `.tasty`↔`.class` directory-relative-path matching that MRJAR breaks.
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` — the full assemble() pipeline
  signed/MRJAR hygiene must extend.
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/OperatorOverloadAcceptanceTest.kt` — confirms
  every existing operator fixture is class-member-only, never extension-operator.
- `gradle/libs.versions.toml`, `gradle.properties` — pinned `kotlinMetadataJvm = "2.4.0"`,
  `kettleKotlinVersion = "2.4.0"`.
- `kotlin-metadata-jvm-2.4.0-sources.jar` (`kotlin/metadata/jvm/KotlinClassMetadata.kt`,
  `kotlin/metadata/jvm/JvmMetadataVersion.kt`, `kotlin/metadata/OptInMarkers.kt`, `kotlin/metadata/Nodes.kt`)
  — confirms `KotlinClassMetadata.version: JvmMetadataVersion` is public/abstract on every subtype,
  `JvmMetadataVersion : Comparable<JvmMetadataVersion>`, and `contextReceiverTypes`'s
  `@RequiresOptIn(..., ERROR)` gating via `ExperimentalContextReceivers`.
- **This research's own live measurement** (2026-09-05, pinned `kotlin-compiler-embeddable:2.4.0` +
  `kotlin-metadata-jvm:2.4.0`, both from the project's own Gradle dependency cache): compiling
  `context(logger: Logger) fun doStuffNamed(x: Int): Int` and reading the real produced `.class`'s
  `@kotlin.Metadata` confirms `contextParameters=[logger]`, `contextReceiverTypes=[]`; attempting
  `-Xcontext-receivers` on the SAME pinned compiler fails at the CLI level with
  `"experimental context receivers are superseded by context parameters. Remove the '-Xcontext-receivers'
  compiler argument and migrate to the new syntax."` — this is the DEFINITIVE, direct-measurement answer to
  22-CONTEXT.md's flagged open question, HIGH confidence, fully reproducible.
- `.planning/phases/19-consumer-side-feasibility-spike/19-SPIKE-VERDICT.md`,
  `.planning/phases/19-consumer-side-feasibility-spike/19-03-SUMMARY.md`,
  `.planning/phases/20-core-v1-0-surface-parity-from-a-plain-jar/20-03-SUMMARY.md`,
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-03-SUMMARY.md`,
  `.planning/phases/21-data-enum-sealed-derived-jar-assembly/21-04-SUMMARY.md`,
  `.planning/STATE.md`, `.planning/REQUIREMENTS.md`, `.planning/research/PITFALLS.md`,
  `.planning/phases/22-extensions-context-params-mirror-version-skew-policy/22-CONTEXT.md` — all read in
  full for this research pass; see inline citations above for which specific facts came from which document.

### Secondary (MEDIUM confidence — WebSearch, cross-referenced with official specs)
- [JEP 238: Multi-Release JAR Files](https://openjdk.org/jeps/238) — official MRJAR structure
  (`META-INF/versions/N/`, `Multi-Release: true` manifest attribute, highest-`N`-wins resolution).
- [Changes - Shadow Gradle Plugin](https://gradleup.com/shadow/changes/) — community precedent for excluding
  `META-INF/*.SF`/`*.RSA`/`*.DSA` when repackaging a signed jar.
- [Removing signed data from jar via maven-shade-plugin (Apache mail archive)](https://lists.apache.org/thread/glz5n0bj6szy0rcvdw5sngdwwx1b3r3t) —
  confirms the `SecurityException: Invalid signature file digest` failure mode this stripping avoids.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new dependency; every version cited is read directly from the pinned
  `gradle/libs.versions.toml`/`gradle.properties`.
- Architecture (context params, extension functions, EXTRACT-04's stripped-class half): HIGH — direct code
  reads with file:line citations confirming these are already-shipped, unmodified paths.
- Architecture (operator-alias-for-extension gap, MRJAR versioned-copy gap): HIGH confidence that the gap
  exists (direct code read, cross-confirmed by the complete absence of any extension-operator fixture in the
  existing test suite); MEDIUM confidence on the exact recommended fix shape (Open Question 1) — genuinely
  left to implementation-time discretion, two viable designs named.
- `contextReceiverTypes` tension: HIGH — resolved by live, reproducible measurement against the pinned
  toolchain during this research pass, not by inference from documentation.
- Signed-jar/MRJAR mechanics: HIGH for the JVM-level structure (official JEP + direct code read of what
  Kettle's passes do NOT yet handle); MEDIUM for the exact recommended implementation shape (left to
  Claude's Discretion per 22-CONTEXT.md).
- Pitfalls: HIGH — every pitfall traces to either a direct code citation or this research's own measurement.

**Research date:** 2026-09-05
**Valid until:** ~30 days, PROVIDED `kettleKotlinVersion`/`kotlinMetadataJvm` in `gradle/libs.versions.toml`/
`gradle.properties` do not change — the `contextReceiverTypes` and `JvmMetadataVersion` findings are pinned to
kotlinc/`kotlin-metadata-jvm` 2.4.0 specifically; re-verify Finding 1 if either version bumps before this
phase is planned.

---
*Phase: 22-extensions-context-params-mirror-version-skew-policy*
*Researched: 2026-09-05*
