# 214-02 DIAGNOSIS: causes that surfaced after the 235-02 and 235-03 repairs

SCRATCH: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad`
Cut: `origin/main` `91d5bf9792a4061566927bd23b4a2d3d8effabfd` (merge of PR #228). Detached scratch worktree `$SCRATCH/214-02-wt` (removed at the end of the plan).

## Merge gate (COMMON section I)
- PR #225 (235-02, star projection): MERGED (`9eff24964` is an ancestor of the cut).
- PR #228 (235-03, tasty-unreadable): MERGED at measurement time (`b9fac566f` is an ancestor of the cut; main head is its merge commit). The assignment expected it open; it was not, so nothing is marked "covered by open PR #228". Measured on the cut: `tasty-unreadable` = 0 in every consumer file on 3.3.9, 3.9.0, 3.10.1 (was 28).

## Commands
1. Copied `/Users/bartlomiejkozak/gsd-dashboard/arrow-scratch/ScratchArrowConsumerDumpTest.kt` and the widened `DerivedSurfaceSmoke.kt` into the scratch worktree (untracked/uncommitted there), then per leg, one module per Gradle invocation of `:kettle-testkit:test`:
   `ARROW_OUT=$SCRATCH/214-02-out/<leg> ARROW_MODULES=arrow-core,arrow-eval,arrow-fx-coroutines,arrow-core-jackson,arrow-core-jackson2 ./gradlew :kettle-testkit:test --rerun --tests '*ScratchArrowConsumerDumpTest' -PscalaTestVersion=<leg> --console=plain` (logs `$SCRATCH/214-02-390.log`, `214-02-3.3.9.log`, `214-02-3.10.1.log`, all `BUILD SUCCESSFUL`). `arrow-failures.json` was not touched.
2. Scratch tests (untracked, in the scratch worktree): `ScratchKeepJarsTest` copies the derived jars to `$SCRATCH/214-02-jars/`; `ScratchFormsTest` prints the reference form of members; `ScratchDetailTest` prints the full scalac error of every failed member and runs the hand-written scalac controls (`$SCRATCH/214-02-jars/detail.txt`, `controls.txt`, `controls2.txt`); `ScratchCtl2Test` the type-alias control.
3. TastyPrinter (`dotty.tools.dotc.core.tasty.TastyPrinter`, scala 3.9.0 jars from the Gradle cache) on `arrow/eval/Eval.tasty` and `arrow/core/Either.tasty` of the derived jars (`$SCRATCH/214-02-jars/Eval.tasty.clean`, `Either.tasty.clean`); `javap -p` on the derived and plain `Eval$Later` / `Eval$Now`.

## Totals (SCALACSUM total ok failed unreferenced)
| Module | 3.9.0 = 3.10.1 | 3.3.9 |
|---|---|---|
| arrow-core | 1160 / 731 / 5 / 424 | 1160 / 721 / 15 / 424 |
| arrow-eval | 282 / 234 / 15 / 33 | same |
| arrow-fx-coroutines | 276 / 141 / 7 / 128 | 276 / 138 / 10 / 128 |
| arrow-core-jackson | 156 / 151 / 0 / 5 | same |
| arrow-core-jackson2 | 154 / 149 / 0 / 5 | same |
Failed on 3.9.0 and 3.10.1: 27 (the failing id lists are identical apart from the `#N` suffix of overload ids, which is not stable between runs). On 3.3.9: 40 = the same 27 plus 13 type-alias members.

The jackson and jackson2 causes that 235-03's PARITY listed as new ("Missing type parameter for ValueDeserializer/JsonDeserializer", 14 + 13 members) are gone on this cut (0 failed): that PARITY was measured on a branch cut before 235-02 merged. They are not new causes.

