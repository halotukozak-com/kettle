# Phase 142 Plan 03: kettle-tasty-emitter helper deduplication Summary

Seven byte-identical helper groups and four twin code fragments in kettle-tasty-emitter/src/main are now defined once as `internal` (no public API change).

## Commits

- 4962d8ad refactor(142-03): dedupe emitter byte/pickle/backing helpers (14 src/main files)
- SUMMARY commit: see `git log -1 -- .planning/phases/142-dedup-11-repo-wide-helper-deduplication/142-03-SUMMARY.md` (docs(142-03): summary)

## Verdicts (all CONSOLIDATE)

| Group | Kept in | Removed from |
|-------|---------|--------------|
| ByteArrayOutputStream.writeShort / writeInt | KettleClassFileWriter.kt (top-level internal) | CompanionClassWriter.kt |
| MethodVisitor.throwIndexOutOfBounds | CaseClassRuntimeBacking.kt (top-level internal) | EnumRuntimeBacking.kt (plus its import and the now-unused CONSTRUCTOR_NAME import) |
| kotlinGetterName / startsWithIsPrefix | RuntimeBackingSpecBuilders.kt (internal) | PlainAccessorRuntimeBacking.kt |
| lengthFramed / buffer | ClassPickler.kt (top-level internal) | Scala3TreePickler.kt (only those two functions removed) |
| (a) ready/skipped resolve block | `Sequence<T>.resolveBacked` in ValueClassErasureBridgeRuntimeBacking.kt | inlined copies in Erasure and Member bridge backings |
| (b) skipped/verify filter | `Iterable<T>.filterVerified` in DirectBoxBridgeRuntimeBacking.kt | inlined copies in DirectBox and OperatorAlias backings |
| (c) receiverText when (x3, three in the file, not two) | private `receiverToken` in RuntimeBackingSpecCodec.kt | three inlined whens |
| (d) NameTableWriter ByteArray block | `concat(parts)` top-level internal in NameTableWriter.kt | NameTableWriter.toByteArray body; Scala3TreePickler.concat |

All bodies were identical modulo names before removal. Notes: Scala3TreePickler.concat had an early `isEmpty -> ByteArray(0)` return; the shared version returns an empty array identically for empty input, so behavior is unchanged. The stale `// ---- buffer plumbing` section header in Scala3TreePickler was removed with its content.

## KEEP decisions

None (no R-DIVERGE). Not touched: the three decode-side `when (parts[n])` token-to-DefaultReceiverSource blocks in RuntimeBackingSpecCodec and `pushInt` duplicated in Enum/CaseClass (outside this plan's seed list).

## Verification

- Static: near-duplicate scan + 142-group-check.py for the seven names: "unexplained groups: 0".
- Gradle was NOT run (per instruction), so compilation is unverified locally. CI run id and BEFORE/AFTER test totals for kettle-tasty-emitter: not yet available (no push performed); to be compared from CI by the orchestrator.
- IDE duplicate-fragment lint (mcp__idea) unavailable (server ECONNREFUSED): UNMEASURED.

## Deviations

- Worked directly in the main tree with explicit pathspec commits (per orchestrator instruction) instead of the plan's detached worktree and temporary index.
- Task 4 CI evidence deferred as above.

## Foreign dirty files seen

ROADMAP.md, 147-04..06 PLAN.md, many kettle-tasty-emitter/src/test files and new test support files (142-05 executor), untracked 147-07-PLAN.md. None touched.
