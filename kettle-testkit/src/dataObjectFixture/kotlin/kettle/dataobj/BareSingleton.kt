package kettle.dataobj

/**
 * A bare Kotlin `data object`: derives successfully instead of aborting the whole containing jar.
 *
 * This is a PLAIN-KOTLINC fixture (source set `dataObjectFixture`, package `kettle.dataobj`, distinct
 * from every other fixture package). It has NO `halotukozak.kettle` dependency of any kind — it is compiled by
 * the project's own pinned kotlinc and its jar is layered onto the consumer path by
 * `DataObjectFixtureTest` exactly as `kettle.corrupt.*` is.
 *
 * Confirmed (rung-3, real scalac 3.8.4 `-Werror` + real JVM execution) that this bare shape derives and
 * executes — `BareSingleton.greet()` returns `"hi from BareSingleton"`.
 *
 * A `data object` has NO `copy`/`componentN` by Kotlin's own design; the fixture deliberately relies on
 * Kotlin's own synthesised `toString` for the `"hi from $this"` interpolation.
 */
data object BareSingleton {
    fun greet(): String = "hi from $this"
}
