package kettle.annot

import kotlin.reflect.KClass

enum class Level { LOW, HIGH }

annotation class Marker

annotation class Defaults(val name: String = "none", val count: Int = 3)

annotation class Levels(val levels: Array<Level> = [])

annotation class Typed(val type: KClass<*>)
