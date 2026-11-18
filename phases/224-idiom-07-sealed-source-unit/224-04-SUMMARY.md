# 224-04 summary

The remaining test constructions of the source unit factory now build the variants directly: 106 sites in 36 files (class 49, object 36, class and object 21). Explicit null parts are dropped; assertions, names and order are untouched.

PR: https://github.com/halotukozak-com/kettle/pull/196 (head 3c9dea192, not merged). Verified by the orchestrator: only test files changed (36 files, +155/-117), no phase or requirement IDs in the diff, CI green (5 pass, 6 skipped by design, none pending).

Factory-focused tests in Scala3TreeTest (neither-part rejection, factory returns the matching variant) deliberately still call the factory; plan 05 removes them with it. The plan estimated 108 sites; the measured total was 107 including the rejection test.

IDIOM-07 is not complete: plan 05 remains.
