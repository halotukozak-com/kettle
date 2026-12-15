package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.jvmActualOfExpectClass
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import java.nio.file.Path
import kotlin.metadata.ClassName

/**
 * The stdlib declares `kotlin.concurrent.atomics.AtomicInt` and friends as `expect` classes whose JVM actuals
 * (`actual typealias AtomicInt = AtomicInteger`) are recorded nowhere in the jar -- no class file, no typealias
 * in any facade's metadata, none in `atomics.kotlin_builtins` -- except as the real JVM descriptor of every
 * member that mentions them. The discovery reads the actual from there.
 */
class ExpectActualDiscoveryTest {
    private val stdlib: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private fun discovered(): Map<ClassName, ClassName> {
        val index = ClasspathIndex.of(listOf(stdlib))
        val parsed = index.internalNames(stdlib).mapNotNull { name ->
            index.bytesOf(name)?.let { name to MetadataReader.read(it) }
        }
        return expectActualsOf(parsed, index)
    }

    @Test
    fun `the atomics expect classes are discovered from the JVM signatures of their members`() {
        discovered()["kotlin/concurrent/atomics/AtomicInt"] shouldEqual "java/util/concurrent/atomic/AtomicInteger"
        discovered()["kotlin/concurrent/atomics/AtomicIntArray"] shouldEqual
            "java/util/concurrent/atomic/AtomicIntegerArray"
    }

    @Test
    fun `every discovered expect class is covered by the IR fallback table with the same actual`() {
        val fromTable = discovered().keys.associateWith {
            jvmActualOfExpectClass(it.replace('/', '.'))?.replace('.', '/')
        }
        discovered() shouldEqual fromTable
    }
}
