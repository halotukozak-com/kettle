# 214-02 CAUSES: classified causes after the 235-02 and 235-03 repairs

Cut: `origin/main` `91d5bf9792a4061566927bd23b4a2d3d8effabfd` (contains #225 and #228, both MERGED; nothing is "covered by open PR #228"). Evidence: `214-02-DIAGNOSIS.md`. Measured legs: 3.3.9, 3.9.0, 3.10.1 over arrow-core, arrow-eval, arrow-fx-coroutines, arrow-core-jackson, arrow-core-jackson2. Failed members: 27 on 3.9.0 and 3.10.1, 40 on 3.3.9.

Every NEW cause row of `235-03-PARITY.txt` has a row below or is recorded as gone:

| 235-03 PARITY row | Result on the cut |
|---|---|
| `<Case>.copy` "X is not defined in inferred type" | cause 1, 19 members |
| `Eval.Later` value "must be called with ()" and copy "arrow.eval.type.Later" | causes 2 (3 members) and 3 (3 members) |
| jackson/jackson2 "Missing type parameter" | gone (0 failed), fixed by #225 |
| fx-coroutines `Resource$package.resource` "does not take parameters" | cause 4, 2 members |
| (not in PARITY) 3.3.9 type-alias failures, mentioned only as a leg difference | cause 5, 13 members on 3.3.9 only |

CAUSE: nested case-class copy with a package-qualified result type
- COUNT: 19 (arrow-core 5, arrow-eval 9, arrow-fx-coroutines 5), same on all three legs.
- MESSAGE: `arrow.core.Left is not defined in inferred type arrow.core.Left[arrow.core.Either.Left[?]#A]`
- FIRST MEMBER: `arrow.core.Either.Left.copy`
VERDICT: generator-bug
- Proposed shared code area: `kettle-mapper` `CaseClassSynthesis.classMembers` (result type of the full-arity `copy` is the class self type whose prefix is the package for a nested class).
- Proposed owner: a new fix plan in phase 235 (suggested id 235-09; the orchestrator adds it to PROPOSED-ROADMAP.md), with a gating proof test over arrow-eval (smallest affected jar, 9 members).

CAUSE: Eval.Later copy overloads unresolvable
- COUNT: 3 (arrow-eval), same on all three legs.
- MESSAGE: `Cannot resolve reference to type arrow.eval.type.Later.`
- FIRST MEMBER: `arrow.eval.Eval.Later.copy` (overloads `#1`..`#3`)
VERDICT: generator-bug (probable; no hand-written equivalent exists because scalac forbids extra `copy` overloads; not separately reproduced)
- Proposed shared code area: same as cause 1 (nested class with more than one `copy` DEFDEF, see the KDoc of `classMembers`). Proposed owner: the same plan as cause 1; the plan re-measures these 3 after the fix and splits them off only if they stay.

CAUSE: property `value` and function `value()` on one class
- COUNT: 3 (arrow-eval: `Eval.Later` 1, `Eval.Now` 2), same on all three legs.
- MESSAGE: `method value in class Later must be called with () argument` (E100)
- FIRST MEMBER: `arrow.eval.Eval.Later.value`
VERDICT: real-kotlin-limit
- Proof: hand-written scalac rejects both defs on one class (`[E120] Conflicting definitions: def value: A ... and def value(): A ... neither has parameters`).
- Proposed `docs/guide/feature-parity.md` text (section "Known gaps and limitations found along the way", to be written by 235-08 only after the user approves the entry): "A Kotlin class can declare a property and a function with the same name and no parameters (for example `Lazy.value` plus a `value()` function). Scala 3 has no form with both, so the class is derived with both members present in the TASTY, but a Scala caller cannot call the property form: scalac reports `method value ... must be called with ()`." Proposed intended-negative entry: `Eval.Later.value`, `Eval.Now.value` (property/function same-name pair). Not approved.

CAUSE: function named like a sibling package
- COUNT: 2 (arrow-fx-coroutines: `Resource$package.resource` overloads `#1`, `#2`), same on all three legs.
- MESSAGE: `package arrow.fx.coroutines.resource in package arrow.fx.coroutines does not take parameters` (E050)
- FIRST MEMBER: `arrow.fx.coroutines.Resource$package.resource#1`
VERDICT: real-kotlin-limit
- Proof: hand-written scalac `package ref.resource` plus `package ref; def resource(a: Int)` gives `[E161] resource is already defined as package ref.resource in package ref` and the same E050 on the call.
- Proposed `docs/guide/feature-parity.md` text (to be written by 235-08 after approval): "Kotlin allows a top-level function and a package of the same name in one package (arrow-fx-coroutines has the function `arrow.fx.coroutines.resource` and the package `arrow.fx.coroutines.resource`). Scala 3 forbids a term and a package of the same name in one scope, so the function cannot be called by its simple name from Scala." Proposed intended-negative entry: `arrow.fx.coroutines.resource` (function vs package). Not approved.

CAUSE: bare reference to a parameterised type alias (3.3.9 only)
- COUNT: 13 on 3.3.9 (arrow-core 10, arrow-fx-coroutines 3); 0 on 3.9.0 and 3.10.1.
- MESSAGE: `type EitherNel takes type parameters`
- FIRST MEMBER: `arrow.core.EitherKt$package.EitherNel`
VERDICT: measurement-bug
- Proof: hand-written `type Nel[A] = List[A]` referenced as `type R1 = ref.Nel` fails on 3.3.9 and compiles on 3.9.0.
- Proposed fix: probe reference form for a parameterised alias (applied to wildcard arguments, or skipped on 3.3.9) in `DerivedSurfaceScalac` `memberPath` / alias handling; owner: a probe-fix plan in phase 235 (suggested id 235-10; the orchestrator adds it). The count stays on 3.3.9 until the probe is fixed (nothing is filtered).

## Totals
| Cause | 3.3.9 | 3.9.0 | 3.10.1 | Verdict |
|---|---|---|---|---|
| 1 nested copy result prefix | 19 | 19 | 19 | generator-bug |
| 2 Eval.Later copy | 3 | 3 | 3 | generator-bug (probable) |
| 3 value property vs function | 3 | 3 | 3 | real-kotlin-limit |
| 4 function vs package | 2 | 2 | 2 | real-kotlin-limit |
| 5 bare parameterised alias | 13 | 0 | 0 | measurement-bug |
| total failed | 40 | 27 | 27 | |

## Unverified
- Cause 1 was not reproduced with a small Kotlin fixture (the real jars are the reproduction); the control is hand-written Scala only.
- Cause 2 is not reproduced separately; whether the cause 1 fix removes it is unknown.
- Cause 3: which `value` overload fails varies between runs (overload numbering), only the count 3 is stable.
- Cause 5: the TASTY of the alias definitions was not printed.
- Jackson/jackson2 and the other Arrow modules not listed above were not re-measured; only the five modules of the 235-03 measurement were.
- The documented intended-negative wording is a proposal only.
