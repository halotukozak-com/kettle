package kotlininterop.tasty

/**
 * TASTy emitter placeholder.
 *
 * Phase 39 (LEGACY-02) reserves the `kotlininterop.tasty.*` package; substance lands in Phase 40
 * (TASTY-01..04) per ROADMAP.md. The shared layer (Model, MetadataReader, TypeMapper,
 * BytecodeVerifier, InlineDecompiler, SkipReason, ScalaBuiltins) is consumed directly by both
 * paths; `kotlininterop.legacy.*` is forbidden from this package per
 * `NoLegacyImportsFromTastyTest`.
 *
 * TODO(Phase 40 / TASTY-03): replace with `DriverEmissionHarness` capturing Driver's
 * `.tasty + .class` output instead of deleting it.
 */
object TastyEmitter
