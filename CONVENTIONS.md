# Kotlin conventions for Kettle code

Written 2026-11-18. These rules replace the idiom guard that was proposed as a CI step: the guard was judged not worth its upkeep (only 3 `!!` on main, an allowlist that churns during the file-split and type-migration phases). If these patterns start coming back after those phases, revisit the guard (branch `ci/idiom-guard`, closed pull request #171).

Kettle-specific skills cover the details: `kettle-kotlin-idiom-helpers`, `kotlin-invariant-sealed-hierarchy`, `kettle-type-driven-migration`, `kotlin-continue-break-removal`.

## 1. No `!!`

Do not unwrap a nullable with `!!`. If the value is genuinely absent-by-construction, model it so the type says so (sealed hierarchy, non-null field in the variant that has it), not with `!!` or `requireNotNull` at the use site.

```kotlin
// before
val owner = decl.owner!!
// after: the variant that has an owner carries it as non-null
when (decl) { is WithOwner -> decl.owner; is Free -> ... }
```

See `kotlin-invariant-sealed-hierarchy`.

## 2. No `else -> error(...)` / `else -> throw` on a closed hierarchy

A `when` over a sealed type or enum is exhaustive without an `else`. A throwing `else` hides a new variant until runtime; omit it so the compiler flags every site that needs updating.

```kotlin
// before
when (kind) { A -> 1; B -> 2; else -> error("unexpected $kind") }
// after
when (kind) { A -> 1; B -> 2 }
```

An `else` that throws is acceptable only on an open type (a `String`, an `Int`, a non-sealed class), where it states a real input error.

## 3. Names and descriptors are typed, not raw `String`

A JVM internal name or descriptor does not travel as a plain `String` parameter named `internalName` or `descriptor`. Use the `Name` / typed value classes (`NonEmptyString`, and the internal-name type once the type migration lands). New code takes the typed form; existing raw parameters are migrated by the type-migration work, not ad hoc.

See `kettle-type-driven-migration` and `kettle-jvm-descriptor-construction`.

## 4. Planning residue and checkers stay out of CI

Phase, milestone, requirement and rule IDs, and `.planning` paths, do not appear in tracked files outside `.planning` (commits, PR text, code, docs). This is checked by hand before a PR is reported: grep the added lines of the diff for the IDs. It is not enforced by a CI step.

Decided 2026-11-19: no Python (or other script) checkers and no tests for them in CI. A one-off scan or checker is written and run locally in the scratchpad, and committed only if something in the build already calls it. The residue gate (script `check-residue.py`, allow-list, tests, lint step) was tried in pull request #220 and closed for that reason, as were the earlier standalone attempts #126, #207 and #208. Branch `ci/residue-gate` keeps the work. Requirement CLEAN-03 is therefore met by this rule, not by a CI gate.
