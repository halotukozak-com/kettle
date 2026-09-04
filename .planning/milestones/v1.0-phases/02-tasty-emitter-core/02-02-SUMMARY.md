---
phase: 02-tasty-emitter-core
plan: 02
subsystem: tasty-container-writer
tags: [tasty, scala3, byte-format, classfile, ground-truth]

requires:
  - kettle-tasty-emitter test harness (Phase 2, plan 02-01: TastyDump, JavaClassStub, ScalaOracle wiring)
provides:
  - TastyVersionTarget (hardcoded 28.3-0 TASTY target, permanently proven to differ from tasty-core's own version)
  - NameTableWriter (interning UTF8/QUALIFIED/SIGNED name-table writer)
  - TastyFileWriter (header + UUID + name table + ASTs-section assembly)
  - CompanionClassWriter (adds TASTY + Scala class-file attributes to a plain .class)
affects:
  - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/
  - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/

tech-stack:
  added: []
  patterns:
    - "NameTableWriter interning: same logical name asked for twice returns the same index, no duplicate entry, mirroring dotc's NameBuffer; ASTs is always index 0"
    - "TastyFileWriter.uuidBytes(): high = pjwHash64(nameTable) xor pjwHash64(ASTs), low = xor of pjwHash64 over any other sections — proven identical to scalac's own algorithm by recomputing a real compiled file's UUID from its own bytes"
    - "CompanionClassWriter: raw constant-pool/attribute-table byte surgery (no ASM dependency) to append two zero-argument UTF8 constants and two class attributes at the end of an existing .class file"

key-files:
  created:
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/NameTableWriter.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyFileWriter.kt
    - kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionClassWriter.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NameTableWriterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyFileWriterTest.kt
    - kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionClassWriterTest.kt
  modified: []

decisions:
  - "TastyVersionTarget hardcodes MAJOR=28/MINOR=3/EXPERIMENTAL=0 as emitter-owned constants, never TastyFormat.MajorVersion()/MinorVersion() — a permanent test asserts the library's own MinorVersion() differs from Kettle's target so the guard cannot go vacuous"
  - "NameTableWriter's three name-tag values (UTF8=1, QUALIFIED=2, SIGNED=63) are emitter-owned constants because TastyFormat.NameTags has no Java-friendly static forwarder"
  - "CompanionClassWriter uses hand-rolled ByteBuffer/ByteArrayOutputStream constant-pool parsing instead of adding an ASM dependency, keeping the class-file patch to two appended UTF8 constants plus two appended class attributes"

metrics:
  duration_minutes: 20
  completed: 2026-08-01
---

# Phase 2 Plan 2: TASTY Container Assembly and Companion-Class Attributes Summary

Built the version-pinned TASTY container writer (`NameTableWriter` + `TastyFileWriter`) and the companion-`.class`
attribute writer (`CompanionClassWriter`) that together make a Kettle-emitted `.tasty` file byte-identical in
header/UUID shape to real scalac output and visible to `scalac` at all — closing the gap where a `.tasty` without
`TASTY`/`Scala` class attributes is silently ignored.

## What Was Built

**Task 1 — `TastyVersionTarget` + `NameTableWriter` (TDD).** Wrote `NameTableWriterTest` first against unresolved
`dev.kettle.emitter.pickle` symbols (RED, confirmed compile failure), then implemented both files. `TastyVersionTarget`
hardcodes the 28.3-0 target with a permanent drift-assertion test against `tasty-core`'s own
`TastyFormat.MinorVersion()` (28.8-0). `NameTableWriter` interns UTF8/QUALIFIED/SIGNED entries with `"ASTs"` always
landing at index 0 (matching real dotc output), recursive left-associative dotted-name nesting, and signed-method-name
entries whose payload references are written in the exact order real scalac produced. All 5 tests pass, including the
byte-exact 85-byte reference table for the `Bar` fixture.

**Task 2 — `TastyFileWriter` (TDD).** Wrote `TastyFileWriterTest` first against unresolved `TastyFileWriter` (RED), then
implemented header + UUID + name-table + `ASTs`-section assembly per the plan's measured byte offsets (magic, 3 version
nats, tooling string, 16 UUID bytes, name-table length + bytes, then each `nat(nameRef) nat(length) bytes` section).
`uuidBytes()` calls `TastyHash.pjwHash64` (never reimplementing the hash) to compute
`high = pjwHash64(nameTable) xor pjwHash64(ASTs)`, `low = xor of any other sections`. The decisive test recompiles
`class Foo` with the real Scala 3 oracle, decodes it with `TastyDump`, and recomputes its own stamped UUID purely from
its own name-table/section bytes — proving Kettle's algorithm is scalac's algorithm, not just self-consistent. Both
matrix legs green (3.3.8: 7s, 3.8.4: 7s), 4/4 tests each.

