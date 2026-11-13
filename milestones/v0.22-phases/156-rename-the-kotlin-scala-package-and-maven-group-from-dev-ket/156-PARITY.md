# Phase 156 parity evidence

PR: https://github.com/halotukozak-com/kettle/pull/33 (branch `rename/halotukozak`, head e2be34dda). CI run 43437939123, conclusion success, 22m54s.

## 1. CI (all SUCCESS, none skipped)

Every check on the PR concluded SUCCESS: build, lint, resolve matrix, test-plugin / test-rest / test-gradle-plugin / showcase on Scala 3.3.9, 3.9.0 and 3.10.1 (3.10.1 is the next leg), test-kt19..kt24, collect-reports x3.
`test-gradle-plugin` SUCCESS on 3.3.9, 3.9.0, 3.10.1; `showcase` SUCCESS on 3.3.9, 3.9.0, 3.10.1.
Master CI after merge (success criterion 4) is pending the user merge.

## 2. Per-module test counts (baseline vs after)

Method: `156-tools/test-counts.py` over artifact `test-reports-scala-3.9.0`. `diff` of baseline-counts.tsv vs after-counts.tsv (data rows): IDENTICAL, 18 rows, 0 failures.

| module | task | tests | failures | skipped |
|---|---|---:|---:|---:|
| kettle-compiler-plugin | test / testKt19..24 | 986/882/900/907/946/985/986 | 0 | 0 |
| kettle-consumer | test | 45 | 0 | 0 |
| kettle-consumer-support | test | 40 | 0 | 0 |
| kettle-coroutines-runtime | test | 15 | 0 | 0 |
| kettle-gradle-plugin | test | 88 | 0 | 25 |
| kettle-mapper | test | 547 | 0 | 0 |
| kettle-metadata-frontend | test | 165 | 0 | 0 |
| kettle-model | test | 256 | 0 | 0 |
| kettle-runtime | test | 35 | 0 | 0 |
| kettle-tasty-emitter | test | 852 | 0 | 3 |
| kettle-testkit | test | 474 | 0 | 1 |
| kettle-util | test | 20 | 0 | 0 |

## 3. Grep gate

`git grep -nE 'dev\.kettle|dev\\.kettle|dev/kettle|dev_kettle' -- . ':!.planning'` in the worktree at e2be34dda: 0 hits. No exceptions.

## 4. javap parity (master d5669c84 vs branch, main classes of util, model, mapper, metadata-frontend, tasty-emitter)

Tool: `148-tools/javap-parity.py --normalize-rename` (new option: after side `halotukozak/kettle`, `halotukozak.kettle`, `com_halotukozak_kettle` mapped back; 7-char value-class mangling hashes blanked on both sides because Kotlin derives them from the class FQN; test_javap_parity.py 15 tests pass). 428 classes compared.

Remaining differences in main classes, all inherent to a rename (none is behavioural):
- `KettlePluginCoordinates`: PLUGIN_ID / GROUP_ID / GRADLE_PLUGIN_ID constants (intended new values; the printed `com.dev.kettle...` is an artifact of the normaliser).
- `hashCode()` of data objects `KTypeRef$EmptyPackage`, `$TypeParam`, `$Wildcard`: constant is the hash of the class name string, changes with the FQN.
- 1 class file name (`FunctionMappingKt$toScala3<hash>$lambda$0$$inlined$sortedBy$1`) differs only in its mangling hash on the before side, since the hash is in the file name not the text.
Test-class-set differences in the tool output are stale test classes in the branch tree vs master (master was compiled with `compileKotlin` only), not a rename effect; test code is covered by section 2.
Raw (non-normalised) javap parity is not claimed: the rename changes every FQN by construction.
