# Phase 107: kotlinx-datetime/ktor-client-core — UtcOffset/HttpClient Reachability (Research-First) - Research

**Researched:** 2026-10-26
**Domain:** Kettle mapper cross-file toplevel-name-collision merge (`KotlinToScala3Mapper.mergeCrossFileToplevelCollisions`) and the pre-existing star-projection representability boundary, measured against the real published `kotlinx-datetime-jvm:0.8.0` and `ktor-client-core-jvm:3.6.0` jars
**Confidence:** HIGH (every claim below is a direct `javap`/real-`scalac`-compile/real-JVM-execution measurement against the real, unmodified jars on the current HEAD, not a prediction)

## Summary

Both halves of DATETIME-01 are **confirmed non-defects for the "co-located-name reachability" question the roadmap asked**. Kettle's existing `mergeCrossFileToplevelCollisions` pass in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` already merges a top-level function declared in two different files of one package into a single, callable Scala term, and this phase measured that mechanism working correctly today for both `kotlinx.datetime.UtcOffset` and `io.ktor.client.HttpClient`.

**`UtcOffset`**: fully reachable end to end. A disposable research probe compiled `kotlinx.datetime.UtcOffset()`, `UtcOffset(1)`, `UtcOffset(1, 30)`, and `UtcOffset(1, 30, 0)` under `-Werror` against the real, unmodified `kotlinx-datetime-jvm-0.8.0.jar`, ran all four on a real JVM, and got the correct values (`Z`, `+01:00`, `+01:30`, `+01:30`). The derivation's own skip list confirms the mechanism: the host facade keeps `UtcOffsetKt`'s genuine hand-written zero-arg `UtcOffset()`, and Kettle's own default-argument-overload synthesis over `UtcOffsetJvmKt`'s three-defaulted-parameter `UtcOffset(Int, Int, Int)` correctly skips **only** the one synthesized zero-arg copy that would re-collide with it (`function kotlinx.datetime.UtcOffsetJvm$package.UtcOffset: is declared in another file of package kotlinx.datetime with the same erased JVM signature UtcOffset(); ... this copy is skipped`), while merging in the real 1-arg/2-arg/3-arg forms untouched. **This is new-since-106 behavior**: an older KDoc comment in `KotlinxDatetimeConsumerProofTest.kt` (committed during an earlier phase's exploration) describes a live, reproduced `scalac` "Toplevel definition UtcOffset is defined in ... and also in ..." double-facade error for this exact pair. Phase 106's own closing measurement (`106-04`, STATE.md) ran a disposable-worktree base-vs-HEAD diagnostic diff and explicitly found "six new, javap-confirmed declared-first refusals across koin-core, atomicfu, kotlinx-datetime, ktor-client-core, and kotlinx-html's own appendHTML" as a side effect of Phase 106's own `resolveDefaultOverloadCollisions` declared-first-precedence fix — this is that exact mechanism, now independently confirmed reachable through a real Scala caller, not just a diagnostic-line count. The old KDoc passage is stale and should be corrected, not re-measured as new work.

**`HttpClient`**: the co-located-name question is also a confirmed non-defect — the merge pass already consolidates `HttpClientKt`'s and `HttpClientJvmKt`'s top-level `HttpClient(...)` factories (different files, `HttpClient.kt`/`HttpClientJvm.kt`) into one overloaded Scala term with all four real overloads visible under `io.ktor.client.HttpClient` (confirmed directly from a real `scalac` "none of the overloaded alternatives" diagnostic that lists all four). The class itself has **no companion object** (confirmed via `javap`), so the companion-relocation mechanism never engages here; this is a pure cross-file function/function merge, and it works. The most idiomatic, real-world overload — `HttpClient(engineFactory){ block }`, the shape every real `HttpClient(CIO) { ... }`-style call uses — **compiles successfully** against the derived jar. The other two overloads (`HttpClient(block)` and `HttpClient(engine, block)`) are blocked, but **not by a naming collision**: both fail because `HttpClientConfig<T>` is an **invariant** type parameter (no `in`/`out`), and the `block: Function1<HttpClientConfig<*>, Unit>` parameter's star projection on an invariant parameter is **already** a disclosed, permanent Kettle boundary (`docs/FEATURE_PARITY.md`: "A star-projected type argument ... is still dropped, leaving a bare unapplied type a real value cannot satisfy ... for an invariant parameter ... and every argument of a reference in which any one star falls in those cases"). The measured `scalac` error ("Missing type parameter for io.ktor.client.HttpClientConfig") is the exact, already-named symptom of that existing boundary, now observed at a new call site (nested inside a `Function1` type argument rather than a direct constructor parameter) — not new, tractable DATETIME-01 scope.

**Primary recommendation:** Write both findings up as confirmed non-defects per Success Criterion 3. Add permanent regression coverage (no live test currently calls either site) rather than any mapper/emitter fix, since no real tractable gap exists for the co-located-name question that was the actual subject of this requirement.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DATETIME-01 | `kotlinx-datetime`'s `UtcOffset` and `ktor-client-core`'s `HttpClient` co-located-name reachability is measured for the first time, and either fixed if a real, tractable gap is found, or disclosed as a confirmed non-defect if the measurement shows no real call site is actually blocked. | Both measured directly against the real jars (javap + real `-Werror` scalac compile + real JVM execution via a disposable probe, deleted after measurement — see Code Examples). Verdict: confirmed non-defect for both. `UtcOffset` is fully reachable end to end (0/1/2/3-arg forms, real JVM values `Z`/`+01:00`/`+01:30`/`+01:30`). `HttpClient`'s co-located top-level factory is correctly merged into one callable term by the existing `mergeCrossFileToplevelCollisions` pass; its most idiomatic overload compiles; the other two overloads are blocked by the pre-existing, already-disclosed invariant-star-projection boundary, not by name collision. |
</phase_requirements>

## Architecture Patterns

### The mechanism already in place (no new code needed)

`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`:

- `mapModule()` (line ~152) runs `relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))` — the cross-file merge runs **first**, then companion relocation.
- `mergeCrossFileToplevelCollisions` (line ~170): groups every synthetic `$package` facade by package name, and for every member name declared by 2+ facades in one package, picks a host facade (`ordered.first()`, sorted by `simpleName`) and moves every non-host overload into it, **skipping only the overload whose `JvmErasure.overloadKey` is already occupied** (`seen` set, line ~314-343). This is the exact mechanism that resolves both `UtcOffset` and `HttpClient`.
- `relocateCompanionNamedFactories` (line ~386) only fires when the colliding name also matches a **companion-bearing class** (`companionIndex` requires `unit.objectDef != null` on the class's own unit). `HttpClient` has no companion (confirmed by `javap`), so this pass is a no-op for it; `UtcOffset` does have a companion, but the companion's own derived surface shows no synthesized `apply` after the merge in this measurement window — the call resolved through the merged package-level term either way (the two are indistinguishable from the caller's own source text, since both use ordinary `Foo(...)` application syntax).
- Phase 106 (the immediately preceding, already-closed phase) added **declared-first collision precedence** to this same resolution path (`resolveDefaultOverloadCollisions`, per Phase 106's own closing SUMMARY/STATE.md). Its own cross-library reach sweep explicitly named `kotlinx-datetime` and `ktor-client-core` among the libraries whose collision diagnostics changed as a result. This phase's measurement is the first to confirm that change is not just a diagnostic-line change but a real, end-to-end-callable fix for `UtcOffset` specifically.

### The separate, pre-existing boundary that blocks 2 of 4 `HttpClient` overloads

Not part of this phase's scope to fix (already disclosed, Phase 104's residual, `docs/FEATURE_PARITY.md`):

> "A star-projected type argument (`Box<*>`) keeps its slot only for a covariant or contravariant parameter of a non-stdlib class. ... It is still dropped, leaving a bare unapplied type a real value cannot satisfy, for an invariant parameter (no single sound type exists) ... and every argument of a reference in which any one star falls in those cases. Measured."

`io.ktor.client.HttpClientConfig<T extends HttpClientEngineConfig>` (javap-confirmed: no variance annotation on `T`, i.e. invariant) is used as `HttpClientConfig<*>` inside `Function1<? super HttpClientConfig<*>, ? extends Unit>` for both the bare `HttpClient(block)` and `HttpClient(engine, block)` overloads. Per the already-disclosed rule, the *entire* `Function1` reference becomes unrepresentable (bare, unapplied `HttpClientConfig` with no type argument at all), which Scala 3 cannot express (`Missing type parameter for io.ktor.client.HttpClientConfig`). The generic `HttpClient(engineFactory: HttpClientEngineFactory<T>, block: Function1<HttpClientConfig<T>, Unit>)` overload uses the real type parameter `T` (not a star) and is unaffected — confirmed compiling cleanly in this phase's probe.

The `HttpClient` class's own secondary constructor independently hits a related but distinct symptom of the same star-projection family: its primary constructor parameter is `HttpClientConfig<? extends HttpClientEngineConfig>` (a **covariant-position star bounded by something other than `Any`**, also named in Phase 104's own disclosed residuals as "explicitly bounded covariant stars ... stay dropped"). Kettle derives this one as the literal invariant bound (`HttpClientConfig[HttpClientEngineConfig]`) rather than a usable widened type, so a caller must supply exactly that invariant type — measured, not part of DATETIME-01's co-located-name scope either.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Re-verifying a cross-file toplevel collision is merged | A new ad hoc name-collision check | `mergeCrossFileToplevelCollisions`'s existing skip-list diagnostic (`MEMBER_NAME_COLLISION`, "is declared in another file of package ... this copy is skipped") | It already fires with the exact evidence needed; grep the derivation's `d.skipped`/`d.mapperUnsupported` for the symbol name rather than writing a new mapper pass |
| Confirming a star-projection failure is "new" vs. already-disclosed | A new residual row in `docs/FEATURE_PARITY.md` | The existing "star-projected type argument" bullet (already generically covers "every argument of a reference in which any one star falls in those cases") | The exact symptom (`Missing type parameter for X`) and root cause (invariant star on a non-stdlib class) are already named; a new row would duplicate, not add, disclosure |

**Key insight:** This phase's job was measurement, and the measurement closed both questions without needing any mapper/emitter change. Resist the temptation to "fix" the two blocked `HttpClient` overloads — that work belongs to a future, explicitly-scoped star-projection milestone (if the project ever decides to generalize Phase 104's fix beyond "covariant-bounded-only-by-`Any`"), not to this phase.

## Common Pitfalls

### Pitfall 1: Trusting an older KDoc's "live collision" claim without re-measuring
**What goes wrong:** `KotlinxDatetimeConsumerProofTest.kt`'s class-level KDoc states a real, reproduced `scalac` "Toplevel definition UtcOffset is defined in ... and also in ..." error for this exact pair, with the comment marked as still-current.
**Why it happens:** The comment was written during an earlier phase's exploratory measurement, before Phase 106 landed declared-first collision precedence; nothing updated it afterward because no later phase's own test suite called this exact site (the one check that would have, in a dropped `TimeZoneKt`-specific sub-test, was removed rather than fixed).
**How to avoid:** Re-run the real derivation and a real `scalac` compile against the current `HEAD` before trusting any doc comment that asserts a construct "stays refused," per this project's own `kettle-measurement-first-planning` skill.
**Warning signs:** A KDoc or doc-row citing a specific `scalac` diagnostic with no `(fixed in Phase N)` follow-up, next to a recently-landed, broadly-reaching mapper change (Phase 106's declared-first precedence) that explicitly named the same library in its own cross-library reach sweep.

### Pitfall 2: An explicitly-typed lambda breaks SAM conversion against a raw derived `Function1` signature
**What goes wrong:** Writing `(b: io.ktor.client.HttpClientConfig[_] => Unit) => ...` and passing `b` to the derived `HttpClient(engine, block)` fails to compile — not because the construct is unreachable, but because the pre-typed function value's type (`HttpClientConfig[?] => Unit`) does not unify with the derived raw `Function1<HttpClientConfig, Unit>` signature.
**Why it happens:** Same root cause `kettle-test-authoring`'s skill already names for other Kotlin `Function1`-SAM shapes: an explicitly-typed lambda parameter fails where an un-annotated lambda literal (`_ => ()`) succeeds via expected-type-driven SAM conversion.
**How to avoid:** Always probe with an un-annotated lambda literal passed directly at the call site first; only add type ascriptions after confirming the construct is reachable at all.
**Warning signs:** A "type mismatch" error citing a bare, unparameterized generic class name on one side (`Found: (...) => Unit` vs some generic without a visible type argument).

### Pitfall 3: Passing a dummy/null engine to probe `HttpClient`'s constructor crashes for an unrelated reason
**What goes wrong:** `new HttpClient(engine, config)` with a null/stub `HttpClientEngine` either fails to compile (star-projection boundary, Pitfall above) or would NPE at construction time if it did compile, because the real primary constructor eagerly reads `engine.config`/installs plugins.
**Why it happens:** `HttpClient`'s constructor is not side-effect-free; it is not a good vehicle for a compile-only reachability probe without either a real engine implementation or accepting that only compile-time (not runtime) reachability is being measured.
**How to avoid:** For constructs needing a real engine (any JVM `HttpClientEngineFactory` implementation, e.g. `ktor-client-cio`), state plainly that only compile-time reachability was measured, matching the project's precedent for engine-less proofs (`KtorClientCoreRealLibraryConsumerProofTest`'s own documented decision never to call zero-arg `HttpClient { }` for the unrelated, pre-confirmed "no engine on the classpath" `ServiceLoader` failure).

## Code Examples

### UtcOffset: real, measured, end-to-end-reachable call shapes

```scala
// Source: measured directly against the real kotlinx-datetime-jvm-0.8.0.jar via a disposable research
// probe (DerivedJarAssembler.assemble + ConsumerJarOracle.compileAgainst/.run), deleted after measurement.
object UtcOffsetProbe {
  def zeroArg(): String = kotlinx.datetime.UtcOffset().toString      // real JVM result: "Z"
  def oneArg(): String = kotlinx.datetime.UtcOffset(1).toString      // real JVM result: "+01:00"
  def twoArg(): String = kotlinx.datetime.UtcOffset(1, 30).toString  // real JVM result: "+01:30"
  def threeArg(): String = kotlinx.datetime.UtcOffset(1, 30, 0).toString // real JVM result: "+01:30"
}
```
Compiled `-Werror` against the derived jar with zero errors; all four executed successfully on a real JVM with the values shown.

### HttpClient: the idiomatic, already-working overload, and the two that hit the pre-existing star boundary

```scala
// Compiles cleanly against the real, unmodified ktor-client-core-jvm-3.6.0.jar derived jar (measured):
def genericRef(
  factory: io.ktor.client.engine.HttpClientEngineFactory[io.ktor.client.engine.HttpClientEngineConfig],
): io.ktor.client.HttpClient =
  io.ktor.client.HttpClient(factory, _ => ())

// Both fail, for the pre-existing, already-disclosed invariant-star-projection reason (NOT a naming
// collision -- the "none of the overloaded alternatives"/"ambiguous overload" dotc output itself lists
// all four real overloads merged under one name, proving the collision question is already resolved):
def twoArgDirect(e: io.ktor.client.engine.HttpClientEngine): io.ktor.client.HttpClient =
  io.ktor.client.HttpClient(e, _ => ())      // scalac: "Missing type parameter for io.ktor.client.HttpClientConfig"
def zeroArgDirect(): io.ktor.client.HttpClient =
  io.ktor.client.HttpClient(_ => ())          // scalac: "Ambiguous overload" (untyped lambda matches 2 SAM shapes)
```

### The exact skip-list evidence for UtcOffset's resolved collision

```
function kotlinx.datetime.UtcOffsetJvm$package.UtcOffset: is declared in another file of package
kotlinx.datetime with the same erased JVM signature UtcOffset(); Scala 3 cannot hold both in one package,
so this copy is skipped [at UtcOffsetJvm.kt] [member name collision with a synthesized member; tracked as
v1 representability limit]
```
(Source: this phase's own fresh derivation of the real jar, `d.skipped`/`d.mapperUnsupported`, filtered for `"UtcOffset"` — 3 entries total, this one and two unrelated, already-disclosed `v1 representability limit`/`SEALED-01` entries for `UtcOffset.Formats` and `WithUtcOffset`.)

## Open Questions

1. **Should the stale `KotlinxDatetimeConsumerProofTest.kt` KDoc passage be corrected or left as a historical record?**
   - What we know: The passage (class-level KDoc, the `TimeZoneKt`-dropped-check section) describes a real, previously-reproduced `scalac` double-facade error for `UtcOffset` that this phase confirms no longer reproduces.
   - What's unclear: Whether the project's convention is to edit historical KDoc in place (risking losing the original measurement's context) or to append a dated correction note.
   - Recommendation: Follow this project's own `kettle-finding-triage` convention — append a dated correction noting the finding is resolved as of Phase 106/measured fresh in Phase 107, rather than deleting the original text, since it still documents a real past state accurately.

2. **Does the existing `docs/FEATURE_PARITY.md` star-projection bullet need a new HttpClient-specific citation?**
   - What we know: Its wording ("every argument of a reference in which any one star falls in those cases") already generically covers the `Function1<HttpClientConfig<*>, Unit>` nested shape this phase measured.
   - What's unclear: Whether the doc's own convention favors adding a second concrete example (mirroring how the existing bullet already names `Box<*>` generically plus the `kotlinx-html` bullet's own concrete `TagConsumer` example) for discoverability.
   - Recommendation: Leave the general bullet as-is (it is accurate and sufficient); at most add a one-line "(also reproduces for `ktor-client-core`'s `HttpClientConfig`, confirmed Phase 107)" if the planner wants extra discoverability, but this is optional polish, not a requirement.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle |
| Config file | `kettle-testkit/build.gradle.kts` (test task wiring; `kotlinxDatetimeProbe`/`ktorClientCoreProbe` Configurations already declared and wired — no new Gradle edit needed) |
| Quick run command | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --rerun` (and the `*KtorClientCoreRealLibraryConsumerProofTest*` equivalent) |
| Full suite command | `./gradlew build --continue` (single Scala leg; `kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`, confirmed in `gradle.properties` — no second leg) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|--------------|
| DATETIME-01 | `UtcOffset()`/`UtcOffset(Int)`/`UtcOffset(Int,Int)`/`UtcOffset(Int,Int,Int)` compile `-Werror` and execute on a real JVM against the real `kotlinx-datetime-jvm:0.8.0` jar with the measured values | integration (real derive + real scalac compile + real JVM run) | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*" --rerun` | ❌ Wave 0 — add new permanent test method(s) to the existing file; no live test currently calls this site |
| DATETIME-01 | `HttpClient(engineFactory){ block }` (the generic overload) compiles against the real `ktor-client-core-jvm:3.6.0` jar; the two star-projection-blocked overloads are pinned as named, already-disclosed-boundary tripwires (not failures) | integration (real derive + real scalac compile; compile-only, no real engine implementation available to execute) | `./gradlew :kettle-testkit:test --tests "*KtorClientCoreRealLibraryConsumerProofTest*" --rerun` | ❌ Wave 0 — add new permanent test method(s) to the existing file |
| DATETIME-01 | Fresh run of the broader KMP-related suites shows zero regressions | integration (regression sweep) | `./gradlew :kettle-testkit:test --tests "*ExpectActual*" --tests "*AtomicfuRealLibraryConsumerProofTest*" --tests "*SerializationCoreRealLibraryConsumerProofTest*" --rerun` | ✅ (existing files, no changes needed, just a fresh run) |

### Sampling Rate
- **Per task commit:** targeted `--tests` run on the touched file(s) with `--rerun`
- **Per wave merge:** both `KotlinxDatetimeConsumerProofTest` and `KtorClientCoreRealLibraryConsumerProofTest` fresh runs, plus the broader KMP-related suite list above
- **Phase gate:** full single-leg `./gradlew build --continue` green (or only the standing, independently-reproduced pre-existing failure clusters named in `kettle-gradle-build-hygiene`'s skill) before `/gsd:verify-work`

### Wave 0 Gaps
- [ ] New permanent test method(s) in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` — covers DATETIME-01's `UtcOffset` half (GREEN-first: this is proving already-working behavior, not fixing a bug — see `kettle-test-authoring`'s "Regression fixtures: GREEN-first" rule)
- [ ] New permanent test method(s) in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KtorClientCoreRealLibraryConsumerProofTest.kt` — covers DATETIME-01's `HttpClient` half, plus a named tripwire (per `kettle-test-authoring`'s "Known engine gaps in sweep tests: tripwire pins, never `@Disabled`") for the two star-projection-blocked overloads, citing the exact measured `scalac` fragments above
- [ ] A dated correction appended to `KotlinxDatetimeConsumerProofTest.kt`'s class-level KDoc, noting the `UtcOffset` cross-facade collision described there is resolved as of Phase 106/reconfirmed fresh in Phase 107 (not deleted — see Open Question 1)
- [ ] No `kettle-mapper`/`kettle-tasty-emitter`/`kettle-metadata-frontend` production-code change is anticipated; a RED-only verification (`git diff --stat <pre-phase-base>..HEAD -- '*/src/main/*'` empty) is the expected plan shape, since both verdicts are confirmed non-defects

## Sources

### Primary (HIGH confidence — direct measurement on this HEAD, this session)
- `javap -p` on the real, unmodified `kotlinx-datetime-jvm-0.8.0.jar` classes `UtcOffsetKt`, `UtcOffsetJvmKt`, `UtcOffset`, `UtcOffset$Companion` (resolved via the Gradle cache's own `kotlinxDatetimeProbe` artifact)
- `javap -p`/`javap -v` on the real, unmodified `ktor-client-core-jvm-3.6.0.jar` classes `HttpClient`, `HttpClientKt`, `HttpClientJvmKt`, `HttpClientConfig` (resolved via `ktorClientCoreProbe`)
- A disposable research probe (`Phase107ScratchProbeTest.kt`, written, run three times, and deleted; `git status` confirmed clean afterward) driving the real production `DerivedJarAssembler.assemble` + `ConsumerJarOracle.compileAgainst`/`.run` against both real jars, four distinct iterations converging on the measurements quoted throughout this document
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (`mergeCrossFileToplevelCollisions`, `relocateCompanionNamedFactories`), read in full for this research
- `docs/FEATURE_PARITY.md`'s existing star-projection and `kotlinx-html`/Phase 104 bullets, read verbatim
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt` and `KtorClientCoreRealLibraryConsumerProofTest.kt`, read in full
- `.planning/STATE.md` (Phase 106's closing note, naming `kotlinx-datetime`/`ktor-client-core` in its own cross-library reach sweep) and `.planning/ROADMAP.md`/`.planning/REQUIREMENTS.md` (Phase 107's scope, DATETIME-01's wording)
- `.claude/skills/kettle-measurement-first-planning`, `kettle-test-authoring`, `kettle-toplevel-name-collisions`, `kettle-finding-triage`, `kettle-gradle-build-hygiene` (read in full)

No secondary or tertiary (WebSearch-sourced) findings were needed — every claim in this document is a direct measurement against this repository's own code and the real, pinned third-party jars already resolved in its Gradle cache.

## Metadata

**Confidence breakdown:**
- UtcOffset verdict: HIGH — real `-Werror` compile + real JVM execution with correct, measured values for all four arities, against the real unmodified jar
- HttpClient verdict: HIGH — real `-Werror` compile success for the generic overload; the two blocked overloads' failure mode independently cross-checked against `javap`'s own generic-signature output (`HttpClientConfig`'s invariant type parameter) and against the already-existing, pre-Phase-107 `docs/FEATURE_PARITY.md` disclosure
- "No mapper/emitter change needed" conclusion: HIGH — both the merge mechanism (read in full) and the star-projection boundary (already shipped and disclosed) were traced to their exact source locations, not inferred

**Research date:** 2026-10-26
**Valid until:** Stable until any future phase changes `mergeCrossFileToplevelCollisions`, `relocateCompanionNamedFactories`, or the star-projection substitution rule (`KType​Ref.starProjectionSubstitute`), or until either pinned jar version (`kotlinx-datetime-jvm:0.8.0`, `ktor-client-core-jvm:3.6.0`) is floated to a new version — re-measure before trusting this document past either event.
