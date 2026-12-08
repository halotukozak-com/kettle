# Phase 243 Plan 02: Static members Summary

Static members of a Kotlin object (including `@JvmOverloads` overloads) and writes to a mutable `@JvmField` now work against Kotlin's own object class; the Koin consumer fixture passes.

## Commit (branch feat/kotlin-object-instance)

- ff8ab29e8 static-member renaming, field setter forwarder, IR JvmField fix, fixtures, tests

## Changes

- Mapper: in `singletonDecls`, every `@JvmStatic` method, including reduced-arity default-argument overloads (`Scala3DefaultForward`), gets `@targetName("<name>$static")`, so the instance forwarder cannot meet Kotlin's static method of the same signature. `DefaultForwarder` now uses `targetName` for its method name.
- Emitter: `FieldForwarder.isSetter` (sidecar token `setter`) writes a static field with `PUTSTATIC`; verify refuses a final field. The facade builder emits one for a getter-less mutable value.
- Compiler plugin IR route: a `@JvmField` property reports a field and no getter, as the metadata route already did.

## Tests

- New unit tests: JvmStaticObjectMemberMappingTest (rename incl. default overloads), CompanionFieldRuntimeBackingTest (setter body, verify, sidecar round-trip).
- New fixtures, both delivery modes: object-static-overloads, object-static-overloads-jar, object-jvmfield-var, object-jvmfield-var-jar.
- Pins updated: object-as-val-matrix(-jar) row `9 jvmfield` went from NoSuchMethodError to `4`.
- Results (Scala 3.9.0): plugin-derive 992/0, consumer 126/0 (koin-core-static-only-component passes), mapper, emitter, model unit tests green, ktlintCheck and detektMain/detektTest (emitter, mapper, compiler-plugin) green.

## Not done

- Other Scala legs, build-tool plugins, Kotlin version lines.
- The gradle cache was damaged mid-run by something outside this worktree; runs after that used `--no-daemon`.

## Self-Check: PASSED

Checked in the orchestrating session: commit ff8ab29e8 resolves, fixture folders and source files named above exist at that commit, the commit touches no .planning file. Test counts are the executor's and were not re-run here.
