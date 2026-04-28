# Requirements: Kettle v2.4

**Defined:** 2026-04-27
**Core Value:** Generator NEVER produces code that doesn't compile — and now: replace ~50 boilerplate sites with idiomatic Scala 3 patterns. Pure refactor, no behavior change.

## v2.4 Requirements

### TypeMapper classNameMap Generalization (CLEAN-CNM)

> Hardcoded `kotlin/collections/X → java.util.X` enumeration replaced with package-translation rule. Auto-handles future Kotlin stdlib collection additions.

- [x] **CLEAN-CNM-01**: Add `private def deriveCollectionMapping(klass: String): Option[String]` to TypeMapper that returns `Some(...)` for `kotlin/collections/X` (strip prefix, strip `Mutable` prefix, prepend `java.util.`; `Iterable` exception → `java.lang.Iterable`) and for `kotlin/{Throwable,Exception,Error}` (→ `java.lang.X`)
- [x] **CLEAN-CNM-02**: `TypeMapper.toScalaType` consults `classNameMap` first, then `deriveCollectionMapping` as fallback
- [x] **CLEAN-CNM-03**: Remove ~16 redundant entries from `classNameMap` (kotlin/collections/* + Throwable/Exception) — only language-primitive entries (~25) remain hardcoded
- [x] **CLEAN-CNM-04**: New `TypeMapperCollectionRuleTest` exercises rule directly: positive cases (List, MutableSet, Iterable, Throwable), negative cases (kotlin/Int — must hit hardcoded path)
- [x] **CLEAN-CNM-05**: All existing TypeMapperTest cases pass byte-identical to v2.3 baseline (rule is semantically equivalent for all migrated entries)
- [x] **CLEAN-CNM-06**: `sbt example/clean example/compile` exits 0; generated method count unchanged vs v2.3 baseline (rule is semantically equivalent — must produce same output)

### Boxing Ceremony Removal (CLEAN-BOX)

> Remove `Integer.valueOf` / `asInstanceOf[java.lang.Long].longValue()` boilerplate. Scala 3 auto-boxes/unboxes for Java interop when expected type propagates.

- [x] **CLEAN-BOX-01**: Remove `Integer.valueOf(mv.k)` / `Integer.valueOf(mv.xi)` calls in `MetadataReader.scala:120,126` — bare `mv.k` / `mv.xi` auto-boxes at `KotlinClassHeader` constructor expected-type position (4 sites)
- [x] **CLEAN-BOX-02**: Same in `DataClassGenerator.scala:168,174` (4 sites)
- [x] **CLEAN-BOX-03**: SealedClassGenerator already done in pre-v2.4 cleanup (commit `e23ffd0`) — verify no remaining `Integer.valueOf` calls
- [x] **CLEAN-BOX-04**: Replace ~18 `.invoke(...).asInstanceOf[java.lang.Long].longValue()` patterns in `runtime/.../ulr/ULongRangeSyntax.scala` with `.invoke(...).asInstanceOf[Long]` (Scala auto-unboxes on cast). Same for `java.lang.Integer.intValue()` and `java.lang.Boolean.booleanValue()` patterns.
- [x] **CLEAN-BOX-05**: All existing tests pass byte-identical (no behavior change)

### Resource Management (CLEAN-RES)

> Replace `try/finally x.close()` with `scala.util.Using.resource`. Java try-with-resources semantics — handles suppressed close() exceptions.

- [x] **CLEAN-RES-01**: `MetadataReader.scala:53,56` — wrap `is`/`jar` in `Using.resource`
- [x] **CLEAN-RES-02**: `InlineDecompiler.scala:92,94` — same
- [x] **CLEAN-RES-03**: `BytecodeVerifier.scala:59,61` — same
- [x] **CLEAN-RES-04**: `DataClassGenerator.scala:42,45` — same
- [x] **CLEAN-RES-05**: `GeneratorMain.scala:267` — wrap PrintWriter
- [x] **CLEAN-RES-06**: `SealedClassGenerator.scala:44,63,87` — same
- [x] **CLEAN-RES-07**: `import scala.util.Using` added where needed (or `scala.util.Using.resource` qualified call site)
- [x] **CLEAN-RES-08**: All existing tests pass byte-identical; no test that depends on resource-leak behavior

### Success Gate (GATE)

- [x] **GATE-01**: All v2.3 baseline tests pass (986); v2.4 may add ~10 unit tests for new rule (TypeMapperCollectionRuleTest)
- [x] **GATE-02**: MilestoneGateTest avoidable threshold ≤ 41 honored
- [x] **GATE-03**: Generated method count unchanged or higher vs v2.3 baseline (rule must be semantically equivalent)
- [x] **GATE-04**: 3 deterministic parallel `sbt plugin/test` runs (no regression of v2.2 STATE refactor)
- [x] **GATE-05**: Zero compile errors across all 4 jars on clean build

## v3 Requirements (Deferred)

### Stretch
- **STRETCH-01**: Suspend function support (Continuation bridge)
- **STRETCH-02**: kotlinx-serialization plugin support
- **STRETCH-03**: Sealed Mirror types with generic type params (P, Q)
- **STRETCH-04**: Maven Central publishing
- **STRETCH-05**: zip/zipWithNext Function2 bridge

## Out of Scope

| Feature | Reason |
|---------|--------|
| New generator features | v2.4 is pure refactor — capability increase blocked |
| Skip reduction beyond v2.3 floor (avoidable 36) | v2.5 candidate; structural floor mostly v3 scope |
| Adding more Kotlin stdlib classes to classNameMap | Rule should auto-handle them; if rule misclassifies, add to override map |
| Operator symbols for relay types | Structural collision documented in v2.2 |
| Ktor suspend routing | v3 (depends on STRETCH-01) |

## Traceability

| Requirement | Phase | Status |
|-------------|-------|--------|
| CLEAN-CNM-01 | Phase 25 | Complete |
| CLEAN-CNM-02 | Phase 25 | Complete |
| CLEAN-CNM-03 | Phase 25 | Complete |
| CLEAN-CNM-04 | Phase 25 | Complete |
| CLEAN-CNM-05 | Phase 25 | Complete |
| CLEAN-CNM-06 | Phase 25 | Complete |
| CLEAN-BOX-01 | Phase 26 | Complete |
| CLEAN-BOX-02 | Phase 26 | Complete |
| CLEAN-BOX-03 | Phase 26 | Complete |
| CLEAN-BOX-04 | Phase 26 | Complete |
| CLEAN-BOX-05 | Phase 26 | Complete |
| CLEAN-RES-01 | Phase 27 | Complete |
| CLEAN-RES-02 | Phase 27 | Complete |
| CLEAN-RES-03 | Phase 27 | Complete |
| CLEAN-RES-04 | Phase 27 | Complete |
| CLEAN-RES-05 | Phase 27 | Complete |
| CLEAN-RES-06 | Phase 27 | Complete |
| CLEAN-RES-07 | Phase 27 | Complete |
| CLEAN-RES-08 | Phase 27 | Complete |
| GATE-01 | Phase 28 | Complete |
| GATE-02 | Phase 28 | Complete |
| GATE-03 | Phase 28 | Complete |
| GATE-04 | Phase 28 | Complete |
| GATE-05 | Phase 28 | Complete |

**Coverage:**
- v2.4 requirements: 24 total
- Mapped to phases: 24/24 (100%)

---
*Requirements defined: 2026-04-27*
