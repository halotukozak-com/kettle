# Arrow derivation surface measurement on merged main

Ref: origin/main 72fccf2015d23976a5f2a9519f7f650245d4e65a (measured 2026-11-20). Script: gsd-dashboard/measure-arrow.sh, run once per Scala leg with GRADLE_EXTRA=-PscalaTestVersion=<leg>.

| Leg | Consumer emitted/rejected (28 lanes) | Plugin-source emitted/rejected | All lines emitted/rejected | scalac whole-surface members total/ok/failed/unreferenced | Smoke packages: ok / no-candidate / exited |
|---|---|---|---|---|---|
| 3.3.9 | 278 / 123 | 39 / 50 | 317 / 173 | 4891 / 2933 / 73 / 1885 | 34 / 11 / 1 (46 packages) |
| 3.9.0 | 278 / 123 | 39 / 50 | 317 / 173 | 4812 / 2958 / 0 / 1854 (collectors: scalac crash) | 34 / 11 / 1 |
| 3.10.1 | 278 / 123 | 39 / 50 | 317 / 173 | 4812 / 2958 / 0 / 1854 (collectors: scalac crash) | 34 / 11 / 1 |

scalac errors in consumer lines: 3.3.9 = 73 (46 scalac-unparsed "Error while emitting", 27 Error, e.g. "type Atomic takes type parameters"); 3.9.0 and 3.10.1 = 0 failed members, but module arrow-collectors recorded SCALAC_ERROR java.lang.AssertionError "Bad superClass for class Collectors" (whole-surface check did not complete for that module).

Smoke: 11 no-candidate packages, 1 exited (arrow.continuations SuspendApp, exit 0), 34 ok, 0 threw/linkage/compile-failed. No-candidate reasons: arrow.core same-shape-overload x46; arrow.core.raise param Raise x11; arrow.fx.coroutines.await CoroutineScope x2 and context-parameters x1; arrow.optics.dsl same-shape-overload x58 and PTraversal x6; arrow.optics.regex PTraversal x5; arrow.optics.regex.dsl PTraversal x2; arrow.optics KProperty1 x4 and KClass x1; arrow.continuations.ktor same-shape-overload x17 and ResourceScope x2; arrow.raise.ktor.server.routing interface-or-trait-only; arrow.raise.ktor.server.resources and arrow.platform.test no public callable member.

Build tools (identical on all legs, plus one retry): gradle failed, sbt failed, mill launcher-missing. Gradle: configuration of the sample consumer build hit HTTP 429 resolving org.jetbrains.kotlin:kotlin-stdlib:2.4.21 from repo.maven.apache.org. sbt: HTTP 429 for repo1.maven.org sbt-1.10.7.pom. Both still 429 on the retry.

## Correction (2026-11-20, after the follow-up)

The consumer totals above (278 / 123) sum every measured consumer lane, including the two optics plugin jars that the census marks `informational` since 8a9fc776f. Excluding them the comparable figures are consumer 239 / 122 (26 lanes), all lines 278 / 172, informational 39 / 1: identical to the previous measurement, so there was no engine movement. The build-tool lanes were re-run afterwards on 3.10.1 through the mirror and pass for Gradle, sbt and Mill (see 235-MEASUREMENT-FOLLOWUP-2026-11-20.md).