CAUSE: nested case-class copy with a package-qualified result type
- Count: 19 (3.9.0, 3.10.1, and 3.3.9): arrow-core 5 (`Either.Left.copy`, `Either.Right.copy`, `Ior.Both.copy`, `Ior.Left.copy`, `Ior.Right.copy`), arrow-eval 9 (`Eval.Memoize/Now/Always/Defer.copy`, `SuspendEval.Memoize/Later/AtMostOnce/Always/Defer.copy`), arrow-fx-coroutines 5 (`ExitCase.Cancelled/Failure.copy`, `Race3.First/Second/Third.copy`).
- Verbatim message (first member `arrow.core.Either.Left.copy`): `arrow.core.Left is not defined in inferred type arrow.core.Left[arrow.core.Either.Left[?]#A]`
- Probe form of the first member: `(??? : arrow.core.Either.Left[?]).copy(???)`
- Emitted (TastyPrinter, `arrow/core/Either.tasty`, DEFDEF `copy` of nested `Left`): the parameter type is owner-qualified, the result type is package-qualified:
```
 12254:           DEFDEF(33) 71 [copy]
 12257:             PARAM(13) 67 [value]
 12260:               IDENTtpt 5 [A]
 12262:                 TYPEREF 5 [A]
 12264:                   THIS
 12265:                     TYPEREF 60 [Left]
 12267:                       THIS
 12268:                         TYPEREF 61 [Either[ModuleClass]]
 12270:                           TERMREFpkg 3 [arrow[Qualified . core]]
 12272:             APPLIEDtpt(14)
 12274:               TYPEREF 60 [Left]
 12276:                 TERMREFpkg 3 [arrow[Qualified . core]]      <- prefix of the result type: the package, not Either's module class
```
  `arrow/eval/Eval.tasty` `Now.copy` (line 1017) has the identical shape (`TYPEREF 59 [Now]` with prefix `TERMREFpkg arrow.eval`).
- Cross-check: hand-written scalac `sealed abstract class Ei[+A,+B]; object Ei { final case class Left[+A](value: A) extends Ei[A, Nothing] }` with `val r1 = (??? : ref.Ei.Left[?]).copy(???)` compiles under `-Werror` (`controls.txt`, CONTROL nested-case-copy success=true). Scalac accepts its own form, rejects Kettle's.
- Code pointer (read, not edited): `kettle-mapper/.../CaseClassSynthesis.classMembers` builds `copy` with `selfType` as result type; its KDoc already documents that the owner-qualified self type of a nested class is resolved as a package member by dotc's case-class completer.
VERDICT: generator-bug

CAUSE: Eval.Later copy overloads unresolvable
- Count: 3 (`arrow.eval.Eval.Later.copy#1`, `#2`, `#3`; arrow-eval, all legs).
- Verbatim message: `Cannot resolve reference to type arrow.eval.type.Later.`
- Emitted: `Eval.Later` carries three `copy` DEFDEFs (`copy(f)`, `copy()`, `copy(mode, f)`; `javap` of the derived class lists `copy(Function0)`, `copy(LazyThreadSafetyMode, Function0)` plus the zero-argument one in TASTY). Two of them (`copy(f)` at 1538, `copy()` at 1580) have the owner-qualified result `TYPEREF 57 [Later]` over `THIS Eval[ModuleClass]`; `copy(mode, f)` at 1613 has the package-qualified result `TYPEREF 57 [Later]` over `TERMREFpkg arrow.eval`, the same shape as the first cause.
- Cross-check: not done with a hand-written equivalent. scalac does not allow extra `copy` overloads on a case class, so a Scala 3 source of the same shape does not exist; the known statement in `CaseClassSynthesis.classMembers` KDoc says a nested class with more than one `copy` DEFDEF is mis-resolved as a package member. It is read from that KDoc and from the emitted TASTY, not reproduced separately.
- This is likely the same root as the first cause plus the multi-`copy` nested case the KDoc names; whether fixing the first cause removes these 3 is unverified.
VERDICT: generator-bug (probable; not separately reproduced)

