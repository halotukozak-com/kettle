# Project Research Summary

**Project:** Kettle v0.18 — Kotlin Version Matrix Extension
**Domain:** Internal test infrastructure — extending a Gradle/kctfork-based, in-process Kotlin-compiler-plugin
test matrix (Kotlin-to-Scala-3-TASTY bridge) to four new Kotlin minor lines (2.1.x, 2.2.x, 2.3.x, and a
freeze of 2.4.x off the current line)
**Researched:** 2026-11-03
**Confidence:** MEDIUM-HIGH overall (mechanisms and existing-repo facts are HIGH confidence, read directly
from source files and Maven Central; exact final-patch pins and per-line exclusion-ledger contents are
MEDIUM, since Kotlin ships continuously and real content can only be confirmed by actually running the suite)

## Executive Summary

This is not a user-facing product milestone — it is an extension of Kettle's own existing, already-proven
test-matrix pattern (used today for Kotlin 1.9.25 and 2.0.21) to four more Kotlin lines: 2.1.x, 2.2.x, 2.3.x,
and a frozen 2.4.x (the line `kettleKotlinVersion` just moved off of, in favor of 2.5.0-Beta2). All four
lines have a real, Maven-Central-confirmed kctfork pairing (`0.7.0`/`0.9.0`/`0.12.1`/`0.14.0` respectively),
so — contrary to the milestone's own framing — no line is expected to lack a usable pairing. The recommended
approach is pure mechanical repetition of the existing `mainKtNN`/`testKtNN` source-set-pair pattern, with
exclusion ledgers (`kt21.txt`-`kt24.txt`) populated empirically from real suite runs, never copied forward
from `kt19.txt`/`kt20.txt`. The 2.4.x freeze is the lowest-risk, fastest phase (it reuses an already-measured,
zero-exclusion configuration); 2.2.x is the one line with a genuine open engineering decision (whether to
thread the opt-in `-Xcontext-parameters` flag), which should be resolved once and carried into 2.3.x.

