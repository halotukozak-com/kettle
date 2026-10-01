# Deferred items (out of this plan's scope)

## ValueClassAcceptanceTest (kettle-compiler-plugin) -- pre-existing, unrelated failure

Discovered incidentally while running this plan's own regression sweep. Not caused by anything in
this plan's `files_modified` scope, and not fixed here.

**What was measured:** on both legs, `ValueClassAcceptanceTest` fails 3 tests --
`a value class nested inside another value class erases to its root Int at a direct position`,
`a Scala consumer round-trips a value-class param and return, dual-channel, and it executes to 6_0`,
and `a String-underlying value class round-trips greet-label to hi bob` -- all with the SAME
diagnostic: even a plain, non-nested `@JvmInline value class` (`Meters`, `Name`) is now unconditionally
refused as `FUTURE-05`.

**Why this is out of scope for 61-06:** the failing test method
(`a value class nested inside another value class erases to its root Int at a direct position`) is
Phase 62-02's own committed feature (`a9fb7eec feat(62-02): erase a nested value class at a direct
position to its root underlying`, `a0fe44ba docs(62-02): complete nested-direct-position value-class
fix plan`), landed after this plan's own Task 1 commit. At the moment this plan's own Task 2 regression
sweep ran, `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`,
`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt`, and
`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` were all uncommitted and
mid-edit in this same shared working tree (a concurrent session's own further value-class work,
disclosed in the SUMMARY). This plan's own `files_modified` scope never touches any of those three
files or any value-class-erasure logic, and this plan's own new fixtures (`IntComparator`, `IntBox`,
`IntLeaf`) are unrelated primitive-override shapes, not value classes at all.

**Not fixed here:** per this plan's own scope boundary (`files_modified` names only test/fixture files
plus this evidence file), and because the root cause plainly belongs to whichever session is presently
mid-edit on `IrModuleExtractor.kt`/`MetadataClassExtractor.kt`/`KotlinDecls.kt`. The closing plan
(61-07) or a future value-class-scoped plan should re-run `ValueClassAcceptanceTest` once that other
session's own work lands and verify it is green again.
