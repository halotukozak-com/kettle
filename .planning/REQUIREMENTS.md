# Requirements: Kettle

**Defined:** 2026-04-08
**Core Value:** Generator NEVER produces code that doesn't compile

## v1 Requirements

### Type Safety

- [x] **TYPE-01**: Generator detects raw generic receivers dynamically (no manual genericTypes set)
- [x] **TYPE-02**: Generator detects unbound type parameters in methods and properties
- [x] **TYPE-03**: Primitive type args in generic positions use boxed types (List[java.lang.Integer] not List[Int])
- [x] **TYPE-04**: Kotlin lambda/inner classes ($-named) never decompiled as constructors

### Overload Resolution

- [x] **OVER-01**: Array methods with per-primitive overloads handled without compilation errors
- [x] **OVER-02**: Comparator param methods either work or are cleanly skipped
- [x] **OVER-03**: Deprecated/new method overload pairs don't cause ambiguity

### Validation

- [x] **VALID-01**: Post-generation compile-test catches any remaining errors
- [x] **VALID-02**: Methods that fail compile-test are removed from output, not left broken
- [x] **VALID-03**: Generator reports count of skipped methods with reasons

### Architecture

- [x] **ARCH-01**: No allowedReceivers whitelist — any receiver type passes if safe
- [x] **ARCH-02**: Minimal problematicReceivers blacklist (only truly broken types)
- [x] **ARCH-03**: All existing 526 tests keep passing

### Coverage

- [x] **COV-01**: kotlin-stdlib generates zero compilation errors
- [x] **COV-02**: arrow-core generates zero compilation errors
- [x] **COV-03**: kotlinx-datetime generates zero compilation errors
- [x] **COV-04**: kotlinx-io generates zero compilation errors
- [x] **COV-05**: Generated method count increases from 779 to 900+

## v2 Requirements

### Extended Coverage

- **EXT-01**: Suspend function bridging (coroutines)
- **EXT-02**: Inline class support (kotlin.Result, kotlin.time.Duration)
- **EXT-03**: Maven Central publishing
- **EXT-04**: Inline decompiler chained call support (+400 methods)
- **EXT-05**: Inline decompiler comparison conditional support (+150 methods)

## Out of Scope

| Feature | Reason |
|---------|--------|
| Suspend functions | Requires Continuation bridge architecture |
| kotlinx-coroutines | Depends on suspend functions |
| kotlinx-serialization | Requires Kotlin compiler plugin |
| Inline classes (Result, Duration) | JVM-erased, mangled methods |
| Maven Central publishing | Separate milestone |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| TYPE-01 | Phase 1 | Complete (01-01) |
| TYPE-02 | Phase 1 | Complete (01-01) |
| TYPE-03 | Phase 1 | Complete |
| TYPE-04 | Phase 1 | Complete (01-01) |
| OVER-01 | Phase 1 | Complete |
| OVER-02 | Phase 1 | Complete |
| OVER-03 | Phase 1 | Complete (01-01) |
| VALID-01 | Phase 2 | Complete |
| VALID-02 | Phase 2 | Complete |
| VALID-03 | Phase 2 | Complete |
| ARCH-01 | Phase 2 | Complete |
| ARCH-02 | Phase 2 | Complete |
| ARCH-03 | Phase 2 | Complete |
| COV-01 | Phase 3 | Complete |
| COV-02 | Phase 3 | Complete |
| COV-03 | Phase 3 | Complete |
| COV-04 | Phase 3 | Complete |
| COV-05 | Phase 3 | Complete |

**Coverage:**
- v1 requirements: 18 total
- Mapped to phases: 18
- Unmapped: 0

---
*Requirements defined: 2026-04-08*
