# Phase 225 verification

Status on 2026-12-16: **open**. It waits for PR #542 to merge with green main, and plan 225-02b is
outstanding. The user decided to close it only after the proofs listed as missing in
`225-PROGRESS-2026-11-25.md` exist.

| Missing proof | Where it is |
|---|---|
| `KType` equals kotlinc's `typeOf` for `List<User>`, nullable, `Int`, abstract `T` forwarded with `using` | already on main: fixtures `ktype-given-equals-typeof(-jar)`, `ktype-given-nullable-explicit-nulls(-jar)`, `ktype-given-nullable-abstract-kotlin-reflect(-jar)`, `reified-typeof-static-host(-jar)` |
| Real in-process ktor request through a lifted routing function | fixture `ktype-routing-arrow-raise-ktor-server` (PR #542) |
| Resource route resolving a `KSerializer` | fixture `ktype-routing-arrow-raise-ktor-resources`, hand-written serializer (PR #542) |
| `Route` reported as `param-type-outside-table` | a limit of the surface smoke helper, which cannot construct a `Route` argument, not a derivation refusal: the resources jar derives with nothing skipped or refused and the route is called (PR #542) |

Both new fixtures passed locally on Scala 3.3.9, 3.9.0 and 3.10.1. PR #542 was not merged when this was written.
The routing fixtures are jar mode only; plugin mode refuses suspend-lambda hosts by design.

Outstanding or not done as planned:

- 225-02b, mutable collection views: `KTypeOf` still gives the read-only view, documented as a limit in
  `docs/guide/runtime.md`. Never built, although the user earlier asked for a mechanism.
- 225-03: the evidence types `KClassOf` and `KTypeOf` exist; no `kotlinClassOf` or `kotlinTypeOf` helpers.
- 225-09 and 225-10: no closure summaries. `respondOrRaise` stays refused (documented).