CAUSE: property `value` and function `value()` on one class
- Count: 3 on every leg (one `arrow.eval.Eval.Later.value` overload and two `arrow.eval.Eval.Now.value` overloads; the `#N` overload suffix that fails differs between runs, e.g. `Later.value#1`/`Now.value#1`,`#2` in one run and `Later.value#2`/`Now.value#2` plus a third in another, because overload numbering follows listing order).
- Verbatim message: `method value in class Later must be called with () argument` (also `... in class Now ...`), scalac code E100.
- Emitted: plain jar `Eval$Now` declares `getValue()` (the `kotlin.Lazy.value` property) and `value()` (an `Eval.value()` function); the derived class keeps both (`javap`: `public A getValue();` and `public A value();`), so the TASTY has a paren-less `def value: A` and a `def value(): A` on one class.
- Cross-check: hand-written scalac `trait Lz[+A]{ def value: A }; final class Lt[A](x: A) extends Lz[A]{ def value: A = x; def value(): A = x }` is rejected by scalac itself: `[E120] Naming Error ... Conflicting definitions: def value: A ... and def value(): A ... neither has parameters.` And `class Lt2[A](x: A){ def value(): A = x }; (??? : Lt2[?]).value` fails with the same E100 as the probe (`controls.txt`). So scalac has no source form for both members; the reader only loads them from TASTY.
VERDICT: real-kotlin-limit (a Kotlin property and a function with the same name and no parameters on one class)

CAUSE: function named like a sibling package
- Count: 2 (`arrow.fx.coroutines.Resource$package.resource#1`, `#2`; arrow-fx-coroutines, all legs).
- Verbatim message: `package arrow.fx.coroutines.resource in package arrow.fx.coroutines does not take parameters` (E050). Probe form: `arrow.fx.coroutines.resource(???)`.
- Emitted: the jar has a package `arrow/fx/coroutines/resource/` (`resource/context/Resource$package.tasty`) and a top-level function `resource` in `arrow.fx.coroutines` (`ResourceKt.resource`, `Resource$package.tasty` in `arrow/fx/coroutines/`).
- Cross-check: hand-written scalac `package ref.resource` in one file and `package ref; def resource(a: Int): Int = a` in another: `[E161] Naming Error: resource is already defined as package ref.resource in package ref` plus the same E050 for the call (`controls2.txt`). scalac has no form where a term and a package of one name coexist.
VERDICT: real-kotlin-limit (a function and a package of the same name in one package)

CAUSE: bare reference to a parameterised type alias (3.3.9 only)
- Count: 13 on 3.3.9 only (arrow-core 10: `EitherKt$package.EitherNel`, `Ior$package.IorNel`, `NonEmptyList$package.Nel`, `RaiseContextualKt$package.Accumulate/Raise/RaiseAccumulate/SingletonRaise`, `RaiseKt$package.EagerEffect/Effect`, `Utils$package.Predicate`; arrow-fx-coroutines 3: `RaiseRacing$package.RaiseHandler`, `Resource$package.Resource`, `resource.context.Resource$package.Resource`). 0 on 3.9.0 and 3.10.1.
- Verbatim message (first member `arrow.core.EitherKt$package.EitherNel`): `type EitherNel takes type parameters`.
- Cross-check: hand-written scalac `package ref; type Nel[A] = List[A]` and `package use; type R1 = ref.Nel`: fails on 3.3.9 (`type Nel takes type parameters`), compiles on 3.9.0 (`success=true`), run with `-PscalaTestVersion` 3.3.9 and 3.9.0 (`controls3-*.txt` summarised here; the file `controls3-x.txt` was overwritten per leg). The probe form is a bare alias name; the same bare form is invalid in scalac 3.3.9 itself.
- Not read in the emitted output: the TASTY of the alias definitions was not printed; the verdict rests on the hand-written control and the leg split.
VERDICT: measurement-bug (probe reference form for a parameterised alias is invalid on 3.3.9; the gap exists only on that leg)

## Not new (for the record)
- `tasty-unreadable`: 0 on the cut (28 before #228).
- jackson/jackson2 `Missing type parameter`: 0 on the cut (was 14 + 13 before #225).
- Other lines in the dump files (`FE` annotation classes, `MAP` value-class / reified / default-argument skips) are the planned causes already classified in `214-CLASSIFICATION.md` and are not repeated here.
