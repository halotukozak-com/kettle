---
phase: 188-refac3-split-01-smaller-functions-and-files
plan: 01
subsystem: emitter
tags: [refactor, file-size, tasty]
---

# 188-01 Summary: Scala3TreePickler split

Split Scala3TreePickler.kt (1767 lines) into Scala3TreePickler (636: class/object/enum/alias), Scala3TypePickler (type refs, type params), Scala3MemberPickler (defDef, valDef, setters, targetName) and PickledFragments (Patch/Picked/PatchScopes plumbing). defDef, pickleClass, primaryConstructor and classLevelTypeParam are now <= 40 lines via helpers (pickleParamClauses, pickleClassMembers, classFlags, ctorParamClause, plain/selfBound class-level type param). PR #176, commit 727fdffb1.

- Seam: lower layer types (no deps), members -> types, tree pickler -> both. Shared patch scope counter became PatchScopes. Evaluation (name intern) order kept.
- Proof: TASTY hash snapshot 158 units, before == after (188-01-tasty-before.tsv / -after.tsv, 188-tools/tasty-hash.py, tested). Emitter module 933 tests, 0 failures, same before/after. compile + ktlintCheck green locally.
- Only function > 40 lines left in pickle/ is the frozen ClassPickler.pickle (ACCEPTED_FUN).

## Deviations
- The test-only testkit hook PR was not made: merging was not allowed in this run and the hook sits in the pickler's own `pickle` entry, so a temporary uncommitted patch (apply/revert in tasty-hash.py) was used for both snapshots; BEFORE taken on clean origin/main, AFTER on the branch.
- javap parity / test-counts compare not run (class split cannot give differences=0); replaced by TASTY hash + equal test totals. CI covers the rest.
- ktlint: the new files are parseable so ktlintFormat reformatted when-entries/long lines in moved code (formatting only); Scala3TreePickler.kt stays on the unparseable list (named companion block).
