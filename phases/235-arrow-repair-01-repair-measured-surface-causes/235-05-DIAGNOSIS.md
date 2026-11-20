# 235-05 DIAGNOSIS: `resource` E050 in arrow-fx-coroutines

SCRATCH used: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/p235-05` (logs, derived and plain jars, spelling results).
Cut: `origin/main` `b78a5d9f2` (contains #228 and #231; merge gate verified, both MERGED). Branch `fix/resource-name-clash` in the agent worktree.
Module key: the plan names `arrow-resources`; the members live in `arrow-fx-coroutines` (the module of `214-02-CAUSES.md`).

## Commands

1. Derive and check on 3.10.1 (scratch copy of the dashboard dump test, smoke step removed, derived jar copied to SCRATCH):
   `ARROW_OUT=$SCRATCH/out-before ARROW_MODULES=arrow-fx-coroutines ./gradlew :kettle-testkit:test --rerun --tests '*ScratchResourceDumpTest' --console=plain -PscalaTestVersion=3.10.1`
   Result: `SCALACSUM 276 146 2 128` (members, ok, failed, unreferenced).
2. Real dotc printer on the derived `arrow/fx/coroutines/Resource$package.tasty`, `javap -p -s` on `Resource$package`, and a scratch test that compiles hand-written spellings against the derived jar (`ScalaOracle.compile`, `-Werror`, 3.10.1).

## E050 messages (verbatim)

```
SCALAC arrow.fx.coroutines.Resource$package.resource#1  E050 Type Error  package arrow.fx.coroutines.resource in package arrow.fx.coroutines does not take parameters (Surface.scala:126)
SCALAC arrow.fx.coroutines.Resource$package.resource#2  E050 Type Error  package arrow.fx.coroutines.resource in package arrow.fx.coroutines does not take parameters (Surface.scala:127)
```

## Emitted declarations named `resource`

Facade `arrow.fx.coroutines.Resource$package` (javap, derived jar): two plain top-level functions, no class or package object named `resource`:

```
public kotlin.jvm.functions.Function2 resource(kotlin.jvm.functions.Function2);
public kotlin.jvm.functions.Function2 resource(kotlin.jvm.functions.Function1, kotlin.jvm.functions.Function3);
```

TASTY of the facade has two DEFDEFs `resource` (offsets 67 and 325). The jar also holds a real Kotlin package `arrow/fx/coroutines/resource/context/` (classes `ResourceKt*`, its own facade `Resource$package`). That package is in the plain jar too, so the pair (function `resource` in `arrow.fx.coroutines`, package `arrow.fx.coroutines.resource`) comes from the Kotlin library, not from Kettle.

## Spellings against the derived jar (Scala 3.10.1, `-Werror`)

| Spelling | Compiles |
|---|---|
| `arrow.fx.coroutines.resource(???)` and `(???, ???)` (what the probe emitted) | no, E050 |
| `import arrow.fx.coroutines.*; resource(???)` | no, E050 |
| `import arrow.fx.coroutines.resource; resource(???)` | no, E050 |
| `package arrow.fx.coroutines; resource(???)` | no, E050 |
| ``arrow.fx.coroutines.`Resource$package`.resource(???)`` and `(???, ???)` | yes |
| ``import arrow.fx.coroutines.`Resource$package`.resource; resource(???)`` | yes |

Note: in the scratch test the facade spellings compiled only with `kettle-runtime` ahead of the library jars on the classpath (with it last, the opaque type `CoroutineSuspended` was reported missing). The probe's own classpath works, see the proof test.

## Cross-check against scalac

`214-02-CAUSES.md` hand-wrote `package ref.resource` plus `package ref; def resource(a: Int)` and got E161 at the definition and the same E050 on the call. That proves Scala cannot define both in one compilation, not that a library holding both cannot be consumed: compiled apart (function in one unit, package in another) and joined in one jar, scalac reads the pair and exposes the function only through its facade, as for the derived jar. The new `DerivedSurfaceScalacTest` case builds that jar by hand and shows the same behaviour with no Kettle output involved.

VERDICT: measurement-bug
DECIDES: Task 2 runs as a probe fix in `DerivedSurfaceScalac` (`MemberLister.memberPath`, `Owner.facadePath`): a facade function whose name equals a package of the jar is referenced through `pkg.Facade$package.name`. No mapper or emitter change. No intended negative is proposed; the member is reachable and compiles.

Caveat for the docs (plan 235-08): a Scala caller cannot reach such a function through the package path or a plain import, only through the facade. Proposed text for `docs/guide/feature-parity.md`, section "Known gaps and limitations found along the way": "A Kotlin top-level function that shares its name with a sibling package (for example `arrow.fx.coroutines.resource` next to the package `arrow.fx.coroutines.resource`) is reachable from Scala only through its file facade, ``arrow.fx.coroutines.`Resource$package`.resource(...)``; the dotted path resolves to the package. Kotlin keeps functions and packages in separate namespaces, Scala does not."

## Expected differing classes (listed in advance)

None. The change is in `kettle-testkit` main (test tooling); no `.tasty` or `.class` of any derived jar changes.
