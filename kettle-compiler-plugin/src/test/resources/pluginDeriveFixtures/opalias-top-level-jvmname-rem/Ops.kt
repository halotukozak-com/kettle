package kettle.sample

open class Plain<T>(val label: String)

class Expr<T>(label: String) : Plain<T>(label)

class Ident<T : Any>(val value: T)

class ModOp(val text: String)

infix operator fun <T : Number?, S : T> Expr<T>.rem(t: S): ModOp = ModOp("$label%$t")

infix operator fun <T : Number?, S : Number> Expr<T>.rem(other: Plain<S>): ModOp = ModOp("$label%${other.label}")

@JvmName("remWithIdent")
infix operator fun <T, S : Number, ID : Ident<T>?> Expr<ID>.rem(other: S): String where T : Number, T : Comparable<T> = "$label%id$other"

@JvmName("remWithIdent2")
infix operator fun <T, S : Number, ID : Ident<T>?> Plain<S>.rem(other: Expr<ID>): String where T : Number, T : Comparable<T> = "${label}%id${other.label}"

infix fun <T : Number?, S : T> Expr<T>.mod(t: S): ModOp = this % t
