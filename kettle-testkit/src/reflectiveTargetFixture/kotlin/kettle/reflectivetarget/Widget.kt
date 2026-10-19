package kettle.reflectivetarget

/** Reflective construction must apply the constructor default when JSON omits `priority`. */
data class Widget(val name: String, val priority: Int = 5)
