---
phase: 200-idiom-02-idiom-slices
plan: 04
requirements: [IDIOM-02]
completed: 2026-11-17
---

# 200-04 Summary: anonymous objects and `as?`

PR (regular): https://github.com/halotukozak-com/kettle/pull/144, branch `idiom/anonymous-objects-and-casts`.

## Row 10 (anonymous `object :`): 15 sites found, 6 converted

Converted to private named classes: ClassFileEditor 4 (AugmentingClassVisitor, MethodStrippingClassVisitor, AccessWideningClassVisitor, PermittedSubclassAppendingClassVisitor, nested in the object), ClassVisitor.kt (ChainingClassVisitor), MethodVisitor.kt (NoopMethodVisitor), ClassWriter.kt (CommonSuperClassWriter), ClassFileFacts second visitor (MemberRefClassVisitor). P1 allowed difference: only these private classes are added.

Kept anonymous: ClassReader.visit (captures `context(BreakContext)` lambdas; a named class cannot compile, tried and reverted), InlineBodyTransplantRuntimeBacking, ReifiedClassVariantRewriter, AnonymousClassCloner (x2), AsmClassFacts, ClassFileFacts first visitor: they write to captured mutable locals, converting would need holder objects (more code, risk).

## Row 11 (`as?`, 38 sites incl. comments): 0 rewritten

All kept. Pattern `(x as? T)?.prop` on a sealed shape or an IR/Km classifier (IrModuleExtractor 5, ReifiedMarkerScan, KotlinDecls 6 shape projections, Scala3Tree 3, MetadataClassExtractor 6, InheritedPropertyNames, MetadataMemberExtractor, MetadataTypeMapperImpl 2, ClasspathIndex, CaseClassSynthesis, RuntimeBackingSpecBuilders 6 with `.nn()`/`mapNotNull`) is a single-subtype projection; a `when` would be longer with no safety gain. MetadataReader `as? T` is a reified typed getter; AsmClassFacts `as? LdcInsnNode ?: return null` is an open-type test. requireNotNull/!! untouched (Scala3SourceUnit split deferred).

## Census

Anonymous `object :` 15 -> 9; `as?` 38 -> 38.

## Proof

`:kettle-tasty-emitter:compileKotlin`, `compileTestKotlin` + `--tests *ClassFileEditorTest *EnumRuntimeBackingTest`, `:kettle-testkit:compileKotlin/compileTestKotlin`, root `ktlintFormat` and `ktlintCheck`: BUILD SUCCESSFUL. Not run: other test suites, javap P1 diff, P2/P3 comparison (left to CI on PR 144).

## Outcome (2026-11-17, user decision)

The user reviewed the pull request for row 10 (anonymous objects to named classes) and closed it without merging: net +24 lines, the
inline logic moves away from its call site, three of the six conversions in `asm/` are one-line subclasses that only exist to build the
wrapper, and the census number is the only gain. Row 10 is dropped as low value. Row 11 (`as?`) stays as reviewed: no site rewritten,
reasons in the table above. The branch `idiom/anonymous-objects-and-casts` is kept. Plan 04 is closed with no code change on main.
