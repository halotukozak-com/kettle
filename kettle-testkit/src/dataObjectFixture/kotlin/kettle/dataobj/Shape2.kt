package kettle.dataobj

/**
 * The TOP-LEVEL-SIBLING variant:
 * a `sealed interface` whose `data object` case (`Dot`) and `data class` case (`Line`) are declared as
 * TOP-LEVEL SIBLINGS of the parent, NOT nested in its body.
 *
 * This is a PLAIN-KOTLINC fixture with NO `halotukozak.kettle` dependency of any kind.
 *
 * Confirmed (rung-3) that THIS shape (top-level siblings) works
 * with the `kettle-model` `require` relaxation ALONE — an exhaustive Scala 3 `match` over
 * `Shape2` compiles `-Werror` with no non-exhaustiveness warning and executes to `"dot|line(3)"`. It does
 * NOT need `kettle-mapper`'s nested-sealed-child route.
 *
 * This fixture is deliberately DIFFERENT from `Body2` (nested-in-class-body cases, a separate gap). Neither
 * is redundant: `Shape2` pins the sibling path, `Body2` pins http4k's real `BodyMode` shape.
 */
sealed interface Shape2

data object Dot : Shape2

data class Line(val length: Int) : Shape2
