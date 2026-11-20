# Requirements: Kettle (v0.29 CI Speed-Up)

v0.22 is archived in `milestones/v0.22-REQUIREMENTS.md`. Research behind this milestone: `research/ci-speedup/{A-ci-timing-audit,B-test-suite-and-module-graph,C-industry-practices}.md`.

## v0.29 Requirements

Closed partial 2026-11-20: CI-SELECT-01 complete; CI-COST-01, CI-PROOF-01, CI-QUEUE-01, CI-SPEED-01 and TEST-ENABLE-01 partial (accepted deviation, owner closed the milestone). Archived in [`.planning/milestones/v0.29-REQUIREMENTS.md`](milestones/v0.29-REQUIREMENTS.md).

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
