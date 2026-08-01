---
created: 2026-08-01T07:35:10.563Z
title: Plan v4.0 — Kotlin + Scala compiler plugins, full API surface
area: planning
files: []
---

## Problem

After v3.0 ships, the user wants to significantly expand kettle's architecture in three
directions simultaneously:

1. **Kotlin compiler plugin.** Today kettle reads an already-compiled Kotlin jar (bytecode +
   `@Metadata`) after the fact. The user wants a plugin that hooks directly into kotlinc's own
   compilation pipeline, so generation happens as part of building the Kotlin module itself
   rather than as a separate post-hoc step against a published jar.
2. **Scala compiler plugin.** Today TASTy harvesting (v3.0) works by generating Scala source and
   driving `dotty.tools.dotc.Driver.process()` from an sbt task, then copying the resulting
   `.tasty + .class` pair out of Driver's temp output dir. The user wants this formalized as an
   actual Scala/Dotty compiler plugin (`-Xplugin` / compiler plugin API, hooking into a real
   compiler phase) instead of the current external-invocation harvest technique.
3. **Full API surface.** Today the generator only emits Kotlin *extension functions* as Scala
   extension methods. The user wants to cover the full top-level Kotlin API: classes, data
   classes, sealed classes, objects, top-level functions, properties — not just extensions.

Discussed 2026-08-01 mid-session while Phase 42 (Wrapper-Extension Two-Phase Emit) was executing
in the background as part of v3.0. User confirmed via AskUserQuestion:

- **Kotlin plugin mechanism:** still routes through Dotty — the plugin would generate Scala
  source in-flight during Kotlin compilation and still hand it to `Driver.process()` to harvest
  TASTy. This is the same harvesting mechanism as v3.0, just triggered from within kotlinc's
  pipeline instead of against a pre-built jar. Explicitly NOT a from-scratch TASTy writer —
  Phase 38 research already found no public TASTy-writer library exists and estimated 3-6 months
  of single-contributor effort to build one; that finding still applies and rules out direct
  emission for the Kotlin-plugin path too.
- **Sequencing:** finish v3.0 (phases 42-45, then audit → complete → cleanup) before opening this
  as a new milestone. Do not pause or replan v3.0 for this.
- **API scope:** full top-level API (classes, data classes, sealed classes, objects, top-level
  functions, properties), not just a curated subset.

## Solution

When starting the next milestone after v3.0 ships, run `/gsd:new-milestone` with this as the
scope seed. Likely needs its own research phase (similar to v3.0's Phase 38 spike) given:

- Feasibility of hooking into kotlinc's compiler-plugin API (K2/FIR) to intercept Kotlin
  declarations mid-compilation, versus the current bytecode/`@Metadata` reading approach.
- Feasibility and API surface for a proper Dotty compiler plugin registered via `-Xplugin`,
  versus the current external `Driver.process()` invocation from an sbt task.
- Scope/sequencing of the full-API expansion (classes/data classes/sealed classes/objects/
  top-level functions/properties) — likely large enough to be its own set of phases independent
  of the two compiler-plugin efforts.

Not yet planned into a roadmap — this todo exists to make sure the direction isn't lost before
v3.0 wraps up.
