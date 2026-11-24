package halotukozak.kettle.emitter.pickle

import com.sun.management.ThreadMXBean
import halotukozak.kettle.emitter.support.AstDecoder
import halotukozak.kettle.emitter.support.flatTags
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.doubles.shouldBeLessThan
import io.kotest.matchers.ints.shouldBeGreaterThan
import org.junit.jupiter.api.Test
import java.lang.management.ManagementFactory
import io.kotest.matchers.doubles.shouldBeGreaterThan as shouldBeGreaterThanDouble

class DeepTreePicklerTest {
    private val pkg = NES("kettle.sample")
    private val className = NES("Holder")
    private val listPkg = NES("scala.collection.immutable")

    private fun appliedChain(leaf: Scala3TypeRef): Scala3TypeRef {
        var chain = leaf
        repeat(DEPTH) { chain = Scala3TypeRef.TopLevel(listPkg, NES("List"), typeArguments = [chain]) }
        return chain
    }

    private fun ownerChain(): Scala3TypeRef {
        var chain: Scala3TypeRef = Scala3TypeRef.TopLevel(pkg, NES("Outer"))
        repeat(DEPTH) { chain = Scala3TypeRef.Nested(chain, NES("Inner")) }
        return chain
    }

    private fun holder(
        typeParams: List<Scala3TypeParam> = [],
        methods: List<Scala3DefDef> = [],
        values: List<Scala3ValDef> = [],
    ) = Scala3ClassDef(
        pkg,
        className,
        typeParams = typeParams,
        classParent = Scala3TypeRef.OBJECT,
        methods = methods,
        values = values,
    )

    private fun unitOf(classDef: Scala3ClassDef) = Scala3ClassUnit(pkg, className, classDef = classDef)

    private fun pickleOnSmallStack(unit: Scala3SourceUnit) {
        onSmallStack(STACK_BYTES) {
            val asts = Scala3TreePickler(NameTableWriter()).pickle(unit)
            asts.size shouldBeGreaterThan DEPTH
        }
    }

    @Test
    fun `pickles a value type nested 20000 type arguments deep on a 256 KiB stack`() {
        val value = Scala3ValDef(NES("x"), appliedChain(Scala3TypeRef.INT))
        pickleOnSmallStack(unitOf(holder(values = [value])))
    }

    @Test
    fun `pickles a method result type nested 20000 type arguments deep on a 256 KiB stack`() {
        val method = Scala3DefDef(NES("m"), appliedChain(Scala3TypeRef.INT))
        pickleOnSmallStack(unitOf(holder(methods = [method])))
    }

    @Test
    fun `pickles a self-referencing class bound nested 20000 type arguments deep on a 256 KiB stack`() {
        val typeParam = Scala3TypeParam(
            NES("T"),
            upperBound = appliedChain(Scala3TypeRef.TypeParam(NES("T"))),
        )
        pickleOnSmallStack(unitOf(holder(typeParams = [typeParam])))
    }

    @Test
    fun `pickles a value type under an owner chain 20000 deep on a 256 KiB stack`() {
        val value = Scala3ValDef(NES("x"), ownerChain())
        pickleOnSmallStack(unitOf(holder(values = [value])))
    }

    private fun standaloneUnit(depth: Int): Scala3SourceUnit {
        var chain = Scala3ObjectDef(pkg, NES("Nested"))
        repeat(depth - 1) { chain = Scala3ObjectDef(pkg, NES("Nested"), nestedObjects = [chain]) }
        val root = Scala3ObjectDef(pkg, className, nestedObjects = [chain])
        return Scala3ObjectUnit(pkg, className, objectDef = root)
    }

    @Test
    fun `pickles standalone nested objects 4000 deep on a 256 KiB stack`() {
        val unit = standaloneUnit(NESTED_OBJECT_DEPTH)
        onSmallStack(STACK_BYTES) {
            Scala3TreePickler(NameTableWriter()).pickle(unit).size shouldBeGreaterThan NESTED_OBJECT_DEPTH
        }
    }

    private fun allocatedByPickling(depth: Int): Double {
        val unit = standaloneUnit(depth)
        val threads = ManagementFactory.getThreadMXBean() as ThreadMXBean
        val thread = Thread.currentThread().threadId()
        val before = threads.getThreadAllocatedBytes(thread)
        Scala3TreePickler(NameTableWriter()).pickle(unit).size shouldBeGreaterThan depth
        return (threads.getThreadAllocatedBytes(thread) - before).toDouble()
    }

    // Wall-clock time is machine-dependent, so the cost is measured as bytes allocated by the pickling thread.
    // The output is quadratic in the depth (see below) and allocation follows it, so doubling the depth must
    // multiply the allocation by about four; re-copying the whole subtree at every nesting level would add a
    // further linear factor and push the ratio towards eight.
    @Test
    fun `standalone nested object pickling allocation grows quadratically not cubically with depth`() {
        val small = allocatedByPickling(GROWTH_DEPTH)
        val large = allocatedByPickling(GROWTH_DEPTH * 2)
        (large / small) shouldBeGreaterThanDouble 3.5
        (large / small) shouldBeLessThan 4.5
    }

    // Every nested object spells its full owner chain, so the pickle is quadratic in the depth; doubling the
    // depth must multiply the output by about four, not by the eight a further linear factor would give.
    @Test
    fun `standalone nested object pickle grows quadratically with depth`() {
        val small = Scala3TreePickler(NameTableWriter()).pickle(standaloneUnit(GROWTH_DEPTH)).size.toDouble()
        val large = Scala3TreePickler(NameTableWriter()).pickle(standaloneUnit(GROWTH_DEPTH * 2)).size.toDouble()
        (large / small) shouldBeGreaterThanDouble 3.5
        (large / small) shouldBeLessThan 4.5
    }

    @Test
    fun `decodes and traverses a tree nested 20000 type arguments deep on a 256 KiB stack`() {
        val value = Scala3ValDef(NES("x"), appliedChain(Scala3TypeRef.INT))
        val asts = Scala3TreePickler(NameTableWriter()).pickle(unitOf(holder(values = [value])))
        onSmallStack(STACK_BYTES) {
            val roots = AstDecoder.decode(asts)
            AstDecoder.tags(asts).size shouldBeGreaterThan DEPTH
            AstDecoder.render(asts).length shouldBeGreaterThan DEPTH
            roots.sumOf { flatTags(it).size } shouldBeGreaterThan DEPTH
        }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 20_000
        const val NESTED_OBJECT_DEPTH = 4_000
        const val GROWTH_DEPTH = 1_000
    }
}
