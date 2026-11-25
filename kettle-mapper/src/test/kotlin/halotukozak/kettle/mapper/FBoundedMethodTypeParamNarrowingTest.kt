package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.support.fileWith
import halotukozak.kettle.mapper.testing.shouldDeclareMethodNamed
import halotukozak.kettle.mapper.testing.shouldHaveNoMethodNamed
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.testing.shouldHaveSingleRefusal
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

private val PKG = NES("halotukozak.kettle.mapper.fbound")

/** Reference to the type parameter named [name] of an enclosing declaration. */
private fun tp(name: String): KTypeRef = KTypeRef.typeParameter(NES(name))

/**
 * Pins the boundary of the multi-bound self-referencing method type parameter shape. kotlinc erases such a
 * parameter to its first bound while dotc erases the intersection by its own rule, so only an owner whose
 * members get a facade forwarder (top-level and object functions) can reconcile the two descriptors; a class
 * member has no forwarder and stays refused.
 */
class FBoundedMethodTypeParamNarrowingTest {
    private fun fboundRefusals(result: halotukozak.kettle.mapper.MappedModule) = result.unsupported.filter {
        it.construct == UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER
    }

    @Test
    fun `a SINGLE-bound self-referencing method type parameter is SUPPORTED`() {
        // class Holder { fun <T : Comparable<T>> maxOf(a: T, b: T): T = a }
        val comparableOfT = KTypeRef(NES("kotlin"), NES("Comparable"), typeArguments = [tp("T")])
        val fn = KFunctionDecl(
            name = NES("maxOf"),
            returnType = tp("T"),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT])],
            valueParameters = [KValueParam(NES("a"), tp("T")), KValueParam(NES("b"), tp("T"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [fn],
        )

        val result = fileWith(PKG, decl).mapped()

        fboundRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
        classDef.shouldNotBeNull()
        val method = classDef.methods.single { it.name == NES("maxOf") }
        val typeParam = method.typeParams.single()
        typeParam.upperBound.simpleName shouldEqual NES("Comparable")
    }

    @Test
    fun `a MULTI-bound self-referencing top-level function type parameter is mapped with the Scala erasure recorded`() {
        val comparableOfT = KTypeRef(NES("kotlin"), NES("Comparable"), typeArguments = [tp("T")], isInterface = true)
        val serializable = KTypeRef(NES("java.io"), NES("Serializable"), isInterface = true)
        val fn = KFunctionDecl(
            name = NES("pick"),
            returnType = tp("T"),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT, serializable])],
            valueParameters = [KValueParam(NES("a"), tp("T"))],
        )

        val result = KModule([KFileDecl(PKG, NES("Tops.kt"), topLevelFunctions = [fn])]).mapped()

        fboundRefusals(result).shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("pick") }
        val typeParam = method.typeParams.single()
        typeParam.upperBound.simpleName shouldEqual NES("Comparable")
        typeParam.scalaErasure.shouldNotBeNull().simpleName shouldEqual NES("Serializable")
    }

    // KNOWN-GAP-UPSTREAM: Multi-bound self-referencing method type param refused; flips when scala/scala3#27176 is fixed upstream; https://github.com/scala/scala3/issues/27176
    @Test
    fun `a MULTI-bound self-referencing method type parameter of a class member is STILL refused`() {
        // class Holder { fun <T> pick(a: T): T where T : Comparable<T>, T : java.io.Serializable = a }
        val comparableOfT = KTypeRef(NES("kotlin"), NES("Comparable"), typeArguments = [tp("T")])
        val serializable = KTypeRef(NES("java.io"), NES("Serializable"))
        val fn = KFunctionDecl(
            name = NES("pick"),
            returnType = tp("T"),
            typeParameters = [KTypeParam(NES("T"), upperBounds = [comparableOfT, serializable])],
            valueParameters = [KValueParam(NES("a"), tp("T"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [fn],
        )

        val result = fileWith(PKG, decl).mapped()

        val refusal = result.unsupported shouldHaveSingleRefusal UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER
        refusal.declarationName shouldEqual NES("$PKG.Holder.pick.T")
        val classDef = result.units
            .single()
            .unit.classDef
        classDef.shouldNotBeNull()
        classDef.methods shouldHaveNoMethodNamed NES("pick")
    }

    @Test
    fun `a method type parameter bounded by an ordinary NON-self-referencing type is NOT refused`() {
        // interface Named; class Holder { fun <T : Named> greet(t: T): String = "" }
        val named = KTypeRef(PKG, NES("Named"))
        val fn = KFunctionDecl(
            name = NES("greet"),
            returnType = KTypeRef.STRING,
            typeParameters = [KTypeParam(NES("T"), upperBounds = [named])],
            valueParameters = [KValueParam(NES("t"), tp("T"))],
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [fn],
        )

        val result = fileWith(PKG, decl).mapped()

        fboundRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
        classDef.shouldNotBeNull()
        classDef.methods shouldDeclareMethodNamed NES("greet")
    }

    @Test
    fun `a SIBLING-bounded method type parameter (Arrow's Atomic update shape) is NOT refused`() {
        // class Holder { fun <V, U : V, R> update(v: V, u: U): R? = null }
        val fn = KFunctionDecl(
            name = NES("update"),
            returnType = tp("R").copy(isNullable = true),
            typeParameters = listOf(
                KTypeParam(NES("V")),
                KTypeParam(NES("U"), upperBounds = listOf(tp("V"))),
                KTypeParam(NES("R")),
            ),
            valueParameters = listOf(
                KValueParam(NES("v"), tp("V")),
                KValueParam(NES("u"), tp("U")),
            ),
        )
        val decl = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = listOf(fn),
        )

        val result = fileWith(PKG, decl).mapped()

        fboundRefusals(result).shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
        classDef.shouldNotBeNull()
        classDef.methods shouldDeclareMethodNamed NES("update")
    }
}
