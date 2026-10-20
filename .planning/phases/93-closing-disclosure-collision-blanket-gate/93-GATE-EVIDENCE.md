# Phase 93 gate evidence

## Disclosure re-confirmation

Re-run at execution time (HEAD `548fbba0`) against `docs/FEATURE_PARITY.md`'s own
`## Known gaps and limitations found along the way` section, by content search (`grep -F`), not by the
research file's own stale line-anchor numbers.

| # | Gap | grep term | found? | where it lives in docs/FEATURE_PARITY.md |
|---|---|---|---|---|
| 1 | exposed-core: `Table` subclass compile failure | `UuidVersion` | yes | "Any Scala subclass of exposed-core's derived `Table` fails to compile" bullet, citing the `UuidVersion` dangling reference and `ExposedCoreRealLibraryConsumerProofTest.kt` |
| 2 | exposed-core: `ComparisonOp` upcast compile failure | `OpBoolean` | yes | "Upcasting a real exposed-core `Op<Boolean>` result to `ComparisonOp` fails to compile" bullet, citing the `Op$OpBoolean` dangling reference |
| 3 | kotlinx-serialization-json: `Json.Default` unreachable | `Json.Default` | yes | "`kotlinx.serialization.json.Json.Default` is unreachable from Scala" bullet, naming the package-name collision with the `Json` builder function |
| 4 | kotlinx-serialization-json: `JsonObject` Map-delegation members invisible | `JsonObject` | yes | "`JsonObject`'s own Map-style element access is unreachable from Scala" bullet, citing the interface-delegation member gap |
| 5 | jackson-module-kotlin: entire reified-generics family unreachable | `jacksonTypeRef` | yes | "jackson-module-kotlin's entire reified-generics family is unreachable from Scala" bullet, listing `jacksonTypeRef` among the 19 located overloads |
| 6 | moshi-kotlin: whole-jar derivation abort | `RuntimeBackingPass` | yes | "A real published jar whose every class is a plain class aborts whole-jar derivation" bullet, citing the exact `RuntimeBackingPass would silently no-op` message |
| 7 | kotlinx-collections-immutable: unresolved-supertype-classifier member loss | `kotlin.collections` | yes | "Any member a Kotlin interface inherits ONLY through an unresolved `kotlin.collections.*` supertype classifier is invisible..." bullet |
| 8 | kotlin-logging: `var` property assignment crashes `scalac` | `kotlin-logging` | yes | "Assigning a mutable `var` property on a Kettle-derived Kotlin `object` from Scala 3 crashes `scalac` itself..." bullet, citing `io.github.oshai:kotlin-logging-jvm:8.0.4` |
| 9 | kotlinx-html: 3 independent reasons the receiver-lambda DSL is unreachable | `kotlinx-html` | yes | "kotlinx-html's own canonical receiver-lambda tag-builder DSL... is unreachable from Scala, for three independent, separately measured reasons" bullet, citing `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0` |
| 10 | koin-core: 7 reified refusals + `KoinJavaComponent` static-only-object gap | `Module.single` | yes | "koin-core's entire registration/retrieval reified-generics family is unreachable from Scala..." bullet, naming `Module.single`/`Module.factory` among the seven refused call sites, plus the separate `KoinJavaComponent` static-only-object bullet immediately below it |
| 11 | koin-core (incidental): `ConsumerJarOracle.kotlinStdlibJar` cross-cutting infra gap | `kotlinStdlibJar` | yes | "A shared `kettle-testkit` test-infrastructure helper resolves the wrong `kotlin-stdlib` jar..." bullet, citing `ConsumerJarOracle.kotlinStdlibJar`'s own documented assumption |
| 12 | kotlinx-coroutines-core / kotlinx-datetime re-confirmation (one disclosed non-Kettle `Instant.plus`/`minus` limitation) | `plus-LRDsOJo` | yes | "`kotlinx-coroutines-core` and `kotlinx-datetime` were both re-measured at their current releases... with zero new Kettle derivation gap found" bullet, citing the backtick-quoted `` `plus-LRDsOJo` ``/`` `minus-LRDsOJo` `` mangled members |

DISCLOSURE-RECONFIRMATION: CLEAN (12/12 already disclosed, 0 restored)

