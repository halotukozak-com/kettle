# Phase 32 Golden-Byte Movement Audit

This is NOT Phase 31's "zero golden-byte movement" bar. Phase 31's own bar held because its change was
**additive**: a new nested module member appeared alongside byte-for-byte-unchanged existing output, so any
movement at all would have been a red flag. Phase 32's ABSTRACT-01 fix (32-04) is different in kind:
`Scala3TreePickler.defDef()`/`valDef()` now unconditionally write one extra `UNITconst` byte for **every**
non-abstract DEFDEF/VALDEF member in the entire engine test suite (and an explicit `ABSTRACT` byte for every
genuinely-abstract one) — a real, intentional, widespread byte-shape change, not a localized addition.
Widespread movement is therefore the CORRECT expected outcome here, not a symptom. The risk this audit
manages is different too: with a change this wide, a single genuinely-unrelated regression could easily hide
inside a "yes, lots of tests moved, that's expected" narrative if the movement were batch-accepted rather
than inspected. This document's job is to make every single movement an individually read, classified and
explained fact, so that an `UNEXPECTED` shape — anything that is not explained by exactly the placeholder-rhs
insertion and/or the explicit `ABSTRACT` flag, at exactly the one structural position `AbstractFlagGroundTruthTest`
pins — has nowhere to hide.

## Classification set

| Class | Meaning |
|---|---|
| `PLACEHOLDER_RHS_INSERTED` | The expectation moved solely because a non-abstract DEFDEF/VALDEF (or the synthetic `x_=` setter) gained one `UNITconst` byte between its type node and its flags. |
| `ABSTRACT_FLAG_ADDED` | The expectation moved solely because a genuinely-abstract DEFDEF/VALDEF gained an explicit `ABSTRACT` flag byte. |
| `BOTH` | The expectation covers members of both kinds and moved for both reasons. |
| `UNEXPECTED` | Anything else. **STOPS THE PLAN.** |

## How the real, full-suite run was measured

`./gradlew :kettle-model:test :kettle-mapper:test :kettle-tasty-emitter:test :kettle-metadata-frontend:test :kettle-consumer:test :kettle-consumer-support:test :kettle-testkit:test :kettle-compiler-plugin:test --rerun-tasks`
(default leg, Scala 3.8.4), run to completion twice — first RED (`BUILD FAILED in 20m 10s`), then, after this
audit's updates, GREEN (`BUILD SUCCESSFUL in 20m 9s`). Full per-module counts, both runs, and the delta table
against 32-02's recorded pre-fix baseline (`evidence/32-02-prefix-baseline.txt` — the per-module
test-class/test/failure/skip counts 32-02 itself measured and committed as the number this audit must diff
against, never memory) are in `evidence/32-05-postfix-full-suite-scala-3.8.4.txt`.

**The complete, real, measured movement list is nine test methods, all in ONE file:**
`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3TreePicklerTest.kt`. Every other test class in
the entire eight-module suite — including every file the plan's own `<interfaces>` section named as a
"known-affected... starting list" (`MutablePropertyGroundTruthTest`, `AuxConstructorGroundTruthTest`,
`Scala3ShapeGroundTruthTest`, `ExtensionGroundTruthTest`, `IntersectionBoundGroundTruthTest`,
`ClassPickerTest`, `Scala3TastyEmitterTest`) — measured GREEN in the first (RED) run already, with zero
change in test/class count. See "Not moved" below for the individually investigated reason each one is
structurally immune, not merely lucky.

## Movement entries

