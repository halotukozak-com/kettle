package kettle.dataobj

/**
 * The NESTED variant: a `sealed class` whose `data object` cases (`Mem`, `Str`) are declared IN THE
 * CLASS BODY, not as top-level siblings.
 *
 * This deliberately reproduces `org.http4k.core.BodyMode`'s real shape from unmodified
 * `org.http4k:http4k-core:6.58.0.0` — `sealed class BodyMode { data object Memory : BodyMode(); data
 * object Stream : BodyMode() }` — a shape confirmed NOT closed by the
 * `kettle-model` `require` fix alone:
 *   - `KotlinToScala3Mapper` refuses every class-body-nested `object` (`UnsupportedConstruct.NESTED_CLASS`),
 *   - `SealedHierarchySynthesis` then downgrades `Body2` to a plain open type
 *     (`UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE`),
 *   - a Scala consumer writing `Body2.Mem` gets `-- [E006] Expected a term, but found a type: Body2`.
 * `kettle-mapper`'s nested-sealed-child route is what closes this.
 *
 * This is a PLAIN-KOTLINC fixture with NO `halotukozak.kettle` dependency of any kind. A `data object` has NO
 * `copy`/`componentN` by Kotlin's own design.
 */
sealed class Body2 {
    data object Mem : Body2()

    data object Str : Body2()
}
