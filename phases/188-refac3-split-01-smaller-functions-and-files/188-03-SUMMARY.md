---
phase: 188-refac3-split-01-smaller-functions-and-files
plan: 03
subsystem: mapper
tags: [refactor, file-size]
---

# 188-03 Summary: split FunctionMapping and ClassDefMapping

FunctionMapping.kt (853) split into four files and ClassDefMapping.kt (504) into two, facade names kept via JvmName + JvmMultifileClass; shared helpers private -> internal; ktlint unparseable list refreshed and newly parseable files formatted. PR #174, commit 0e5079868.

- Not split: IrModuleExtractor, MetadataClassExtractor, MetadataTypeMapperImpl (single classes); 13 long functions in ModuleMapping, CompanionSynthesis, MetadataModuleExtractor, IrModuleExtractor, ClassDefMapping, FunctionMapping.mapErased accepted with reasons in 188-03-PARITY.txt (no extraction done; follow-up if wanted).
- Proof: javap parity over kettle-mapper: differences=19, all expected facade/visibility effects (ACCEPTED). test-counts not run; targeted mapper tests, compile, ktlintCheck green locally.
- Deviation: plan's differences=0 impossible with a facade split; plan's function extraction not performed.
