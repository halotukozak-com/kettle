package kettle.sample

import kotlin.reflect.KType
import kotlin.reflect.typeOf

class User

fun expected(): List<KType> = listOf(
    typeOf<String?>(),
    typeOf<List<User>?>(),
    typeOf<Int?>(),
    typeOf<Array<String>?>(),
    typeOf<User?>(),
)