The single largest real risk is not the Kotlin-version research itself but the state of the surrounding
infrastructure: `kettle-compiler-plugin/build.gradle.kts`'s per-line wiring is hand-duplicated (not
parametrized), so adding four lines by copy-paste would create six near-identical ~60-line blocks that must
each be independently maintained — this should be refactored into one parametrized helper as part of adding
the first new line, not after all four exist. Separately, kctfork has a documented hard per-release compiler
pin with no slack for mismatches, and the current line (`kettleKotlinVersion=2.5.0-Beta2`) is *already*
running with a kctfork release (`0.14.0`) pinned to a different, older compiler (`2.4.20`) — a real,
pre-existing version-skew risk this milestone should not inherit or deepen for its own new lines. Exclusion
ledgers must be built empirically per line (never copied from an existing line's ledger), since which tests
are legitimately excluded is a function of exactly which language features exist on that specific line —
copying forward would either hide real regressions or wrongly re-exclude tests that should now pass.

The recommended phase order is: (1) a standalone pre-existing stale-docs fix (independent, no dependency),
(2) 2.4.x freeze (fastest, confirms nothing regressed, lowest risk), (3) 2.1.x (predicted to mirror
`kt20.txt` closely, lowest research risk among the "new" lines, and should also be the phase that refactors
the hand-duplicated Gradle wiring before further copies are made), (4) 2.2.x (the one line with a real
opt-in-flag decision to make), (5) 2.3.x (applies 2.2.x's decision for consistency), (6) a final docs/CI
wrap-up phase. Confidence in the plumbing and existing-repo mechanisms is HIGH; confidence in the *exact*
exclusion-ledger contents for the three genuinely new lines is MEDIUM until each is actually run.

## Key Findings

### Recommended Stack

No new technology is introduced. This milestone pins each of four Kotlin lines to its final verified patch
and pairs it with a kctfork release whose own release notes name that Kotlin version as its target, reusing
the exact `resolutionStrategy.eachDependency` override mechanism already proven in production for the
`1.9.25`/kctfork-`0.4.1` pairing (a 2-patch override gap). The riskiest of the four new pairings is 2.3.x
(`0.12.1` bundles `2.3.0`, forced to `2.3.21` — a 3-patch gap, the largest attempted so far), which should be
spiked and measured early rather than assumed to work by analogy.

**Core technologies:**
- `dev.zacsweers.kctfork:core` `0.7.0`/`0.9.0`/`0.12.1`/`0.14.0` — in-process kctfork drivers, one per new
  line — each release's own notes name a specific Kotlin target, HIGH confidence per pairing
- `org.jetbrains.kotlin:kotlin-compiler` `2.1.21`/`2.2.21`/`2.3.21`/`2.4.21` — the real forced `kotlinc` per
  line, verified as each line's last non-prerelease Maven Central release — reused via the existing
  `resolutionStrategy` override, zero new mechanism
- Gradle version catalog + `gradle.properties` — permanently-frozen per-line aliases/knobs, mirroring the
  existing `kettleKotlinLine19Version`/`kettleKotlinLine20Version` pattern exactly

### Expected Features

This is internal test infrastructure — "users" means Kettle's own CI gate, and "table stakes" means matching
the rigor v0.11 already established for the existing two older lines.

**Must have (table stakes):**
- A confirmed kctfork pairing per line, a representative final-patch pin, and full consumer-side (7
  construct-category) + author-side (full kctfork suite + named exclusion ledger) proof for every new line
- New `testKt21`-`testKt24` Gradle tasks wired into `testAllKotlinLines`, plus `docs/COMPATIBILITY.md` table
  rows and CI drift-guard extension (including fixing the pre-existing stale `2.4.20`/renamed-property
  references already flagged in the brief)

**Should have (differentiators):**
- An explicit, single, documented decision on whether to thread the opt-in `-Xcontext-parameters` flag for
  2.2.x/2.3.x (both lines keep the feature in Preview) — made once on 2.2.x, reused for 2.3.x
- Recognizing that 2.4.x's exclusion ledger is expected to stay near-empty (it is the already-measured,
  currently-passing "current line" configuration being frozen, not a new discovery)

**Defer (v2+ / explicitly out of scope):**
- Growing the 7 fixture construct categories to cover each new line's own novel language features (guard
  conditions, explicit backing fields, collection literals, unused-return-value checker, etc.)
- Publishing compiler-plugin build artifacts for the older/new lines (only the current line is published
  today)

### Architecture Approach

No new module, CI job, or matrix axis is introduced — this repo already explicitly rejected a Kotlin-line CI
matrix axis in favor of scaling by adding Gradle source-set pairs and `Test` tasks inside
`kettle-compiler-plugin`'s single `build.gradle.kts`, selected purely by task name (never by a `-P` flag,
which is reserved for the current/default line only). The ledger file for each new line must exist
(header-only) before the corresponding Gradle task can even be configured, since `readKotlinLineLedger` reads
it unconditionally at configuration time — so the build order is strictly: pin versions → create empty
ledger → wire source sets/task → run for real → populate ledger from observed failures → extend
`testAllKotlinLines` → extend CI → update docs, in that order, with docs always last (CI drift-guards
enforce the table reflects only observed, not projected, results).

**Major components:**
1. `gradle.properties` / `gradle/libs.versions.toml` — single source of truth for every pinned version and
   frozen kctfork alias
2. `kettle-compiler-plugin/build.gradle.kts` — per-line `mainKtNN`/`testKtNN` source-set pairs, dependency
   force, and `Test` task wiring (currently hand-duplicated per line, not parametrized)
3. `kotlin-line-exclusions/ktNN.txt` — per-line, empirically-populated exclusion ledgers, read at
   configuration time
4. `.github/workflows/ci.yml` + `docs/COMPATIBILITY.md` — CI-enforced consistency between pinned versions,
   hardcode guards, and the public compatibility table

