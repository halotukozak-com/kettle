# Phase 76 -- Deferred Items

Out-of-scope findings and open hand-offs surfaced during this phase's own work, logged here rather than
built or fixed (per this project's own scope-boundary discipline: only issues directly caused by, or
explicitly scoped into, a phase's own success criteria get fixed in that phase).

1. **CI placement of `testAllKotlinLines`/`testKt19`/`testKt20`, including Maven Central 429 mitigation --
   routed to Phase 77 (KGATE-01/02).**
   - **What is NOT built in Phase 76 and why:** Phase 76's own scope (KPLUG-01..03) is "make the
     per-Kotlin-line compiler-plugin suite run and pass" -- it is deliberately silent on whether/how those
     tasks get invoked by CI. `testAllKotlinLines` exists today as a convenience local aggregate
     (`dependsOn("test", "testKt19", "testKt20")`), confirmed NOT wired into `check`.
   - **Expected shape:** `.github/workflows/ci.yml` needs a step (within the existing per-Scala-leg jobs, not
     a new YAML matrix axis -- see the `kettle-kotlin-version-matrix-cartesian` skill) that runs
     `testAllKotlinLines` or its three constituent tasks, crossed with `-PscalaTestVersion` exactly as this
     phase's own evidence already proved works. At CI scale (3 Kotlin lines x 2 Scala legs = 6 invocations
     per workflow run, on top of the existing `./gradlew build` per leg), the already-documented Maven
     Central 429 hazard (`RETROSPECTIVE.md`, hit at 2-leg scale) needs a designed-in mitigation
     (pre-resolved/cached coordinates and/or staggered starts), not a retrofit after a first CI failure.
   - **Status:** Open, routed to Phase 77 (KGATE-01/02). See `ROADMAP.md`'s Phase 77 section.

2. **Production delivery: the published compiler-plugin artifact still ships only the current-line
   variant -- needs a user decision, not built here.**
   - **What is NOT built in Phase 76 and why:** KPLUG-02's own wording mentions the plugin being loaded "via
     a real consumer's own KGP/compiler version in production," but Phase 76's own scope was building and
     TESTING the `mainKt19`/`mainKt20` variants inside this repo's own test suite (via kctfork), not
     publishing them. The published `dev.kettle:kettle-compiler-plugin` Maven artifact and
     `KettleGradlePlugin.getPluginArtifact()` (the function a real consumer's Gradle build calls to resolve
     which plugin jar to apply) still resolve only the current-line (`mainKt24`-equivalent) build output.
   - **Concretely:** a real consumer building with Kotlin 1.9.x or 2.0.x today would still get the
     current-line-compiled plugin jar loaded into their own older compiler process -- exactly the scenario
     Phase 74's spike measured as broken before any of this phase's fixes existed. Building and testing the
     1.9/2.0 variants inside Kettle's own repo does NOT yet mean a consumer on those lines gets a matching
     plugin.
   - **Expected shape (unscoped, needs a user decision before any phase builds it):** publish the
     `mainKt19`/`mainKt20` compiled output as additional artifact variants (e.g. Gradle variant-aware
     publishing, or separate classifier/coordinate jars), and have `KettleGradlePlugin.getPluginArtifact()`
     (or an equivalent new selection point) choose among them based on the consuming build's own detected
     Kotlin/KGP version. This is new publishing-pipeline and plugin-apply-time logic, not a seam/test
     extension of what Phase 76 already built.
   - **Status:** Open, unassigned to any phase. Needs a user decision on priority/scope before planning.

3. **`OTHER`/`K1-BEHAVIOURAL` ledger entries that might be fixable with more scope -- none found.**
   - 76-05's own completed census (see `evidence/76-05-per-line-green.txt`) recorded zero `OTHER` entries on
     either line (`KPLUG76-05-KT19-LEDGER`/`KT20-LEDGER`: `OTHER=0` on both). Every `K1-BEHAVIOURAL` entry was
     individually reasoned as either a by-design ground-truth measurement pinned to the current compiler
     (`AbstractMemberDefaultGroundTruthTest`, `SuspendClassMemberRuntimeRoundTripTest` -- "fixing" these to
     pass on an older line would falsify what they measure, not close a gap) or a genuine K1-vs-K2 front-end
     multiplatform-merge divergence outside the compat seam's own IR-parameter/receiver-shape scope
     (`ActualDeclarationKindAcceptanceTest`/`ActualTypeAliasAcceptanceTest`/`ExpectActualDefaultAcceptanceTest`,
     kt19-only, absent on kt20 since 2.0.21 is K2-by-default).
   - **Status:** Closed -- no fixable-with-more-scope entries exist in either ledger as of this phase's
     closing HEAD. Nothing to hand off.
