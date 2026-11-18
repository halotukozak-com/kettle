# 203-04a summary

The default, ctor-default, direct-box, operator-alias, enum, plain-accessor, inline-body-transplant, interface-static and value-class member bridge passes now take `JvmInternalName` for owner, root, host and companion-outer names and for the host-class-bytes lookups. `ClassMemberTable.visitCompanionFieldGetStatic` takes `JvmInternalName?`. Nine pass-boundary `toNonEmptyString()` conversions removed. Suspend, value-class erasure bridge, companion-field and value-class passes already consumed typed spec fields; no change needed.

PR: https://github.com/halotukozak-com/kettle/pull/198 (head d37f12f83, not merged). Verified by the orchestrator: 15 files, +77/-68, no phase or requirement IDs in the diff, CI green (15 pass, 1 skipped by design).

Counts: about 20 main sites against the planned 102, about 12 test sites against the planned 310, because earlier slices had already retyped the spec fields and test constants. No separate failing-test commit and no new byte-snapshot tests: the signature change compiles only together with its test updates. Existing emitted-instruction and bytes assertions stayed green unchanged. No javap check or sidecar byte comparison against main was run.

Temporary conversions left for later slices: `ClassFileEditor.moduleClass` and `augment`, `ClassReader.superName`, ASM visitor callbacks in the inline-body capture, ModuleFacade's `hostClassBytesByName` adapter for the reified-variant rewriter.

IDIOM-05 is not complete: plans 04 and 05 remain.
