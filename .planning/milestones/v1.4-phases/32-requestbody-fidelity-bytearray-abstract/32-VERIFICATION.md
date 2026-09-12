---
phase: 32-requestbody-fidelity-bytearray-abstract
verified: 2026-09-10T00:00:00Z
status: passed
score: 4/4 success criteria verified
re_verification: no (lightweight independent re-check, not a re-run of the full dependency-scoped gate)
---

# Phase 32: RequestBody Fidelity — ByteArray Overloads & Abstract/Concrete Flags — Verification Report

**Phase Goal:** `okhttp3.RequestBody`'s full overloaded `create(...)` factory cluster is callable end-to-end,
and its concrete/final methods are correctly marked non-abstract in derived TASTY.
**Verified:** 2026-09-10
**Status:** PASS
**Mode:** Lightweight independent re-check (per task instructions) — not a re-run of the full both-legs gate,
which already ran twice this phase (once RED-then-fixed, once clean RETRY) and is fully documented in
`32-GATE-EVIDENCE.md`. This verification spot-checks the claims against the actual codebase and re-runs one
targeted, fast test class on the default leg only.

## Summary Verdict

**PASS.** All four ROADMAP.md Phase 32 success criteria are genuinely achieved by the code, not merely
claimed by the SUMMARY/GATE-EVIDENCE documents. The four claimed `src/main` engine files were independently
re-diffed against the git-log-derived anchor and match exactly. The real-okhttp consumer proof test
(`RequestBodyConsumerProofTest`) is a real, non-trivial test — real unmodified `okhttp-jvm:5.5.0` jar, real
`DerivedJarAssembler`, real scalac compile via `ConsumerJarOracle.compileAgainst`, real JVM execution via
`ConsumerJarOracle.run` — not a typecheck-only stub. It was independently re-run (not just read) on the
default leg during this verification and passed 6/6, matching the gate's own claim. The routed-forward
`okhttp3.MediaType` `APPLIEDtpt`/162 finding genuinely blocks only the real-okhttp-subclass half of
ABSTRACT-02's proof, and that gap is explicitly and transparently disclosed in both the gate document and the
test's own KDoc — it is not silently hiding a BYTEARRAY or ABSTRACT regression (both bugs' mechanisms are
independently proven elsewhere: BYTEARRAY-02 fully on real okhttp via method 3's real-overload-cluster
execution; ABSTRACT-02's real-library half via ASM ground truth + a synthetic subclass that mirrors
`RequestBody`'s exact method shapes through the same, unbranched emitter code path). No contradiction found
between REQUIREMENTS.md's "Validated" claims and the actual evidence.

## Goal Achievement

### Observable Truths (derived from ROADMAP.md's 4 success criteria, verbatim)

| # | Truth (ROADMAP SC) | Status | Evidence |
|---|---|---|---|
| 1 | A `kotlin.ByteArray`-typed parameter derives to a resolvable TASTY reference, confirmed by a real fixture compiling+executing on a real JVM | VERIFIED | `Scala3TypeMapping.kt`'s 8-entry `PRIMITIVE_ARRAY_ELEMENTS` table (read directly, lines 164-174, 418-419) maps all 8 Kotlin primitive-array types to `scala.Array[<elem>]`; `32-03-bytearray-green-scala-3.8.4.txt` records real executed values `s:hello\|b:3\|i:4` and `1\|2\|3\|4\|5\|6\|7\|8`, plus a byte-level name-table proof that `kotlin`/`<X>Array` names are absent post-fix |
| 2 | A regression fixture with multiple overloads of the same name, one previously broken, confirms ALL remain callable after the fix — real scalac + real JVM | VERIFIED | Re-run during this verification: `RequestBodyFixtureTest` 6/6 GREEN, `RequestBodyConsumerProofTest` 6/6 GREEN (fresh, default leg, this session). Method 3 (`every RequestBody create overload resolves and is callable`) drives 6 real, Kotlin-metadata-visible `create(MediaType?, ...)` overloads (3 byte[]-taking + 2 non-byte[]) to real JVM execution `5\|5\|5\|5\|5` |
| 3 | Concrete methods with real bodies, and `final` methods, are emitted non-abstract in derived TASTY — `javap`-style + real Scala subclass compile | VERIFIED | `Scala3TreePickler.kt`'s `defDef()`/`valDef()` (read directly, lines ~539-648) conditionally write a `UNITconst` placeholder rhs iff `!isAbstract`, and an explicit `ABSTRACT` flag iff `isAbstract`; `isAbstract` is threaded from `Scala3Tree.kt`'s new fields through `KotlinToScala3Mapper.kt`'s `mapFunction`/`mapProperty`. `AbstractFlagGroundTruthTest` (13 tests, `kettle-tasty-emitter`) mechanically proves this byte-exact; the synthetic `RequestBodyFixtureTest` subclass compiles clean implementing only the genuinely-abstract members and is still rejected when a genuinely-abstract one is omitted (anti-vacuity) |
| 4 | Real, unmodified `okhttp-jvm`'s `RequestBody` companion: every overload resolves+callable, and `contentLength`/`isDuplex`/`isOneShot`/`sha256` confirmed non-abstract matching real `javap`, via real scalac+JVM | VERIFIED | `RequestBodyConsumerProofTest` method 1 re-measures the real jar with ASM (15 `create` overloads / 7 byte[]-taking / 7 `create$default` bridges — corrects a research-prose "6"; 6-method abstract/final table exact match to REQUIREMENTS.md's ABSTRACT-02 wording); method 3 executes the real overload cluster (`5\|5\|5\|5\|5`); the real-subclass half of the "compiles" proof is honestly disclosed as blocked by a pre-existing, unrelated `okhttp3.MediaType` v1.5 defect and carried instead by the synthetic fixture + ASM — not silently substituted |

