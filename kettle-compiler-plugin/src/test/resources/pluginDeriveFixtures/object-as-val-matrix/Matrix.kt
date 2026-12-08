package kettle.sample

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable

object Marker

fun isMarker(x: Any): String = (x === Marker).toString()

sealed class Maybe {
    object Empty : Maybe()

    data class Full(val value: Int) : Maybe()
}

fun describe(m: Maybe): String = when (m) {
    is Maybe.Empty -> "empty"
    is Maybe.Full -> "full ${m.value}"
}

fun isEmptyRef(m: Maybe): String = (m === Maybe.Empty).toString()

sealed class Opt<out A>

object Nada : Opt<Nothing>()

data class Some<out T>(val value: T) : Opt<T>()

fun <A> fold(o: Opt<A>): String = when (o) {
    is Nada -> "none"
    is Some -> "some ${o.value}"
}

interface Named {
    fun name(): String
}

object Impl : Named {
    override fun name(): String = "impl"
}

fun callNamed(n: Named): String = n.name() + " " + (n === Impl)

fun isImpl(a: Any): String = (a === Impl).toString()

abstract class Base(val x: Int, val y: String) {
    fun show(): String = "$x:$y"
}

object Derived : Base(7, "seven")

fun showBase(b: Base): String = b.show() + " " + (b === Derived)

data object Datum

fun datum(a: Any): String = "$a ${a == Datum} ${a.hashCode() == Datum.hashCode()} ${a === Datum}"

object Loud {
    fun volume(): Int = 11
}

interface Source {
    fun pick(r: Loud): String

    fun give(): Loud
}

fun callFromKotlin(s: Source): String = s.pick(Loud) + " " + (s.give() === Loud)

class KotlinSource : Source {
    override fun pick(r: Loud): String = "kotlin-" + r.volume()

    override fun give(): Loud = Loud
}

object Members {
    var counter: Int = 0
    val label: String = "lbl"
    const val LIMIT: Int = 42

    @JvmField
    var field: Int = 3

    fun twice(i: Int): Int = i * 2

    fun withDefault(i: Int = 5): Int = i

    fun sum(vararg xs: Int): Int = xs.sum()

    fun readCounter(): Int = counter
}

object Statics {
    @JvmStatic
    fun st(): String = "static"
}

class Owner {
    companion object : Named {
        override fun name(): String = "companion"
    }
}

class Factory {
    companion object Fac : Named {
        override fun name(): String = "fac"
    }
}

fun isOwnerCompanion(a: Any): String = (a === Owner.Companion).toString()

fun isFac(a: Any): String = (a === Factory.Fac).toString()

data object Ser : Serializable

object Plain

fun sameClass(a: Any): String = (a::class == Marker::class).toString()

fun pureNames(): String =
    listOf(Marker.javaClass.name, Marker::class.simpleName, Marker.toString().substringBefore('@')).joinToString()

fun reflectObjectInstance(): String = (Marker::class.objectInstance === Marker).toString()

fun reflectSealed(): String = Maybe::class.sealedSubclasses.map { it.simpleName.orEmpty() }.sorted().joinToString()

fun serialize(a: Any): String {
    val bytes = ByteArrayOutputStream()
    ObjectOutputStream(bytes).use { it.writeObject(a) }
    val back = ObjectInputStream(ByteArrayInputStream(bytes.toByteArray())).readObject()
    return (back === Ser).toString()
}

fun serializeFromKotlin(): String = serialize(Ser) + " " + Ser.javaClass.declaredMethods.any { it.name == "readResolve" }
