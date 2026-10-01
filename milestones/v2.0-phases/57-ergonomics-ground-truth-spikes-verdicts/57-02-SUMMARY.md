# Phase 57 Plan 02: Bounds Erasure Ground Truth + SCALACLI-02 Re-check Summary

One-liner: real kotlinc 2.0.21/2.4.0 + javap descriptors for two-interface-bound erasure (method and class
level, order-swapped, mixed class+interface, F-bound residual, two controls) plus a real dotc reference
proving PITFALLS.md's order-dependence divergence, and a dated SCALACLI-02 NO-GO verdict against a precise
extension-point definition.

This is NOT the closing plan for Phase 57 — REQUIREMENTS.md, ROADMAP.md and STATE.md are untouched by this
plan, per its own frontmatter/instructions. Plan 57-04 owns the SCALACLI-02 bookkeeping tick.

## Bounds ground truth (for Phases 59-60)

Real kotlinc-compiled, javap-dumped erasure for `Bounds.kt`'s ten declarations — all accepted by kotlinc
with zero diagnostics, at both kotlinc 2.0.21 (installed) and kotlinc 2.4.0 (repo-pinned, downloaded this
session, `build/kettle-kotlinc/2.4.0/`) — every descriptor and Signature value identical across both
versions.

```
BOUNDS-KOTLINC-VERSIONS: 2.0.21, 2.4.0
BOUNDS-CROSS-VERSION-AGREEMENT: yes - every descriptor and Signature value identical across both versions
BOUNDS-METHOD-AB-PICK: (LA;)LA;
BOUNDS-METHOD-BA-PICK: (LB;)LB;
BOUNDS-CLASS-AB-INIT: (LA;)V
BOUNDS-CLASS-AB-FIELD-VALUE: LA;
BOUNDS-CLASS-AB-GETVALUE: ()LA;
BOUNDS-CLASS-AB-ECHO: (LA;)LA;
BOUNDS-CLASS-BA-INIT: (LB;)V
BOUNDS-CLASS-BA-FIELD-VALUE: LB;
BOUNDS-CLASS-BA-GETVALUE: ()LB;
BOUNDS-CLASS-BA-ECHO: (LB;)LB;
BOUNDS-METHOD-MIXED-INTERFACE-FIRST-PICK: (LBase;)LBase;
BOUNDS-METHOD-MIXED-CLASS-FIRST-PICK: (LBase;)LBase;
BOUNDS-METHOD-FBOUND-PLUS-INTERFACE-PICK: (Ljava/lang/Comparable;)Ljava/lang/Comparable;
BOUNDS-CONTROL-UNBOUNDED-PICK: (Ljava/lang/Object;)Ljava/lang/Object;
BOUNDS-CONTROL-SINGLE-BOUND-PICK: (LA;)LA;
BOUNDS-ERASURE-RULE: kotlinc's real classfile Signature attribute always structurally reorders a type
  parameter's bound list to put any CLASS bound first, followed by interface bounds in their ORIGINAL
  source declaration order; the single erased (non-generic) descriptor always equals the erasure of
  whichever bound sits in that reordered FIRST slot -- the class bound's own raw erasure when present, else
  the FIRST-DECLARED interface bound's raw erasure when all bounds are interfaces. Declaration order is
  decisive among interface-only bounds but irrelevant once a class bound is present.
BOUNDS-MATCHES-KETTLE-FIRST-BOUND-DESIGN: partial - Kettle's mapper derives its typeParamBounds entry from
  the literal FIRST-DECLARED source bound (`def.typeParams.associate { it.name to it.upperBound }`, no
  class-bound-precedence check). This matches kotlinc exactly for the pure-interface shapes (MethodAB/BA)
  and for MethodMixedClassFirst, but would diverge for a mixed class+interface bound where the class bound
  is declared SECOND (MethodMixedInterfaceFirst shape) -- a real, previously unmeasured divergence risk, not
  triggered by any current code path but flagged for Phase 59/60 to check bound KIND, not just position.
DOTC-REFERENCE-AB-PICK: (LA;)LA;
DOTC-REFERENCE-BA-PICK: (LA;)LA;
DOTC-REFERENCE-CLASS-AB-INIT: (LA;)V
DOTC-DIVERGES-FROM-KOTLINC: yes - ScalaRefBA (T <: B & A, same order as kotlinc's real MethodBA) erases via
  dotc's erasedGlb to (LA;)LA;, while kotlinc's real MethodBA bytecode erases to (LB;)LB; for the identical
  bound order -- dotc's erasure is order-independent (lexicographic), kotlinc's is order-dependent
  (first-declared wins). Confirms PITFALLS.md Pitfall 5 with real compiled bytecode on both sides.
```

