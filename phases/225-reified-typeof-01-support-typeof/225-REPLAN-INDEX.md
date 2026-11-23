# Phase 225 re-plan index (2026-11-23), proposal only, nothing written into .planning

| plan | verdict | one line |
|---|---|---|
| 225-02 | DROPPED (done on main) | macro shipped in #273 as opaque `KTypeOf` in `kettle-runtime-reflect`; only a SUMMARY close-out remains (moved to 02b Task 0) |
| 225-02b | KEPT, off critical path | mutable views; candidates rewritten for the opaque type (entry point inside the opaque scope); no dependency from 04-10 |
| 225-03 | SHRUNK to sweep, mergeable into 10 | helpers are `KClassOf` (#276) and `KTypeOf`; only the hand-spelled `getKotlinClass(classOf[..])` sweep remains |
| 225-04 | REVISED | evidence is a plain `KType` in bytecode (no wrapper, no getValue); inline `TypeReference` for `T?`; Class locals derivable from the KType classifier |
| 225-05 | REVISED (small) | clone extra is a plain KType field; dependency on 02 removed |
| 225-06 | REVISED, gains a measurement task | D2 default flips to KTypeOf instead of ClassTag for kind-6 parameters; descriptor `Lkotlin/reflect/KType;`; TASTy reference to a top-level opaque type measured; classpath requirement |
| 225-07 | REVISED | one `using KTypeOf` per parameter; proofs also assert `KClassOf` vs `TypeInfo.type` |
| 225-08 | REVISED | same; serializer takes the `KTypeOf` as a `KType` directly; stackable on 07 |
| 225-09 | REVISED, still conditional | 209 status to be read from main; KTypeOf replaces ClassTag |
| 225-10 | REVISED | no kotlinClassOf docs; classpath and implicit-search notes; new Task 1b pins the known open gaps |
