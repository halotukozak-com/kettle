# Requirements: Kettle

**Defined:** 2026-04-13
**Core Value:** Generator NEVER produces code that doesn't compile — and now: every skipped method either generates correctly OR is in a small documented inherent-skip set.

## v2.1 Requirements

### Foundation (gating)

- [x] **FOUND-01**: New `SkipReason.ScalaBuiltinShadow(receiverClass, methodName)` enum case exists, keyed on `(receiverScalaType, methodName)` pairs (not name-only)
- [x] **FOUND-02**: ScalaBuiltinShadow detection wired in CodeGenerator filter chain before any new-method generation
- [x] **FOUND-03**: Skip report distinguishes "avoidable" vs "inherent" categories in stderr output

### Annotation-Based Generation

- [x] **ANNO-01**: Methods marked `@Deprecated` in Kotlin generate as Scala extension methods with `@deprecated(message, since)` annotation (not skipped)
- [x] **ANNO-02**: `KotlinExtensionFunction.deprecationMessage: Option[String]` populated by MetadataReader from ASM `AnnotationVisitor.visit("message")`
- [x] **ANNO-03**: DeprecatedOverload SkipReason removed from CodeGenerator filter chain — count drops from ~41 to 0

### Nullable Receivers

- [x] **NULL-01**: No-arg extension methods on nullable receivers generate as `extension (self: ReceiverType | Null)` blocks
- [x] **NULL-02**: New `TypeMapper.toScalaNullable` helper renders `T | Null` receiver types
- [x] **NULL-03**: NullableReceiver SkipReason count drops from ~42 to 0 for no-arg methods

### Operator + ComponentN

- [x] **OPER-01**: `componentN` destructuring methods generate (e.g., `Pair.component1`, `Triple.component2`) — narrow `hasOperatorName` predicate to no longer block them
- [x] **OPER-02**: OperatorName SkipReason count drops from ~77 (component-related) toward 0; remaining cases are inherent (e.g., `get-impl`/`set-impl` already covered by InlineClassMangledMethod)

### Type System Boxing

- [x] **BOX-01**: `ClosedFloatingPointRange` and `OpenEndRange` added to `javaGenericContainers`; BoxingMismatch skip count drops from ~4 to 0
- [x] **BOX-02**: `java/util/Comparator` added to `javaGenericContainers`; ComparatorParam skip count drops from ~40 to 0
- [x] **BOX-03**: All 658 existing tests still pass; no signature regressions on previously-stable methods

### Facade Closure

- [x] **FAC-01**: `find` / `findLast` methods get JVM name mapping → MissingFacadeMethod count drops by ~18
- [x] **FAC-02**: `maxWith` / `minWith` reclassified to use `*OrNull` variants → ~4 additional methods generated
- [x] **FAC-03**: Confirmed-absent facade entries (deprecated-and-removed; ~20 methods) reclassified as inherent (new SkipReason.MissingFacadeInherent or moved to existing inherent category)
- [x] **FAC-04**: MissingFacadeMethod avoidable count drops from ~46 to <5

### Detection Wiring

- [x] **DET-01**: `OverloadConflict` SkipReason emitted from `dedup` step in CodeGenerator (currently declared but never produced)
- [x] **DET-02**: `PrimitiveArrayAmbiguity` SkipReason emitted from BytecodeVerifier ambiguity check (currently declared but never produced)
- [x] **DET-03**: Skip report shows true non-zero counts for both before any elimination work targets them

### Hash-Mangled Operator Methods

- [ ] **MANG-01**: `GeneratorMain.implMethodsByClass` predicate widened to include hash-mangled non-`-impl` names (e.g. `plus-LRDsOJo`) when `containingClass == receiverType.className`
- [ ] **MANG-02**: WrapperGenerator emits proxy methods for mangled operators alongside `-impl` proxies, using `getDeclaredMethods.find(_.getName == jvmName)` reflection pattern
- [ ] **MANG-03**: Reflection lookup uses literal JVM method name (not Scala-encoded `$minus` form) and arity `1 + fn.parameters.size`
- [ ] **MANG-04**: Runtime integration test asserts actual return values for at least 3 mangled operators per inline class family (UInt, ULong, UShort, UByte, Duration)
- [ ] **MANG-05**: InlineClassMangledMethod SkipReason count drops from ~238 to 0 (or to remaining inherent cases with documented reason)

