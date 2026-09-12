---
phase: 34
slug: milestone-acceptance
created: 2026-09-11
---

# Phase 34 — Acceptance: ROADMAP Success Criteria vs. Real Captured Evidence

This document maps each of `ROADMAP.md`'s four Phase 34 success criteria, verbatim, to the specific captured
evidence that satisfies it. `34-05-PLAN.md` (the closing plan) cites this document rather than re-deriving
the SC-by-SC case.

---

## SC1

> `examples/consumer-showcase/`'s README and build no longer describe or require any JDK-equivalent
> workaround for `data object`, kotlinx-datetime multi-file classes, `ByteArray` overloads, or
> wrongly-abstract `RequestBody` methods.

## Verdict: PASS

`examples/consumer-showcase/README.md`'s "What this found" section (rewritten disclosure-first in
`34-03-PLAN.md` Task 2, commit `ef75087`) contains a dedicated "### Fixed (v1.4)" subsection listing all four
constructs by name, each explicitly stated fixed and naming the exact fixing phase:

- **`data object`** — "DATAOBJ-01/02, **Phase 31**" — "Exercised here at runtime by `BodyModeDemo`: the exact
  `BodyMode.Memory`/`.Stream` pattern match prints `memory|stream`."
- **Kotlin's JVM multi-file-class merging** (kotlinx-datetime) — "MULTIFILE-01/02, **Phase 33**" —
  "Exercised here at runtime by `DateTimeSection`: the common-part 7-`Int` factory and the JVM-part
  `java.time.Month` factory both resolve to the SAME merged `LocalDateTime`."
- **`kotlin.ByteArray`-typed parameter poisoning overload resolution** — "BYTEARRAY-01/02, **Phase 32**" —
  "Exercised here at runtime by `HttpSection`: every `POST` constructs a real `okhttp3.RequestBody` via
  `RequestBody.create(null, jsonBody)`."
- **Concrete methods wrongly marked abstract** (`RequestBody.contentLength()`/`.isDuplex()`/`.isOneShot()`) —
  "ABSTRACT-01/02, **Phase 32**" — "Exercised here at runtime by the same `HttpSection` call."

No occurrence of any "still uses plain JDK APIs instead" / "cannot be added to any Kettle-managed project
today" claim remains for any of these four constructs (confirmed by `34-03-SUMMARY.md`'s own Self-Check: the
old "http4k-core cannot be added to any Kettle-managed project today" and "almost none of
kotlinx-datetime-jvm's public surface can be used today" claims are gone). `build.sbt` carries the same
fixed-vs-residual framing inline (see SC2 below) rather than any workaround language.

---

## SC2

> The example project compiles with real scalac against the real, unmodified http4k-core, kotlinx-
> datetime-jvm, and okhttp-jvm jars, consumed via Kettle's consumer-side path — no Kettle step in any of
> the three libraries' own builds.

## Verdict: PASS

`examples/consumer-showcase/build.sbt` (wired in `34-01-PLAN.md` Task 2) declares the three real,
unmodified Maven Central coordinates directly in `libraryDependencies`:

```scala
"org.http4k" % "http4k-core" % "6.58.0.0",
"org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.8.0",
"com.squareup.okhttp3" % "okhttp-jvm" % "5.5.0" exclude ("com.squareup.okio", "okio-jvm"),
```

None of these three coordinates is built, vendored, or otherwise touched by any Kettle build step in its own
right — they are ordinary already-published Maven Central artifacts, substituted post-resolution on the
`Compile`/`Runtime` classpaths by the single `addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)` line
(`project/plugins.sbt`), exactly the "no producer-side step" pitch `README.md`'s own opening paragraph states.

The captured `evidence/34-04-run-sh-final.txt` transcript's `== 3/3` step is the real `sbt run` that resolves
these three jars, substitutes Kettle-derived TASTY-carrying jars for them, and compiles `Main.scala` with a
real `scalac`:

```
== 3/3: resolving real Arrow / kotlinx-datetime / http4k / OkHttp, substituting, compiling, running ==
...
[info] Kettle: cache hit [compile] http4k-core-6.58.0.0.jar -> c305daad5d0baad625c1afd93186dc488bef2afecd0dc6001552622dc6c360cb-0.1.0-SNAPSHOT-3.3.8.jar
[info] Kettle: cache hit [compile] kotlinx-datetime-jvm-0.8.0.jar -> ee44b51f8977c2f51d575299a4fc6782ab3700eba4cfc7fad548cced1543936a-0.1.0-SNAPSHOT-3.3.8.jar
[info] Kettle: cache hit [compile] okhttp-jvm-5.5.0.jar -> 234194a04aac54858df0a750d243af7b2e39df5e4eb86e9912043ad33a9f9a52-0.1.0-SNAPSHOT-3.3.8.jar
[info] running (fork) kettle.consumer.showcase.Main
```

`[info] running (fork) kettle.consumer.showcase.Main` is only reached because `sbt run`'s prior compile
phase (real `scalac` against these three derived jars plus the real, unmanaged `arrow-core-jvm`/
`kotlin-stdlib`/`okio-jvm` jars) succeeded with no `BUILD FAILED` anywhere in the transcript.

