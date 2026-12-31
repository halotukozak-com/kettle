package halotukozak.kettle.emitter.coroutines

import halotukozak.kettle.util.JvmInternalName
import java.io.Closeable
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.net.URL
import java.net.URLClassLoader
import java.nio.file.Path

/**
 * kotlinc's own coroutine transformer, run in a class loader of its own over the compiler jar of the Kotlin line that
 * compiled the input. Its shaded ASM never reaches Kettle: only class files and strings cross the boundary.
 */
internal class KotlincCoroutineTransformer private constructor(
    private val loader: BridgeClassLoader,
    private val transform: Method,
) : Closeable {
    /** What to turn into a state machine: the method [hostName] of [hostClass], whose reified types come as the evidence of [evidenceTypes]. */
    class Request(
        val hostClass: ByteArray,
        val hostName: String,
        val hostDescriptor: String,
        val helperOwner: JvmInternalName,
        val helperName: String,
        val continuationName: JvmInternalName,
        val reifiedParameters: List<String>,
        val evidenceTypes: List<JvmInternalName>,
        val receiver: JvmInternalName?,
        val needsStateMachine: Boolean,
        val clones: List<ClassClone>,
        val trailingCount: Int,
        val captured: List<CapturedClass> = [],
    )

    /** A class that captures the reified type of the evidence at [evidenceIndex] in its generic superclass. */
    class CapturedClass(
        val name: JvmInternalName,
        val evidenceIndex: Int,
        val superclass: JvmInternalName
    )

    /** A class the host instantiates and the clone that stands in for it, which takes the evidence of the reified types. */
    class ClassClone(
        val original: JvmInternalName,
        val clone: JvmInternalName,
        val carriesKTypes: Boolean
    )

    sealed interface Outcome {
        /**
         * [helperClass] holds the one method to add to the helper owner; [continuationClass] is its continuation, or
         * null when the host needed no state machine.
         */
        class Built(val helperClass: ByteArray, val continuationClass: ByteArray?) : Outcome

        class Refused(val reason: String) : Outcome
    }

    fun transform(request: Request): Outcome = try {
        val classes = transform.invoke(
            null,
            request.hostClass,
            request.hostName,
            request.hostDescriptor,
            request.helperOwner.toString(),
            request.helperName,
            request.continuationName.toString(),
            request.reifiedParameters,
            request.evidenceTypes.map(JvmInternalName::toString),
            request.receiver?.toString(),
            request.needsStateMachine,
            request.clones.map { listOf(it.original.toString(), it.clone.toString(), it.carriesKTypes.toString()) },
            request.trailingCount,
            request.captured.map { listOf(it.name.toString(), it.evidenceIndex.toString(), it.superclass.toString()) },
        ) as List<*>
        Outcome.Built(classes[0] as ByteArray, (classes[1] as ByteArray).takeIf { it.isNotEmpty() })
    } catch (failure: InvocationTargetException) {
        Outcome.Refused(reasonOf(failure.targetException))
    }

    private fun reasonOf(failure: Throwable): String = when (failure) {
        is IllegalStateException -> "kotlinc's coroutine transformer cannot take the host: ${failure.message}"
        else -> "kotlinc's coroutine transformer failed with ${failure.javaClass.simpleName}: ${failure.message}"
    }

    override fun close() = loader.close()

    private class BridgeClassLoader(urls: Array<URL>, private val adapterVariant: String?) :
        URLClassLoader(urls, ClassLoader.getPlatformClassLoader()) {
        override fun findClass(name: String): Class<*> {
            val bytes = resourceDirectories(name).firstNotNullOfOrNull { directory ->
                val resource = "/$directory/${name.replace('.', '/')}.class.bin"
                KotlincCoroutineTransformer::class.java.getResourceAsStream(resource)?.use { it.readBytes() }
            }
            return if (bytes == null) super.findClass(name) else defineClass(name, bytes, 0, bytes.size)
        }

        private fun resourceDirectories(name: String): List<String> =
            if (adapterVariant != null && (name == ADAPTER || name.startsWith("$ADAPTER$"))) {
                listOf("$BRIDGE_RESOURCES-$adapterVariant", BRIDGE_RESOURCES)
            } else {
                [BRIDGE_RESOURCES]
            }
    }

    companion {
        private const val BRIDGE_RESOURCES = "halotukozak/kettle/emitter/coroutines/bridge-classes"
        private const val BRIDGE_PACKAGE = "halotukozak.kettle.emitter.coroutines.bridge"
        private const val BRIDGE_ENTRY = "$BRIDGE_PACKAGE.CoroutineBridge"
        private const val ADAPTER = "$BRIDGE_PACKAGE.StateMachineAdapter"

        /**
         * A transformer over [compilerJar] of [line], with [runtimeJars] (the Kotlin standard library and whatever
         * else the compiler needs) beside it.
         */
        fun open(
            compilerJar: Path,
            runtimeJars: List<Path>,
            line: CompilerLine
        ): KotlincCoroutineTransformer {
            val loader = BridgeClassLoader(
                (listOf(compilerJar) + runtimeJars).map { it.toUri().toURL() }.toTypedArray(),
                line.adapterVariant,
            )
            return try {
                val entry = loader.loadClass(BRIDGE_ENTRY)
                val method = entry.getMethod(
                    "transform",
                    ByteArray::class.java,
                    String::class.java,
                    String::class.java,
                    String::class.java,
                    String::class.java,
                    String::class.java,
                    List::class.java,
                    List::class.java,
                    String::class.java,
                    Boolean::class.javaPrimitiveType,
                    List::class.java,
                    Int::class.javaPrimitiveType,
                    List::class.java,
                )
                KotlincCoroutineTransformer(loader, method)
            } catch (failure: ReflectiveOperationException) {
                loader.close()
                throw failure
            } catch (failure: LinkageError) {
                loader.close()
                throw failure
            }
        }
    }
}
