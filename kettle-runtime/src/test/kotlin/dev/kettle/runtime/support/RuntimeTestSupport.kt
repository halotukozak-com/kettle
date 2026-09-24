package dev.kettle.runtime.support

import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import kotlin.coroutines.Continuation
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

inline fun <reified T> classOf(): Class<T> = T::class.java

inline fun <reified T : Any> primitiveClassOf(): Class<T> = T::class.javaPrimitiveType!!

// Calls a compiled suspend function the way a derived facade does: static call, trailing Continuation.
// invokeWithArguments rethrows the callee's exception as-is (Method.invoke would wrap it).
object SuspendFixture {
    private val facade = Class.forName("dev.kettle.runtime.fixture.SuspendFixtureKt")

    fun handle(
        name: String,
        vararg params: Class<*>,
    ): MethodHandle =
        MethodHandles.publicLookup().findStatic(
            facade,
            name,
            MethodType.methodType(classOf<Any>(), arrayOf(*params, classOf<Continuation<*>>())),
        )
}

// The opaque type's companion lives in the file's package object, hence the JVM-level names.
object ScalaSentinel {
    private val module = dev.kettle.runtime.`CoroutineSuspended$package`.`CoroutineSuspended$`.`MODULE$`

    val instance: Any get() = module.instance()

    fun matches(value: Any?): Boolean = module.unapply(value)
}

object DiscardingContinuation : Continuation<Any?> {
    override val context: CoroutineContext = EmptyCoroutineContext

    override fun resumeWith(result: Result<Any?>) = Unit
}
