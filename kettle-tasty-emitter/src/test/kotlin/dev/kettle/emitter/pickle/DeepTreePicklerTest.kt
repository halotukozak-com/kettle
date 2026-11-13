package dev.kettle.emitter.pickle

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.flatTags
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import io.kotest.matchers.ints.shouldBeGreaterThan
import org.junit.jupiter.api.Test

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

    private fun unitOf(classDef: Scala3ClassDef) = Scala3SourceUnit(pkg, className, classDef = classDef)

    private fun pickleOnSmallStack(unit: Scala3SourceUnit, expectedAtLeast: Int = DEPTH) {
        onSmallStack(STACK_BYTES) {
            val asts = Scala3TreePickler(NameTableWriter()).pickle(unit)
            asts.size shouldBeGreaterThan expectedAtLeast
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

    @Test
    fun `pickles standalone nested objects 1000 deep on a 256 KiB stack`() {
        var chain = Scala3ObjectDef(pkg, NES("Nested"))
        repeat(NESTED_OBJECT_DEPTH - 1) { chain = Scala3ObjectDef(pkg, NES("Nested"), nestedObjects = [chain]) }
        val root = Scala3ObjectDef(pkg, className, nestedObjects = [chain])
        pickleOnSmallStack(Scala3SourceUnit(pkg, className, objectDef = root), NESTED_OBJECT_DEPTH)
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
        const val NESTED_OBJECT_DEPTH = 1_000
    }
}
