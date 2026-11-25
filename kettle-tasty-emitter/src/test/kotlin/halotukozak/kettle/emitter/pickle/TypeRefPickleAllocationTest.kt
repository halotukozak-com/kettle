package halotukozak.kettle.emitter.pickle

import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.allocatedBytes
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.longs.shouldBeLessThan
import org.junit.jupiter.api.Test
import java.security.MessageDigest

class TypeRefPickleAllocationTest {
    private val pkg = NES("kettle.sample")
    private val listPkg = NES("scala.collection.immutable")

    private fun appliedChain(depth: Int, leaf: Scala3TypeRef = Scala3TypeRef.INT): Scala3TypeRef =
        (1..depth).fold(leaf) { chain, _ -> Scala3TypeRef.TopLevel(listPkg, NES("List"), typeArguments = [chain]) }

    private fun wildcardChain(depth: Int): Scala3TypeRef = (1..depth).fold(Scala3TypeRef.INT) { chain, _ ->
        Scala3TypeRef.TopLevel(
            listPkg,
            NES("List"),
            typeArguments = [Scala3TypeRef.UpperBoundedWildcard(chain)],
        )
    }

    private fun pickledTypeAllocation(ref: Scala3TypeRef, semantic: Boolean): Long {
        val pickler = Scala3TypePickler(NameTableWriter())
        var measured = 0L
        onSmallStack(STACK_BYTES) {
            measured = allocatedBytes { check(pickler.typeRef(ref, null, semantic).isNotEmpty()) }
        }
        return measured
    }

    private fun assertLinearGrowth(
        label: String,
        build: (Int) -> Scala3TypeRef,
        semantic: Boolean
    ) {
        val small = pickledTypeAllocation(build(DEPTH), semantic)
        val large = pickledTypeAllocation(build(DEPTH * 2), semantic)
        println("Kettle evidence: $label allocation n=$DEPTH $small bytes, n=${DEPTH * 2} $large bytes")
        (large.toDouble() / small) shouldBeLessThanOrEqual MAX_GROWTH
    }

    @Test
    fun `type-argument chain pickle allocation grows at most 2_2 times when the depth doubles`() {
        assertLinearGrowth("plain chain", { appliedChain(it) }, semantic = false)
    }

    @Test
    fun `semantic type-argument chain pickle allocation grows at most 2_2 times when the depth doubles`() {
        assertLinearGrowth("semantic chain", { appliedChain(it) }, semantic = true)
    }

    @Test
    fun `wildcard chain pickle allocation grows at most 2_2 times when the depth doubles`() {
        assertLinearGrowth("wildcard chain", { wildcardChain(it) }, semantic = false)
    }

    @Test
    fun `type-argument chain 20000 deep pickles within 100 MB of allocation`() {
        val allocated = pickledTypeAllocation(appliedChain(ABSOLUTE_DEPTH), semantic = false)
        println("Kettle evidence: plain chain allocation n=$ABSOLUTE_DEPTH $allocated bytes")
        allocated shouldBeLessThan ABSOLUTE_LIMIT_BYTES
    }

    private fun holder(
        typeParams: List<Scala3TypeParam> = [],
        methods: List<Scala3DefDef> = [],
        values: List<Scala3ValDef> = [],
    ) = Scala3ClassDef(
        pkg,
        NES("Holder"),
        typeParams = typeParams,
        classParent = Scala3TypeRef.OBJECT,
        methods = methods,
        values = values,
    )

    private fun unitOf(classDef: Scala3ClassDef): Scala3SourceUnit =
        Scala3ClassUnit(pkg, NES("Holder"), classDef = classDef)

    private fun valueUnit(type: Scala3TypeRef) =
        unitOf(holder(values = [Scala3ValDef(NES("x"), type)], methods = [Scala3DefDef(NES("m"), type)]))

