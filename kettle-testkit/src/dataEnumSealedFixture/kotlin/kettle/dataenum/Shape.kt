package kettle.dataenum

/** Level 1 of the hierarchy. All subclasses are TOP-LEVEL classes (never Kotlin nested
 *  classes), deliberately staying clear of the known MetadataTypeMapper.classifierRef
 *  dot-vs-`$` nested-name gap. */
sealed class Shape

data class Circle(val radius: Int) : Shape()

/** Level 2: a sealed subclass that is ITSELF sealed. Its own leaves live in ShapeExtras.kt — genuinely
 *  multi-file AND nested. */
sealed class Polygon : Shape()
