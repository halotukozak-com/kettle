package dev.kettle.emitter.classfile

import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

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
    fun `allFor builds a spec per standalone nested object in a chain 20000 deep on a 256 KiB stack`() {
        val unit = unitOf(standaloneObjectChain(DEPTH))
        onSmallStack(STACK_BYTES) {
            val specs = RuntimeBackingSpec.allFor(unit)
            assertEquals(DEPTH + 1, specs.size)
        }
    }

    @Test
    fun `allFor builds a spec per nested case class in a companion chain 20000 deep on a 256 KiB stack`() {
        val unit = unitOf(nestedCaseClassChain(DEPTH))
        onSmallStack(STACK_BYTES) {
            val specs = RuntimeBackingSpec.allFor(unit)
            assertEquals(DEPTH + 1, specs.size)
        }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 20_000
    }
}
