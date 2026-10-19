package kettle.reflectivetarget

/** Reflective construction must apply the constructor default when JSON omits `weight`. */
data class Gadget(val label: String, val weight: Int = 7)
