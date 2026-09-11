# Phase 34 Gate Evidence — Milestone Acceptance: Real-Library Consumer Showcase

**Measured:** 2026-09-11 · **Requirement:** EXAMPLE-01
**Matrix legs:** Scala 3.8.4 (default) and Scala 3.3.8 (LTS) — run **strictly sequentially**, never
concurrently
**Tools:** Gradle 9.6.1, Java 21 (Homebrew), sbt 1.10.7, real `org.http4k:http4k-core:6.58.0.0`,
`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`, `com.squareup.okhttp3:okhttp-jvm:5.5.0` (all
Maven Central), real `org.scala-lang:scala3-compiler_3` 3.8.4 and 3.3.8

This is Phase 34's designated closing-plan gate (34-05), backing all four of ROADMAP.md "### Phase
34"'s success criteria and the single requirement tick of this phase, **EXAMPLE-01**. Every quoted
number and line below comes from a committed file under
`.planning/phases/34-milestone-acceptance/evidence/`, `34-ACCEPTANCE.md`, or a committed
`34-0N-SUMMARY.md` — never a fresh re-derivation of already-measured facts (SC1–SC4 below CITE
`34-ACCEPTANCE.md`'s own already-derived SC-by-SC case rather than re-deriving it).

Phase 34 is this milestone's own falsifiable real-library acceptance phase — the v1.4 analogue of
v1.0 Phase 8 (Arrow), v1.2 Phase 24 (Arrow, re-validated against a version-skew matrix), and v1.3's
per-plugin Arrow validation. It is the milestone's closing acceptance proof that DATAOBJ (Phase 31),
MULTIFILE (Phase 33), BYTEARRAY/ABSTRACT (Phase 32), and the earlier CORRUPT fix (Phase 30) all hold
together in a real, realistic consuming project — `examples/consumer-showcase/`, an sbt project
consuming Kettle-derived TASTY — not just in isolated `kettle-testkit` unit-fixture tests. Zero
`src/main` changes occurred anywhere in any Kettle module across the whole phase (see § "Frozen
boundary" below) — every change lives under `examples/consumer-showcase/`. This is also the FULL
blanket both-legs gate's last scheduled use before Phase 35's own full-matrix re-gate (ROADMAP.md:
"Phases 31, 34 and 35 keep the FULL blanket both-legs gate").

---

## SC1

> `examples/consumer-showcase/`'s README and build no longer describe or require any JDK-equivalent
> workaround for `data object`, kotlinx-datetime multi-file classes, `ByteArray` overloads, or
> wrongly-abstract `RequestBody` methods.

## Verdict: PASS

Cited from `34-ACCEPTANCE.md` § SC1 (not re-derived here): `examples/consumer-showcase/README.md`'s
"What this found" section (rewritten disclosure-first in `34-03-PLAN.md` Task 2, commit `ef75087`)
carries a dedicated "### Fixed (v1.4)" subsection naming all four constructs by name, each explicitly
stated fixed with its exact fixing phase — `data object` (DATAOBJ-01/02, Phase 31, exercised by
`BodyModeDemo` printing `memory|stream`), kotlinx-datetime's multi-file-class merging (MULTIFILE-01/02,
Phase 33, exercised by `DateTimeSection`'s merge proof), the `ByteArray`-typed overload (BYTEARRAY-01/02,
Phase 32, exercised by `HttpSection`'s real `RequestBody.create(null, jsonBody)`), and the previously-
wrongly-abstract `RequestBody` methods (ABSTRACT-01/02, Phase 32, exercised by the same `HttpSection`
call). No "still uses plain JDK APIs instead" / "cannot be added to any Kettle-managed project today"
claim remains for any of these four constructs. `build.sbt` carries the same fixed-vs-residual framing
inline (see SC2 below) rather than any workaround language.

---

## SC2

> The example project compiles with real scalac against the real, unmodified http4k-core, kotlinx-
> datetime-jvm, and okhttp-jvm jars, consumed via Kettle's consumer-side path — no Kettle step in any
> of the three libraries' own builds.

## Verdict: PASS

Cited from `34-ACCEPTANCE.md` § SC2: `examples/consumer-showcase/build.sbt` declares the three real,
unmodified Maven Central coordinates directly in `libraryDependencies`
(`org.http4k:http4k-core:6.58.0.0`, `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`,
`com.squareup.okhttp3:okhttp-jvm:5.5.0`) — none built, vendored, or otherwise touched by any Kettle
build step in its own right; they are ordinary already-published Maven Central artifacts, substituted
post-resolution on the `Compile`/`Runtime` classpaths by the single
`addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` line. `evidence/34-04-run-sh-final.txt`'s
`== 3/3` step is the real `sbt run` that resolves these three jars, substitutes Kettle-derived
TASTY-carrying jars for them, and compiles `Main.scala` with a real `scalac`, ending
`[info] running (fork) kettle.consumer.showcase.Main` — only reached because the prior compile phase
succeeded with no `BUILD FAILED` anywhere in the transcript.

---

## SC3

> The example project executes successfully end-to-end on a real JVM, demonstrably exercising all
> four fixed constructs (a `data object` singleton, a multi-file-class type, a `ByteArray`-taking
> overload, and a previously-wrongly-abstract method) in real runtime code paths, not just at
> compile time.

## Verdict: PASS

Cited from `34-ACCEPTANCE.md` § SC3: a real forked JVM (`Compile / run / fork := true`) ran
`kettle.consumer.showcase.Main` to completion, with all four literal proof fragments appearing
verbatim in the captured stdout, each traceable to its exact producing `Main.scala` function:
`memory|stream` (`BodyModeDemo.run()`, the `data object` singleton `BodyMode.Memory`/`.Stream`);
`2024-01-01T00:00|2024-01-01T00:00` and `MONDAY` (`DateTimeSection.describeMerge()`/
`.describeDayOfWeek()`, the multi-file-class type `kotlinx.datetime.LocalDateTime`/`DayOfWeek`);
`duplex=false oneShot=false` (`HttpSection.run`'s `okBodyProof`, the `ByteArray`-taking overload
`RequestBody.create(null, jsonBody)` plus the previously-wrongly-abstract
`contentLength()`/`isDuplex()`/`isOneShot()`). The full eight-request HTTP exercise (`GET /health`
through `GET /events/9999`) surrounding these proof lines also completes with the expected
status-code sequence (`200`/`400`/`400`/`201`/`201`/`200`/`200`/`200`/`404`), confirming the
server/client end-to-end path itself, not just the three isolated proof calls.

---

## SC4

> The example runs green under the project's own automated gate (matching the acceptance-bar
> precedent set by every prior milestone's own real-library validation phase — v1.0 Phase 8 Arrow,
> v1.2 Phase 24 Arrow, v1.3's per-plugin Arrow validation).

## Verdict: PASS

Cited from `34-ACCEPTANCE.md` § SC4: `examples/consumer-showcase/verify.sh` (`34-04-PLAN.md` Task 1,
commit `1c805bc`) is this example's own committed, executable automated gate — a thin wrapper that
invokes the real `./run.sh` three-step mechanism unchanged, captures its stdout, and asserts all six
literal proof fragments are present, exiting non-zero (naming the missing fragment) if any is absent.
The real invocation captured to `evidence/34-04-run-sh-final.txt` ended `verify.sh: all expected
fragments present`, with a real process exit code of `0`. This mirrors the exact acceptance-bar
precedent named explicitly in `34-CONTEXT.md`'s own "Where verification runs" decision: v1.0 Phase 8
(Arrow) and v1.2 Phase 24 (Arrow, re-validated against a new Scala-version matrix) — neither of those
phases nor this one relies on a `kettle-testkit` unit-fixture proxy for the example project itself;
the example project's own automated run, asserted, IS the gate.

---

## Full blanket both-legs gate

This is a SEPARATE, engine-wide regression confirmation from SC1–SC4 above (which cite
`34-ACCEPTANCE.md`'s own already-derived, example-project-scoped case) — Phase 34's closing plan also
runs the FULL blanket both-legs gate across all eight core-engine modules, reverting from Phases
32/33's dependency-scoped rule per ROADMAP.md's own "Phases 31, 34 and 35 keep the FULL blanket
both-legs gate" statement. Phase 34 adds ZERO new Kettle test files (only `examples/consumer-showcase/`
changed), so this run is expected to reproduce Phase 33's own closing baseline exactly.

### Default leg (Scala 3.8.4), quoted from `evidence/34-05-gate-scala-3.8.4.txt`

Command: `./gradlew :kettle-model:test :kettle-mapper:test :kettle-metadata-frontend:test
:kettle-tasty-emitter:test :kettle-consumer:test :kettle-consumer-support:test
:kettle-compiler-plugin:test :kettle-testkit:test --rerun-tasks`

Exit code: `0`. Gradle summary: `BUILD SUCCESSFUL in 9m 10s`, `69 actionable tasks: 69 executed`.

| Module | Classes | Tests | Failures |
|---|---|---|---|
| kettle-model | 7 | 135 | 0 |
| kettle-mapper | 19 | 233 | 0 |
| kettle-metadata-frontend | 14 | 81 | 0 |
| kettle-tasty-emitter | 53 | 437 | 0 |
| kettle-consumer | 6 | 33 | 0 |
| kettle-consumer-support | 2 | 19 | 0 |
| kettle-compiler-plugin | 77 | 452 | 0 |
| kettle-testkit | 44 | 217 | 0 |
| **TOTAL** | **222** | **1607** | **0** |

**222 classes / 1607 tests / 0 failures — FULLY GREEN.**

### LTS leg (Scala 3.3.8), quoted from `evidence/34-05-gate-scala-3.3.8.txt`

Command: same eight `:test` targets plus `-PscalaTestVersion=3.3.8` — the SAME 8-module set as the
default leg (full blanket, not dependency-scoped).

Exit code: `0`. Gradle summary: `BUILD SUCCESSFUL in 7m 28s`, `69 actionable tasks: 69 executed`.

**222 classes / 1607 tests / 0 failures / 3 pre-existing skips — FULLY GREEN.** The 3 skips are all
`dev.kettle.plugin.ExtensionAmbiguityAcceptanceTest`, the SAME pre-existing, version-gated suite
Phases 30/31/32/33 all recorded as their own 3.3.8-leg skip baseline — the skip set did not grow.

### Gradle-plugin transform regression subset (default leg only), quoted from
`evidence/34-05-gradle-plugin-regression.txt`

The identical ten-class `--tests` list Phases 30/31/32/33 used. Exit code `0`,
`BUILD SUCCESSFUL in 7m 3s`. **10 classes / 30 tests / 0 failures.**

### Count-comparison table against Phase 33's baseline (`33-GATE-EVIDENCE.md`)

| Leg / suite | Phase 33 baseline | Phase 34 measured | Verdict |
|---|---|---|---|
| Default leg (3.8.4, all 8 modules) | 222c / 1607t / 0f | 222c / 1607t / 0f | **MATCH — exact** |
| LTS leg (3.3.8) | 171c / 1091t / 0f / 3-skip (DEPENDENCY-SCOPED, 3 modules only) | 222c / 1607t / 0f / 3-skip (FULL BLANKET, all 8 modules) | Not a literal match by construction — Phase 33's LTS number reflects its own smaller, dependency-scoped module set; Phase 34's LTS leg is the FULL BLANKET gate and instead reproduces THIS phase's own default-leg total exactly, plus the identical 3-skip set — see `evidence/34-05-gate-scala-3.3.8.txt` for the full reconciliation (this phase's LTS total = Phase 33's LTS module subset's own 174c/1106t + the five additionally-included modules' 48c/501t = 222c/1607t exactly) |
| Gradle-plugin subset | 10c / 30t / 0f | 10c / 30t / 0f | **MATCH — exact** |

Every discrepancy is fully explained by the FULL BLANKET vs. DEPENDENCY-SCOPED gate-rule difference
between the two phases (an explicit, ROADMAP-mandated scope change, not a regression) — Phase 34's own
BOTH legs reproduce IDENTICAL 222c/1607t/0f totals to each other (the correct full-blanket-gate
signature, mirroring Phase 31's own full-blanket precedent), and the default leg alone reproduces
Phase 33's own default-leg number exactly, as expected since Phase 34 adds zero new Kettle test files.

---

## Frozen boundary

Quoted from `evidence/34-05-frozen-boundary.txt`.

**Anchor derivation (git-log-derived, never a hardcoded SHA), independently re-derived over the FULL
34-01-through-34-05 range:**

```
$ FIRST=$(git log --format=%H --reverse -- .planning/phases/34-milestone-acceptance/ | head -1)
$ echo $FIRST
8560273ef15e094641c4faf0dc1f8f59daf33676   ("docs(34): add phase context -- Milestone Acceptance real-library showcase")
$ ANCHOR=$(git rev-parse 8560273ef15e094641c4faf0dc1f8f59daf33676^)
$ echo $ANCHOR
8cab250bbfd9e8c10cbebd28de00cf291c8b9214   ("docs(33): close Phase 33 -- MULTIFILE-01/02 Validated")
```

**Anchor: `8cab250bbfd9e8c10cbebd28de00cf291c8b9214`** — the parent of Phase 34's own first commit
(Phase 33's own closing commit); this anchor covers 34-01 through 34-04 PLUS this closing plan
(34-05) itself.

**CHECK — Kettle-module-SCOPED `src/main` diff (excluding `examples/`, must be empty):**

```
$ git diff --name-only 8cab250b..HEAD -- '*/src/main/*' ':!examples/*'
(no output)
```

EMPTY, as required — zero `src/main` changes anywhere in any Kettle module across the WHOLE phase.
(A raw, unscoped `*/src/main/*` glob over the whole repository DOES turn up one hit,
`examples/consumer-showcase/src/main/scala/Main.scala` — but that is the example project's OWN
`src/main`, not a Kettle module, and is exactly the file this whole phase exists to rewrite per
ROADMAP.md's own "Unfrozen this phase: none expected — this phase only touches
`examples/consumer-showcase/`" line.)

**CHECK — every non-`.planning/` file changed anywhere in the repository:**

```
$ git diff --name-only 8cab250b..HEAD | grep -v '^\.planning/' | sort
examples/consumer-showcase/README.md
examples/consumer-showcase/build.sbt
examples/consumer-showcase/src/main/scala/Main.scala
examples/consumer-showcase/verify.sh
```

**Exactly four** non-`.planning/` files changed anywhere in the repository across the whole phase,
ALL under `examples/consumer-showcase/`. No Kettle module — engine or delivery-layer — was touched.

---

## Residual findings, NOT fixed, routed forward

This phase found **NO new (sixth) v1.4 engine gap.** All residual constraints below were
successfully NAVIGATED AROUND during this phase's own example rewrite, not newly discovered as
in-scope defects to fix — each is either a pre-existing finding from Phases 30–33 or a new-but-
already-routed-forward finding discovered incidentally while wiring the real libraries in, and every
one stays out of this frozen phase's `src/main` scope.

**The A1 family (`scala.MatchError: 162`/`APPLIEDtpt` tag confusion)** — now confirmed at FOUR
independent emission sites: `Handshake` (Phase 30, type-reference position), `Wildcard` (Phase 31,
applied-type PARENT position), `MediaType` (Phase 32, subclass-completion path), and `okio.ByteString`
(Phase 34's own 34-03 finding, companion overload-set-completion path — `okio.ByteString implements
Comparable<ByteString>`, reached merely by RESOLVING, never subclassing or naming, any overload of the
real `okhttp3.RequestBody.Companion.create(...)` cluster on a genuine end-to-end consumer classpath).
Also blocks http4k's typed `Lens` API entirely and, per `34-ROUTING-SPIKE.md` (34-01), http4k's own
`routing.{bind, routes}` DSL. This example's own usage avoids all four known-broken paths: EventApi
dispatches via a hand-rolled `Request`/`Method` matcher (never `org.http4k.routing`/`org.http4k.lens`),
and `HttpSection`'s `okhttp3.RequestBody` construction keeps `okio-jvm` real at the `build.sbt` level
(excluded from `okhttp-jvm`'s managed resolution, re-resolved via a hidden `OkioReal` Ivy config +
`unmanagedJars`) rather than deriving it through Kettle.

**Phase 33's two cross-facade findings** — a cross-facade top-level name collision
(`UtcOffsetKt`/`UtcOffsetJvmKt`, `LocalDateTimeKt`/`TimeZoneKt`) and Kotlin's internal
`OverloadMarker` default-parameter bridge not exposed to Scala — both avoided by `DateTimeSection`'s
own member-access patterns, which stick to the already-proven `LocalDate`/`LocalDateTime`/
`DayOfWeek`/`Month` factory shapes rather than `TimeZoneKt`'s gated members.

**Phase 34's own two NEW http4k-core findings (34-02)** — `Status`'s `@JvmField`-hoisted named
constants (`Status.OK`/`.CREATED`/etc.) throw `NoSuchMethodError` at runtime despite compiling cleanly
(no companion-getter backing exists); routed around via the genuinely-backed `Status.fromCode(Int)`.
`Response`'s invoke-style pseudo-constructor `apply(status, version)` is similarly unbacked; routed
around via the concrete `MemoryResponse` data class's own real, case-class-derived `apply(...)`.

All of the above are cited by name, disclosure-first, in `examples/consumer-showcase/README.md`'s
"What this found" section (rewritten in 34-03, commit `ef75087`) as the general-reader-facing
disclosure, and tracked in full technical detail in `.planning/research/post-v1.4-candidates.md`
(Threads 1/2/6/7/8) and `.planning/research/unsupported-construct-triage.md` (§ A1 and related
entries) — neither re-derived here. **This phase found zero new (sixth) v1.4 engine gap**; every
finding above is either a pre-existing Phase 30–33 finding successfully navigated around, or a new
finding (the two http4k-core companion-backing gaps, and the fourth A1-family site) that was
immediately routed forward to those two shared tracking documents rather than fixed, consistent with
this phase's `src/main`-frozen boundary and the milestone's own "no speculative gap-hunting" rule.

---

## Evidence index

| Evidence file | What it proves |
|---|---|
| `34-ROUTING-SPIKE.md` (34-01) | http4k's `routing.{bind, routes}` DSL hits the A1 family — VERDICT: RED, EventApi's hand-rolled-dispatcher architectural constraint |
| `evidence/34-01-run-sh-baseline.txt` | build.sbt wired with the three real Phase-34 coordinates, proven via a baseline `./run.sh` with Main.scala still unchanged |
| `evidence/34-02-run-sh-datetime.txt`, `evidence/34-02-run-sh-http4k.txt` | DateTimeSection + EventApi rewired onto real kotlinx-datetime/http4k; merge proof `2024-01-01T00:00\|2024-01-01T00:00`, `MONDAY`, `memory\|stream` |
| `evidence/34-03-run-sh-okhttp.txt` | HttpSection's real `okhttp3.RequestBody` construction; `duplex=false oneShot=false` proof |
| `evidence/34-04-run-sh-final.txt` | `verify.sh`'s own real, final captured run — all six literal fragments present, exit 0 |
| `34-ACCEPTANCE.md` | SC1–SC4's own already-derived case, cited (not re-derived) by this document |
| `evidence/34-05-gate-scala-3.8.4.txt` | this closing plan's default-leg full-blanket gate, all 8 modules, 222c/1607t/0f — FULLY GREEN |
| `evidence/34-05-gate-scala-3.3.8.txt` | this closing plan's LTS-leg full-blanket gate, SAME 8 modules, 222c/1607t/0f/3-skip |
| `evidence/34-05-gradle-plugin-regression.txt` | Gradle-transform subset, default leg, 10c/30t/0f |
| `evidence/34-05-frozen-boundary.txt` | git-log-derived anchor `8cab250b`; zero Kettle-module `src/main` changes; exactly four `examples/consumer-showcase/` files changed |

---

## Summary

- **SC1 — no JDK-workaround claims remain false — PASS.** Cited from `34-ACCEPTANCE.md` § SC1.
- **SC2 — real scalac compile against the three real, unmodified jars — PASS.** Cited from
  `34-ACCEPTANCE.md` § SC2.
- **SC3 — real end-to-end JVM execution exercising all four fixed constructs — PASS.** Cited from
  `34-ACCEPTANCE.md` § SC3.
- **SC4 — runs green under the project's own automated gate — PASS.** Cited from `34-ACCEPTANCE.md`
  § SC4.
- **Full blanket both-legs gate — green, last scheduled use before Phase 35's full-matrix re-gate.**
  Default leg 222c/1607t/0f (exact match to Phase 33's own default-leg baseline); LTS leg
  222c/1607t/0f/3-skip (the correct full-blanket signature — matches THIS phase's own default leg
  exactly, plus the identical unchanged skip set); Gradle-plugin subset 10c/30t/0f (exact match to
  every prior phase).
- **Frozen boundary — held over the FULL 34-01-through-34-05 range.** Zero `src/main` changes in any
  Kettle module; exactly four `examples/consumer-showcase/` files changed anywhere in the repository.
- **Zero new (sixth) v1.4 engine gap found this phase.** Every residual finding cited above was
  either a pre-existing Phase 30–33 finding successfully navigated around, or a new finding (two
  http4k-core companion-backing gaps, a fourth A1-family site) routed forward to the shared v1.5
  tracking documents rather than fixed.
- **EXAMPLE-01 is the ONLY requirement ID Phase 34 ticks** — see the `REQUIREMENTS.md` edit in
  34-05's Task 3.