**Score:** 4/4 truths verified.

### Required Artifacts (the 4 claimed `src/main` files)

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `kettle-mapper/.../Scala3TypeMapping.kt` | 8-entry `PRIMITIVE_ARRAY_ELEMENTS` table + lookup | VERIFIED | Read directly — table present at lines 164-174, wired into `toScala3` at line 419 |
| `kettle-mapper/.../KotlinToScala3Mapper.kt` | `isAbstract` threaded into `mapFunction`/`mapProperty` | VERIFIED | `isAbstract = fn.isAbstract` (line 1412), `isAbstract = prop.isAbstract` (line 1530) |
| `kettle-model/.../Scala3Tree.kt` | New `isAbstract` field on `Scala3DefDef`/`Scala3ValDef` | VERIFIED | `val isAbstract: Boolean = false` present on both classes (lines 343, 445) with KDoc explaining default rationale |
| `kettle-tasty-emitter/.../Scala3TreePickler.kt` | Conditional placeholder-rhs + explicit `ABSTRACT` flag in `defDef()`/`valDef()`/`mutableSetterDefDef()` | VERIFIED | All three write sites present and read directly (lines 561, 645, 682); explicit flag writes at 587/648 |

All four artifacts are wired (not orphaned) — confirmed by the golden-byte-movement audit (`32-GOLDEN-MOVEMENT.md`: 9 moved assertions, all `PLACEHOLDER_RHS_INSERTED`, `UNEXPECTED: 0`) and by `AbstractFlagGroundTruthTest`'s 13 passing byte-equality guards.

### Key Link Verification

| From | To | Via | Status | Details |
|---|---|---|---|---|
| `KFunctionDecl.isAbstract`/`KPropertyDecl.isAbstract` (extraction) | `Scala3DefDef.isAbstract`/`Scala3ValDef.isAbstract` (model) | `KotlinToScala3Mapper.mapFunction`/`mapProperty` | WIRED | Direct read confirms threading; no `kettle-metadata-frontend` change needed since extraction already captured the fact correctly (measured, not assumed, per 32-RESEARCH.md and confirmed by frozen-boundary CHECK 1) |
| `Scala3DefDef.isAbstract` (model) | TASTY `UNITconst`/`ABSTRACT` bytes (emitter) | `Scala3TreePickler.defDef()`/`valDef()` | WIRED | Direct read of the conditional writes; independently confirmed by `AbstractFlagGroundTruthTest` |
| `kotlin.ByteArray` (KTypeRef) | `scala.Array[Byte]` (Scala3TypeRef) | `Scala3TypeMapping.toScala3` via `PRIMITIVE_ARRAY_ELEMENTS` | WIRED | Direct read; independently confirmed by real JVM execution in `RequestBodyFixtureTest`/`RequestBodyConsumerProofTest` |
| `RequestBodyConsumerProofTest` | real `okhttp-jvm:5.5.0` jar + real scalac + real JVM | `DerivedJarAssembler.assemble` + `ConsumerJarOracle.compileAgainst`/`.run` | WIRED | Confirmed by reading the test file directly — no mocking, no typecheck-only shortcut; re-run fresh during this verification, 6/6 GREEN |

### Requirements Coverage

| Requirement | Source Plan | Description (paraphrased) | Status | Evidence |
|---|---|---|---|---|
| BYTEARRAY-01 | 32-03 | `ByteArray` no longer produces unresolvable TASTY ref; broken overload no longer poisons siblings | SATISFIED | `Scala3TypeMapping.kt` table; real dotc semantics confirmed (no extra "sibling protection" code needed, and none was added — correctly, since the fix is purely making the reference resolvable) |
| BYTEARRAY-02 | 32-02/32-03/32-06 | Real okhttp `RequestBody.create(...)` cluster resolves+callable | SATISFIED | `RequestBodyConsumerProofTest` method 3, real-executed `5\|5\|5\|5\|5`, re-confirmed fresh this session |
| ABSTRACT-01 | 32-04 | Concrete/final methods emitted non-abstract in TASTY | SATISFIED | `Scala3TreePickler.kt` conditional writes; `AbstractFlagGroundTruthTest` 13/13 |
| ABSTRACT-02 | 32-02/32-04/32-06 | Real okhttp's `contentLength`/`isDuplex`/`isOneShot`/`sha256` confirmed non-abstract | SATISFIED | ASM ground truth (method 1) + synthetic real-scalac subclass (`RequestBodyFixtureTest`); real-okhttp-subclass half honestly disclosed as blocked by the unrelated, pre-existing, routed-to-v1.5 `MediaType`/162 defect, not silently substituted |

