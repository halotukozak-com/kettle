package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.collections.shouldHaveSize
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Test
import java.time.Duration

class DeepRuntimeBackingSpecTest {
    private val pkg = NES("kettle.sample")
    private val rootName = NES("Root")
    private val nestedName = NES("Nested")

    private fun unitOf(objectDef: Scala3ObjectDef) = Scala3SourceUnit(pkg, rootName, objectDef = objectDef)

    private fun standaloneObjectChain(depth: Int): Scala3ObjectDef {
        var chain = Scala3ObjectDef(pkg, nestedName)
        repeat(depth - 1) { chain = Scala3ObjectDef(pkg, nestedName, nestedObjects = [chain]) }
        return Scala3ObjectDef(pkg, rootName, nestedObjects = [chain])
    }

    private fun nestedCaseClassChain(depth: Int): Scala3ObjectDef {
        val owner = Scala3TypeRef(pkg, rootName)
        val accessor = Scala3ValDef(NES("x"), Scala3TypeRef.INT)
        val nestedClass = Scala3ClassDef(
            packageName = pkg,
            simpleName = nestedName,
            classParent = Scala3TypeRef.OBJECT,
            kind = Scala3CaseClass(caseAccessors = [accessor]),
            ctorParams = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            owner = owner,
        )
        var chain = Scala3ObjectDef(pkg, nestedName)
        repeat(depth - 1) {
            chain = Scala3ObjectDef(pkg, nestedName, nestedClasses = [nestedClass], nestedObjects = [chain])
        }
        return Scala3ObjectDef(pkg, rootName, nestedClasses = [nestedClass], nestedObjects = [chain])
    }

    // KNOWN-GAP: each nested object's spec holds owner-chain-length internal names, about 2.8 GB at 20000 deep; flips when specs share the owner chain instead of copying it
    @Disabled(
        "every nested object's spec holds two internal names as long as its owner chain, about 2.8 GB of strings at 20000 deep against a 3 GB test heap",
    )
    @Test
    fun `allFor builds a spec per standalone nested object in a chain 20000 deep on a 256 KiB stack`() {
        val unit = unitOf(standaloneObjectChain(DEPTH))
        onSmallStack(STACK_BYTES) {
            val specs = RuntimeBackingSpec.allFor(unit)
            specs shouldHaveSize DEPTH + 1
        }
    }

    // KNOWN-GAP: each nested object's spec holds owner-chain-length internal names, about 2.8 GB at 20000 deep; flips when specs share the owner chain instead of copying it
    @Disabled(
        "every nested object's spec holds two internal names as long as its owner chain, about 2.8 GB of strings at 20000 deep against a 3 GB test heap",
    )
    @Test
    fun `allFor builds a spec per nested case class in a companion chain 20000 deep on a 256 KiB stack`() {
        val unit = unitOf(nestedCaseClassChain(DEPTH))
        onSmallStack(STACK_BYTES) {
            val specs = RuntimeBackingSpec.allFor(unit)
            specs shouldHaveSize DEPTH + 1
        }
    }

    @Test
    fun `allFor builds a spec per standalone nested object in a chain 2000 deep within a time bound`() {
        val unit = unitOf(standaloneObjectChain(MEASURED_DEPTH))
        assertTimeoutPreemptively(Duration.ofSeconds(MEASURED_SECONDS)) {
            onSmallStack(STACK_BYTES) {
                RuntimeBackingSpec.allFor(unit) shouldHaveSize MEASURED_DEPTH + 1
            }
        }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 20_000
        const val MEASURED_DEPTH = 2_000
        const val MEASURED_SECONDS = 10L
    }
}