### Critical Pitfalls

1. **kctfork has a hard per-release compiler pin, and the current line is already skewed** — `kctfork
   0.14.0` bundles `kotlin-compiler-embeddable:2.4.20`, not the just-bumped `kettleKotlinVersion=2.5.0-Beta2`;
   verify each new line's real POM directly from Maven Central (not release-notes prose) before trusting a
   pairing, and don't let this pre-existing skew deepen.
2. **Hand-duplicated Gradle wiring will roughly triple on copy-paste** — refactor
   `kettle-compiler-plugin/build.gradle.kts`'s per-line block into one parametrized function during the
   phase that adds the first new line, not after four more copies already exist.
3. **Exclusion ledgers must never be copied from an existing line** — `kt19.txt`'s K1-BEHAVIOURAL entries and
   both files' CONSTRUCT-ABSENT entries (Arrow contracts, `context(...)` params) are version-boundary-specific;
   start every new `ktNN.txt` empty and classify only real, observed failures per line.
4. **`kotlinMetadataJvm`'s own ceiling has no automated cross-check against the matrix** — CI's hardcode
   guard allowlists it out entirely; add a permanent regression check in this milestone since it's the first
   matrix touch since the gap was found (though it cannot be triggered by these four, all-older lines).
5. **Two CI-enforced + two silent non-code surfaces must each be touched per new line** — missing the new
   `gradle.properties` key from `ci.yml`'s hand-maintained `for`-loops silently removes guard coverage rather
   than failing loudly; add it to both loops in the same commit as the key itself.

## Implications for Roadmap

Based on combined research, suggested phase structure:

### Phase 1: Stale-docs correctness fix
**Rationale:** Standalone, no dependency on any new line's research or implementation; unblocks
`docs/COMPATIBILITY.md`/`docs/version-configuration.md` from being untrustworthy regardless of how many new
lines land later.
**Delivers:** Corrected `2.4.20` literal and renamed Gradle property references in docs.
**Addresses:** Pre-existing bug flagged directly in the milestone brief (FEATURES.md MVP list).
**Avoids:** Pitfall 6(b) — stale docs being load-bearing for CI's drift guard.

### Phase 2: 2.4.x freeze
**Rationale:** Lowest risk, fastest phase — reuses an already-measured, currently-passing configuration
(`2.4.20`/kctfork `0.14.0`) that was the default `test` pin moments before this session's `kettleKotlinVersion`
bump; any exclusion appearing here would be a regression signal worth stopping for.
**Delivers:** `testKt24` task, near-empty `kt24.txt`, confirmed via one real run (not assumed from the prior
"current line" result).
**Addresses:** Table-stakes bar for the 2.4.x line (FEATURES.md).
**Avoids:** Pitfall 7 — the `kettle-testkit` module already uses the label "Kt24" for the pinned/current
line's skew fixture; grep for existing `Kt24`/`kt24` identifiers before introducing a same-named but
differently-scoped identifier in `kettle-compiler-plugin`.

### Phase 3: 2.1.x line + Gradle-wiring refactor
**Rationale:** Lowest research risk among the three genuinely new lines (predicted to closely mirror
`kt20.txt`'s shape, no new K1/context-parameter boundary crossed); the natural point to refactor
`build.gradle.kts`'s hand-duplicated per-line block before a third and fourth copy are made by hand.
**Delivers:** Parametrized per-line Gradle helper function; `testKt21` task; empirically-populated `kt21.txt`.
**Uses:** The existing `resolutionStrategy.eachDependency` override mechanism (STACK.md), now called via a
shared helper instead of copy-paste (ARCHITECTURE.md Pitfall 3).
**Implements:** Pattern 1 (per-line source-set pair + line-scoped dependency force), generalized.

### Phase 4: 2.2.x line + opt-in-flag decision
**Rationale:** The one line with a genuine open engineering/scope decision (whether to thread
`-Xcontext-parameters`) — must be resolved here first since 2.3.x's exclusion-list shape depends on it, not
the reverse.
**Delivers:** `testKt22` task, `kt22.txt` ledger, and one explicit, documented decision on the opt-in flag
question (either direction acceptable; inconsistency across 2.2.x/2.3.x is not).
**Addresses:** FEATURES.md's flagged differentiator and anti-feature risk (don't flip exclusions to green via
unreviewed flag-threading).

