package kettle.dataobj

/**
 * Phase 31 / 31-01 (DATAOBJ-01) — ROADMAP Phase 31 Success Criterion 2, the TOP-LEVEL-SIBLING variant:
 * a `sealed interface` whose `data object` case (`Dot`) and `data class` case (`Line`) are declared as
 * TOP-LEVEL SIBLINGS of the parent, NOT nested in its body.
 *
 * This is a PLAIN-KOTLINC fixture with NO `dev.kettle` dependency of any kind.
 *
 * 31-RESEARCH.md § "Code Examples" + § Summary rung-3-proved that THIS shape (top-level siblings) works
 * with the 2-line `kettle-model` `require` relaxation ALONE (31-03) — an exhaustive Scala 3 `match` over
 * `Shape2` compiles `-Werror` with no non-exhaustiveness warning and executes to `"dot|line(3)"`. It does
 * NOT need 31-04's `kettle-mapper` nested-sealed-child route.
 *
 * This fixture is deliberately DIFFERENT from `Body2` (nested-in-class-body cases, the GAP that 31-04
 * closes). Neither is redundant: `Shape2` pins the sibling path, `Body2` pins http4k's real `BodyMode`
 * shape.
 */
sealed interface Shape2

data object Dot : Shape2

data class Line(val length: Int) : Shape2
