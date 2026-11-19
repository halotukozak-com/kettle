package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.support.mapOne
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KClassShape
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.nested")

/**
 * A synthesized `copy` of a nested data class must return the owner-qualified class type, the same path
 * the class itself and its companion are hosted under; a package-qualified result names a class that does
 * not exist, so scalac cannot find `copy` on the inferred type.
 */
class NestedClassShapeAcceptanceTest {
    private val hostRef = Scala3TypeRef(PKG, NES("Host"))

    private fun dataDecl(name: String, typeParameters: List<KTypeParam> = []): KClassDecl = KClassDecl(
        packageName = PKG,
        simpleName = NES(name),
        shape = KPlainClass(isData = true),
        primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        typeParameters = typeParameters,
    )

    private fun hostWith(shape: KClassShape, nested: List<KClassDecl>): Scala3ObjectDef {
        val host = KClassDecl(packageName = PKG, simpleName = NES("Host"), shape = shape, nested = nested)
        return fileWith(PKG, host)
            .mapped()
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
    }

    private fun Scala3ObjectDef.nestedClass(name: String): Scala3ClassDef =
        nestedClasses.single { it.simpleName == NES(name) }

    private fun Scala3ClassDef.copyResultTypes(): List<Scala3TypeRef> =
        methods.filter { it.name == NES("copy") }.map { it.returnType }

    private fun Scala3ClassDef.shouldCopyTo(expected: Scala3TypeRef) {
        val results = copyResultTypes()
        results.shouldNotBeEmpty()
        results.forEach { it shouldEqual expected }
    }

    @Test
    fun `a data class nested in a class copies to the owner-qualified class type`() {
        val item = hostWith(KPlainClass(), [dataDecl("Item")]).nestedClass("Item")

        item.shouldCopyTo(Scala3TypeRef(null, NES("Item"), owner = hostRef))
    }

    @Test
    fun `a data class nested in an object copies to the owner-qualified class type`() {
        val item = hostWith(KObject(), [dataDecl("Item")]).nestedClass("Item")

        item.shouldCopyTo(Scala3TypeRef(null, NES("Item"), owner = hostRef))
    }

    @Test
    fun `a generic nested data class copies to the applied owner-qualified class type`() {
        val generic = dataDecl("Item", typeParameters = [KTypeParam(NES("A"))])
        val item = hostWith(KPlainClass(), [generic]).nestedClass("Item")

        item.shouldCopyTo(
            Scala3TypeRef(null, NES("Item"), typeArguments = [Scala3TypeRef.typeParam(NES("A"))], owner = hostRef),
        )
    }

    @Test
    fun `a data class nested two levels deep copies to the full owner path`() {
        val mid =
            KClassDecl(packageName = PKG, simpleName = NES("Mid"), shape = KPlainClass(), nested = [dataDecl("Leaf")])
        val midCompanion = hostWith(KPlainClass(), [mid]).nestedObjects.single { it.simpleName == NES("Mid") }

        val midRef = Scala3TypeRef(null, NES("Mid"), owner = hostRef)
        midCompanion.nestedClass("Leaf").shouldCopyTo(Scala3TypeRef(null, NES("Leaf"), owner = midRef))
    }

    @Test
    fun `a top-level data class keeps the package-qualified copy type`() {
        val classDef = mapOne(PKG, dataDecl("Plain")).classDef.shouldNotBeNull()

        classDef.shouldCopyTo(Scala3TypeRef.inPackage(PKG, NES("Plain")))
        classDef.owner shouldEqual null
    }
}
