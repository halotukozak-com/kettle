package kettle.reflectivetarget

/** A sealed hierarchy for polymorphic JSON. Subclasses are top-level, never nested. */
sealed class Shape

data class Circle(val radius: Double) : Shape()

data class Square(val side: Double) : Shape()
