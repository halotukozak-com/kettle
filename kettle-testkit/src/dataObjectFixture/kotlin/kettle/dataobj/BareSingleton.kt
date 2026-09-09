package kettle.dataobj

/**
 * Phase 31 / 31-01 (DATAOBJ-01) — ROADMAP Phase 31 Success Criterion 1: a bare Kotlin `data object`
 * derives successfully instead of aborting the whole containing jar at `KotlinDecls.kt:404`.
 *
 * This is a PLAIN-KOTLINC fixture (source set `dataObjectFixture`, package `kettle.dataobj`, distinct
 * from every prior fixture package). It has NO `dev.kettle` dependency of any kind — it is compiled by
 * the project's own pinned kotlinc and its jar is layered onto the consumer path by
 * `DataObjectFixtureTest` (31-01) exactly as `kettle.corrupt.*` (Phase 30) is.
 *
 * 31-RESEARCH.md § "Code Examples" proved (rung-3, real scalac 3.8.4 `-Werror` + real JVM execution)
 * that this bare shape derives and executes — `BareSingleton.greet()` returns `"hi from BareSingleton"` —
 * once the 2-line `kettle-model` `require` relaxation (31-03) lands. It does NOT depend on 31-04.
 *
 * A `data object` has NO `copy`/`componentN` by Kotlin's own design; the fixture deliberately relies on
 * Kotlin's own synthesised `toString` for the `"hi from $this"` interpolation.
 */
data object BareSingleton {
    fun greet(): String = "hi from $this"
}
