# Plan 192-03: partial progress

Merged outside the plan's own PR: the `SourceFile.fromPath` deprecation suppress in the compiler-plugin test support
was removed by compiling real source files through `SourceFile.new` (new `CompileFilesFragmentsTest`), which lowered
the suppress budget from 21 to 20.

Still open in this plan: the 8 test `UNCHECKED_CAST` cases and the single-case suppress tail.
The plan stays unticked and gets its SUMMARY only when those are done.

Decision (dashboard `pr108-partial-192-03`, answered 2026-11-15): record partial progress, keep the plan open.
