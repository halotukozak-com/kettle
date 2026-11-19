package halotukozak.kettle.model.scala3

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.allocatedBytes
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class Scala3TypeRefAllocationTest {
    private val leaf = Scala3TypeRef(NES("p"), NES("Leaf"))

    private fun argumentChain(depth: Int): Scala3TypeRef =
        (1..depth).fold(leaf) { argument, _ -> Scala3TypeRef(NES("p"), NES("A"), typeArguments = [argument]) }

    private fun toStringAllocation(ref: Scala3TypeRef): Long {
        var measured = 0L
        onSmallStack(STACK_BYTES) {
            measured = allocatedBytes { check(ref.toString().isNotEmpty()) }
        }
        return measured
    }

    @Test
    fun `toString allocation grows at most 2_2 times when a type-argument chain doubles in depth`() {
        val small = toStringAllocation(argumentChain(DEPTH))
        val large = toStringAllocation(argumentChain(DEPTH * 2))
        println("Kettle evidence: toString allocation n=$DEPTH $small bytes, n=${DEPTH * 2} $large bytes")
        (large.toDouble() / small) shouldBeLessThanOrEqual MAX_GROWTH
    }

    private fun naive(ref: Scala3TypeRef): String = ref.dottedName.toString() +
        if (ref.typeArguments.isEmpty()) "" else ref.typeArguments.joinToString(", ", "[", "]") { naive(it) }

    private fun shapes(): List<Scala3TypeRef> {
        val outer = Scala3TypeRef(NES("p"), NES("Outer"))
        val nested = Scala3TypeRef.Nested(Scala3TypeRef.Nested(outer, NES("Mid")), NES("In"))
        val param = Scala3TypeRef.TypeParam(NES("T"))
        val empty = Scala3TypeRef.EmptyPackageTopLevel(NES("Local"), typeArguments = [param])
        val wildcard = Scala3TypeRef.UpperBoundedWildcard(Scala3TypeRef.INT)
        return [
            leaf,
            nested,
            param,
            empty,
            Scala3TypeRef(NES("p"), NES("Box"), typeArguments = [nested]),
            Scala3TypeRef.Nested(outer, NES("Inner"), typeArguments = [leaf, param, empty]),
            Scala3TypeRef(NES("p"), NES("Wild"), typeArguments = [wildcard]),
            Scala3TypeRef(
                NES("p"),
                NES("Map"),
                typeArguments = [leaf, Scala3TypeRef(NES("p"), NES("List"), typeArguments = [wildcard])],
            ),
            Scala3TypeRef.EmptyPackageTopLevel(NES("Multi"), typeArguments = [leaf, nested, param, wildcard]),
        ]
    }

    @Test
    fun `toString equals a naive recursive rendering for small shapes`() {
        for (shape in shapes()) {
            shape.toString() shouldEqual naive(shape)
        }
    }

    @Test
    fun `toString equals a naive recursive rendering for chains 1 to 40 deep`() {
        for (depth in 1..40) {
            val chain = argumentChain(depth)
            chain.toString() shouldEqual naive(chain)
            val wrapped =
                Scala3TypeRef(
                    NES("p"),
                    NES("W"),
                    typeArguments = [chain, leaf, Scala3TypeRef.UpperBoundedWildcard(chain)],
                )
            wrapped.toString() shouldEqual naive(wrapped)
        }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 1_000
        const val MAX_GROWTH = 2.2
    }
}