All nine entries are in module `kettle-tasty-emitter`, class `Scala3TreePicklerTest`. Six assert
`GOLDEN_BOX_ASTS` (the `BOX_UNIT` fixture: `class Box[+A]` with a concrete `get(): A` method and a concrete
`stored: A` property, no abstract member at all); three assert `SOLO_PRE_ENUM_ASTS` (the `SOLO` fixture: an
`object Solo` with one concrete `greet(): String` method). Neither fixture has ANY abstract member, so every
entry here is `PLACEHOLDER_RHS_INSERTED` — none is `ABSTRACT_FLAG_ADDED` or `BOTH` (the ABSTRACT-flag half of
32-04's fix is separately, directly verified by `AbstractFlagGroundTruthTest`, unaffected by this plan).

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `pickling the golden Box unit returns exactly the measured 86 ASTs bytes`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** that pickling `BOX_UNIT` (`class Box[+A]` with a `get(): A` method and a
`stored: A` property) produces exactly the historically-captured `GOLDEN_BOX_ASTS` byte array — Kettle's own
frozen regression golden for this shape, not a real-scalac ground-truth measurement.
**Before:**
```
DEFDEF(130) len=11        <- get(): A
  EMPTYCLAUSE(45)
  IDENTtpt(111)
    TYPEREF(117)
      THIS(90)
        TYPEREF(117)
          TERMREFpkg(64)
VALDEF(129) len=10         <- stored: A
  IDENTtpt(111)
    TYPEREF(117)
      THIS(90)
        TYPEREF(117)
          TERMREFpkg(64)
(PACKAGE len=84, 86 total ASTs bytes)
```
**After:**
```
DEFDEF(130) len=12        <- get(): A
  EMPTYCLAUSE(45)
  IDENTtpt(111)
    TYPEREF(117)
      THIS(90)
        TYPEREF(117)
          TERMREFpkg(64)
  UNITconst(2)
VALDEF(129) len=11         <- stored: A
  IDENTtpt(111)
    TYPEREF(117)
      THIS(90)
        TYPEREF(117)
          TERMREFpkg(64)
  UNITconst(2)
(PACKAGE len=86, 88 total ASTs bytes)
```
**Why:** `Box.get()` (DEFDEF) and `Box.stored` (VALDEF) are both concrete (`isAbstract` defaults to `false`
on `Scala3DefDef`/`Scala3ValDef`), so `defDef()`/`valDef()` each insert one `UNITconst` byte immediately after
the member's own type node — exactly two new bytes, 86 -> 88. The class's own type-parameter, its super-call
`APPLY`, and its primary constructor (the `STABLE`-flagged first DEFDEF) are byte-for-byte unchanged: the
primary constructor is name-exempt from `normalizeFlags`' `Deferred` inference regardless of this fix.
**Fixed by:** updating `GOLDEN_BOX_ASTS`'s literal hex string (86 -> 88 bytes) and this test's own name
(the literal "86" it asserted is now "88").

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `an isCase false class with empty ctorParams still pickles the golden Box bytes byte-for-byte`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** that `BOX_UNIT` (already `isCase=false` with empty `ctorParams`) round-trips to
the identical `GOLDEN_BOX_ASTS` bytes, proving an unrelated `isCase`/`ctorParams` code path is a true no-op
for this shape.
**Before:** identical to the entry above — the prior 86-byte `GOLDEN_BOX_ASTS` (`get()`'s DEFDEF len=11,
`stored`'s VALDEF len=10, both with NO `UNITconst`).
**After:** identical to the entry above — the new 88-byte `GOLDEN_BOX_ASTS` (`get()`'s DEFDEF len=12,
`stored`'s VALDEF len=11, both with an added trailing `UNITconst(2)`).
**Why:** same root cause as above — `get()`/`stored` are both concrete, each gains one `UNITconst` byte.
**Fixed by:** the same `GOLDEN_BOX_ASTS` constant update (one shared fix for both this entry and the one above).

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `a top-level class's own type-parameter self-reference is byte-identical to before this task`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** a regression guard for the `typeRef()` type-parameter branch rewrite — that a
top-level enclosing class (`enclosing.owner == null`) still routes through `TERMREFpkg`, never
`THIS-TYPEREF-THIS`, by re-asserting the WHOLE `GOLDEN_BOX_ASTS` array is unchanged by that unrelated rewrite.
**Before:** identical to the first entry — the prior 86-byte `GOLDEN_BOX_ASTS`.
**After:** identical to the first entry — the new 88-byte `GOLDEN_BOX_ASTS`.
**Why:** same root cause — `get()`/`stored` are concrete, each gains one `UNITconst` byte; the
type-parameter self-reference shape itself (the part this test actually targets) is untouched.
**Fixed by:** the same `GOLDEN_BOX_ASTS` constant update.

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `GOLDEN_BOX_ASTS is still byte-identical after extension support was added`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** a regression guard proving the (unrelated) extension-method support added in an
earlier phase left `BOX_UNIT`'s own pickled bytes untouched.
**Before:** identical to the first entry — the prior 86-byte `GOLDEN_BOX_ASTS`.
**After:** identical to the first entry — the new 88-byte `GOLDEN_BOX_ASTS`.
**Why:** same root cause — `get()`/`stored` are concrete, each gains one `UNITconst` byte.
**Fixed by:** the same `GOLDEN_BOX_ASTS` constant update.

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `GOLDEN_BOX_ASTS is still byte-identical after contextual-clause support was added`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** the same no-op regression guard as above, for the (unrelated) contextual-clause
(`using`) support added in a later phase.
**Before:** identical to the first entry — the prior 86-byte `GOLDEN_BOX_ASTS`.
**After:** identical to the first entry — the new 88-byte `GOLDEN_BOX_ASTS`.
**Why:** same root cause — `get()`/`stored` are concrete, each gains one `UNITconst` byte.
**Fixed by:** the same `GOLDEN_BOX_ASTS` constant update.

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `GOLDEN_BOX_ASTS is still byte-identical after enum-root support was added`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** the same no-op regression guard, for the (unrelated) enum-root support added in
an earlier phase.
**Before:** identical to the first entry — the prior 86-byte `GOLDEN_BOX_ASTS`.
**After:** identical to the first entry — the new 88-byte `GOLDEN_BOX_ASTS`.
**Why:** same root cause — `get()`/`stored` are concrete, each gains one `UNITconst` byte.
**Fixed by:** the same `GOLDEN_BOX_ASTS` constant update.

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `SOLO_PRE_ENUM_ASTS is still byte-identical after extension support was added`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** that `SOLO` (`object Solo` with a `greet(): String` method) round-trips to the
historically-frozen `SOLO_PRE_ENUM_ASTS` bytes — a no-op regression guard proving the (unrelated) extension
support left this object shape untouched.
**Before:**
```
DEFDEF(130) len=7          <- module class primary constructor (unchanged, STABLE)
  EMPTYCLAUSE(45)
  TYPEREF(117)
    TERMREFpkg(64)
  STABLE(32)
DEFDEF(130) len=6          <- greet(): String
  EMPTYCLAUSE(45)
  TYPEREF(117)
    TERMREFpkg(64)
(PACKAGE len=70, 72 total ASTs bytes)
```
**After:**
```
DEFDEF(130) len=7          <- module class primary constructor (unchanged, STABLE)
  EMPTYCLAUSE(45)
  TYPEREF(117)
    TERMREFpkg(64)
  STABLE(32)
DEFDEF(130) len=7          <- greet(): String
  EMPTYCLAUSE(45)
  TYPEREF(117)
    TERMREFpkg(64)
  UNITconst(2)
(PACKAGE len=71, 73 total ASTs bytes)
```
**Why:** `Solo.greet()` is a concrete method, so it gains one `UNITconst` byte immediately after its own
return-type node — 72 -> 73 bytes. `Solo`'s own module VALDEF (the companion value, carrying a real
`constructorApply` initializer already) and the module class's own primary-constructor DEFDEF (`STABLE`-flagged)
are BOTH untouched — the two structurally-exempt writers this fixture exercises.
**Fixed by:** updating `SOLO_PRE_ENUM_ASTS`'s literal hex string (72 -> 73 bytes).

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `SOLO_PRE_ENUM_ASTS is still byte-identical after contextual-clause support was added`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** the same no-op regression guard as above, for the (unrelated) contextual-clause
(`using`) support.
**Before:** identical to the entry above — the prior 72-byte `SOLO_PRE_ENUM_ASTS` (`greet()`'s DEFDEF len=6,
no `UNITconst`).
**After:** identical to the entry above — the new 73-byte `SOLO_PRE_ENUM_ASTS` (`greet()`'s DEFDEF len=7,
with an added trailing `UNITconst(2)`).
**Why:** same root cause — `greet()` is concrete, gains one `UNITconst` byte.
**Fixed by:** the same `SOLO_PRE_ENUM_ASTS` constant update.

---

### kettle-tasty-emitter / Scala3TreePicklerTest / `an object with empty enumCases and empty typeAliases pickles byte-identically to before this task`

**Class:** PLACEHOLDER_RHS_INSERTED
**What this test measures:** that `obj.enumCases`/`obj.typeAliases` being empty is a true no-op for a plain
object, by re-asserting `SOLO` pickles to the unchanged `SOLO_PRE_ENUM_ASTS` bytes (the constant this test
itself is named after, captured "immediately before 04-06 Task 2 (enum companion support) was added").
**Before:** identical to the two entries above — the prior 72-byte `SOLO_PRE_ENUM_ASTS`.
**After:** identical to the two entries above — the new 73-byte `SOLO_PRE_ENUM_ASTS`.
**Why:** same root cause — `greet()` is concrete, gains one `UNITconst` byte.
**Fixed by:** the same `SOLO_PRE_ENUM_ASTS` constant update.

---

## Uniformity check

**Step A — is every changed line explained by exactly one of the two permitted insertions?**

The `git diff` of the only test file this plan touched (`Scala3TreePicklerTest.kt`) changes exactly two
literal hex-string constants (plus one test-method name and two KDoc blocks recording the new byte counts —
no logic, no assertion). Both literal byte-array diffs were decoded and compared with `AstDecoder`, not
eyeballed:

```
###OLDBOX### (86 bytes)                          ###NEWBOX### (88 bytes)
...                                               ...
  DEFDEF(130) len=11   <- get()                     DEFDEF(130) len=12   <- get()
    EMPTYCLAUSE(45)                                   EMPTYCLAUSE(45)
    IDENTtpt(111)                                     IDENTtpt(111)
      TYPEREF(117)                                      TYPEREF(117)
        THIS(90)                                          THIS(90)
          TYPEREF(117)                                        TYPEREF(117)
            TERMREFpkg(64)                                       TERMREFpkg(64)
                                                        UNITconst(2)          <-- INSERTED
  VALDEF(129) len=10   <- stored                     VALDEF(129) len=11   <- stored
    IDENTtpt(111)                                       IDENTtpt(111)
      TYPEREF(117)                                        TYPEREF(117)
        THIS(90)                                            THIS(90)
          TYPEREF(117)                                          TYPEREF(117)
            TERMREFpkg(64)                                         TERMREFpkg(64)
                                                        UNITconst(2)          <-- INSERTED
```
Every other node (`TYPEPARAM`, `TYPEBOUNDS`, `APPLY`/`SELECTin`/`NEW`, the primary constructor's own
`TYPEPARAM`/`EMPTYCLAUSE`/`TYPEREF`/`STABLE`) is IDENTICAL in tag, order, and (once each length-framed
ancestor's own `len=` is corrected for the +1/+2 byte growth it now contains) nesting. The ONLY diff is the
two inserted `UNITconst(2)` leaf nodes, each the last child of its own member, each immediately after that
member's own type node. **uniform: yes**

```
###OLDSOLO### (72 bytes)                          ###NEWSOLO### (73 bytes)
...                                                ...
  DEFDEF(130) len=7    <- ctor (unchanged)           DEFDEF(130) len=7    <- ctor (unchanged)
    EMPTYCLAUSE(45)                                    EMPTYCLAUSE(45)
    TYPEREF(117)                                       TYPEREF(117)
      TERMREFpkg(64)                                     TERMREFpkg(64)
    STABLE(32)                                         STABLE(32)
  DEFDEF(130) len=6    <- greet()                     DEFDEF(130) len=7    <- greet()
    EMPTYCLAUSE(45)                                     EMPTYCLAUSE(45)
    TYPEREF(117)                                        TYPEREF(117)
      TERMREFpkg(64)                                      TERMREFpkg(64)
                                                         UNITconst(2)          <-- INSERTED
```
The primary-constructor DEFDEF (`STABLE`-flagged) is BYTE-IDENTICAL, before and after. The ONLY diff is one
inserted `UNITconst(2)` on `greet()`'s own DEFDEF, immediately after its return-type node. **uniform: yes**

Every one of the 9 movement entries above is one of these two exact insertions (both are
`PLACEHOLDER_RHS_INSERTED`; none is `ABSTRACT_FLAG_ADDED` or `BOTH`, since neither `BOX_UNIT` nor `SOLO` has
an abstract member). **uniform: yes** for all 9.

**Step B — cross-check against the emitter itself.**

```
$ grep -n 'UNITconst' kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt
541:        // reads (name -> params -> tpt -> rhs (MAY be empty) -> modifiers). It is a single `UNITconst` byte
561:                    buffer { it.writeByte(TastyFormat.UNITconst()) }
627:     * The placeholder (`TastyFormat.UNITconst()`, a single byte, no length framing) is written strictly
645:                    if (!value.isAbstract) it.writeByte(TastyFormat.UNITconst())
682:                buffer { it.writeByte(TastyFormat.UNITconst()) } +
```

Five lines match the bare word `UNITconst`, but only THREE of them are actual write sites (lines that call
`it.writeByte(TastyFormat.UNITconst())`): line 561 (`defDef()`), line 645 (`valDef()`), line 682
(`mutableSetterDefDef()`) — exactly the three functions 32-04 named. Lines 541 and 627 are KDoc prose
(sentences that mention the mechanism by name), not code, and write nothing.

**A measured quirk, recorded rather than silently worked around:** the plan's own literal check
`grep -c 'TastyFormat.UNITconst()'` (the exact call-with-parens substring, to exclude the bare-word comment
at line 541) returns **4**, not 3 — because the KDoc at line 627 happens to ALSO quote the literal substring
`` `TastyFormat.UNITconst()` `` (in backticks, as prose, describing the mechanism) rather than just the bare
word. `grep` cannot distinguish "this string appears in a comment describing the code" from "this string IS
a call in the code" — the same class of pre-existing shell-one-liner quirk 32-01/32-02 already hit and
documented for BSD `wc -l`'s leading-whitespace behaviour. This is a PRE-EXISTING fact of the already-committed
32-04 code (`kettle-tasty-emitter/src/main` is frozen in this plan — untouched, unedited), not something this
plan introduced or could fix without an `src/main` edit this plan's own constraints forbid. The SEMANTIC
claim — exactly three functions unconditionally or conditionally call `writeByte(TastyFormat.UNITconst())`,
and no fourth call site exists anywhere in the file — is verified true by direct reading of all five matched
lines above: three are calls, two are prose. `defDef()`, `valDef()`, `mutableSetterDefDef()`, and NO OTHER
function in this file, ever write a `UNITconst` byte.

**Step C — confirming build.**

`./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test --rerun-tasks` — exit **0**.
`kettle-tasty-emitter`: 53 classes / 437 tests / 0 failures (was 9 failures before this audit's updates).
`kettle-compiler-plugin`: 77 classes / 451 tests / 0 failures (unchanged from 32-02's baseline — zero
movement, see "Not moved" below).

**All 9 movements are explained by the same one-byte insertion at the same structural position; zero scattered or inconsistent diffs.**

## Summary counts

- Total moved assertions: **9**
- `PLACEHOLDER_RHS_INSERTED`: **9**
- `ABSTRACT_FLAG_ADDED`: **0**
- `BOTH`: **0**
- UNEXPECTED: 0

9 + 0 + 0 = 9, matching the entry count exactly.

## Not moved (and why that matters)

**The five structurally-exempt sibling writers `AbstractFlagGroundTruthTest` (32-04) already pins as
byte-unchanged, re-confirmed here against the real, widened full-suite run rather than trusted from that
file alone:**

- **`caseAccessor`** (a `data class`'s constructor accessor, TASTY `PARAM` tag) — `normalizeFlags`'
  `tag != PARAM` guard structurally exempts it regardless of any flags byte. No test in the full suite
  asserting a `caseAccessor`'s own byte shape moved (confirmed: zero `CaseClassGroundTruthTest` failures).
- **`enumCaseValDef`** (an enum case's companion `val`) — has no `isAbstract` fact at all (its input is a
  `Scala3EnumCase`, not a `Scala3ValDef`); deliberately untouched by 32-04, routed to v1.5. Zero
  `EnumGroundTruthTest`/`SealedGroundTruthTest` failures confirm it did not move.
- **`moduleValue`** (a companion object's own VALDEF) — already writes a real `constructorApply` initializer,
  so its rhs was never empty; `SOLO_PRE_ENUM_ASTS`'s own decoded before/after (above) shows this VALDEF
  byte-identical in both legs, a direct, mechanical re-confirmation from the real full-suite run.
- **`primaryConstructor`** (a class's own `<init>` DEFDEF) — constructor-named, structurally exempt
  (`!name.isConstructorName`); `GOLDEN_BOX_ASTS`'s own decoded before/after (above) shows `BOX_UNIT`'s
  constructor DEFDEF (the `STABLE`-flagged one) byte-identical in both legs.
- **`moduleConstructor`** (a companion object's own module-class `<init>` DEFDEF) — same constructor-name
  exemption; `SOLO_PRE_ENUM_ASTS`'s own decoded before/after (above) shows this DEFDEF (also `STABLE`-flagged)
  byte-identical in both legs.

If ANY of these five had moved, it would have been `UNEXPECTED` and stopped the plan. None did.

**The known-affected "starting list" from the plan's own `<interfaces>` section, individually investigated
rather than assumed correct or assumed incorrect:**

- **`MutablePropertyGroundTruthTest`** — 32-04 recorded it stayed GREEN and flagged it here as a finding to
  confirm, not trust. Confirmed: `grep -c 'ScalaOracle.compile' MutablePropertyGroundTruthTest.kt` = 1,
  `grep -c 'Scala3TreePickler(' MutablePropertyGroundTruthTest.kt` = 0 — it measures REAL scalac's own output
  directly (`ScalaOracle.compile`), never invoking Kettle's own pickler at all, so this plan's change to
  Kettle's OWN `Scala3TreePickler` cannot move it. Structurally immune, not merely lucky.
- **`AuxConstructorGroundTruthTest`** (`AUX_CONSTRUCTOR_DEFDEF_TAGS`/`ORDINARY_METHOD_DEFDEF_TAGS`, documented
  as scalac-measured) — same investigation, same result: `ScalaOracle.compile` = 2 refs, `Scala3TreePickler(`
  = 0 refs. Measures real scalac directly; structurally immune.
- **`ExtensionGroundTruthTest`**, **`IntersectionBoundGroundTruthTest`**, **`Scala3ShapeGroundTruthTest`**
  (named for their `children[...]`/`children.size` positional assertions) — same investigation, same result
  for all three: each uses ONLY `ScalaOracle.compile` (3, 5, and 1 refs respectively), ZERO
  `Scala3TreePickler(` refs. All three measure real scalac's own tree shape directly; none can be moved by a
  change to Kettle's own pickler.
- **`ClassPickerTest`** and **`Scala3TastyEmitterTest`** (named as "the only two files carrying literal
  `byteArrayOf(...)` expectations in the emitter's test tree") — investigated by READING the code, not by
  its test staying green alone: `ClassPickerTest`'s `GOLDEN_ASTS` pickles a `MinimalClassDef` through
  `ClassPickler` — a COMPLETELY DIFFERENT, older pickler class from `Scala3TreePickler`, confirmed by file
  (`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/ClassPickler.kt`); 32-04's fix touched only
  `Scala3TreePickler.kt`, so `ClassPickler`'s output is structurally unable to move. `Scala3TastyEmitterTest`'s
  one `byteArrayOf` literal (`assertArrayEquals(byteArrayOf(0x5C, 0xA1, 0xAB, 0x1F), emitted.tastyBytes.copyOf(4))`)
  checks only the file's own four-byte TASTY MAGIC header — never touches DEFDEF/VALDEF content at all.

**Confirmed: `grep -rl 'Scala3TreePickler(' kettle-tasty-emitter/src/test/` returns exactly five files** —
`AbstractFlagGroundTruthTest.kt` (32-04's own new golden, already fully accounted for), `TastyAttributionPassTest.kt`,
`Scala3TreePicklerTest.kt` (this audit's 9 entries), `Scala3TastyEmitterTest.kt` (header-only, above), and
`support/EmittedDependency.kt` (a shared test helper, not itself a test class). `TastyAttributionPassTest.kt`'s
own `assertArrayEquals` calls compare two FRESHLY-DERIVED runtime values against each other (a recovered UUID
against a recomputed UUID; a second run's bytes against the first run's bytes for idempotency) — never a
frozen historical literal — so it is self-consistency-checking, not golden-byte-checking, and cannot move
regardless of the underlying byte shape. `kettle-compiler-plugin`'s own test tree has ZERO
`Scala3TreePickler(`/`byteArrayOf` references at all (confirmed: `grep -rl` returns nothing) — its acceptance
suite runs real derive + real scalac + real JVM execution and asserts BEHAVIOR, never a raw byte, which is
the mechanical reason its own 451 tests show zero movement despite exercising the widened ABSTRACT-byte
surface on every single run.

This is the complete, real, measured movement surface for Phase 32's ABSTRACT-01 fix: **9 entries, all
`PLACEHOLDER_RHS_INSERTED`, all in one file, zero `UNEXPECTED`.**
