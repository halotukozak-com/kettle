# Feature Research

**Domain:** Internal test infrastructure — extending a Kotlin-compiler-version test matrix for a
Kotlin-to-Scala-3-TASTY compiler-plugin bridge (Kettle)
**Researched:** 2026-11-03
**Confidence:** MEDIUM-HIGH (grounded in Kotlin's own official "What's new" pages per line, the kctfork
project's own CHANGELOG, and Kettle's own already-recorded, real-measured `kt19.txt`/`kt20.txt` exclusion
ledgers — not assumption)

> Note on domain fit: this is not a user-facing product, so "users" below means Kettle's own engineering
> process / CI gate, not an external audience. "Table stakes" = what every new matrix line must prove to be
> considered done at all (same bar v0.11 set). "Differentiators" = per-line findings that make this milestone
> more than mechanical repetition. "Anti-features" = temptations that would silently expand scope beyond what
> v0.11's own precedent and the milestone brief ask for.

## Feature Landscape

### Table Stakes (Every New/Frozen Line Must Have These)

Non-negotiable per v0.11's own established bar (`docs/COMPATIBILITY.md`, `kt19.txt`/`kt20.txt`). Missing any
of these for a line = that line isn't actually "tested with full rigor," just claimed.

| Feature | Why Expected | Complexity | Notes |
|---------|--------------|------------|-------|
| Confirmed kctfork release paired to the line | Author-side suite runs entirely in-process via kctfork; no release = no author-side test possible, must be disclosed as a real finding, not forced | LOW (see Differentiators — all four lines have a real kctfork match already) | kctfork's own CHANGELOG pins a release per Kotlin line: `0.7.0`→`2.1.0`, `0.8.0`→`2.2.0` (`0.9.0`→`2.2.20`), `0.12.0`→`2.3.0`, `0.13.0`/`0.14.0`→`2.4.0`/`2.4.20` |
| Representative final-patch pin | Existing convention (`1.9.25`, `2.0.21`) — a fixed, non-moving historical target, not "whatever is latest today" | LOW–MEDIUM | 2.1.x/2.2.x have multiple patches after `.0` (2.1.10, 2.1.20, 2.2.10, 2.2.20, 2.2.21 confirmed to exist); real Maven Central/JetBrains-releases check needed at implementation time to name the true final patch, since Kotlin ships continuously |
| Consumer-side: all seven fixture construct categories | Same bar as 1.9.25/2.0.21/2.4.20 — data class, enum, generics, sealed hierarchy, suspend fn, value class, KMP expect/actual, each real-`kotlinc`-compiled → Kettle-derived → real-`scalac`-compiled → real-JVM-executed | LOW per line (mechanical clone of the existing `kettle.skew.*` multiplatform-`JavaExec` route per Phase 75) | No construct-category work needed — the route is already generalized across lines; this is "add one more line to the loop," not new fixture design |
| Author-side: full kctfork suite run + named exclusion ledger | Every genuinely-incompatible test must be named with a reason, no silent exclusions (enforced convention, see `kt19.txt`/`kt20.txt` header comment) | LOW–MEDIUM per line, HIGHER for 2.1.x (see below) | New `kt21.txt`/`kt22.txt`/`kt23.txt`/`kt24.txt` files, same `CATEGORY \| reason` format |
| New Gradle properties + `testKt21`/`testKt22`/`testKt23`/`testKt24` tasks | Mirrors `testKt19`/`testKt20`; CI's `testAllKotlinLines` must pick these up | LOW | Pure mechanical extension of existing Gradle wiring |
| `docs/COMPATIBILITY.md` table row + CI drift guard extension | Doc is CI-drift-guarded (live-enforced); a new line not reflected there fails the guard, not just "forgot to update docs" | LOW | Also must fix the pre-existing stale `2.4.20`/renamed-property references the brief flags |

### Differentiators (Per-Line Findings — What Makes This More Than Mechanical Repetition)

Grounded directly in each line's own official "What's new" page plus kctfork's own CHANGELOG. Complexity
reflects expected real exclusion-list size and engineering effort, **not** importance.

