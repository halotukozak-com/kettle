# Plan 203-03b Summary: JvmInternalName (slice B, runtime backing spec family)

PR: https://github.com/halotukozak-com/kettle/pull/190 (base main, after slice A #183 merged). CI was not yet complete when this summary was written.

## Done
- RED first: `JvmInternalNameBackingSpecTest` covers specs built from internal names, nullable `companionOuterInternalName`, malformed sidecars (dotted root, descriptor as interface), ASM overload byte identity against the string twins, and `Type.getObjectType`.
- Typed fields in the `RuntimeBackingSpec` family: `rootInternalName`, `moduleInternalName`, `parentInternalName`, `interfaceInternalNames`, `hostInternalName`, `companionOuterInternalName`, `boxInternalName`, `fieldOwnerInternalName`, `varargElementInternalName`.
- Builders (`RuntimeBackingSpecBuilders*`) take and return `JvmInternalName`; slice A temporary conversions removed. `KettleClassFileWriter.jvmInternalName` added.
- Conversion on read only in the sidecar parse path; the write side is unchanged.
- ASM wrapper overloads delegating to the `NonEmptyString` ones (`ClassVisitor.visit` with `@JvmName`, `MethodVisitor.visitTypeInsn/visitFieldInsn/visitMethodInsn`, `Type.getObjectType`).

## Counts
48 files changed in the PR (executor estimated about 60); about 270 `NES(...)` to `JvmInternalName(...)` replacements in tests. Under the 600-site limit, so no bulk moved to the next slice.

## Binary-visible
Spec constructors, getters, `component`/`copy` and builder signatures change type and mangled suffix. Backing fields stay unboxed `String` (checked with `javap -p`). Sidecar bytes identical; the parse-then-render corpus test passes unchanged.

## Temporary conversions left for the slices that own the passes
`toNonEmptyString()` at spec read points in the case-class, enum, plain-accessor, module-facade (about 17 sites), default-forwarder, direct-box-bridge, operator-alias, ctor-default-forwarder, interface-static-forwarder and value-class-member-bridge backing passes, and in `RuntimeBackingPass`. The three `*InternalName` fields of the `VarargOverloadDisambiguation` descriptors are still `NonEmptyString`. Some test constants stay `NonEmptyString` and are wrapped at spec construction.

## Deviations
One main-source commit instead of per-field commits (the spec change does not compile in pieces); `KettleClassFileWriter.jvmInternalName` added and `JvmDescriptors.internalNameOf` return type changed; PR not stacked.

## Verification status
Local: 312 targeted emitter tests in 16 classes green, compile of all modules and ktlintCheck clean, byte-identity gate green after the rebase. Not run locally: the wider emitter, testkit, consumer and plugin suites (left to CI). No full `javap -public -s` diff was produced.

## Requirements bookkeeping
IDIOM-05 is NOT complete: this is slice B of five; 203-03c, 04, 04a and 05 are open. Mark it only after the last slice merges with green CI.
