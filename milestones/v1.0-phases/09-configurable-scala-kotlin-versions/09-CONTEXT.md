# Phase 9: Configurable Scala & Kotlin Versions - Context

**Gathered:** 2026-08-28
**Status:** Ready for planning

<domain>
## Phase Boundary

The Scala 3 and Kotlin compiler versions Kettle builds/tests against become configurable rather than hardcoded, so
the project can track new Scala/Kotlin releases (including symbolic channels like Scala's `3.LTS`/`3.NEXT`) without
source changes. Concretely: the CI test-matrix's `-PscalaTestVersion=3.3.8`/`=3.8.4` pins and the `kotlin =
"2.4.0"` build dependency in `gradle/libs.versions.toml` move to configurable Gradle properties (or equivalent),
not hardcoded literals. This phase also revisits the Phase 6 EXT-02 SIP-54 floor decision (STATE.md, RESOLVED
2026-08-26: kept the 3.3.8 LTS floor, scoped EXT-02's ambiguity assertions to the 3.8.4 leg only) now that version
selection is configurable — evaluating whether tracking a `3.LTS` channel forward is viable instead of a one-time
hardcoded bump. This is pure infrastructure: no new Kotlin-to-TASTY feature surface, no user-facing behavior — it
changes how existing, already-proven functionality is configured and tested, not what it does.

</domain>

<decisions>
## Implementation Decisions

### Claude's Discretion
All implementation choices are at Claude's discretion — pure infrastructure phase. Goal keywords ("configurable",
"not hardcoded"), success criteria (all technical: "set via a configurable Gradle property... not hardcoded in
build files"), and absence of any user-facing behavior in the phase goal all match the infrastructure-phase
pattern, so no grey-area discussion is needed. Concrete choices deferred to planning/research: which Gradle
mechanism (project property, `gradle.properties` default, version catalog entry, or a combination); whether/how to
support Scala's symbolic `3.LTS`/`3.NEXT` channels (Coursier/sbt support needs checking — flagged as "evaluate" in
the phase's own ROADMAP wording, not a commitment); and whether the EXT-02 SIP-54 floor decision changes as a
result.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `gradle/libs.versions.toml` already centralizes `kotlin = "2.4.0"`, `scala3Latest = "3.8.4"`, `scala3Lts =
  "3.3.8"` as named version-catalog entries — the version SOURCE already exists, just not yet exposed as a
  Gradle-property override.
- `.github/workflows/ci.yml` already runs a `matrix.scala3-version: [ "3.3.8", "3.8.4" ]` axis passing
  `-PscalaTestVersion=${{ matrix.scala3-version }}` to `./gradlew build`, and a grep-based guard step asserting
  `libs.versions.toml` still pins `scala3Lts`/`scala3Latest` to those exact values — this guard will need
  updating or removing as part of making the pins configurable.

### Established Patterns
- The project already threads `-PscalaTestVersion` through Gradle to select which Scala 3 compiler/library the test
  suite compiles/executes against (see STATE.md phase 01-05 note: "CI matrix axis is the Scala 3 test-dependency
  version (-PscalaTestVersion)") — this is the existing precedent to extend to the Kotlin compiler version too.

### Integration Points
- `gradle/libs.versions.toml` (version catalog)
- `.github/workflows/ci.yml` (matrix + guard step)
- Wherever `-PscalaTestVersion` is currently read in the Gradle build (test module build files) — likely also
  where the Kotlin compiler version needs an equivalent read-point added

</code_context>

<specifics>
## Specific Ideas

No specific requirements — open to standard approaches. The ROADMAP entry itself names the two concrete mechanisms
to evaluate (configurable Gradle property; Scala `3.LTS`/`3.NEXT` symbolic channels) — these are starting points
for research/planning, not locked decisions.

</specifics>

<deferred>
## Deferred Ideas

None — discussion stayed within phase scope.

</deferred>