---

## SC3

> The example project executes successfully end-to-end on a real JVM, demonstrably exercising all four
> fixed constructs (a `data object` singleton, a multi-file-class type, a `ByteArray`-taking overload, and
> a previously-wrongly-abstract method) in real runtime code paths, not just at compile time.

## Verdict: PASS

`evidence/34-04-run-sh-final.txt`'s `== 3/3` step ends with `[success] Total time: 3 s, completed Sep 11,
2026, 9:02:38 AM` and no `BUILD FAILED` anywhere in the transcript — a real forked JVM (`Compile / run /
fork := true`) ran `kettle.consumer.showcase.Main` to completion. All four literal proof fragments appear
verbatim in the captured stdout, each traceable to the exact `Main.scala` function that produces it:

| Literal fragment (verbatim from `evidence/34-04-run-sh-final.txt`) | Producing function | Fixed construct |
|---|---|---|
| `memory|stream` | `BodyModeDemo.run()` | `data object` singleton (`org.http4k.core.BodyMode.Memory`/`.Stream`) — DATAOBJ-01/02 |
| `2024-01-01T00:00\|2024-01-01T00:00` | `DateTimeSection.describeMerge()` | multi-file-class type (`kotlinx.datetime.LocalDateTime`, common + JVM factories merged) — MULTIFILE-01/02 |
| `MONDAY` | `DateTimeSection.describeDayOfWeek()` | multi-file-class type (`kotlinx.datetime.DayOfWeek` factory) — MULTIFILE-01/02 |
| `duplex=false oneShot=false` | `HttpSection.run`'s `okBodyProof` (inside its `post` closure) | `ByteArray`-taking overload (`okhttp3.RequestBody.create(null, jsonBody)`) + previously-wrongly-abstract methods (`contentLength()`/`isDuplex()`/`isOneShot()`) — BYTEARRAY-01/02 + ABSTRACT-01/02 |

The exact captured lines:

```
[info] === data object proof (BodyMode.Memory/.Stream via real http4k-core) ===
[info] memory|stream
[info] === date/time (real org.jetbrains.kotlinx:kotlinx-datetime-jvm) ===
[info] now in Europe/Warsaw -> 2026-09-11T09:02:37.794375 | merge proof: 2024-01-01T00:00|2024-01-01T00:00 | DayOfWeek proof: MONDAY
[info] okhttp3.RequestBody proof (ByteArray overload + previously-abstract methods) -> cl=75 duplex=false oneShot=false
```

Each is reached via a real runtime code path (a real pattern match against a real derived `data object`, a
real derived-JVM-facade factory call, a real derived companion-object overload resolution and method
invocation) — none is a compile-time-only reference. The full eight-request HTTP exercise (`GET /health`
through `GET /events/9999`) surrounding these three proof lines also completes with the expected status-code
sequence (`200`/`400`/`400`/`201`/`201`/`200`/`200`/`200`/`404`), confirming the server/client end-to-end path
itself, not just the three isolated proof calls, runs successfully.

---

## SC4

> The example runs green under the project's own automated gate (matching the acceptance-bar precedent set
> by every prior milestone's own real-library validation phase — v1.0 Phase 8 Arrow, v1.2 Phase 24 Arrow,
> v1.3's per-plugin Arrow validation).

## Verdict: PASS

`examples/consumer-showcase/verify.sh` (`34-04-PLAN.md` Task 1, commit `1c805bc`) is this example's own
automated gate: a thin, committed, executable wrapper that invokes the real `./run.sh` three-step mechanism
unchanged, captures its stdout, and asserts all six literal proof fragments are present, exiting non-zero
(naming the missing fragment) if any is absent. The real invocation captured to
`evidence/34-04-run-sh-final.txt` ended:

```
verify.sh: all expected fragments present
```

with a real process exit code of `0` (`EXIT_CODE=0`, captured directly from the shell that ran it).

This mirrors the exact acceptance-bar precedent `34-CONTEXT.md`'s own "Where verification runs" decision
names explicitly: **v1.0 Phase 8** (Arrow — the milestone that established "a real `sbt`/example-project run,
output captured and asserted, is this project's own acceptance mechanism for a real-library consumer
example") and **v1.2 Phase 24** (Arrow, re-validated against a new Scala-version matrix under the same
real-run acceptance bar). Neither of those phases nor this one relies on a `kettle-testkit` unit-fixture
proxy for the example project itself — the example project's own automated run, asserted, IS the gate, for
all three phases alike.

---

## Summary

| SC | Verdict |
|---|---|
| SC1 — no JDK-workaround claims remain false | PASS |
| SC2 — real scalac compile against the three real, unmodified jars | PASS |
| SC3 — real end-to-end JVM execution exercising all four fixed constructs | PASS |
| SC4 — runs green under the project's own automated gate | PASS |

All four ROADMAP Phase 34 success criteria are satisfied by real, captured, reproducible evidence.
`34-05-PLAN.md` may cite this document directly when ticking `EXAMPLE-01`.
