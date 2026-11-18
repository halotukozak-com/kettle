package halotukozak.kettle.emitter.pickle

import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import java.security.MessageDigest

/**
 * Pins the exact pickle bytes for owner-qualified shapes (nested objects, nested case-class companions and
 * nested type references), so a rewrite of the owner-chain encoding cannot change the output.
 */
class OwnerChainPickleStabilityTest {
    private val pkg = NES("kettle.sample")
    private val rootName = NES("Root")
    private val nestedName = NES("Nested")

    private fun sha256(unit: Scala3SourceUnit): String {
        val bytes = Scala3TreePickler(NameTableWriter()).pickle(unit)
        return MessageDigest.getInstance("SHA-256").digest(bytes).toHexString()
    }

    private fun standaloneChain(depth: Int): Scala3SourceUnit {
        var chain = Scala3ObjectDef(pkg, nestedName)
        repeat(depth - 1) { chain = Scala3ObjectDef(pkg, nestedName, nestedObjects = [chain]) }
        return Scala3ObjectUnit(pkg, rootName, objectDef = Scala3ObjectDef(pkg, rootName, nestedObjects = [chain]))
    }

    private fun caseClassChain(depth: Int): Scala3SourceUnit {
        val accessor = Scala3ValDef(NES("x"), Scala3TypeRef.INT)
        val nestedClass = Scala3ClassDef(
            packageName = pkg,
            simpleName = nestedName,
            classParent = Scala3TypeRef.OBJECT,
            kind = Scala3CaseClass(caseAccessors = [accessor]),
            ctorParams = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
            owner = Scala3TypeRef(pkg, rootName),
        )
        var chain = Scala3ObjectDef(pkg, nestedName)
        repeat(depth - 1) {
            chain = Scala3ObjectDef(pkg, nestedName, nestedClasses = [nestedClass], nestedObjects = [chain])
        }
        val root = Scala3ObjectDef(pkg, rootName, nestedClasses = [nestedClass], nestedObjects = [chain])
        return Scala3ObjectUnit(pkg, rootName, objectDef = root)
    }

    private fun nestedTypeValue(depth: Int): Scala3SourceUnit {
        var ref: Scala3TypeRef = Scala3TypeRef.TopLevel(pkg, NES("Outer"))
        repeat(depth) { ref = Scala3TypeRef.Nested(ref, NES("Inner")) }
        val holder = Scala3ClassDef(
            pkg,
            NES("Holder"),
            classParent = Scala3TypeRef.OBJECT,
            values = [Scala3ValDef(NES("x"), ref)],
        )
        return Scala3ClassUnit(pkg, NES("Holder"), classDef = holder)
    }

    @Test
    fun `owner-qualified pickles keep their exact bytes`() {
        val actual = sortedMapOf(
            "standalone1" to sha256(standaloneChain(1)),
            "standalone3" to sha256(standaloneChain(3)),
            "standalone40" to sha256(standaloneChain(40)),
            "caseClass1" to sha256(caseClassChain(1)),
            "caseClass6" to sha256(caseClassChain(6)),
            "nestedType1" to sha256(nestedTypeValue(1)),
            "nestedType4" to sha256(nestedTypeValue(4)),
            "nestedType40" to sha256(nestedTypeValue(40)),
        )
        actual shouldEqual EXPECTED
    }

    private companion object {
        val EXPECTED: Map<String, String> = mapOf(
            "caseClass1" to "d57adc57c17d985cbd33b1f8b71f17b9d208a258bfa2800975b28f6e5c49b208",
            "caseClass6" to "7eb3ab62d1ceea269e04a7f62c0a3a412be6f34db8bebadb4046f633a717cd73",
            "nestedType1" to "9b1ae7f7fa5f986248e91d8c818a7bed316befee93bfce0819f78b194bc98157",
            "nestedType4" to "b546b350af1d9545a1ff7370bcc0ee95500078c838bd8a53d7a1deb397dbb00e",
            "nestedType40" to "fa13ba59c6388abd61bbd32d269f58a4a1481008dd5f243a45815315db4ac1af",
            "standalone1" to "a45ba1f6a0af28c07db51e0ec5a1849e0014c645865f6a8a4760c84d7c75369e",
            "standalone3" to "3d23947f2b09fbd7ea03cdc31a4cc6815284a07080a49d541d03338ded9a2bc5",
            "standalone40" to "596594572f39257608528ee91fc4f8d600d8d2b3f72d71a989fa5faa86112bad",
        )
    }
}