**Task 3 — `CompanionClassWriter` (TDD).** Wrote `CompanionClassWriterTest` first against unresolved
`dev.kettle.emitter.classfile` (RED), then implemented `addTastyAttributes()`: a `ByteBuffer` walk of the constant pool
(using a fixed-size lookup table for all non-UTF8 tags, correctly double-stepping the entry index past `CONSTANT_Long`/
`CONSTANT_Double`) to find the constant-pool and class-attribute boundaries, then a `ByteArrayOutputStream` rebuild that
appends two new UTF8 constants (`"TASTY"`, `"Scala"`) and two new class attributes (`TASTY` with the 16-byte UUID
payload, `Scala` empty) without touching field/method tables. Verified: patched output still loads and instantiates via
a real `URLClassLoader`; a non-16-byte UUID throws `IllegalArgumentException`; and — the regression test that pins the
whole contract — a real scalac-compiled `Foo.class`'s embedded `TASTY` attribute bytes are found to equal `Foo.tasty`'s
own header UUID byte-for-byte. Both matrix legs green (3.3.8: 8s, 3.8.4: 20s), 4/4 tests each.

## Deviations from Plan

None — plan executed exactly as written, byte-for-byte matching the provided file content, offsets, and algorithm.

### Transient Infrastructure Note (not a deviation, not fixed)

During full-module verification (`./gradlew :kettle-tasty-emitter:test`, no test filter), the aggregate test task twice
failed with `NoSuchFileException` on `build/test-results/test/binary/in-progress-results-generic.bin` *after* every
individual test (including all of plan 02-02's and the concurrently-landing 02-03's `StdlibSymbolsTest`) had already
reported `PASSED`. This is a Gradle test-result-file race from two concurrent `./gradlew` invocations (this plan and the
concurrently-executing 02-03) writing into the same module's shared `build/` directory at once — not caused by any code
in this plan. A subsequent retry (no code changes) produced a clean `BUILD SUCCESSFUL`. Logged here per the
scope-boundary rule rather than "fixed."

## Verification

- `./gradlew :kettle-tasty-emitter:test --tests "*NameTableWriterTest*"` — BUILD SUCCESSFUL, 5/5 passing
- `./gradlew :kettle-tasty-emitter:test --tests "*TastyFileWriterTest*"` on both legs — BUILD SUCCESSFUL, 4/4 passing
  each (3.3.8: 7s, 3.8.4: 7s)
- `./gradlew :kettle-tasty-emitter:test --tests "*CompanionClassWriterTest*"` on both legs — BUILD SUCCESSFUL, 4/4
  passing each (3.3.8: 8s, 3.8.4: 20s)
- `./gradlew :kettle-tasty-emitter:test` (full module, default 3.8.4 leg) — BUILD SUCCESSFUL, all tests incl.
  concurrently-added `StdlibSymbolsTest` passing
- `./gradlew :kettle-tasty-emitter:test -PscalaTestVersion=3.3.8` (full module, LTS leg) — BUILD SUCCESSFUL
- `./gradlew build --continue` — BUILD SUCCESSFUL across all modules
- `grep -rc 'TastyFormat.MinorVersion' kettle-tasty-emitter/src/main/` — 0 in every file

## Self-Check: PASSED

- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyVersionTarget.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/NameTableWriter.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/TastyFileWriter.kt
- FOUND: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/CompanionClassWriter.kt
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/NameTableWriterTest.kt
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/TastyFileWriterTest.kt
- FOUND: kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionClassWriterTest.kt
- FOUND commit a12e360 (Task 1)
- FOUND commit af4bd03 (Task 2)
- FOUND commit 3fa4c03 (Task 3)
