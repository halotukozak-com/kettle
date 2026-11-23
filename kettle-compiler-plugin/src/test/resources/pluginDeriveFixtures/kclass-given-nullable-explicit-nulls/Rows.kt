package kettle.sample

class User

fun expected(): List<Any> = listOf(
    User::class,
    Int::class,
    List::class,
    IntArray::class,
    User::class,
    List::class,
    String::class,
    Array<String>::class,
)

fun expectedJava(): List<Class<*>> = listOf(
    User::class.java,
    Int::class.java,
    List::class.java,
    IntArray::class.java,
)
