# Phase 12 — Deferred / Out-of-Scope Items Found During Execution

## Generic-supertype interface delegation (`class X : SomeInterface<Concrete>`) — pickler gap

**Found:** 12-03 Task 2, writing `InterfaceDelegationAcceptanceTest`.

**What:** `12-DELEGATION-PROBE.md` recorded `generic-supertype delegation: resolved`, based on
`InterfaceDelegationProbeTest` measuring the *extracted* `GStore.pick` return type as `kotlin.Int` and the
ASM forwarder descriptors. That verdict is extraction-level only — the probe never round-tripped the
generic-supertype TASTY through real scalac.

The rung-3 acceptance test (`class GBacking : GRepo<Int>` + `class GStore : GRepo<Int> by b`,
`new GStore(new GBacking()).pick()` expecting `42`) found real scalac **cannot read the emitted TASTY**
on `-PscalaTestVersion=3.8.4`:

```
Could not read definition class GStore in .../kettle/sample/GStore.tasty.
Caused by: scala.MatchError: 162 (of class java.lang.Integer)
```

`162` is `APPLIEDtpt`. `Scala3TreePickler` emits an APPLIED **class-path mixin parent** (`: GRepo<Int>`)
inside-out — `identTpt()` writes `IDENTtpt name` then appends `appliedType()`'s `APPLIEDtpt(...)`, i.e.
`IDENTtpt name APPLIEDtpt(tycon, args)`, where real scalac's measured shape is
`APPLIEDtpt(IDENTtpt name, args)`. `Scala3TreePickler.pickleParents()` line ~247:
`classParentApply(classParent, cls) + concat(cls.traitParents.map { identTpt(it, cls) })` — the
`identTpt` branch has no applied-parent handling.

**Scope:** affects ANY `class X : SomeInterface<ConcreteArg>` (a resolved type argument on a mixin/trait
parent), not just interface delegation. Latent, pre-existing — **not introduced by Phase 12**. It was
simply never exercised end-to-end before (no acceptance/golden test has an applied trait parent with a
non-type-parameter argument).

**Why deferred, not fixed here:** `12-CONTEXT.md` § "Interface delegation" explicitly anticipated this —
"if it needs real work, refuse the generic-supertype case". A correct fix needs fresh ground-truth
measurement of the applied-mixin-parent byte shape on both matrix legs plus a `Scala3TreePickler` change
on the pickler surface the whole of Phase 12 is designed to avoid touching. That is a phase of its own,
not a closing-plan deviation.

**Consequence for DELEG-01:** unaffected. DELEG-01's literal requirement is the monomorphic
`class Store : Repo by backing` exposing `Repo`'s full surface — fully proven rung-3 on both legs by
`InterfaceDelegationAcceptanceTest`'s four tests (method + `val` + read/write `var` + `Store` used where
`Repo` is expected). Genuinely-generic delegation (`class GStore<T> : GRepo<T> by b`), diamond delegation
and variance-conflicting `by` were already deferred per `12-CONTEXT.md`; the resolved-argument
generic-supertype case now joins them.

**Suggested follow-up:** a future phase measures the applied-mixin-parent shape (`class X : Cmp[String]`,
`class X : GRepo[Int]`) on 3.3.8 + 3.8.4, then either fixes `pickleParents`/`identTpt` to emit
`APPLIEDtpt(IDENTtpt name, args)` for an applied class-path mixin, or adds a located mapper refusal for an
applied trait parent carrying a non-type-parameter argument (closing the current silent TASTY trap).
