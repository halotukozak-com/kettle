# 212-02 Summary

PR: https://github.com/halotukozak-com/kettle/pull/269 (non-draft, not merged), head 532008acf87d3320c944810779a38d92d0a7b12a, branch feat/sealed-child-in-class, worktree .claude/worktrees/sealed-class (cut from origin/main 89a371a63).
SCRATCH = /private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p212-02 (logs red-mapper.log, red-fixtures-3.10.1.log, green*-fixtures-<leg>.log, existing-*.log, ktlint2.log).

## Design as built (leaf-first, family B only)
- KotlinToScala3Mapper: `hostedNestedNames` registry (dotted Kotlin names of hosted nested classes and objects) and `isEmittableChild` (top-level or in registry).
- NestedClassRouting.mapHostedClass: hosts nested classes, objects, enums first, then maps the class with `mapper::isEmittableChild`; registers itself; on null result removes registry entries under its path. hostNestedObjects registers each hosted object.
- Not done in this plan: the shared sibling-ordering helper (family A, 212-03). Top-level predicate in buildCompanionObjectDef untouched. No emitter change.
- Side effect: for a hosted class that fails to map, its nested declarations are now mapped (and may emit their own refusals) before the class result is known.

## Red (commit 312bc5bea, tests only)
- Mapper: pin 1 failed at diagnostics-empty (the sealed refusal); pin 2 (child does not map, stays open, one refusal) passed.
- Fixtures on 3.10.1, 6 of 6 failed: plugin mode with "expected no Kettle warnings; got: sealed class ... declared inside another class body"; jar twins with "No given instance of Mirror.SumOf ... not a generic sum"; non-exhaustive pair "expected compilation to fail but it succeeded".
## Green
- Mapper tests (HostedSealed*, *Sealed*, *Nested*) BUILD SUCCESSFUL.
- Six fixtures on 3.3.9, 3.9.0, 3.10.1: BUILD SUCCESSFUL each (own invocation). Existing filters `sealed` (48 pass), `mirror` (10), `unsup151-45` (18) on 3.10.1: pass, expected.check unchanged.
- Kotlin-direct check (kotlinc 2.0.21): `closed(count:3:0);open:42:boom;half:2` and `continue:a:5;done:b` equal the fixture output. Labels order (Window,Count / Done,Continue) comes from scalac's Mirror, ordinals consistent with it.
- Non-exhaustive: scalac "It would fail on pattern case: _: kettle.sample.Breaker.State.HalfOpen" on 3.10.1 (check text identical on all legs since fixtures pass).
- ktlintCheck BUILD SUCCESSFUL. Identifier greps on diff, commits, PR body: empty.

## Finding (not fixed)
Plugin mode only, Scala 3.3.9 only: for a data class child `Continue<Input, Output>(override val output: Output, ...)` of a generic interface with `val output: Output`, `c.output` on the child type is "Ambiguous overload ... value output in class Continue" (also with Done). Jar mode passes on 3.3.9; 3.9.0 and 3.10.1 pass in both modes. Unrelated to sealing; the fixture reads `d.output` through the parent instead. Needs its own investigation.

## Not done
- Parity (before/after TASTY hashes, jar digests, javap-parity) and the arrow-resilience re-derivation (sealed-child 3 -> 0, TASTY SEALED dump) were not run; CI is the only broader check.
- Consumer cache not cleared (fixtures in kettle-compiler-plugin derive in-process; kettle-consumer tests not run).
- docs/guide/unsupported-constructs.md rows (lines 68, 141) not edited (belongs to the closure plan).
- Real Decision.Continue (Duration property, private constructor) not covered; fixture uses Long.
- IR plugin-source lane for hosted sealed classes only covered by the plugin-mode fixtures.
