// Phase 20 core-surface fixture — a PLAIN Kotlin library, NO Kettle plugin and NO Kettle library dependency.
// See `Shapes.kt` for the full fixture note.
//
// Part A of a two-file @JvmMultifileClass facade — the locked multifile-facade rung-3 construct.
@file:JvmName("Utils")
@file:JvmMultifileClass

package kettle.core

fun alpha(n: Int): Int = n + 1

val alphaTag: String = "alpha"
