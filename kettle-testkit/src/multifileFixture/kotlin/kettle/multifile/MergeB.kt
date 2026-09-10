// Phase 33 / 33-02 (MULTIFILE-01) core-surface fixture — a PLAIN Kotlin library, NO Kettle plugin and NO
// Kettle library dependency. A FOURTEENTH, PARALLEL fixture source set; package `kettle.multifile` is
// deliberately distinct from every prior fixture package so all fixture jars can coexist on one classpath.
//
// Part B of a two-file @JvmMultifileClass facade whose two parts declare the SAME top-level simple name
// (`render`) — the exact shape real kotlinx-datetime's `LocalDateTime` top-level factory has, spread across
// its commonMain and jvmMain parts. Phase 20's kettle/core/UtilsA.kt + UtilsB.kt pair is NOT this shape
// (its `alpha`/`beta` names are disjoint, so it never triggers dotc's "Toplevel definition" error) and is
// frozen evidence — hence this new pair (33-RESEARCH.md Open Question 3).
@file:JvmName("Merged")
@file:JvmMultifileClass

package kettle.multifile

/** COLLIDING half B: `render` is ALSO declared, at a different arity/signature, in MergeA.kt. */
fun render(s: String): String = "str:$s"

/** A non-colliding member unique to the JVM-specific half — proves the merge keeps BOTH halves' members. */
val jvmTag: String = "jvm"
