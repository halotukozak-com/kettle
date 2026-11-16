# Phase 220 summary: kettle-runtime interop audit

Delivered `AUDIT.md` (commits 34c1a85cc, ae175ff30): about 95 rows, each compiled with a real `scalac` in the consumer (RAW)
view and the key ones run; roughly 50 work, 8 work with friction, 37 do not. Consumer evidence comes from mockk, ktor-server,
arrow-fx-coroutines, arrow-core, clikt, http4k, kotlinx-serialization, kotest and kotlinx-html; koin and ktor-client showed
nothing beyond known derivation gaps. The April 2026 `KotlinScalaConversion` typeclass was reviewed and re-verified (T1 to T8).

Success criteria: 1 (areas listed) section 2-7; 2 (compiled/run, three verdicts) all tables; 3 (consumer call sites) section 9;
4 (prior art and the October candidates) section 8.

Section 12 re-ran the stdlib facade rows on Scala 3.10.1: scala/scala3#27176 is fixed there (facade calls compile), still open on 3.9.0.

Hand-off to Phase 221 (user checkpoint): the ranked gap list is section 10 and the web page version is the published artifact.
Open decisions are on the dashboard (`runtime-v034-build-set`, `runtime-collection-stance`, `runtime-unit-signature-rule`).
