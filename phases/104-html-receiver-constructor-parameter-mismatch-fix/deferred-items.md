# Deferred items

## testKt19/testKt20: ResultValueClassRuntimeRoundTripTest pre-existing failure, unrelated to 104-02

`:kettle-compiler-plugin:testKt19` and `:kettle-compiler-plugin:testKt20` (the `kettleKotlinLine19Version` /
`kettleKotlinLine20Version` compiler-line test tasks) fail two `ResultValueClassRuntimeRoundTripTest` methods
(`Result receivers execute from a real Scala call`, `Result receivers derive with zero skips and zero
warnings`) with a kotlinc PARSE error in the test's own in-memory fixture source:

```
e: .../OrdinaryResult.kt:10:12 Expecting comma or ')'
e: .../OrdinaryResult.kt:10:12 Expecting a top level declaration
e: .../OrdinaryResult.kt:10:54 Unresolved reference: tag
```

Confirmed pre-existing and unrelated to the 104-02 IR-path star-projection fix: with
`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` stashed back to its
104-01 state, `./gradlew :kettle-compiler-plugin:testKt19 --tests "*ResultValueClassRuntimeRoundTripTest*"
--rerun` fails identically (same two tests, same parse error, same line/column). The failure is a
PARSE-time error in the fixture source, which happens before IR extraction runs at all, so it cannot be
caused by a change inside `IrType.toKotlin()`. The default (non-line-pinned) `:kettle-compiler-plugin:test`
task, which compiles against the project's main `kettleKotlinVersion`, passes this same test class with zero
failures -- this is specific to how `kettleKotlinLine19Version`/`kettleKotlinLine20Version` parse this
fixture's source, not to the star-projection change.

Not fixed by 104-02 (out of its scope: the only files 104-02 may touch are `KotlinDecls.kt`,
`MetadataTypeMapper.kt`, `IrModuleExtractor.kt`, none of which are `ResultValueClassRuntimeRoundTripTest` or
its fixture). Left for a future investigation of `ResultValueClassRuntimeRoundTripTest`'s own fixture source
against the kt19/kt20 compiler lines.