### Phase 5: 2.3.x line
**Rationale:** Applies Phase 4's decision for consistency rather than re-litigating it; expected to be mostly
a confirmation phase.
**Delivers:** `testKt23` task, `kt23.txt` ledger (expected near-identical shape to `kt22.txt`).
**Uses:** The parametrized Gradle helper from Phase 3; the flag decision from Phase 4.

### Phase 6: CI + docs wrap-up (if not folded into each line's own phase)
**Rationale:** CI's two hand-maintained guard loops and `docs/COMPATIBILITY.md` must reflect every line
touched; docs can only be written from observed (not projected) results, so this is sequenced last per line
or as a final consolidation pass.
**Delivers:** `testAllKotlinLines` extended to all new tasks; CI guard loops updated; compatibility table rows
finalized.
**Avoids:** Pitfall 6 — a `gradle.properties` key added without a matching CI guard entry silently loses
protection rather than failing loudly.

### Phase Ordering Rationale

- 2.4.x goes first among the "new line" work because it has zero upstream research dependency (its answer is
  already sitting in the repo today) — fastest confirmation that the overall mechanism still works before
  spending effort on genuinely unknown lines.
- 2.1.x is sequenced before 2.2.x/2.3.x specifically to host the Gradle-wiring refactor, since 2.1.x itself
  carries no scope-decision risk and is the safest line to validate the refactored helper against.
- 2.2.x must precede 2.3.x because the opt-in-flag decision is made once and reused, not independently
  re-decided — reversing this order would risk inconsistent treatment across the two lines.
- Docs/CI-guard updates are deliberately pushed to the end of each per-line phase (or a final phase) because
  the enforced drift guard can only be satisfied by an already-observed, green result.

### Research Flags

Phases likely needing deeper research during planning:
- **Phase 3 (2.1.x + refactor):** the Gradle-wiring refactor's exact shape (parametrized function signature,
  how to handle the per-line compat-seam source directories — `compatKt21`/`compatKt22`/`compatKt23` needs are
  explicitly unresolved in ARCHITECTURE.md and require real compilation experiments, not just file inspection)
- **Phase 4 (2.2.x):** the opt-in-flag threading decision has real downstream engineering cost if "thread the
  flag" is chosen — needs its own spike/research before committing
