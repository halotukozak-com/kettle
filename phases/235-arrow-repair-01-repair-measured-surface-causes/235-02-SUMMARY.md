# 235-02 Summary: star projections keep their slot

Status: PARTIAL. Fix proven locally; PR #225 open (non-draft); CI red only from main's breakage in #224; reduced parity.

- Commit 7e2a48754, branch `fix/star-projection-wildcard`, 11 files. `KTypeRef.starProjectionArgument` returns the sound substitute (Any/Nothing) or the wildcard; `kotlin`/`kotlin.*` targets still drop the list. Both front ends call it; mapper and pickler unchanged.
- Diagnosis: generator-bug (bare `ValueDeserializer` in emitted TASTY gives E056; `[?]` and `[? <: AnyRef]` compile on 3.3.9 with -Werror). TastyPrinter output captured for one of three sites only.
- Red then green: arrow-core-jackson/jackson2 proof tests 17 E056 + 6 E141 -> 0 on 3.3.9, 3.9.0, 3.10.1; unit suites KTypeRefTest 25, MetadataTypeMappingTest 14, IrModuleExtractorTest 55, Scala3TypeMappingTest 83 green. Remaining 20 failures are tasty-unreadable (unchanged, belongs to 235-03).
- Fixture `ktor-client-core-httpclient-engine-block-star-projection-gap` flipped to success (needed `extraJarProperties=kettle.runtime.files`); known-gaps budget 45 -> 42.
- Parity is REDUCED: five jars compared entry by entry before/after (arrow-core 0 differ, jackson 26, jackson2 22, ktor-client-core 30, stdlib 8, all with wildcards in plain-jar javap). Not run: TASTY snapshot over emitter/consumer suites, DeterministicAssemblyTest digest, javap-parity per module, test-count diff.
- CI on #225 (merge ref over d6f143d8b): detekt and lint red, both from #224 (ZipFile import in ArrowCensusWiringTest, version literal at kettle-testkit/build.gradle.kts:69); a fix PR is in progress. Downstream test jobs skipped, so full CI is unproven.
- Docs text proposed for 235-08 (feature-parity star-projection bullet) is in the agent report; to be carried into 235-08.
