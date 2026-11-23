package kettle.sample

class User

class Box<T>

class Pair2<A, B>

class Producer<out T>

enum class Color { RED }

fun expected(): List<Any> = listOf(
    User::class,
    Box::class,
    Pair2::class,
    Producer::class,
    Color::class,
    Pair::class,
    Int::class,
    String::class,
    List::class,
    Map::class,
    Set::class,
    IntArray::class,
    Array<String>::class,
)

fun expectedJava(): List<Class<*>> = listOf(
    User::class.java,
    Int::class.java,
    String::class.java,
    List::class.java,
    IntArray::class.java,
)
