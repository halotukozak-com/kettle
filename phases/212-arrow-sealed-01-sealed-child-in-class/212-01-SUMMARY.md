# 212-01 Summary

Measurement only; no production code, test, fixture, commit, push or PR. SCRATCH = `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p212-01`. Probe worktree `.claude/worktrees/sealed-probe` (branch `measure/sealed-nested-child`, from `origin/main` 89a371a63), left clean (0 commits ahead, empty `git status`).

Machine lines (also in 212-01-MEASUREMENT.md):
```
212 design: leaf-first
212 emitter change: none
```

Results
- Mapper dump (Task 1): all five declarations are refused with `SEALED_HIERARCHY_NOT_EMITTABLE`; every child of every one maps with no diagnostic of its own, so D-3 has no census instance. `Target` (top-level) is already sealed today; only `TargetWithFoci` is refused. Not done: IR-lane dump.
- Scala side (Task 2): hand-written Scala 3 for all shapes (including children in an unrelated object) compiles with exhaustive match under `-Werror` on 3.3.9, 3.9.0, 3.10.1; real Kettle pickler over real mapper output (post-hoc sealed) is accepted by scalac on all three legs for depth-2 children, sealed-node-as-child, generic sealed interface, siblings, unrelated-class child, and a hand-built private hosted child. No emitter change.
- Design (Task 3): leaf-first with a module-level registry of hosted paths and a single ordering helper; recompute rejected (parallel tree walk, refusal suppression/re-raise).
- Unrelated-class child (extra scope): metadata lists it; name derivable from parent metadata; correctness needs the child to actually be hosted, hence cross-unit order or a registry from a prior pass; small-to-medium, one PR after 212-02/03; private child is medium-to-large and a separate decision (D-2).
- Findings to carry into fixtures: `Mirror.SumOf` fails for non-case-class children even when sealed (red recipe in 212-COMMON B only works for data-class children); `Decision[Int, String]` produces `Unreachable case` for `Done` because `Any?` maps to `java.lang.Object`.
- Pins: no existing test pins the refusal of a hosted sealed class; docs rows at `docs/guide/unsupported-constructs.md` lines 68 and 141 to edit.

Files: `planning-files/212-01-MEASUREMENT.md`, `planning-files/probe-sources/`, `planning-files/dumps/`.
Deviations: scala-cli for 3.10.1 hit HTTP 429 (not retried); used Gradle-cached compilers for all three legs. Built `kettle-runtime` into the scratch emitter test classpath (reverted).