- **Pairing verification (any new-line phase):** each kctfork→Kotlin-compiler POM pairing should be
  re-verified via direct Maven Central POM fetch at implementation time (research found this already
  necessary once, for the current line's own skew) — don't rely solely on this research's changelog-based
  findings

Phases with standard patterns (skip research-phase):
- **Phase 2 (2.4.x freeze):** mechanical clone-and-freeze of an already-measured, already-passing
  configuration — no new research needed, just confirmation
- **Phase 5 (2.3.x):** mostly repeats Phase 4's resolved decision; low novel-research need
- **Phase 1 (stale-docs fix) and Phase 6 (CI/docs wrap-up):** purely mechanical, patterns fully established
  by existing `kt19`/`kt20` wiring

## Confidence Assessment

| Area | Confidence | Notes |
|------|------------|-------|
| Stack | HIGH for version numbers (verified directly against Maven Central metadata and JetBrains' own GitHub releases); MEDIUM-HIGH for exact kctfork↔Kotlin pairing boundaries (extrapolated from one proven precedent, not independently re-tested for all four new lines) |
| Features | MEDIUM-HIGH (grounded in Kotlin's official "What's new" pages and kctfork's own CHANGELOG, plus Kettle's own real exclusion ledgers — not assumption, but per-line exclusion-list shape is a prediction until actually run) |
| Architecture | HIGH for Gradle/CI wiring (read directly from real files); MEDIUM for exact kctfork↔Kotlin pairings; LOW for which compat-seam source directories each new line will need (requires real compilation experiments, not resolvable from Gradle files alone) |
| Pitfalls | HIGH for mechanisms verified directly in this repo's files and Maven Central POMs; MEDIUM for how new lines will actually behave (extrapolated from the documented 1.9→2.0 transition, not yet measured on 2.1+) |

**Overall confidence:** MEDIUM-HIGH

### Gaps to Address

- **Compat-seam source directories per new line** (`compatKt21`/`compatKt22`/`compatKt23`, or reuse of
  `compatPre22`) cannot be determined from Gradle files alone — requires compiling `src/main/kotlin` against
  each new line's real `kotlin-compiler` jar and observing what breaks. Flag for Phase 3's own research/spike.
- **Exact final-patch Kotlin versions and precise kctfork pairing releases** should be re-confirmed against
  live Maven Central and kctfork's own POM/changelog at implementation time — this research's findings are
  dated 2026-11-03 and Kotlin ships continuously.
- **No kctfork release yet targets Kotlin 2.5.x**, while Kettle's own "current line" is already
  `2.5.0-Beta2` — a real, pre-existing mismatch adjacent to but out of scope for this milestone's 2.1-2.4
  work. Flag for the roadmap to decide whether it needs its own phase or an explicit out-of-scope note.
- **The 3-patch override gap for 2.3.x** (`0.12.1`'s bundled `2.3.0` forced to `2.3.21`) is the largest
  patch-override distance attempted so far (prior precedent is a 2-patch gap). Recommend an early spike
  confirming this override actually compiles and runs before building exclusion lists on top of it.
- **`docs/version-configuration.md`** was not fully read during architecture research and likely needs its
  own new-keys update — verify during implementation.

## Sources

### Primary (HIGH confidence)
- Maven Central `maven-metadata.xml` for `org.jetbrains.kotlin:kotlin-compiler` and
  `dev.zacsweers.kctfork:core` — direct fetch, real version lists
- `repo1.maven.org/.../core-0.14.0.pom` — direct fetch confirming kctfork 0.14.0's actual bundled compiler
  version (2.4.20, not 2.5.0-Beta2)
- `JetBrains/kotlin` GitHub releases page — confirmed 2.4.21/2.5.0-Beta2 release dates and status
- This repository's own files, read directly: `kettle-compiler-plugin/build.gradle.kts`,
  `gradle.properties`, `gradle/libs.versions.toml`, `docs/COMPATIBILITY.md`, `.github/workflows/ci.yml`,
  `kotlin-line-exclusions/kt19.txt`/`kt20.txt`, `kettle-testkit/build.gradle.kts`,
  `ConsumerJarOracle.kt`, `.claude/skills/.archive/kettle-kctfork-version-pairing/SKILL.md`,
  `.planning/milestones/v0.11-phases/76-compiler-plugin-multi-version-support/evidence/76-04-ceiling-fix.txt`

### Secondary (MEDIUM confidence)
- `zacsweers/kotlin-compile-testing` GitHub releases page / CHANGELOG.md — per-release Kotlin-version
  pairings, official but not independently cross-checked against every candidate's own POM
- Official Kotlin "What's new" pages (2.1.0 through 2.4.0) — feature-introduction versions used to predict
  exclusion-ledger shape per line

### Tertiary (LOW confidence)
- WebSearch results (versionlog.com, alternativeto.net, InfoQ, InfoWorld) for 2.1.x/2.2.x patch-release
  dates — used only to establish that multiple post-`.0` patches exist, not to name a definitive final patch

---
*Research completed: 2026-11-03*
*Ready for roadmap: yes*
