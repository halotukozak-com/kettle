# Phase 207 measurement breakdown: `value-class` refusals

Source: `leg-3.10.1.json` (generated 2026-11-20 11:34, measured on `origin/main` 72fccf201), raw per-declaration
lines from `/tmp/kettle-arrow-raw.kSA140/*.txt` (the JSON keeps only 5 examples per cause; the raw logs hold all
of them). Refusal text for every one of the 84: "X is a @JvmInline value class declaring its own type
parameter(s); its direct parameter, return, receiver and property positions are not yet representable"
(emitted from `Scala3TypeMapping.unrepresentableInfo`, branch `direct && !bridged`).

## 1. By lane and cause id

Cause id is `value-class` in every case (no other cause id contains "value").

| Lane | cause id | count |
|---|---|---|
| consumer-arrow-core (jar) | value-class | 40 |
| plugin-source (arrow-core .kt source) | value-class | 40 (same 40 declarations, source instead of jar) |
| consumer-arrow-core-jackson | value-class | 2 |
| consumer-arrow-core-jackson2 | value-class | 2 |
| every other consumer lane | - | 0 |
| **total** | | **84** (consumer lanes alone: 44; unique declarations: 40 + 2 jackson) |

The roadmap numbers (104 consumer / 92 source) are stale: the lifts merged since (#101 direct positions, #120/#121
lane close and nullable, #158 trivial lifts, #151 pins) already removed 60 of 104 consumer and 52 of 92 source
refusals. All of those PRs are ancestors of the measured `origin/main` 72fccf201, so the remaining 84 are
REAL residuals, not stale measurement. Nothing newer than 72fccf201 touches value classes
(`git log 72fccf201..origin/main` is empty).

## 2. By declaration shape (the 40 arrow-core declarations)

Classification was done from the arrow-core source vendored at
`kettle-compiler-plugin/src/test/resources/arrow/arrow/core/` and the refusal gate in
`FunctionMapping.kt` (`bridgeable = !ownerIsValueClass && genericValueClassBridgeable`, where
`genericValueClassBridgeable = !isSuspend && !isAbstract && no defaulted/vararg parameter`) plus
`isBoxedGenericValueClass` (nullable stays boxed only when the underlying cannot carry null).

| Shape | Declarations | Count | Why still refused | Covered by merged work? |
|---|---|---|---|---|
| S1 member declared inside the generic value class, taking or returning a generic value class | NonEmptyList: distinct, distinctBy, map, flatMap, mapIndexed, plus x3, coflatMap, align, padZip x2, zip x10 (22); NonEmptySet: plus x2, distinct, distinctBy, map, flatMap, mapIndexed, zip (8) | 30 | `ownerIsValueClass` makes `bridgeable` false; 151-62 summary: "value-class-owned members" still refused | No. 151-62 lifted top-level/class-owner functions only; 151-64 stopped partial and listed this as residual |
| S2 generic value class return with a `vararg` parameter | `NonEmptyList.nonEmptyListOf`, `NonEmptyList.Companion.of(head, vararg)`, `nonEmptySetOf`, `NonEmptySet.Companion.of(head, vararg)` | 4 | `genericValueClassBridgeable` excludes vararg | No (151-62 lists "defaulted or vararg parameters" as refused) |
| S3 nullable generic value class over a non-null reference underlying, in a return | `toNonEmptyListOrNull`, `wrapAsNonEmptyListOrNull`, `toNonEmptySetOrNull` x2, `wrapAsNonEmptySetOrNull` | 5 | kotlinc erases `NonEmptyList<T>?` to the nullable `List`, `isBoxedGenericValueClass` is false; #121 refused it on purpose ("erases to its underlying type") | Only the boxed-underlying nullable case (#121). This erasing-to-reference case is a real residual |
| S4 abstract function with a generic value class parameter | `raise.Accumulate.accumulateAll(errors: NonEmptyList<Error>)` | 1 | `!isAbstract` in `genericValueClassBridgeable` | No (151-62: "suspend or abstract functions") |
| total arrow-core | | 40 | | |

Jackson lanes (2 + 2, same two declarations in each lane): `NonEmptyListDeserializer.deserialize` and
`NonEmptySetDeserializer.deserialize`, an override returning a generic value class. The measurement JSON carries no
source for them. UNMEASURED: whether the return is `NonEmptyList<*>` (star projection) or `NonEmptyList<Any?>`
and whether the owner class is open to the abstract/override gate; the first task of 207-04 measures it from the
real arrow-jackson sources and `javap` before any code.

Success criterion check: `NonEmptyCollection.toNonEmptySet` is NOT in the refusal list (an interface default
member returning `NonEmptySet<E>`): already derived. `distinct` and `flatMap` are S1 (NonEmptyList and NonEmptySet).

## 3. Verdict

Cluster is NOT closed: 40 real arrow-core declarations plus 2 jackson ones remain (84 lane-level refusals). The
cause id is the expected one (`value-class`). The first of the four residual shapes (S1) is 75 percent of the
count. Four plans, executed in order because they all edit `FunctionMapping.kt` and the direct-box bridge backing;
a fifth closes the census, docs and pins.
