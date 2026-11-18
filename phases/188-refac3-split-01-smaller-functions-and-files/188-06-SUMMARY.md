---
phase: 188-refac3-split-01-smaller-functions-and-files
plan: 06
subsystem: emitter
tags: [refactor, file-size]
---

# 188-06 Summary: split the runtime backing spec builders and codec

Split RuntimeBackingSpecBuilders.kt (1464) into four files (498/185/425/464) and RuntimeBackingSpecCodec.kt (656) into render (315) and parse (403) files, with the old facade names kept via JvmName + JvmMultifileClass. Declarations moved verbatim; shared helpers went private to internal; ktlint unparseable list refreshed. PR #169, commit c170e06c2.

- ModuleFacadeRuntimeBacking.kt and RuntimeBackingSpec.kt accepted (single object / sealed interface with nested variants); long functions accepted with reasons in 188-06-PARITY.txt. PR #163 also touches ModuleFacadeRuntimeBacking.kt.
- Proof: javap parity over the emitter module compared 921 classes; differences=20, all the two facade classes plus added `__Part` classes (accepted, per plan). test-counts compare not run (no full suites locally; CI covers); targeted specs green, compile/ktlint green.
- Deviation: the plan's `differences=0` check cannot hold with a facade split; recorded as ACCEPTED.
