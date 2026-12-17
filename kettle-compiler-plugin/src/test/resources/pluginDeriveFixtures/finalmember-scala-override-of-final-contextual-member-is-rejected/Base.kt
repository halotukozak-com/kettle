package kettle.sample

class Scope(val base: Int)

interface Face

open class Base : Face {
    context(scope: Scope)
    fun read(): Int = scope.base
}
