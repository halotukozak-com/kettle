# Requirements: Kettle

**Defined:** 2026-04-10
**Core Value:** Generator NEVER produces code that doesn't compile

## v1.1 Requirements

### Detection

- [x] **DET-01**: MetadataReader scans `k=1` (Class) entries and detects inline classes via `Attributes.isValue`
- [x] **DET-02**: Inline class registry maps Kotlin class name → underlying JVM type + property name

### Representation

- [x] **REP-01**: Generator produces Scala 3 opaque type wrappers for detected inline classes
- [x] **REP-02**: Opaque type wrappers include factory methods and underlying value access

### Verification

- [x] **VER-01**: BytecodeVerifier accepts underlying JVM type when matching inline class receivers
- [x] **VER-02**: TypeMapper resolves inline class types using the registry

### Generation

- [x] **GEN-01**: Extension methods on inline class receivers generate correct `-impl` static call bodies
- [x] **GEN-02**: Hash-mangled operator methods skipped with `SkipReason.InlineClassMangledMethod`
- [x] **GEN-03**: Runtime integration tests validate actual method dispatch (not just compilation)

### Coverage

- [x] **COV-01**: `kotlin.time.Duration` extensions generate and pass runtime tests
- [x] **COV-02**: Unsigned types (UInt, ULong, UByte, UShort) extensions generate correctly
- [x] **COV-03**: Zero compilation errors maintained across all 4 existing jars after changes

## v2 Requirements

### Extended Inline Classes

- **EXT-01**: `kotlin.Result<T>` generic inline class support (underlying: `Any?`)
- **EXT-02**: Inline decompiler chained call support (+400 methods)
- **EXT-03**: Inline decompiler comparison conditional support (+150 methods)
- **EXT-04**: Suspend function bridging (coroutines)
- **EXT-05**: Maven Central publishing

## Out of Scope

| Feature | Reason |
|---------|--------|
| `kotlin.Result<T>` support | Generic inline class wrapping `Any?` — needs type parameter threading, defer to v1.2 |
| Hash-mangled operator methods | `plus-LRDsOJo` style names require complex dispatch; skip cleanly for now |
| Suspend functions | Requires Continuation bridge architecture |
| kotlinx-coroutines | Depends on suspend functions |
| kotlinx-serialization | Requires Kotlin compiler plugin |
| AnyVal wrapper approach | Research confirms opaque types are correct — AnyVal causes JVM class identity conflicts |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| DET-01 | Phase 4 | Complete |
| DET-02 | Phase 4 | Complete |
| VER-01 | Phase 4 | Complete |
| VER-02 | Phase 4 | Complete |
| REP-01 | Phase 5 | Complete |
| REP-02 | Phase 5 | Complete |
| GEN-01 | Phase 6 | Complete |
| GEN-02 | Phase 6 | Complete |
| GEN-03 | Phase 6 | Complete |
| COV-01 | Phase 7 | Complete |
| COV-02 | Phase 7 | Complete |
| COV-03 | Phase 7 | Complete |

**Coverage:**
- v1.1 requirements: 12 total
- Mapped to phases: 12
- Unmapped: 0

---
*Requirements defined: 2026-04-10*