| Line | Headline changes relevant to Kettle's 7 construct categories or K1/K2 boundary | Expected exclusion-list shape | Complexity |
|------|-------------------------------------------------------------------------------|-------------------------------|------------|
| **2.1.x** (`2.1.0`, bugfix `2.1.10`, tooling `2.1.20`+; several minors behind 2.5.0-Beta2) | K2 already default (same front-end as 2.0.21) — **no new K1-BEHAVIOURAL exclusions expected beyond the 3 tests already pinned to diverge "on every other line by design"** (`AbstractMemberDefaultGroundTruthTest` ×2, `SuspendClassMemberRuntimeRoundTripTest`). Everything kt19/kt20 already label "introduced in Kotlin 2.2" (Arrow's `ExperimentalExtendedContracts`, `context(...)` parameter syntax, the unified `IrFunction.parameters`/`IrParameterKind` IR shape) is **still absent on 2.1.x too** — so `kt21.txt` is expected to closely mirror `kt20.txt`'s shape (≈57 CONSTRUCT-ABSENT + 3 ground-truth), not introduce new categories. Actual 2.1-native changes (guard conditions in `when`, non-local `break`/`continue`, multi-dollar string interpolation, `@SubclassOptInRequired`, sealed-exhaustiveness/generic-overload-resolution heuristic tweaks) are all **preview/opt-in or compiler-internal-heuristic changes that don't touch the 7 construct categories at all** — none of Kettle's fixtures exercise them, so none should produce new exclusions | **Lowest-finding-risk of the three "new" lines** — expect `kt21.txt` ≈ a near-copy of `kt20.txt` | LOW–MEDIUM (mechanical; main risk is the kctfork pairing being a `.0` release (`0.7.0`) rather than a true "final patch" match, needs real verification) |
| **2.2.x** (`2.2.0`; final patch likely `2.2.20`/`2.2.21`, needs real confirmation) | **This is the exact line where kt19.txt/kt20.txt's own predicted boundary lands**: `kotlin.contracts.ExperimentalExtendedContracts` (used by vendored Arrow `Either.kt`) and `context(...)` parameter syntax both become available — but **context parameters are still Preview, gated behind `-Xcontext-parameters`**, not default-on (confirmed: Stable only from 2.4.0). `-jvm-default` also goes Stable in 2.2.0 and its **default mode changes** (interface methods now default to `enable` — default impl + bridges + `DefaultImpls`, vs. the pre-2.2.0 default of `disable`-equivalent bridges-only) — directly relevant to the `AbstractMemberDefaultGroundTruthTest` ground-truth pair, which is explicitly pinned to default-bridge placement and "expected to diverge... by design." Nested type aliases go Beta; context-sensitive resolution (enum/sealed name omission) goes Preview | A **real decision point, not just a mechanical run**: Arrow's `ExperimentalExtendedContracts`-gated tests (6-7 entries in current ledgers) could flip from CONSTRUCT-ABSENT to passing, IF the opt-in annotation alone is sufficient (likely — it's an `@OptIn` marker, not a compiler flag). The `context(...)` parameter fixtures (14 entries) stay excluded UNLESS the milestone chooses to thread `-Xcontext-parameters` through kctfork's compiler-args for this line specifically — a real scope decision to flag for the roadmap, not assumed either way. The `jvm-default` mode-default change may make `AbstractMemberDefaultGroundTruthTest` match 2.4.x's behavior rather than diverge (worth checking, not assuming "diverges everywhere") | MEDIUM-HIGH — the only line where a real engineering choice (opt-in flag threading vs. staying conservative) materially changes the exclusion count, and where a previously-documented prediction gets its first real test |
| **2.3.x** (`2.3.0`; stabilization release, final patch needs confirmation) | A stabilization release: nested type aliases + data-flow-based `when`-exhaustiveness go Stable; "unused return value checker" goes Experimental (`-Xreturn-value-checker`, opt-in, **off by default** — should not affect existing fixtures unless explicitly enabled); explicit backing fields Experimental; context-sensitive resolution refined. **None of these touch the 7 construct categories' mechanics.** `context(...)` parameters remain Preview here too (same `-Xcontext-parameters` gate as 2.2.x) | Expected **near-identical to `kt22.txt`** for the CONSTRUCT-ABSENT set (same context-parameter/contracts boundary, same decision carries over) — this line is mostly a confirmation that 2.2.x's findings are stable, not a new investigation | LOW–MEDIUM (lower engineering risk than 2.2.x since the flag-threading decision, if made, is already resolved by then — this line just repeats it) |
| **2.4.x** (freezing what's *already* the measured "current line" row, `2.4.20`, one minor behind `2.5.0-Beta2`) | Context parameters go **Stable** (default-on, no flag) except explicit context arguments (still Experimental); explicit backing fields Stable; annotation use-site targets Stable; **K1 compiler fully removed** (`-language-version=1.9` no longer accepted at all — confirms `kt19.txt`'s K1-BEHAVIOURAL entries are a `1.9.25`-only phenomenon, never relevant again on any future line); collection literals (`[...]`) Experimental | **Already measured, not hypothetical**: `docs/COMPATIBILITY.md` currently shows `2.4.20` tested as the (pre-this-session) "current line" with **full suite (601), nothing excluded**. This milestone's job for 2.4.x is to re-pin that already-green result as its own permanent `testKt24` line/ledger (an empty or near-empty `kt24.txt`) rather than discover anything new | **Lowest complexity of all four** — mechanical clone-and-freeze of an already-passing, already-measured configuration; treat any *new* exclusion appearing here as a real regression worth investigating, not an expected finding |

### Anti-Features (Scope-Creep Temptations to Explicitly Avoid)

| Anti-Feature | Why it looks appealing | Why it's out of scope here | Instead |
|--------------|------------------------|------------------------------|---------|
| Threading `-Xcontext-parameters`/other preview/opt-in compiler flags into the matrix "to get more green checks" on 2.2.x/2.3.x without an explicit decision | Flipping CONSTRUCT-ABSENT→passing looks like progress | Changes what "representative line" means (testing with non-default flags isn't the same claim as "this is how 2.2.x actually behaves out of the box"); v0.11's own precedent never enabled opt-in flags for the older lines either | Treat as a named open question for the roadmap/phase research, decide explicitly once, apply the same decision to both 2.2.x and 2.3.x for consistency |
| Expanding the 7 fixture construct categories to cover 2.1-2.4's *own* new constructs (guard conditions, explicit backing fields, collection literals, unused-return-value checker, etc.) | Those are real new Kotlin features Kettle doesn't test yet | Out of scope for *this* milestone (brief explicitly scopes to matching v0.11's existing rigor on existing categories, not growing the category count) — conflating "new Kotlin feature coverage" with "version matrix extension" repeats the exact input-vs-build conflation this project has been burned by before (v0.11 Phases 74-77) | Record as a separate, explicitly-named candidate for a future milestone (same pattern as `project_kettle_v2_6_community_build_gap_candidates` style backlog) |
| Picking a non-final, arbitrarily-convenient patch (e.g. always the exact version kctfork's CHANGELOG happens to mention, like `2.2.0` or `2.4.0`) instead of verifying the true final patch of each minor line | Saves a Maven Central lookup | Breaks the stated "final patch of the minor line" convention the table documents and depends on (`1.9.25` not `1.9.0`, `2.0.21` not `2.0.0`) — silently weakens what the table claims | Do the real lookup per line at implementation time (not from training data / this research's necessarily-stale web results), same as v0.11 did |
| Forcing a line to "pass" by rounding up a missing kctfork pairing or silently skipping the author-side half | Keeps the matrix looking uniform across all lines | Directly contradicts the milestone brief's own explicit instruction: "a line with no usable pairing is reported as a real finding, not forced" | If a line's real pairing doesn't exist (not expected here, per the CHANGELOG evidence above, but must be reconfirmed live against Maven Central, not this research alone), disclose it exactly like v0.9's honestly-Pending items were disclosed |

## Feature Dependencies

```
Confirmed kctfork release per line (2.1/2.2/2.3/2.4)
    └──requires──> Real Maven Central / kctfork-release lookup at implementation time
                       (this research's CHANGELOG-based findings are MEDIUM confidence —
                        a real artifact-existence check is still required, not optional)

Representative final-patch pin per line
    └──requires──> Real Kotlin-releases-page lookup per line (2.1.x/2.2.x final patch not
                        yet nameable from this research with HIGH confidence — multiple
                        patches confirmed to exist, "final" one is time-sensitive)
    └──enables──>  Gradle property + testKt2X task (mirrors testKt19/testKt20 pattern exactly)

Consumer-side 7-construct-category fixture run per line
    └──reuses──>   the already-generalized kettle.skew.* multiplatform-JavaExec route (Phase 75)
                        — NOT a new mechanism, pure extension

Author-side kctfork suite run per line
    └──produces──> kt21.txt / kt22.txt / kt23.txt / kt24.txt exclusion ledgers
                       (same CATEGORY | reason format as kt19.txt/kt20.txt)
    └──depends-on──> the 2.2.x context-parameter/opt-in-flag decision (see Anti-Features) —
                        this ONE decision, made once, determines the CONSTRUCT-ABSENT entry
                        count for BOTH kt22.txt and kt23.txt consistently

docs/COMPATIBILITY.md table + CI drift guard
    └──requires──> every one of the above, PLUS the already-flagged pre-existing stale-doc
                        fix (2.4.20 reference, renamed Gradle property names) called out
                        directly in the milestone brief — this is a real pre-existing bug,
                        not new-line-specific work, and blocks the table being trustworthy
                        regardless of how many new lines are added
```

### Dependency Notes

- **2.4.x is the only line with zero upstream research dependency** — its answer (full suite, nothing
  excluded) is already sitting in `docs/COMPATIBILITY.md` today, under the "current line" label, measured by
  the same CI that will become its own frozen `testKt24` row. This should be the fastest phase/plan in the
  milestone, and any surprise finding there (an exclusion appearing where the current-line row shows none)
  is a regression signal worth stopping for.
- **2.2.x's context-parameter/opt-in-flag decision gates 2.3.x's exclusion-list shape**, not the reverse —
  do 2.2.x's research and decision first, then apply the same choice to 2.3.x for consistency rather than
  re-litigating it.
- **2.1.x has no real dependency on the 2.2.x decision** — its CONSTRUCT-ABSENT set is expected to mirror
  `kt20.txt` almost exactly (2.1.x predates the context-parameter/contracts boundary entirely, same as
  2.0.21), so it can be done independently, in parallel, or in any order relative to 2.2.x/2.3.x.
- **The pre-existing stale-doc fix (2.4.20 literal, renamed `kettleKotlinGradlePluginStdlib`/
  `kettleKotlinMatrix` properties) is NOT gated on any new line landing** — it's a standalone correctness fix
  the brief surfaces alongside the matrix extension, and could be done first/separately without waiting on
  any of 2.1/2.2/2.3/2.4's own research.

## MVP Definition

### Launch With (this milestone)

- [ ] Real kctfork-pairing confirmation for 2.1.x/2.2.x/2.3.x (Maven Central lookup, not assumption) — table
      stakes, blocks everything else for those three lines
- [ ] Representative final-patch pin named for each of 2.1.x/2.2.x/2.3.x, plus 2.4.x's own frozen pin
- [ ] `testKt21`/`testKt22`/`testKt23`/`testKt24` Gradle tasks + properties, mirroring `testKt19`/`testKt20`
- [ ] Consumer-side 7-construct-category proof per line (reusing the existing multiplatform-`JavaExec` route)
- [ ] Author-side full kctfork suite run per line + named `kt21.txt`/`kt22.txt`/`kt23.txt`/`kt24.txt` ledgers
- [ ] One explicit, documented decision on the 2.2.x/2.3.x context-parameter opt-in-flag question (either
      direction is acceptable; silence/inconsistency between the two lines is not)
- [ ] `docs/COMPATIBILITY.md` + `docs/version-configuration.md` corrected (new rows AND the pre-existing
      stale `2.4.20`/renamed-property references)

### Add After Validation (if findings warrant)

- [ ] If 2.2.x's opt-in-flag decision lands on "thread the flag through," the same flag-handling mechanism
      should be reused for 2.3.x and (if ever revisited) 2.1.x — not re-invented per line
- [ ] If any line's real kctfork pairing turns out NOT to exist (contradicting this research's CHANGELOG
      reading), the honest-Pending disclosure pattern from v0.9's 4 blocked requirements is the precedent to
      follow, not a forced workaround

### Future Consideration (explicitly out of this milestone)

- [ ] Growing the 7 fixture construct categories to cover 2.1-2.4's own *new* language features (guard
      conditions, explicit backing fields, collection literals, unused-return-value checker, nested type
      aliases, context-sensitive resolution) — real, separate candidate work, not version-matrix extension
- [ ] Publishing the 2.1/2.2/2.3/2.4 compiler-plugin builds (today only the current line's plugin is
      published, same as 1.9/2.0 — this milestone's brief doesn't ask to change that)
- [ ] Re-litigating the already-closed K1-vs-K2 question — 2.4.0 confirms K1 is fully removed going forward,
      so `kt19.txt` is now provably the ONLY line that will ever need true K1-BEHAVIOURAL entries; no new
      line in this milestone needs that category

## Feature Prioritization Matrix

| Line/Item | Research Value | Implementation Cost | Priority |
|-----------|-----------------|----------------------|----------|
| 2.4.x freeze | LOW (already measured) | LOW | P1 — do first, fastest, confirms nothing regressed |
| 2.1.x full matrix | MEDIUM (confirms kt20.txt-shaped prediction holds one line further back) | LOW–MEDIUM | P1 |
| 2.3.x full matrix | MEDIUM (mostly confirms 2.2.x's decision generalizes) | LOW–MEDIUM | P1 |
| 2.2.x full matrix + opt-in-flag decision | HIGH (the one line with a real open engineering/scope decision) | MEDIUM–HIGH | P1 — but sequence it before 2.3.x so the decision carries over |
| Pre-existing stale-doc fix (2.4.20 literal, renamed properties) | LOW research value, high correctness value | LOW | P1 — standalone, no dependency |
| Opt-in-flag threading mechanism (if chosen) | — | MEDIUM | P2, conditional on the 2.2.x decision |
| Growing construct categories beyond 7 | HIGH long-term | HIGH | P3 — explicitly future milestone |
| Publishing older-line plugin artifacts | — | MEDIUM | P3 — explicitly out of scope per brief |

## Sources

- `docs/COMPATIBILITY.md` (this repo) — existing table, "representative line" convention, CI wiring,
  HIGH confidence (it's Kettle's own live-enforced, CI-drift-guarded source of truth)
- `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt`, `kt20.txt` (this repo) — real, already-measured
  exclusion categories and reasons for the two existing older lines, HIGH confidence (real recorded findings,
  not research)
- `.planning/PROJECT.md` (this repo) — v0.18 milestone brief's target features and v0.11's own retrospective
  accomplishment text, HIGH confidence (project's own authoritative state)
- [What's new in Kotlin 2.1.0](https://kotlinlang.org/docs/whatsnew21.html) (official docs) — HIGH confidence
- [What's new in Kotlin 2.2.0](https://kotlinlang.org/docs/whatsnew22.html) (official docs) — HIGH confidence
- [What's new in Kotlin 2.3.0](https://kotlinlang.org/docs/whatsnew23.html) (official docs) — HIGH confidence
- [What's new in Kotlin 2.4.0](https://kotlinlang.org/docs/whatsnew24.html) (official docs) — HIGH confidence
- [Kotlin 2.1.0 released (JetBrains blog)](https://blog.jetbrains.com/kotlin/2024/11/kotlin-2-1-0-released/) —
  MEDIUM-HIGH (corroborating, official)
- [Kotlin 2.2.0 released (JetBrains blog)](https://blog.jetbrains.com/kotlin/2025/06/kotlin-2-2-0-released/) —
  MEDIUM-HIGH
- [Kotlin 2.3.0 released (JetBrains blog)](https://blog.jetbrains.com/kotlin/2025/12/kotlin-2-3-0-released/) —
  MEDIUM-HIGH
- `zacsweers/kotlin-compile-testing` CHANGELOG.md (official project changelog, fetched directly) — per-release
  Kotlin-version pairings (`0.7.0`→2.1.0, `0.8.0`→2.2.0, `0.9.0`→2.2.20, `0.10.0`-prep/`0.12.0`→2.3.0,
  `0.13.0`→2.4.0, `0.14.0`→2.4.20), MEDIUM-HIGH confidence (official changelog text, but not independently
  cross-checked against Maven Central artifact listings in this research pass — do that check before
  committing to a pairing in implementation)
- WebSearch (versionlog.com, alternativeto.net, InfoQ, InfoWorld) for 2.1.x/2.2.x patch-release dates — LOW-
  MEDIUM confidence, used only to establish that multiple post-`.0` patches exist per line (not to name a
  definitive "final patch" — that needs a real lookup at implementation time)

---
*Feature research for: Kettle v0.18 Kotlin Version Matrix Extension*
*Researched: 2026-11-03*
