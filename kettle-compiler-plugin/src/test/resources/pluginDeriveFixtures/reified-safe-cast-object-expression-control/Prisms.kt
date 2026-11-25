package kettle.sample

interface Either<out L, out R>

class Left<out L>(val value: L) : Either<L, Nothing> {
    override fun toString(): String = "Left($value)"
}

class Right<out R>(val value: R) : Either<Nothing, R> {
    override fun toString(): String = "Right($value)"
}

interface Prism<S, A> {
    fun getOrModify(source: S): Either<S, A>

    fun reverseGet(focus: A): S
}

open class Animal(val name: String) {
    override fun toString(): String = "${javaClass.simpleName}($name)"
}

class Dog(name: String) : Animal(name)

class Cat(name: String) : Animal(name)

inline fun <S, reified A : S> instance(): Prism<S, A> = object : Prism<S, A> {
    override fun getOrModify(source: S): Either<S, A> = (source as? A)?.let { Right(it) } ?: Left(source)

    override fun reverseGet(focus: A): S = focus
}
