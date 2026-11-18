package halotukozak.kettle.metadata

import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import kotlin.metadata.KmClassifier
import kotlin.metadata.KmType
import kotlin.metadata.KmTypeProjection
import kotlin.metadata.KmVariance

class DeepTypeNestingExtractionTest {
    private val stackBytes = 262144L
    private val depth = 20000

    private val index = ClasspathIndex.of([coreFixtureJar, kotlinStdlibJar])
    private val mapper = MetadataTypeMapperImpl(index, MetadataDiagnostics())

    private fun listOf(argument: KmType): KmType = KmType().apply {
        classifier = KmClassifier.Class("kotlin/collections/List")
        arguments.add(KmTypeProjection(KmVariance.INVARIANT, argument))
    }

    private fun nestedList(levels: Int): KmType {
        var type = KmType().apply { classifier = KmClassifier.Class("kotlin/Int") }
        repeat(levels) { type = listOf(type) }
        return type
    }

    private fun depthOf(ref: KTypeRef): Int {
        var current = ref
        var levels = 0
        while (current.typeArguments.isNotEmpty()) {
            current = current.typeArguments.single()
            levels++
        }
        current.simpleName shouldEqual NES("Int")
        return levels
    }

    @Test
    fun `a type-argument chain 20000 deep maps on a 256 KiB stack`() {
        val type = nestedList(depth)
        onSmallStack(stackBytes) {
            val ref = context(KSourceLocation.UNKNOWN, TypeParameterScope.EMPTY) { mapper.run { type.toKotlin() } }
            depthOf(ref) shouldEqual depth
        }
    }
}