### Success Gate

- [x] **GATE-01**: Total avoidable skips across all 4 jars = 0 (or documented as inherent)
- [x] **GATE-02**: All 658+ existing tests pass; zero compilation errors across kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io
- [x] **GATE-03**: Generated method count ≥ 1850 (current ~1400 + ~450 from eliminated skips)

## v3 Requirements

### Stretch / Future

- **STRETCH-01**: `MissingFacadeMethod` Function2 bridge for `zip` / `zipWithNext` (~2 skips)
- **STRETCH-02**: TASTy generation instead of Scala source code (PROJECT.md candidate)
- **STRETCH-03**: Suspend function support (Continuation bridge architecture)
- **STRETCH-04**: kotlinx-coroutines Flow interop
- **STRETCH-05**: Maven Central publishing

## Out of Scope

| Feature | Reason |
|---------|--------|
| Stub bodies (`???`) for skip suppression | Anti-feature — violates core invariant; fake count reduction |
| `kotlin-reflect` jar on classpath | Bloat; existing `java.lang.reflect` covers all needs |
| Rename-on-collision for ObjectMethod (toString/hashCode/equals) | User decision: stays inherent skip; renaming pollutes API |
| Compile-test failure retry with workarounds | User decision: accept genuine compile failures as inherent |
| Inherent skip elimination (RawGeneric, NothingType, ObjectMethod, LambdaInnerClass, UnboundTypeParam, InternalOrUnsupported, CompileTestFailure, WrapperCompileFailed) | These have hard JVM/language constraints; documented as accepted |
| kotlinx-serialization | Requires Kotlin compiler plugin |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| FOUND-01 | Phase 11 | Complete |
| FOUND-02 | Phase 11 | Complete |
| FOUND-03 | Phase 11 | Complete |
| ANNO-01 | Phase 11 | Complete |
| ANNO-02 | Phase 11 | Complete |
| ANNO-03 | Phase 11 | Complete |
| NULL-01 | Phase 11 | Complete |
| NULL-02 | Phase 11 | Complete |
| NULL-03 | Phase 11 | Complete |
| OPER-01 | Phase 11 | Complete |
| OPER-02 | Phase 11 | Complete |
| BOX-01 | Phase 12 | Complete |
| BOX-02 | Phase 12 | Complete |
| BOX-03 | Phase 12 | Complete |
| FAC-01 | Phase 13 | Complete |
| FAC-02 | Phase 13 | Complete |
| FAC-03 | Phase 13 | Complete |
| FAC-04 | Phase 13 | Complete |
| DET-01 | Phase 13 | Complete |
| DET-02 | Phase 13 | Complete |
| DET-03 | Phase 13 | Complete |
| MANG-01 | Phase 14 | Pending |
| MANG-02 | Phase 14 | Pending |
| MANG-03 | Phase 14 | Pending |
| MANG-04 | Phase 14 | Pending |
| MANG-05 | Phase 14 | Pending |
| GATE-01 | Phase 15 | Complete |
| GATE-02 | Phase 15 | Complete |
| GATE-03 | Phase 15 | Complete |

**Coverage:**
- v2.1 requirements: 29 total (note: REQUIREMENTS.md header said 27; actual count is 29 — FOUND×3 + ANNO×3 + NULL×3 + OPER×2 + BOX×3 + FAC×4 + DET×3 + MANG×5 + GATE×3)
- Mapped to phases: 29
- Unmapped: 0

---
*Requirements defined: 2026-04-13*
*Traceability updated: 2026-04-13 (roadmap v2.1)*
