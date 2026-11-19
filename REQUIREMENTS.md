# Requirements: Kettle (v0.29 CI Speed-Up)

v0.22 is archived in `milestones/v0.22-REQUIREMENTS.md`. Research behind this milestone: `research/ci-speedup/{A-ci-timing-audit,B-test-suite-and-module-graph,C-industry-practices}.md`.

## v0.29 Requirements

- [ ] **CI-COST-01** (Phase 152, revised 2026-11-13): The default Kotlin line runs per push or pull request and all lines run nightly and on `workflow_dispatch`; the three push Scala legs stay; `runs-on` is overridable by `CI_RUNNER`; `paths-ignore`/path filters contain only audit-proven unread paths, guarded by a unit-tested script.
- [ ] **CI-SELECT-01**: A pull request runs only the module and test sets its changed paths can affect (module graph plus a hand-written override table for `kettle-testkit`, consumer fixtures, expected.check folders, `docs/COMPATIBILITY.md`); anything touching `buildSrc`, `gradle/`, `ci.yml`, version pins or an unmapped path runs everything; `main`, the nightly and `workflow_dispatch` run everything.
- [~] **CI-PROOF-01 (PARTIAL: local replay and dependency cross-check done; the live proof PRs were dropped by user decision 2026-11-16, see 160-03-SUMMARY.md)**: A periodic full run proves selection never hid a failure: a deliberately broken change in each mapped area is caught by its selected subset, recorded in a result file.
- [~] **CI-QUEUE-01 (PARTIAL: mechanism delivered and measured, the short-job wait improvement is not demonstrated, see 161-VERIFICATION.md)**: Short jobs (lint, `build`, `collect-reports`, pull-request jobs) never wait behind a long suite: runner labels (for example `ci-fast`), `max-parallel` on matrices, and a decision on a scheduler, measured by queue-wait median and p90.
- [ ] **CI-SPEED-01**: Fail-fast ordering, Gradle build and compile caches that actually hit on the self-hosted runners, test sharding for `test-plugin` and `test-gradle-plugin`, and a flaky-test retry policy that does not hide real failures, each with a measured effect.
- [~] **TEST-ENABLE-01 (PARTIAL: launcher suites run nightly and green, the Kotlin/Native probe stays off by decision, see 163-VERIFICATION.md)** (Phase 999.4): The 16 `@Disabled` gradle-plugin test classes (sbt, Mill, scala-cli) and the Kotlin/Native probe run in CI as a nightly or labelled-runner job, with the launchers installed on the runners.

### Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| CI-COST-01 | 152 | Pending |
| CI-SELECT-01 | 160 | Pending |
| CI-PROOF-01 | 160 | Partial: local checks only, live proof PRs dropped (160-03-SUMMARY.md) |
| CI-QUEUE-01 | 161 | Partial (161-VERIFICATION.md) |
| CI-SPEED-01 | 162 | Pending |
| TEST-ENABLE-01 | 163 | Partial (163-VERIFICATION.md) |

## v0.24 Requirements

- [x] **DETEKT-01** (Phase 227): detekt runs in CI in its own job, with type resolution over every Kotlin module, and fails on a new `!!`, ZipFile import, planning-identifier or KNOWN-GAP comment, `requireNotNull` call or `shouldBe`/`shouldNotBe` import; baselines hold only pre-existing violations (`requireNotNull` boundary sites carry a justified `@Suppress` instead), and the built-in rule sets are measured and the useful ones enabled.
- [ ] **SUPPR-01** (Phase 228): Every remaining suppress is listed by rule and file and classified removable by model change, removable by config, or irremovable with the reason.
- [ ] **SUPPR-02** (Phase 229): The removable suppresses are removed by fixing the cause, the budget is lowered with each slice, and no rule is disabled globally or baselined to do it.
- [ ] **SUPPR-03** (Phase 230): The closing census equals the budget, each remaining suppress has a recorded reason, and the contributor docs state the policy.
- [ ] **TIDY-01** (Phase 231): Every removal candidate (class, function, test, script, resource) is listed with reference-search evidence; tests carry a reason and a covering test.
- [ ] **TIDY-02** (Phase 232): The candidates are removed in slices with equal-or-explained build and test counts and unchanged emitted bytes.
- [ ] **TIDY-03** (Phase 233): Unused scripts are removed and a tested CI guard fails on a new unreferenced script.
- [ ] **TIDY-04** (Phase 234): The tidy conventions are enforced by detekt with a shrinking baseline, the closing census equals the result, and the docs state what is enforced.

| Requirement | Phase | Status |
|-------------|-------|--------|
| DETEKT-01 | 227 | Complete 2026-11-19 |
| SUPPR-01 | 228 | Pending |
| SUPPR-02 | 229 | Pending |
| SUPPR-03 | 230 | Pending |
| TIDY-01 | 231 | Pending |
| TIDY-02 | 232 | Pending |
| TIDY-03 | 233 | Pending |
| TIDY-04 | 234 | Pending |

## Carried over (not part of v0.29)

SCALA-NIGHTLY-01 (145), LINT-01 (148), WARN-ZERO-01 (153) stay with v0.24; UNSUP-ZERO-01 (151) has no owning milestone since v0.23 closed PARTIAL on 2026-11-17 (see below). They are re-listed when their milestones start.

UNSUP-ZERO-01 status 2026-11-17: v0.23 closed PARTIAL by user decision (`close-partial`); the requirement is NOT satisfied, NOT ticked, and stays pending with no owning milestone until a follow-up phase or milestone takes it (archive: `milestones/v0.23-REQUIREMENTS.md`). Details: PARTIAL, not ticked. 9 of the 18 original registry entries are retired; 9 remain, and not all are proven (c): CLASS_LEVEL_APPLIED_FBOUND and FBOUNDED_METHOD_TYPE_PARAMETER are open (b) lifts, marker-bearing reified functions are user-deferred to the KType-macro milestone, and the generic value class residuals, sealed foreign-owner children, DEFAULT_ARGUMENT and INNER_CLASS shapes lack a committed pinned-compiler (c) proof (`phases/151-*/151-REGISTRY-AUDIT.md`, `151-FOLLOWUPS.md`, `151-CLOSURE.md`).

## Out of Scope

- A timing script or a committed baseline (Phase 159 dropped by the user, 2026-11-13): before/after numbers are taken with `gh` when a phase needs them; `research/ci-speedup/A-ci-timing-audit.md` is the before.

- Branch protection, rulesets, secret scanning: blocked on the private free plan, owned by v1.0.0.
- GitHub-hosted runners for the test jobs: all jobs stay on the self-hosted runners.
