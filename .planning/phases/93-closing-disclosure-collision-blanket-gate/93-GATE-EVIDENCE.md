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
