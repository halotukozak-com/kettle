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
import io.kotest.matchers.doubles.shouldBeGreaterThan
import io.kotest.matchers.doubles.shouldBeLessThan
import org.junit.jupiter.api.Assertions.assertTimeoutPreemptively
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

    @Test
    fun `allFor builds a spec per standalone nested object in a chain 4000 deep on a 256 KiB stack`() {
        val unit = unitOf(standaloneObjectChain(DEPTH))
        onSmallStack(STACK_BYTES) {
            val specs = RuntimeBackingSpec.allFor(unit)
            specs shouldHaveSize DEPTH + 1
        }
    }

    @Test
    fun `allFor builds a spec per nested case class in a companion chain 4000 deep on a 256 KiB stack`() {
        val unit = unitOf(nestedCaseClassChain(DEPTH))
        onSmallStack(STACK_BYTES) {
            val specs = RuntimeBackingSpec.allFor(unit)
            specs shouldHaveSize DEPTH + 1
        }
    }

    @Test
    fun `allFor builds a spec per standalone nested object in a chain 4000 deep within a time bound`() {
        val unit = unitOf(standaloneObjectChain(DEPTH))
        assertTimeoutPreemptively(Duration.ofSeconds(MEASURED_SECONDS)) {
            onSmallStack(STACK_BYTES) {
                RuntimeBackingSpec.allFor(unit) shouldHaveSize DEPTH + 1
            }
        }
    }

    // Each spec holds internal names as long as its owner chain, so the total name length is quadratic in the
    // depth; doubling the depth must multiply it by about four, not by the eight a cubic copy would give.
    @Test
    fun `allFor internal name length grows quadratically with depth`() {
        fun totalNameLength(depth: Int): Double {
            val specs = RuntimeBackingSpec.allFor(unitOf(standaloneObjectChain(depth)))
            return specs.sumOf {
                it.rootInternalName
                    .toString()
                    .length
                    .toDouble()
            }
        }
        val ratio = totalNameLength(GROWTH_DEPTH * 2) / totalNameLength(GROWTH_DEPTH)
        ratio shouldBeGreaterThan 3.5
        ratio shouldBeLessThan 4.5
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 4_000
        const val GROWTH_DEPTH = 1_000
        const val MEASURED_SECONDS = 2L
    }
}
