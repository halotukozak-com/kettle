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

- [ ] **GEN-01**: Extension methods on inline class receivers generate correct `-impl` static call bodies
- [ ] **GEN-02**: Hash-mangled operator methods skipped with `SkipReason.InlineClassMangledMethod`
- [ ] **GEN-03**: Runtime integration tests validate actual method dispatch (not just compilation)

### Coverage

- [ ] **COV-01**: `kotlin.time.Duration` extensions generate and pass runtime tests
- [ ] **COV-02**: Unsigned types (UInt, ULong, UByte, UShort) extensions generate correctly
- [ ] **COV-03**: Zero compilation errors maintained across all 4 existing jars after changes

## v2 Requirements

### Extended Inline Classes

- **EXT-01**: `kotlin.Result<T>` generic inline class support (underlying: `Any?`)
- **EXT-02**: Inline decompiler chained call support (+400 methods)
- **EXT-03**: Inline decompiler comparison conditional support (+150 methods)
- **EXT-04**: Suspend function bridging (coroutines)
- **EXT-05**: Maven Central publishing

### Code Quality (Review Notes) — Phase 5.1

- [x] **RN-01**: Reformat entire codebase with scalafmt
- [x] **RN-02**: Use optional braces syntax (map:, flatMap:, filter:, etc.) throughout
- [ ] **RN-03**: Eliminate hardcoded type/class names — derive from registry or config
- [ ] **RN-04**: Move embedded Kotlin code strings to resource files loaded at runtime
- [ ] **RN-05**: Enable explicit nulls — use `| Null` instead of `Option` where applicable
- [ ] **RN-06**: Simplify and refactor Arrow conversions
- [ ] **RN-07**: Resolve all IntelliJ IDEA hints and warnings
- [ ] **RN-08**: Use named tuples where case classes are unnecessary
- [ ] **RN-09**: Empty `missingJvmClassMethods` — verify or skip all methods with reason
- [ ] **RN-10**: Support function arity > 5 in `generateTopLevelDelegation`
- [ ] **RN-11**: Move `generateSequenceForComprehension` to runtime module or external template
- [x] **RN-12**: Use `mutable.Set.empty[String]` and similar idiomatic constructors (verify no remaining instances)
- [x] **RN-13**: Use pattern match instead of long if-else chains (verify no remaining instances)

### Future Milestones (from Review Notes)

- **RN-HARD-01**: [v3.0] Skip reason should be empty — incrementally eliminate all skip reasons one by one
- **RN-HARD-02**: [v3.0] Generate TASTy instead of Scala source code — full code generator rewrite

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
| GEN-01 | Phase 6 | Pending |
| GEN-02 | Phase 6 | Pending |
| GEN-03 | Phase 6 | Pending |
| COV-01 | Phase 7 | Pending |
| COV-02 | Phase 7 | Pending |
| COV-03 | Phase 7 | Pending |

| RN-01 | Phase 5.1 | Complete |
| RN-02 | Phase 5.1 | Complete |
| RN-03 | Phase 5.1 | Pending |
| RN-04 | Phase 5.1 | Pending |
| RN-05 | Phase 5.1 | Pending |
| RN-06 | Phase 5.1 | Pending |
| RN-07 | Phase 5.1 | Pending |
| RN-08 | Phase 5.1 | Pending |
| RN-09 | Phase 5.1 | Pending |
| RN-10 | Phase 5.1 | Pending |
| RN-11 | Phase 5.1 | Pending |
| RN-12 | Phase 5.1 | Complete |
| RN-13 | Phase 5.1 | Complete |
| RN-HARD-01 | v3.0 | Deferred |
| RN-HARD-02 | v3.0 | Deferred |

**Coverage:**
- v1.1 requirements: 25 total (12 original + 13 review notes)
- Mapped to phases: 25
- Unmapped: 0
- Deferred to future milestones: 2

---
*Requirements defined: 2026-04-10*
