# Reified marker census (plan 05)

Evidence only. Scanner: `151-reified-census/ReifiedScan.java` (ASM, jars read by entry name through the zip API, nothing extracted or executed). Aggregation: `151-reified-census/summarize.py` over the committed per-jar TSVs. Reproduce: `java -cp asm-9.10.1.jar:asm-tree-9.10.1.jar ReifiedScan.java <label> <jar> > <label>.tsv`, then `python3 summarize.py`.

## Method

A method is counted when its bytecode still holds `Intrinsics.reifiedOperationMarker(op, name)` (markers are resolved away at every concrete call site, so a surviving marker identifies a reified inline declaration or a regenerated lambda body). Operation kinds come from the integer constant before the call: 0 NEW_ARRAY, 1 AS (CHECKCAST), 2 SAFE_AS, 3 IS (INSTANCEOF), 4 JAVA_CLASS (class literal), 5 ENUM_REIFIED, 6 TYPE_OF. Verdicts:

- SIMPLE: only IS, AS, SAFE_AS, JAVA_CLASS markers (delegation to another reified call is recorded in `inlinedCallees` and is simple when the callee is).
- NONSIMPLE:TYPE_OF: a `typeOf`/`nullableTypeOf` marker (needs a full generic `KType`; a `Class`-taking variant cannot carry it).
- NONSIMPLE:crossinline-lambda: the function instantiates an anonymous class that itself holds markers (a crossinline/suspend lambda regenerated at each call site; the body would have to be rewritten and a state-machine class regenerated).
- ANON-BODY: the marker-bearing method inside such an anonymous class; excluded from function counts, reported as a separate column.

Jars (Gradle cache, versions as pinned by the consumer proofs): kotest-assertions-core-jvm 6.2.6, ktor-server-core-jvm / ktor-utils-jvm / ktor-http-jvm 3.6.1, arrow-core-jvm 2.3.0, mockk-jvm 1.14.11, jackson-module-kotlin 2.22.4, koin-core-jvm 4.2.2. arrow-fx-coroutines-jvm 2.3.0 and kotest-assertions-shared-jvm 6.2.6 were scanned and hold zero markers (their TSVs are not kept).

## Per-jar and overall table

| jar | marker-bearing functions | SIMPLE | crossinline-lambda | TYPE_OF | simple % | IS | AS | SAFE_AS | JAVA_CLASS | NEW_ARRAY | ENUM | TYPE_OF | anon bodies |
|---|---|---|---|---|---|---|---|---|---|---|---|---|---|
| arrow-core | 9 | 7 | 2 | 0 | 77.8 | 7 | 0 | 0 | 0 | 0 | 0 | 0 | 4 |
| jackson-module-kotlin | 18 | 16 | 2 | 0 | 88.9 | 22 | 0 | 0 | 19 | 0 | 0 | 0 | 2 |
| koin-core | 281 | 93 | 188 | 0 | 33.1 | 0 | 0 | 3 | 502 | 0 | 0 | 0 | 94 |
| kotest-assertions-core | 56 | 29 | 27 | 0 | 51.8 | 13 | 14 | 0 | 28 | 0 | 0 | 0 | 81 |
| ktor-http | 1 | 1 | 0 | 0 | 100.0 | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| ktor-server-core | 25 | 0 | 12 | 13 | 0.0 | 13 | 13 | 0 | 13 | 0 | 0 | 13 | 36 |
| ktor-utils | 11 | 6 | 1 | 4 | 54.5 | 5 | 0 | 0 | 8 | 0 | 0 | 4 | 2 |
| mockk | 12 | 10 | 2 | 0 | 83.3 | 3 | 3 | 0 | 9 | 0 | 0 | 0 | 2 |
| TOTAL | 413 | 162 | 234 | 17 | 39.2 | 64 | 30 | 3 | 579 | 0 | 0 | 17 | 221 |

Rows are method-level (overloads and `$default` variants count separately, as the bytecode holds them).

## Simple-marker percentage

| Population | Marker-bearing functions | SIMPLE | Percent |
|---|---|---|---|
| All 8 jars | 413 | 162 | 39.2 |
| Target libraries (kotest-assertions-core, ktor x3, arrow-core) | 102 | 43 | 42.2 |
| Target libraries, lenient (ignore the lambda flag, count a function simple if every marker kind is simple) | 102 | 85 | 83.3 |

Even the lenient figure is below the 90 percent threshold, and it still counts the 17 TYPE_OF functions as non-simple. ktor-server-core (the library with the most blocked functions) has 0 of 25 simple: 13 use `typeOf`, 12 spawn marker-bearing crossinline classes.

## Non-simple functions grouped by cause

- TYPE_OF (17): ktor-server-core 13 (`ApplicationConfig.property`/`propertyOrNull`/`getAs`, `receive`/`receiveOrNull`/`receiveNullable`, `respond`/`respondNullable`/`respondWithType`), ktor-utils 4. `typeInfo`/`typeOfOrNull` inlined; the marker needs a generic `KType`.
- crossinline-lambda (234 functions, 221 anonymous-body methods): koin-core 188 (the registration DSL `single`/`factory`/`scoped`/`viewModel` families), kotest-assertions-core 27, ktor-server-core 12 (`post`/`put`/`patch`/`query` routing overloads), arrow-core 2 (`catchReified`), mockk 2, jackson-module-kotlin 2, ktor-utils 1.

## Libraries blocked by reified declarations (what a lift would buy)

From `151-CENSUS.md`:

| Library | Blocked by REIFIED_TYPE_PARAMETER | Share of that library's `mapperUnsupported` |
|---|---|---|
| ktor-server-core | 25 | 25 of 69 |
| kotest-assertions-core | 4 (two functions, each twice) | 4 of 127 |
| sqldelight-runtime | 1 | 1 of 11 |
| arrow-core / arrow-fx-coroutines | arrow-core 9 marker-bearing methods (7 simple); arrow-fx-coroutines none; no committed REIFIED count for either | not committed |
| koin-core, jackson-module-kotlin, mockk | family unmeasured in the committed counts (FEATURE_PARITY: 7 koin call sites refused, 19 jackson overloads, `mockk<T>`) | not committed |

Per library, the strict-simple share (functions a Class-taking rewrite could cover mechanically): ktor-server-core 0 of 25, kotest-assertions-core 29 of 56, arrow-core 7 of 9, ktor-utils 6 of 11, ktor-http 1 of 1. The largest blocker (Ktor, 25) is exactly the population route (a) cannot serve.

## Caveats

- Only jars present in the Gradle cache were scanned; ktor-server-routing and other split Ktor modules were not available.
- The markers are as emitted by each library's own compiler, not by the pinned 2.4.0 compiler; the operation-kind constants are stable across Kotlin 1.x/2.x but this is Kotlin-side ABI. CI-confirm: the marker kind counts above are not asserted by any fixture; as no lane keeps a constant on this evidence (route (a) is rejected), no fixture is required.

recommendation: NO-GO

Reasoning: the simple-marker share is 39.2 percent overall and 42.2 percent over the target libraries against a 90 percent threshold; the lenient figure of 83.3 percent still fails, and the dominant blocker (Ktor, 25 of 25 non-simple) needs `typeOf` or regenerated crossinline lambda classes, neither of which a `Class`-taking bytecode rewrite supplies. Route (a) is rejected with this census as proof; plan 09 confirms with the user and does not fund plan 36.
