package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.allocatedBytes
import halotukozak.kettle.util.onSmallStack
import io.kotest.matchers.doubles.shouldBeLessThanOrEqual
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.longs.shouldBeLessThanOrEqual
import org.junit.jupiter.api.Test

class NestedSpecAllocationTest {
    private val pkg = NES("kettle.sample")
    private val rootName = NES("Root")
    private val nestedName = NES("Nested")

    private fun unitOf(objectDef: Scala3ObjectDef) = Scala3ObjectUnit(pkg, rootName, objectDef = objectDef)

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

    private fun allocationOf(unit: Scala3ObjectUnit): Long {
        var measured = 0L
        onSmallStack(STACK_BYTES) {
            measured = allocatedBytes { check(RuntimeBackingSpec.allFor(unit).isNotEmpty()) }
        }
        return measured
    }

    private fun nameFloorBytes(unit: Scala3ObjectUnit): Long = RuntimeBackingSpec.allFor(unit).sumOf {
        it.rootInternalName
            .toString()
            .length
            .toLong() + it.moduleInternalName
            .toString()
            .length
            .toLong()
    }

    @Test
    fun `allFor allocation for a standalone nested object chain stays within a small multiple of its name floor`() {
        val unit = unitOf(standaloneObjectChain(DEPTH))
        val floor = nameFloorBytes(unit)
        val allocated = allocationOf(unit)
        println(
            "Kettle evidence: nested spec allocation n=$DEPTH $allocated bytes, name floor $floor bytes, " +
                "ratio ${allocated.toDouble() / floor}",
        )
        allocated shouldBeLessThanOrEqual MAX_FLOOR_MULTIPLE * floor
    }

    @Test
    fun `allFor allocation grows at most 2_2 times when a nested case class chain doubles in depth`() {
        val small = allocationOf(unitOf(nestedCaseClassChain(GROWTH_DEPTH)))
        val large = allocationOf(unitOf(nestedCaseClassChain(GROWTH_DEPTH * 2)))
        println(
            "Kettle evidence: nested case class allocation n=$GROWTH_DEPTH $small bytes, n=${GROWTH_DEPTH * 2} $large bytes",
        )
        (large.toDouble() / small) shouldBeLessThanOrEqual MAX_GROWTH
    }

    private data class SpecNames(
        val kind: String?,
        val root: String,
        val module: String?
    )

    private fun namesOf(specs: List<RuntimeBackingSpec>): List<SpecNames> = specs.map {
        SpecNames(it::class.simpleName, it.rootInternalName.toString(), it.moduleInternalName?.toString())
    }

    private fun Scala3ObjectDef.ref(objectOwner: Scala3TypeRef?): Scala3TypeRef =
        objectOwner?.let { Scala3TypeRef(null, simpleName, owner = it) }
            ?: Scala3TypeRef.inPackage(packageName, simpleName)

    private fun spec(kind: String, ref: Scala3TypeRef): SpecNames {
        val root = JvmErasure.internalNameOf(ref).toString()
        return SpecNames(kind, root, "$root\$")
    }

    // Plain recursion over the same two shapes, naming each level through JvmErasure.internalNameOf of its own ref.
    private fun oracle(objectDef: Scala3ObjectDef, objectOwner: Scala3TypeRef?): List<SpecNames> {
        val result = mutableListOf<SpecNames>()
        for (cls in objectDef.nestedClasses.filterNot { it.isPrivate }) {
            val classOwner = checkNotNull(cls.owner)
            result += spec("CaseClass", Scala3TypeRef(null, cls.simpleName, owner = classOwner))
            val companion = objectDef.nestedObjects.first { it.simpleName == cls.simpleName }
            result += oracle(companion, classOwner)
        }
        val paired = objectDef.nestedClasses.map { it.simpleName }.toSet()
        val ownRef = objectDef.ref(objectOwner)
        for (nested in objectDef.nestedObjects.filterNot { it.simpleName in paired || it.isPrivate }) {
            result += spec("ModuleFacade", Scala3TypeRef(null, nested.simpleName, owner = ownRef))
            result += oracle(nested, ownRef)
        }
        return result
    }

    @Test
    fun `nestedSpecsFor lists standalone nested objects in pre-order with names from JvmErasure`() {
        for (depth in listOf(1, 2, 10, 60)) {
            val root = standaloneObjectChain(depth)
            namesOf(nestedSpecsFor(root)) shouldEqual oracle(root, null)
        }
    }

    @Test
    fun `nestedSpecsFor lists nested case classes and their companions in pre-order with names from JvmErasure`() {
        for (depth in listOf(1, 2, 10, 60)) {
            val root = nestedCaseClassChain(depth)
            namesOf(nestedSpecsFor(root)) shouldEqual oracle(root, null)
        }
    }

    private companion object {
        const val STACK_BYTES = 262_144L
        const val DEPTH = 4_000
        const val GROWTH_DEPTH = 1_000
        const val MAX_GROWTH = 2.2
        const val MAX_FLOOR_MULTIPLE = 2L
    }
}