    private fun digestOf(unit: Scala3SourceUnit): String {
        val names = NameTableWriter()
        val ast = Scala3TreePickler(names).pickle(unit)
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(ast)
        digest.update(names.toByteArray())
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun pinnedUnits(): Map<String, Scala3SourceUnit> {
        val outer = Scala3TypeRef.TopLevel(pkg, NES("Outer"))
        val nestedOwner = Scala3TypeRef.Nested(Scala3TypeRef.Nested(outer, NES("Mid")), NES("Inner"))
        val typeParam = Scala3TypeRef.TypeParam(NES("T"))
        val alias = Scala3TypeRef.Alias(
            pkg,
            NES("Names"),
            aliasExpansion = Scala3TypeRef.STRING,
            aliasModule = "Names\$package",
        )
        return mapOf(
            "applied chain depth 3" to valueUnit(appliedChain(3)),
            "applied chain depth 50" to valueUnit(appliedChain(50)),
            "wildcard argument" to valueUnit(wildcardChain(1)),
            "wildcard chain depth 2" to valueUnit(wildcardChain(2)),
            "nested owner chain" to valueUnit(
                Scala3TypeRef.Nested(nestedOwner, NES("Leaf"), typeArguments = [appliedChain(2), nestedOwner]),
            ),
            "alias argument" to valueUnit(appliedChain(2, leaf = alias)),
            "type parameter with enclosing class" to unitOf(
                holder(
                    typeParams = [Scala3TypeParam(NES("T"))],
                    values = [
                        Scala3ValDef(NES("a"), typeParam),
                        Scala3ValDef(NES("b"), appliedChain(3, leaf = typeParam)),
                    ],
                ),
            ),
            "wildcard class bound" to unitOf(
                holder(typeParams = [Scala3TypeParam(NES("T"), upperBound = wildcardChain(2))]),
            ),
            "self-referencing class bound" to unitOf(
                holder(
                    typeParams = [Scala3TypeParam(NES("T"), upperBound = appliedChain(4, leaf = typeParam))],
                ),
            ),
        )
    }

    @Test
    fun `pickled units keep the bytes recorded before the type pickler was reworked`() {
        val actual = pinnedUnits().mapValues { digestOf(it.value) }
        actual shouldEqual PINNED_DIGESTS
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 1_000
        const val MAX_GROWTH = 2.2
        const val ABSOLUTE_DEPTH = 20_000
        const val ABSOLUTE_LIMIT_BYTES = 100L * 1024 * 1024
        val PINNED_DIGESTS: Map<String, String> = mapOf(
            "applied chain depth 3" to
                "3e7b48568a5af8f8500a1ad8a69c8bb6e03f8c303d570c88ceb838c2523c7652",
            "applied chain depth 50" to
                "69247f31935aa8060c28ae38ba6d67dc8d5aec9248263129a0b451e0f7cc2a65",
            "wildcard argument" to
                "b1409741f29b53355187754ed113559b1f2a1f660a9206248a1ee51c69a09eb9",
            "wildcard chain depth 2" to
                "5a3fb47e5911bd66818343a99e59efb1b8803156f9196b669bdf763e4981422d",
            "nested owner chain" to
                "de2a1ad4a8915b3c88e15709ba67a73ed8eeab8884306537737b59aa3199333d",
            "alias argument" to
                "66837cf8d4546f802a74bdfef00891899252d98d6e10a54f4c7a97e7d48004ee",
            "type parameter with enclosing class" to
                "bf0d463e8db89a581b1bf09b9181477fa8ac95927a75d5372e4f79e7c38f5bcc",
            "wildcard class bound" to
                "fca49b3e8d2cc1af6e50d926f3f12e0be9c7aa2346397ac1f55c102a9a3b5257",
            "self-referencing class bound" to
                "5ea8b55e8496d97f2eab3d5982874d5f9b3b420687cf1be4e92a9ed9e783c30a",
        )
    }
}