Full transcript: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-kotlinc-javap-bounds-erasure.txt`.
Re-runnable probe: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-bounds-probe/run.sh`
(`KOTLINC=<path> bash run.sh`), source `Bounds.kt`, dotc reference `ScalaRef.scala`.

Zero BOUNDS-shaped mapper/emitter code was written — `JvmErasure.kt`, `JvmDescriptors.kt`,
`KotlinToScala3Mapper.kt` and `Scala3TreePickler.kt` were read-only references this session, confirmed
byte-unchanged: `git diff --stat HEAD -- kettle-mapper kettle-tasty-emitter kettle-compiler-plugin` prints
nothing.

## SCALACLI-02 verdict draft

Fresh, execution-day (2026-09-28) check against a precise definition of "post-resolution extension point"
(a supported mechanism letting third-party code observe and REPLACE already-resolved dependency jars,
excluding `--extra-jars`/`using jar`, compiler plugins, `export --sbt|--mill`, and custom repositories).

Checked: local `scala-cli version` (1.16.0, outdated — latest is 1.17.1) and `--help-full`; every GitHub
release note between v1.12.2 and v1.17.1 (10 releases, via the GitHub releases API); the `cli-options` and
`directives` reference docs pages. The one new candidate found since Phase 29 — `--sloth`/`--sloth-agent`
(a JDK-26 lazy-val bytecode patcher, new in a recent release) — was examined against the definition and
does NOT qualify: it is a fixed, scala-cli-internal patch for one known bytecode-compatibility issue, not a
third-party-pluggable hook.

```
SCALACLI-CHECK-DATE: 2026-09-28
SCALACLI-INSTALLED-VERSION: 1.16.0
SCALACLI-LATEST-RELEASE: v1.17.1 (2026-09-17)
SCALACLI-RELEASES-REVIEWED: v1.12.2..v1.17.1
SCALACLI-SOURCES-CHECKED: local scala-cli version/--help-full; GitHub releases API; cli-options reference
  docs; directives reference docs -- all reachable, none unreachable
SCALACLI-POST-RESOLUTION-EXTENSION-POINT: none-found
SCALACLI-VERDICT: NO-GO (stays out of scope)
```

Full transcript: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-scalacli-release-check.txt`.

**This is a draft verdict, not the bookkeeping tick.** Plan 57-04 (the phase's closing plan) is the only
plan that edits `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` and records the SCALACLI-02 disposition.

## Deviations from Plan

None — plan executed exactly as written. Both the kotlinc 2.4.0 download and the scala-cli/dotc compile
step succeeded on the first attempt (no fallback paths were needed): the 2.4.0 CLI download, unzip and
`-version` check all succeeded, and `scala-cli compile` against the kotlinc-produced classes succeeded
without a network/bootstrap failure.

One incidental finding surfaced while measuring (not a deviation, since it required no fix and touched no
code): `KotlinToScala3Mapper.kt`'s current `typeParamBounds` construction (`it.upperBound`, the literal
first-declared source bound) has a latent divergence risk for a mixed class+interface multi-bound where the
class bound is declared second — documented above in `BOUNDS-MATCHES-KETTLE-FIRST-BOUND-DESIGN` for Phase
59/60 to account for. No current code path constructs such a `typeParamBounds` entry, so nothing needed
fixing here.

## Self-Check

- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-bounds-probe/Bounds.kt`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-bounds-probe/ScalaRef.scala`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-bounds-probe/run.sh`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-kotlinc-javap-bounds-erasure.txt`
- FOUND: `.planning/phases/57-ergonomics-ground-truth-spikes-verdicts/evidence/57-02-scalacli-release-check.txt`
- FOUND commit `19891297` (Task 1: bounds ground truth)
- FOUND commit `676e1a97` (Task 2: SCALACLI-02 dated verdict)
- CONFIRMED: `git diff --stat HEAD -- kettle-mapper kettle-tasty-emitter kettle-compiler-plugin` prints nothing
- CONFIRMED: `bash 57-02-bounds-probe/run.sh` exits 0 against the installed kotlinc
- CONFIRMED: `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` not touched by this plan (per its own instruction)

## Self-Check: PASSED
