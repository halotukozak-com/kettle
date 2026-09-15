// A PLAIN Kotlin library, NO Kettle plugin and NO Kettle library dependency; a separate, parallel fixture
// source set. Package `kettle.multifile` is deliberately distinct from every prior fixture package so
// all fixture jars can coexist on one classpath.
//
// Part A of a two-file @JvmMultifileClass facade whose two parts declare the SAME top-level simple name
// (`render`) — the exact shape real kotlinx-datetime's `LocalDateTime` top-level factory has, spread across
// its commonMain and jvmMain parts. kettle/core/UtilsA.kt + UtilsB.kt is NOT this shape (its `alpha`/`beta`
// names are disjoint, so it never triggers dotc's "Toplevel definition" error) and is frozen evidence --
// hence this new pair.
@file:JvmName("Merged")
@file:JvmMultifileClass

package kettle.multifile

/** COLLIDING half A: `render` is ALSO declared, at a different arity/signature, in MergeB.kt. */
fun render(n: Int): String = "int:$n"

/** A non-colliding member unique to the common half — proves the merge keeps BOTH halves' members. */
val commonTag: String = "common"
