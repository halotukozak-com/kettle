# 235-04 DIAGNOSIS: nested data class `copy` with a package-qualified result type

SCRATCH used: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p235-04` (all logs, derived jars, TASTY dumps below live there).
Cut: `origin/main` `91d5bf9792a4061566927bd23b4a2d3d8effabfd` (contains #224, #225, #228; merge gate verified with `gh pr list --state merged` and `git merge-base --is-ancestor 91d5bf979 origin/main`).
Branch `fix/nested-data-class-copy` in the agent worktree (no second worktree was created).

## Scope note

The plan was written against 13 members ("is not defined in inferred type"). The re-count on the cut gives 19 (arrow-core 5, arrow-eval 9, arrow-fx-coroutines 5), the number already recorded in `214-02-CAUSES.md`. Same cause, same message; the 13 of the plan were a pre-#224 count. Not widened to the other four causes of `214-02-CAUSES.md`.

## Commands

1. Derive and check arrow-eval on 3.10.1 (scratch copy of the dashboard dump test with the smoke step removed, untracked, deleted before commit):
   `ARROW_OUT=$SCRATCH/p235-04/out-before ARROW_MODULES=arrow-eval ./gradlew :kettle-testkit:test --rerun --tests '*ScratchNestedCopyDumpTest' --console=plain -PscalaTestVersion=3.10.1` (log `before-eval-3101.log`, BUILD SUCCESSFUL).
   Result line: `SCALACSUM 282 234 15 33` (members, ok, failed, unreferenced); the failed set is 9 x "X is not defined in inferred type ...", 3 x `Later.copy` "Cannot resolve reference to type arrow.eval.type.Later.", 3 x "method value in class ... must be called with () argument".
2. Real dotc printer on the derived `arrow/eval/Eval.tasty`:
   `java -cp scala3-compiler_3-3.10.0:scala3-library_3-3.10.0:tasty-core_3-3.10.0:scala3-interfaces-3.10.0:scala-library-3.10.0 dotty.tools.dotc.core.tasty.TastyPrinter arrow/eval/Eval.tasty` (output `eval-before.plain.txt`).

## Emitted output (verbatim, from `eval-before.plain.txt`)

`Eval.Now.copy` (the synthesized full-arity copy of a nested data class). The parameter type is owner-qualified (`THIS Now` over `THIS Eval[ModuleClass]` over the package); the RESULT type is `Now` with prefix `TERMREFpkg arrow.eval`, the package, not `Eval[ModuleClass]`:

```
  1017:           DEFDEF(33) 70 [copy]
  1020:             PARAM(13) 18 [value]
  1023:               IDENTtpt 5 [A]
  1025:                 TYPEREF 5 [A]
  1027:                   THIS
  1028:                     TYPEREF 59 [Now]
  1030:                       THIS
  1031:                         TYPEREF 54 [Eval[ModuleClass]]
  1033:                           TERMREFpkg 3 [arrow[Qualified . eval]]
  1035:             APPLIEDtpt(14)
  1037:               TYPEREF 59 [Now]
  1039:                 TERMREFpkg 3 [arrow[Qualified . eval]]      <- result prefix: the package
  1041:               TYPEREF 5 [A]
```

`Eval.Later` carries three `copy` DEFDEFs. The two Kotlin-declared ones (`copy(f)` at 1538, `copy()` at 1580) have the owner-qualified result (`TYPEREF 57 [Later]` over `THIS Eval[ModuleClass]`). The synthesized one (`copy(mode, f)`, 1613) has the package-qualified result:

```
  1642:             APPLIEDtpt(14)
  1644:               TYPEREF 57 [Later]
  1646:                 TERMREFpkg 3 [arrow[Qualified . eval]]      <- package again
```

Owner path of the real class (Kotlin metadata, `javap`): `arrow/eval/Eval$Now`, i.e. `Eval.Now`; the class itself, its companion (`nestedCaseCompanion`, which builds its self type with `owner = <outer>`) and every parameter reference use the owner path. Only `CaseClassSynthesis.classMembers` receives a self type built by `Scala3TypeRef.inPackage(pkg, simpleName, ...)` in `mapClassDef`, because `mapClassDef` is not told the owner (`mapHostedClass` attaches it afterwards with `.copy(owner = ownerRef)`).

## Nesting is the variable

Every nested data class of the three jars fails (arrow-core 5 of 5, arrow-eval 9 of the 9 with a synthesized `copy`, plus `Later`; arrow-fx-coroutines 5), none of the top-level data classes of the same jars appears in a failed list. Plain-jar scan of nested data classes (`nested-data.py`): arrow-core 5 (`Either$Left/Right`, `Ior$Both/Left/Right`), arrow-eval 10 (`Eval$Always/Defer/Later/Memoize/Now`, `SuspendEval$Always/AtMostOnce/Defer/Later/Memoize`), arrow-fx-coroutines 5 (`Race3$First/Second/Third`, `CyclicBarrier$Awaiting/Resetting`; `ExitCase.Cancelled/Failure` are in the failed list of the probe too).

## Cross-check against scalac

`214-02-DIAGNOSIS.md` (same cut): hand-written `sealed abstract class Ei[+A,+B]; object Ei { final case class Left[+A](value: A) extends Ei[A, Nothing] }` with `(??? : ref.Ei.Left[?]).copy(???)` compiles under `-Werror` (control `nested-case-copy`, success=true). scalac accepts its own form (copy result owner-qualified) and rejects Kettle's (copy result package-qualified, naming a class `arrow.eval.Now` that does not exist).

VERDICT: generator-bug
DECIDES: Task 2 runs. Fix in `kettle-mapper`: build the self type of a nested class from its owner so the synthesized `copy` returns the owner-qualified type. No intended negative is proposed.

## Expected differing classes (listed in advance)

Only the `.tasty` entries whose outermost class hosts a nested data class and only the `copy` DEFDEFs of those nested classes. By the scan above: arrow-core `arrow/core/Either.tasty`, `arrow/core/Ior.tasty`; arrow-eval `arrow/eval/Eval.tasty`, `arrow/eval/SuspendEval.tasty`; arrow-fx-coroutines `arrow/fx/coroutines/ExitCase.tasty`, `arrow/fx/coroutines/Race3.tasty`, `arrow/fx/coroutines/CyclicBarrier.tasty`. kotlin-stdlib: none (0 nested data classes in the scan of kotlin-stdlib 2.4.21). Every `.tasty` outside this list, and the three non-pickler jars entries, must be byte-identical. In the emitter and consumer snapshot suites the expected differing units are those that map a nested data class (the nested-class shape tests); every difference outside them blocks the plan.
