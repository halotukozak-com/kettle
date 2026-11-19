# 235-09 DIAGNOSIS: cause 4 spike (function named like a sibling package)

SCRATCH: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/arrow-c3` (spike logs `spike-3.3.9.log`, `spike-3.9.0.log`, `spike-3.10.1.log`, results `spike-<leg>/spike.txt`).
Cut: `origin/main` `fbf40f72db7dace7fa2d6a8773d6dbaba1d01afb`, branch `fix/property-getter-name-clash` worktree (the scratch test was untracked and deleted before the cause-3 commit).
SPIKE ONLY: no production change for cause 4.

## Method

Scratch test `ScratchResourceSpikeTest` (testkit, untracked): derives the real arrow-fx-coroutines 2.3.0 jar with `DerivedJarAssembler.assemble` (classpath = census files + kettle-runtime jar), then compiles five hand-written Scala sources with `ScalaOracle.compile` (`-Werror`) against the derived jar, one source per reference form, and for each source that compiles runs `use.Use.run` through `ScalaOracle.invokeObjectMethod` (classpath = compiled output + derived jar + kettle-runtime + census). The argument is the one-lambda overload `resource(suspend ResourceScope.() -> A)`, written as `(scope: ResourceScope, c: Continuation[? >: Int]) => Int.box(1)`. Invocation per leg: `ARROW_OUT=<dir> ./gradlew :kettle-testkit:test --rerun --tests '*ScratchResourceSpikeTest' --console=plain -PscalaTestVersion=<leg>`, `~/.kettle/consumer-cache` cleared first; all three BUILD SUCCESSFUL.

## What is in the derived jar

`arrow/fx/coroutines/Resource$package.tasty` (facade object, `Resource$package$.class` + mirror), the kept Kotlin class `arrow/fx/coroutines/ResourceKt.class` with the `public static` overloads `resource(Function2)` and `resource(Function1, Function3)` (`javap -p`), and the sub-package `arrow/fx/coroutines/resource/`. `ResourceKt` has no `.tasty`, so scalac reads it as a Java-style class and its statics are members of the companion `ResourceKt`.

## Measured (identical on 3.3.9, 3.9.0, 3.10.1)

| Reference form | compiles (-Werror) | runs |
|---|---|---|
| `arrow.fx.coroutines.resource[Int](f)` (the probe's bare form) | no: `package arrow.fx.coroutines.resource in package arrow.fx.coroutines does not take type parameters` (E050) | n/a |
| `arrow.fx.coroutines.ResourceKt.resource[Int](f)` | yes | returns, no linkage error |
| ``arrow.fx.coroutines.`Resource$package`.resource[Int](f)`` | yes | returns, no linkage error |
| `import arrow.fx.coroutines.ResourceKt.resource as mk; mk[Int](f)` | yes | returns |
| ``import arrow.fx.coroutines.`Resource$package`.resource as mk; mk[Int](f)`` | yes | returns |

The bare form fails for the reason of the earlier diagnosis (a term and a package of one name cannot both be named by the unqualified reference); it fails for hand-written Scala without Kettle as well. Both qualified forms are reachable today with the current emission.

## Verdict

VERDICT: probe-form (the two remaining arrow-fx-coroutines members are reachable from hand-written Scala on all three legs through `ResourceKt.resource` and the facade ``Resource$package.resource``; only the bare reference of the probe fails, and no scalac accepts it).

RECOMMENDATION (needs the user, dashboard decision `arrow-c4-resource-reference-form`, default `probe-form`):
1. `probe-form`: in `DerivedSurfaceScalac.memberPath`, when a top-level function's simple name equals a sub-package of its package, reference it as `<File>Kt.<name>` (or the facade form); emission unchanged, 2 members move from failed to ok, zero engine change.
2. `document-limit`: keep the 2 members counted and document the bare-name limit with the two working forms.
3. `emit-object-member`: emit an `object ResourceKt` with the member in TASTY (engine change, not measured here; the earlier dashboard measurement of this shape on 3.3.9/3.9.0 was hand-written source, not emitted TASTY).

## Unproven

- Execution semantics of the suspend lambda (only that `resource(...)` returns and links).
- The overload `resource(Function1, Function3)` was not compiled.
- Emission of a new `object ResourceKt` into TASTY (option 3).
- Scala 3.10.1 for the earlier hand-written `object ResourceKt` measurement: here 3.10.1 is covered only for the forms in the table.
