# Phase 12 — Interface Delegation Probe Findings

**Measured:** 2026-08-31 against the pinned kotlinc 2.4.0 and scala3-compiler_3, via
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/InterfaceDelegationProbeTest.kt`.
**This note carries NO requirement ID.** DELEG-01 is ticked only by 12-03.

delegation zero-code: yes

generic-supertype delegation: resolved

## Forwarder bytecode (fixture 1, `class Store : Repo by b`)

`kettle/sample/Store`'s full declared method set (ASM, sorted):
`<init>(Lkettle/sample/Backing;)V`, `find(I)Ljava/lang/String;`, `getCount()I`, `getCursor()I`,
`setCursor(I)V`.

| Member       | Descriptor                  | ACC_SYNTHETIC | ACC_BRIDGE |
|--------------|-----------------------------|---------------|------------|
| `find`       | `(I)Ljava/lang/String;`     | no            | no         |
| `getCount`   | `()I`                       | no            | no         |
| `getCursor`  | `()I`                       | no            | no         |
| `setCursor`  | `(I)V`                      | no            | no         |

The forwarders are plain `public` instance methods — kotlinc marks them with neither `ACC_SYNTHETIC`
nor `ACC_BRIDGE`. `IrModuleExtractor.isEligibleMember()` does not test either flag anyway, but even a
hypothetical synthetic filter would not touch these.

Delegate field: `$$delegate_0` (`Lkettle/sample/Backing;`), absent from every emitted `.tasty`: yes.
(Raw ASCII-byte scan for `delegate_0` over every `*.tasty` under the emitted classes dir — no match.)

## Extractor outcome

From `KettleCompilationResult.extractedModules`, `KClassDecl` `kettle.sample.Store`:

- `functions` contains `find` — survives `isEligibleMember()` (`!isFakeOverride`, real forwarding body,
  `correspondingPropertySymbol == null`, not data/enum synthetic).
- `properties` contains `count` (immutable) and `cursor` (`isMutable == true`) — both survive the
  `IrProperty` filter (`!hasExtensionReceiver() && !hasContextParameters()`).
- `superInterfaces` names `kettle.sample.Repo`.
- No extracted member is named `$$delegate_0` — the `IrField` is dropped by the file/class `when`'s
  `else -> Unit` arm.
- `out.kettleWarnings.isEmpty()` and `out.attribution.runtimeBacking.skipped.isEmpty()` (dual-channel).

## Generic supertype (fixture 2, `class GStore : GRepo<Int> by b`)

Measured `pick` methods on `kettle/sample/GStore` (ASM, sorted): `pick()Ljava/lang/Integer;` (the
resolved forwarder — the `GRepo<Int>` type argument is carried through) and `pick()Ljava/lang/Object;`
(the erased bridge kotlinc pairs with it).

Extracted `GStore.pick` return type: `kotlin.Int` (`isTypeParameterRef == false`) — **resolved**, not
raw/erased and not a bare type-parameter name.

What this implies: monomorphic generic-supertype delegation (`by` to `GRepo<Int>`) is **free** — the
forwarder and the extracted model both carry the resolved argument, so it maps through the ordinary type
path with no mapper change. It is NOT on `12-CONTEXT.md`'s "still refuse" list for this shape. (Genuinely
generic delegation — `class GStore<T> : GRepo<T> by b` — and variance-conflicting `by` remain deferred/
refused per 12-CONTEXT.md; this probe only clears the resolved-argument case.)

## Consequences for 12-02 and 12-03

- **12-02 scope: typealias-only.** Interface delegation needs no production change — no extractor arm,
  no mapper tweak, no filter change. `PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE` is `true`
  (`TypeAliasGroundTruthTest`), so the typealias work is the `$package`-object route already described in
  `12-RESEARCH.md` §1 with no new pickler branch.
- **12-03 acceptance scope:** `InterfaceDelegationAcceptanceTest` must exercise a Scala consumer calling
  every delegated member of fixture 1 — `find` (method), `count` (`val`), `cursor` (`var`, get + set) —
  on a `Store` instance, each forwarding to the backing instance and returning the asserted value, and
  `Store` usable where `Repo` is expected; plus the monomorphic generic-supertype case
  (`GStore : GRepo<Int> by b`, `pick()` returns `42`). Both matrix legs, dual-channel assertion
  (`kettleWarnings.isEmpty()` AND `attribution.runtimeBacking.skipped.isEmpty()`). It must NOT cover
  genuinely-generic (`GStore<T> : GRepo<T> by b`), diamond, or variance-conflicting delegation — those
  stay deferred/refused.

Delegation zero production code: YES.
