# Phase 142 Plan 12: sha256 and classBytesFromJar into kettle-util testFixtures Summary

`sha256(ByteArray)` and `classBytesFromJar(Path, String)` now live once in kettle-util testFixtures (`Digests.kt`, `JarEntries.kt`), consumed through `testImplementation(testFixtures(project(":kettle-util")))`.

## Commits

- adabff8c: refactor(142-12): share sha256 and classBytesFromJar through kettle-util testFixtures

## Verdicts

| Group | Verdict | Copies removed |
|-------|---------|----------------|
| sha256(bytes) | CONSOLIDATE | Scala3TypeRefPicklingPinTest, DeterministicAssemblyTest, ExtensionOperatorAliasProofTest (bodies identical: SHA-256, `%02x`) |
| classBytesFromJar | CONSOLIDATE | MetadataFixtures.kt (public), testkit ProofTestSupport.kt (internal); bodies identical |

## KEEP decisions

- `sha256(path: Path)` in PermittedSubclassesDisagreementTest, ConsumerJarOracleKotlinStdlibJarTest and gradle-plugin StdlibPassThroughTest: different signature (Path, not ByteArray), so not a literals-only difference. KEEP.
- gradle-plugin `LocalMavenRepoFixture.sha256(file)` and `sha256OfEntry`: different input and module. KEEP.

## Deviations

- [Rule 3] Callers of the moved `classBytesFromJar` relied on same-package visibility and needed an added import. Imports only, five extra files beyond files_modified: MetadataSurfaceProbeTest, MetadataVersionGroundTruthTest (metadata-frontend); ArrowConsumerProofTest, KotlinxHtmlRealLibraryConsumerProofTest, ContextReceiverTypesMeasurementTest (testkit).
- Removed the now-unused `dev.kettle.util.ZipFile` import from MetadataFixtures.kt.
- Worked in the main tree with explicit-pathspec commits instead of a worktree (per orchestrator instruction).

## Verification status

- Static only: no Gradle run, no scan-script run, IDE lint unavailable (idea MCP ECONNREFUSED). Grep confirms one definition each of `sha256(ByteArray)` and `classBytesFromJar`.
- CI run id and per-module test totals before/after: UNVERIFIED, not pushed. To be filled in after the orchestrator pushes.

## Self-Check: PASSED (commit adabff8c exists; Digests.kt and JarEntries.kt exist)
