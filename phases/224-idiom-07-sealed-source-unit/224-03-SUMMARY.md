# 224-03 summary

The four largest emitter test files now build `Scala3ClassUnit`, `Scala3ObjectUnit` or `Scala3ClassAndObjectUnit` directly: 110 constructions (RuntimeBackingSpecTest 47, Scala3TreePicklerTest 41, AbstractFlagGroundTruthTest 13, Scala3TypeRefPicklingPinTest 9). The split is class 50, object 41, both 19. Explicit `null` parts are gone; tests and assertions are untouched.

PR: https://github.com/halotukozak-com/kettle/pull/191 (stacked on the variants PR, not merged). Verified by the orchestrator: no `Scala3SourceUnit(` factory call left in the four files; CI green on the stacked base (matrix jobs skipped until the base merges).

Targeted tests: 93, 76, 13 and 9 pass for the four classes.

IDIOM-07 is not complete: plans 04 and 05 remain.