## Cross-library collision check (all 9 derivable libraries)

`AllLibrariesCollisionTest` (`kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/AllLibrariesCollisionTest.kt`)
derives `exposed-core`, `kotlinx-serialization-json`, `jackson-module-kotlin`, `kotlinx-collections-immutable`,
`kotlin-logging`, `kotlinx-html`, `koin-core`, `kotlinx-coroutines-core`, and `kotlinx-datetime` together on one
shared classpath (`moshi-kotlin` deliberately excluded -- its whole-jar derivation abort is the already-disclosed
gap #6 above, not re-attempted here).

Run via `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.AllLibrariesCollisionTest" --rerun
--console=plain`: `BUILD SUCCESSFUL`, `AllLibrariesCollisionTest > ... PASSED`, zero `FAILED`. Measured wall-clock:
test body itself 22.72s, full Gradle invocation 27-33s across three runs (`@Timeout(90, MINUTES)` left unchanged --
no need to raise it; this is two orders of magnitude under budget). One prior invocation with the exact same
`--tests "*AllLibrariesCollisionTest*"` wildcard pattern reported `No tests found for given includes` despite the
class compiling successfully in that same invocation (`kettle-testkit:compileTestKotlin` ran and produced fresh
`.class` output, confirmed by file inspection) -- a one-time Gradle test-filter/first-compile ordering quirk on
the very first build to see a brand-new test class matched by a wildcard pattern, not a real "no tests" condition;
every subsequent run of the identical wildcard command passed cleanly. Recorded as an environment note, not a test
or code defect.

The `ALL-LIBRARIES-*` lines (from the JUnit XML's `system-out`, since this project's default `testLogging` does not
echo passing-test stdout to the Gradle console):

```
ALL-LIBRARIES-DERIVED-JARS: [exposed-core-derived.jar, kotlinx-serialization-json-derived.jar, jackson-module-kotlin-derived.jar, kotlinx-collections-immutable-derived.jar, kotlin-logging-derived.jar, kotlinx-html-derived.jar, koin-core-derived.jar, kotlinx-coroutines-core-jvm-derived.jar, kotlinx-datetime-jvm-derived.jar]
ALL-LIBRARIES-DUPLICATE-ENTRIES: []
ALL-LIBRARIES-SHARED-FACADE-PACKAGES: []
ALL-LIBRARIES-UNION-SIBLINGS: [kotlin-reflect-2.3.20.jar, kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar, kotlinx-coroutines-core-jvm-1.11.0.jar, kotlin-stdlib-2.4.20.jar, slf4j-api-2.0.9.jar, annotations-23.0.0.jar, kotlinx-serialization-core-jvm-1.11.0.jar, jackson-databind-2.22.4.jar, jackson-core-2.22.4.jar, jackson-annotations-2.22.jar, stately-concurrent-collections-jvm-2.1.0.jar, stately-concurrency-jvm-2.1.0.jar, stately-strict-jvm-2.1.0.jar]
ALL-LIBRARIES-COMBINED-E2E: users.id|[1,2,3]|5|[1, 2, 3]|[1, 2, 3, 4]|kettle.allwave.named|true|true|true|hello from koin|2024-01-01|2024-01-01|true|done
```

Union-siblings inspection note: the union includes `kotlinx-datetime-jvm-0.7.1-0.6.x-compat.jar` alongside
`kotlinx-datetime-jvm-0.8.0.jar` being the headline library being derived in its own right -- exposed-core drags
in an older `kotlinx-datetime` compat release as a transitive sibling, exactly the already-known risk named at
lock time (`kettle-gsd-phase-workflow` skill's "Sibling Kotlin jars" note). `dedupeByHighestVersion` keeps the
highest-version jar per artifact by construction, and the combined run executed and returned the exact expected
value with this union in place -- no runtime failure traces to this sibling-version choice (a taxonomy-4 scope
note, not a collision finding). No other new sibling-version surprise beyond what waves 1/2 already resolved.

The combined `-Werror` compile succeeded (`result.success=true`) and the compiler output contains zero occurrences
of the literal string `Toplevel definition`. The combined JVM execution returned the exact expected concatenation
of all 9 libraries' own already-passing calls.

COLLISION-CHECK: ZERO COLLISION
