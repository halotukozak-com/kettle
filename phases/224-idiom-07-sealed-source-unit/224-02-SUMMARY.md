# 224-02 summary

`RuntimeBackingSpecBuilders.allFor` and `Scala3TastyEmitter` read `Scala3SourceUnit` through its variants. PR: https://github.com/halotukozak-com/kettle/pull/192 (stacked on the variants PR, not merged). Verified by the orchestrator: three files changed, no `objectDef!!` or `requireNotNull(...objectDef)` left in the emitter sources; CI green so far, the rest pending.

- Unwraps of a unit's `objectDef`: 3 before, 0 after. The pickler already used `?.let` and is unchanged.
- The enum branch applies to `Scala3ClassAndObjectUnit` only, so a class-only unit with an enum root takes the plain-class path (it used to throw; the mapper never builds that shape).
- Private helper `classOwnSpec` holds the class-side branches to avoid duplicating them under the variant `when`.
- The emitter derives the module class path from `tastyPath.resolveSibling` and `objectDef.moduleClassName` instead of `unit.moduleClassPath` (same value).
- Pins in `RuntimeBackingSpecUnitVariantTest` (6) pass before and after the change, so there was no RED step; they pin existing behaviour. Local targeted tests: RuntimeBackingSpecTest 93, Scala3TastyEmitterTest 7, EnumRuntimeBackingTest 12, Scala3TreePicklerTest 76, all pass.

IDIOM-07 is not complete: plans 04 and 05 remain.
