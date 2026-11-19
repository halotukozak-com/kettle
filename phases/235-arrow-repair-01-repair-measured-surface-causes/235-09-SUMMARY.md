# 235-09 SUMMARY

SCRATCH: `/private/tmp/claude-501/-Users-bartlomiejkozak-IdeaProjects-kettle/5cc20faa-756f-479a-a07b-2e65b3914825/scratchpad/arrow-c3`
Cut: `origin/main` `fbf40f72db7dace7fa2d6a8773d6dbaba1d01afb`.

## Cause 3: property `value` vs function `value()` (PR https://github.com/halotukozak-com/kettle/pull/235, non-draft, head fb4f96df2f9328af22fc1d75af3893b5113b8afb, not merged)

- Fix: `kettle-mapper/.../ClassDefMapping.kt`, `aliasGettersClashingWith`: a class property with no alias whose name equals a parameterless function of the same class gets `targetName = jvmGetterName ?: kotlinGetterName(name)`. Facade-level collisions already had the same rule (`getterAliasIfClashing`).
- Test first: consumer fixture `propgetterclash-a-class-with-a-property-and-a-same-named-function-resolves-both-forms` (new-plugin-derive, -Werror, run). Red on main (3.10.1): `expected: 10:11, actual: 11:11` (the paren-less `cell.value` ran the function). Green after the fix on 3.3.9, 3.9.0, 3.10.1 (one invocation each, logs `red-3101.log`, `green-3.3.9.log`, `green-3.9.0.log`, `green-3101.log`). `:kettle-mapper:test` whole module green.
- A second fixture mirroring `Eval.Now` (nested data class implementing `Lazy`, overriding `value()`) was tried and dropped: it passes on main in plugin mode on 3.10.1, so it proved nothing; the arrow-eval measurement below is the evidence for that shape.
- Counts (scalac -Werror over the derived jar; failed members, before -> after):

| library | 3.3.9 | 3.9.0 | 3.10.1 |
|---|---|---|---|
| arrow-core | 10 -> 10 | 0 -> 0 | 0 -> 0 |
| arrow-eval | 3 -> 0 | 3 -> 0 | 3 -> 0 |
| arrow-fx-coroutines | 5 -> 5 | 2 -> 2 | 2 -> 2 |

(arrow-core 10 and fx 5 on 3.3.9 are the parameterised-alias members and the package-named function, not touched.)
- Parity: TASTY hash snapshot over Scala3TreePicklerTest, *ShapeAcceptanceTest, *RuntimeBackingTest, Scala3TastyEmitterTest (emitter) and DerivedJarAssemblerTest, DeterministicAssemblyTest (consumer): before=118 after=118 differences=0 (hook adapted to `internal fun pickle`, in SCRATCH, reverted before commit). DeterministicAssemblyTest derived jar SHA-256 before == after `ff62d7e64d50625f72be28f5a9605fc09b89a1b58735c712a77abdfc37d79ed1`. Derived-jar digests (`ScratchDigestTest`): kotlin-stdlib, arrow-core, arrow-fx-coroutines identical per entry; arrow-eval differs only in `arrow/eval/Eval.tasty` (plus the jar digest).
- Hygiene: ktlintCheck, detektMain/detektTest/detektTestFixtures BUILD SUCCESSFUL; ci.yml version-literal snippet exit 0; ratchet, suppress and known-gaps scripts exit 0; text-rule grep over added lines and commit message empty.
- Docs: one row in the engine fidelity table of `docs/guide/feature-parity.md` (factual, cites the fixture folder glob and the arrow-eval counts).

## Cause 4: spike only

See `235-09-DIAGNOSIS.md`. VERDICT: probe-form: `ResourceKt.resource` and the facade ``Resource$package.resource`` compile and link on all three legs; only the bare package-qualified name fails. Dashboard decision `arrow-c4-resource-reference-form` added (backup `/tmp/decisions.json.before-arrow-c4`).

## Unproven

- Behaviour of the arrow-eval `Eval.Now` shape in plugin-derive mode is not reproduced by a fixture (passes on main); the evidence is the derived-jar measurement.
- Cause-4 execution semantics, second overload, and emitted `object ResourceKt` (see DIAGNOSIS).
- CI result of PR 235: see the final report.
