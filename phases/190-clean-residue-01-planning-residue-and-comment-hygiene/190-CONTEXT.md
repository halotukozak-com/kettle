# Phase 190: Planning Residue and Comment Hygiene - Context

Milestone v0.27 items (2) and (3). Folds in item B of the refactor/naming audit (comment prose trimming) and the old-label rewrite of 157-04.

## Measured at planning time (main @ c483fe20a)
- 18 tracked files outside `.planning` mention `Phase NN`, `.planning` or `GSD`.
- Kotlin/Scala/kts: 10 hits, all in test names or test comments (IrModuleExtractorTest 2, SuspendAbiGroundTruthTest 1, EnclosingClassTypeParamBoundRefusalTest 1, FBoundedMethodTypeParamNarrowingTest 1, SealedMappingTest 1, KotlinDeclsTest 1, Scala3TreeTest 2, Scala3TreePicklerTest 1). Test NAMES are backtick method names: renaming changes the JUnit test id, so per-testcase compare must map old to new names (rename table in the PARITY file).
- Non-code: ARROW-COVERAGE-BASELINE.md 16, examples/consumer-showcase/verify.sh 14, examples/consumer-showcase/build.sbt 8, .gitignore 4, scripts/blanket-gate.sh 2, kettle-sbt-plugin/build.sbt 1, .github/workflows/ci.yml (count by the census).
- Requirement/rule IDs in comments (pattern `[A-Z]{3,}-[0-9]{2}`) are counted by 190-01; the earlier cleanup already removed most of the code ones.
- `.claude/` is untracked (gitignored): skills there that cite removed things are local files, edited directly by the user's workflow, not by a PR. Phase 190-03 lists them for the user.
- Order: 190-01 (pure census, no dependency) first; 190-02 non-code files next (docs/ waits for Phases 166/167); 190-03 last, after 190-01/02, Phase 188 and the Phase 151 PRs that touch the same engine lines.

## Comment rule
Keep a comment only if it states a non-obvious why that the code and its names cannot. Delete narration, history ("used to", "since v..."), and citations of phases, milestones, requirement IDs, rule IDs and planning docs, even when the sentence has a real why: reword the why without the citation. Never touch license headers or `@Suppress` justifications that name an external issue (those are not planning residue; external URLs stay).

## Proof
Comment-only edits in main modules are proven by javap parity (comments do not reach bytecode: differences=0 must be trivial) plus `ktlintCheck`; test-only modules and test renames are proven by the rename table plus a per-testcase compare that applies it; non-code files are proven by the CI job-graph diff. The residue script is repo tooling (`scripts/check-residue.py`, allow-list in `scripts/residue-allowlist.txt`), so the Phase 191 CI gate can run it.
