package halotukozak.kettle.coroutines.fixture

/** Signatures that mention `kotlin.Unit` as a class type, the way a classfile-read library (e.g. mockk) does. */
class UnitFixture {
    /** Runs [f] with [s] and reports whether [f] really returned the `Unit` singleton. */
    fun run(s: String, f: (String) -> Unit): Boolean = f(s) === Unit

    /** `T = Unit`: hands back whatever the caller supplied. */
    fun <T> echo(t: T): T = t

    /** Wraps a [Unit] value whose identity the Kotlin side can check. */
    fun isUnitSingleton(value: Unit): Boolean = value === Unit

    /** A value-returning `Unit` function. */
    fun unitValue(): Unit = Unit

    /** Takes a `T = Unit` value and checks it from the Kotlin side. */
    fun echoIsUnit(value: Unit): Boolean = echo(value) === Unit
}
