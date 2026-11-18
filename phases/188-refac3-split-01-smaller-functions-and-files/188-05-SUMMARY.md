---
phase: 188-refac3-split-01-smaller-functions-and-files
plan: 05
subsystem: model
tags: [refactor, file-size]
---

# 188-05 Summary: split the model files

Scala3Tree.kt (1105) split into three files (346/439/330) and KotlinDecls.kt (772) into three (268/248/264); added KTypeRef.NOTHING. PR #175 (commits 10cb770c2, 94f421cf7).

- Proof: javap parity of kettle-model: differences=3, all expected (NOTHING; isRootedInEmptyPackage private->internal and its call site). test-counts compare not run; :kettle-model:test, checkModelPurity and ktlintCheck pass locally; dependents left to CI.
- Deviations: plan's differences=0 cannot hold (visibility change forced by the cross-file move, plus the planned NOTHING). Scala3Tree.kt:invoke (49 lines) accepted.
- ktlint: KotlinDecls.kt split revealed the new file KotlinDeclClasses.kt is parseable; PropertyExtraction was one-lined to satisfy ktlint class-signature. Scala3TreeDefs.kt added to the unparseable list.
