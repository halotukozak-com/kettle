# Plan 203-03c Summary: JvmInternalName (slice C, module facade, case class and pass driver)

PR: https://github.com/halotukozak-com/kettle/pull/194 (stacked on the slice B PR, not merged). Verified by the orchestrator: 17 files, +313/-149, no planning identifiers in the PR body; CI green so far, the rest pending.

## Done
- RED commit first: `JvmInternalNameModuleCaseClassTest` pins SHA-256 of module and root bytes captured from the pre-migration code; it failed to compile against the old signatures.
- `ModuleFacadeRuntimeBacking`: `apply`, super-init resolution, host access and `Applied.extraClasses` keys typed `JvmInternalName`.
- `CaseClassRuntimeBacking`, `CaseClassModuleForwarders`: root and module names, constants, `hostClassBytes`, `shapeOf`, vararg element and companion outer names typed.
- `RuntimeBackingPass`, `TastyAttributionPass`, `DerivedJarAssembler`: class-bytes lookups are `(JvmInternalName) -> ByteArray?`; the assembler passes `classpathIndex::bytesOf` directly.
- Spec-read `toNonEmptyString()` conversions removed.

## Counts
About 40 changed main lines in 6 files, 10 existing test files touched plus the new one; far below the planned 368 sites because slice B already retyped the spec fields and most test constants.

## Temporary conversions left for later slices
ASM wrapper `ClassFileEditor` APIs (`moduleClass`, `augment`, `SuperCtorArg`), `ClassReader.superName`, the emit-apply-body, inline-body-transplant, reified-variant-rewriter, suspend and default-forwarder/bridge passes, and two ModuleFacade adapters (`byNonEmptyName`, `putAllByName`).

## Deviations
Main and test changes are single commits (signatures only compile together). Several tests outside the three named in the plan needed typed lookups (suspend, operator-alias, reified, companion-field, direct-box, generic-value-class).

## Verification
212 targeted emitter tests in 16 classes green, ktlintCheck and compileTestKotlin clean across all modules. Not run locally: wider emitter, testkit, consumer and plugin suites (CI).

IDIOM-05 is NOT complete: slices 04a, 04 and 05 remain.