No orphaned requirements found — REQUIREMENTS.md maps exactly these 4 IDs to Phase 32 and all 4 appear in plan frontmatter (32-06's `requirements-completed`).

### Anti-Patterns Found

None. Grepped all four changed `src/main` files for `TODO|FIXME|XXX|HACK|PLACEHOLDER|not implemented|stub` —
every match is either legitimate KDoc prose describing the TASTY `UNITconst` placeholder-rhs mechanism (the
actual, deliberate fix) or unrelated pre-existing code (`TastyBuffer` address-patch placeholders). No stub
returns, no empty handlers, no console-log-only implementations.

### Frozen-Boundary Spot-Check (independently re-derived, not merely read)

```
$ git log --format=%H --reverse -- .planning/phases/32-requestbody-fidelity-bytearray-abstract/ | head -1
d5a04963c799c6991d0943e55fa41690b37ebd1a
$ git rev-parse d5a04963c799c6991d0943e55fa41690b37ebd1a^
9a28460da1542274600cdae3d266c86f41e556ae
$ git diff --stat 9a28460da..HEAD -- <8 frozen src/main paths>
(no output)
$ git diff --name-only 9a28460da..HEAD -- '*/src/main/*'
kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt
kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
```

Exact match to `32-GATE-EVIDENCE.md`'s own claim — 8 frozen paths empty diff, exactly 4 changed files across
exactly 3 modules (`kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`). `kettle-metadata-frontend` is
confirmed byte-unchanged, matching the claim that extraction already carried the abstract/final fact
correctly.

### Fresh Targeted Test Re-Run (this verification session, default leg only)

```
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.RequestBodyConsumerProofTest" \
                                 --tests "dev.kettle.testkit.consumer.RequestBodyFixtureTest" -q
```
Exit 0. Parsed JUnit XML:
- `RequestBodyConsumerProofTest`: tests="6" skipped="0" failures="0" errors="0"
- `RequestBodyFixtureTest`: tests="6" skipped="0" failures="0" errors="0"

Matches the gate document's claimed 6/6 + 6/6. (Transiently-regenerated evidence `.txt` files under
`evidence/` from this re-run were `git checkout`-restored to their originally-committed content, per the
same discipline the phase's own plans established — no unintended file changes remain from this
verification; `git status --porcelain` is clean of `.planning` changes.)

### `190bcc7` Diagnostic-Wording Fix — Spot-Checked, Not Just Trusted

Read the commit diff directly: it broadens two `MediaType` blocker-pinning assertions from matching only
`"okhttp3/MediaType.tasty"` to matching either that or `"okhttp3/MediaType.class"`, while still requiring
`scala.MatchError: 162` AND the MediaType-specific filename — a legitimate broadening (accommodating real
cross-version diagnostic wording), not a weakening that could mask an unrelated failure. Confirmed the
3.3.8-leg evidence file (`32-02-okhttp-abstract-anti-vacuity-scala-3.3.8.txt`) genuinely shows the real dotc
3.3.8 diagnostic naming `okhttp3/MediaType.class` (not `.tasty`) — the fix responds to a real, observed,
different string, not a fabricated one.

### MediaType/162 Blocker — Confirmed to Block Only What It Claims

Read `RequestBodyConsumerProofTest` methods 5/6 directly: both assert (a) the subclass genuinely fails
(`assertFalse(result.success)`), (b) the failure is EXACTLY `scala.MatchError: 162` on `MediaType`, and (c)
the output contains no `kotlin.type.*` (BYTEARRAY conflation guard). This mechanically prevents the MediaType
blocker from silently absorbing a BYTEARRAY or ABSTRACT regression — if either bug resurfaced, the
non-conflation assertion or the exact-failure-signature assertion would fail loudly. The real-library
subclass-compiles half of ABSTRACT-02 is the one and only thing genuinely not provable against real okhttp in
this phase, and that gap is proven by an independent, uniform mechanism (ASM ground truth of the real
bytecode + a synthetic fixture exercising the identical, unbranched emitter code path) rather than silently
skipped.

### Human Verification Required

None. All four success criteria are backed by real scalac compiles and real JVM executions, independently
re-run and confirmed during this verification, not merely visual/UX judgments.

### Gaps Summary

No gaps found. The one honestly-disclosed limitation — ABSTRACT-02's real-okhttp-subclass proof being
pre-empted by the pre-existing, unrelated `okhttp3.MediaType` `APPLIEDtpt`/162 defect (routed to v1.5) — is
transparently documented in both `32-GATE-EVIDENCE.md` and the test's own KDoc, is not a Phase 32 regression
(engine byte-identical to Phases 30/31 in this respect), and does not block or mask verification of either
BYTEARRAY-01/02 or ABSTRACT-01/02, both of which have independent, real, non-substitutable proof paths.

---

_Verified: 2026-09-10_
_Verifier: Claude (gsd-verifier)_
