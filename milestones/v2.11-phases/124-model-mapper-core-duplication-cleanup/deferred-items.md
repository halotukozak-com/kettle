# Phase 124 Deferred Items

## Out-of-scope sites observed, not changed

These sites share the same package/simple-name join *shape* as DEDUP-08's 6 consolidated sites, but were
deliberately left out of this phase's scope, per Plan 01's own decision table (`124-01-SUMMARY.md`):

- **`Scala3TypeRef.dottedName`** (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`) —
  an owner-qualified, String-built variant of the join (walks an owner chain, not a single
  `packageName`/`simpleName` pair), a different shape from `qualifiedName`'s signature. Candidate for
  adoption once Phase 125 remodels `Scala3TypeRef` into a sealed hierarchy — that remodel is the natural
  point to decide whether `dottedName`'s owner-walk can be re-expressed in terms of `qualifiedName`.

- **`KettleClassFileWriter.kt`'s slash-path join** (`packageName.replace('.', '/') + "/" + simpleName`) —
  produces a JVM internal path (`a/b/C`), not a dotted name (`a.b.C`); a structurally different output
  shape from `qualifiedName`, so not a duplicate of the join this phase consolidated. Also sits inside the
  live `emitter/classfile/` foreign-edit zone (a separate, actively-running session's in-progress
  ASM-wrapper/URLClassLoader migration), so touching it risked a merge collision with work that is not this
  phase's to finish.

- **`ModuleMapping.kt`'s nullable `pkg` string keys** — three remaining `$pkg`-based expressions that
  `facade.fullName`'s DEDUP-07 rewrite deliberately left untouched because none of them have a facade
  object in scope to call `.fullName` on:
  - `companionIndex[NES("$pkg.${m.name}")]`
  - `NES("$pkg.$name") in companionIndex`
  - `KTypeAliasDecl.toScala3`'s `NES("$pkg.$name")`

  These would render a literal `"null.$name"` string for a root-package input if `pkg` were ever null, but
  that is unreachable today: `KFileDecl.toScala3()` aborts on `UnsupportedConstruct.UNNAMED_PACKAGE` before
  any facade unit (and therefore before any of these three expressions) is ever built from an unnamed
  package. A future cleanup pass could route these three through `qualifiedName` too, for consistency with
  the 6 sites this phase already consolidated, but they are not required for correctness today and were
  not touched by Plan 02's facade.fullName rewrite or any later plan in this phase.

## Follow-up candidates from 124-01/124-02's own SUMMARYs

- **124-01-SUMMARY.md**: both `Scala3TypeRef.dottedName` and `KettleClassFileWriter.kt`'s slash-path join
  were named at Plan 01's own decision point as deliberately out of scope (restated above with the reasons
  given there).
- **124-02-SUMMARY.md**: the rejected shared-holder-type alternative for `jvmOwnerIsStatic`
  (`Scala3JvmOwner(internalName, isStatic)`) would have rewritten ~50 named-argument construction sites
  plus `RuntimeBackingSpecBuilders.kt`'s 9 reads — the latter sits inside the same live `emitter/classfile/`
  foreign-edit zone named above. Not attempted; the sealed-interface mechanism this phase shipped needed no
  such rewrite.
