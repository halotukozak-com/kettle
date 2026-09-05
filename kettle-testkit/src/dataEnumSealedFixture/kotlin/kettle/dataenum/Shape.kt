package kettle.dataenum

/** CPARITY-03, level 1 of the hierarchy. All subclasses are TOP-LEVEL classes (never Kotlin nested
 *  classes) — 21-RESEARCH.md Open Question 2: this keeps the phase clear of the known, out-of-scope
 *  MetadataTypeMapper.classifierRef dot-vs-`$` nested-name gap. */
sealed class Shape

data class Circle(val radius: Int) : Shape()

/** Level 2: a sealed subclass that is ITSELF sealed. Its own leaves live in ShapeExtras.kt — the
 *  "genuinely multi-file AND nested" requirement (21-CONTEXT.md). */
sealed class Polygon : Shape()
