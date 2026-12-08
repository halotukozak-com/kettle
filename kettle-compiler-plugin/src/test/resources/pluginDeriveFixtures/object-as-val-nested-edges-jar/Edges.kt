package kettle.sample

abstract class Base(val kind: String)

sealed class Shape {
    object Origin : Shape() {
        class Offset(val dx: Int)
    }

    data class Circle(val r: Int) : Shape()
}

interface Codec {
    object Identity : Codec {
        class Config(val level: Int)
    }
}

class Holder {
    object Tools {
        class Hammer(val weight: Int)

        object Inner {
            fun ok(): String = "inner"
        }
    }

    class Middle {
        object Deep {
            class Bottom(val n: Int)
        }
    }

    companion object {
        object Cache {
            fun size(): Int = 0
        }
    }
}

object Config : Base("config") {
    class Bounded<T : Number>(val value: T)

    interface Listener<in T> {
        fun on(value: T): String
    }

    sealed interface Mode

    object On : Mode

    object Off : Mode

    private object Standby : Mode

    fun standby(): Mode = Standby

    fun <T> notify(listener: Listener<T>, value: T): String = listener.on(value)

    val self: Config get() = this
}

object Duo {
    class Item(val id: Int)

    fun Item(): Item = Item(42)

    val items: List<Item> get() = listOf(Item(1), Item(2))
}

fun shape(s: Shape): String = when (s) {
    Shape.Origin -> "origin"
    is Shape.Circle -> "circle ${s.r}"
}

fun codec(c: Codec): String = (c === Codec.Identity).toString()

fun base(b: Base): String = "${b.kind} ${b === Config}"

fun mode(m: Config.Mode): String = when (m) {
    Config.On -> "on"
    Config.Off -> "off"
    else -> "standby"
}

fun offsets(a: Shape.Origin.Offset, b: Codec.Identity.Config, c: Holder.Tools.Hammer, d: Holder.Middle.Deep.Bottom): Int =
    a.dx + b.level + c.weight + d.n

fun tools(a: Any, b: Any, c: Any): String =
    "${a === Holder.Tools} ${b === Holder.Tools.Inner} ${c === Holder.Middle.Deep}"
