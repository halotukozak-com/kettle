package dev.kettle.emitter.classfile

import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.scala3.Scala3SourceUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * [RuntimeBackingSpec.allFor] builds one root-direct [RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE] spec
 * for a value class carrying at least one member marked [dev.kettle.model.scala3.Scala3DefDef.valueClassMemberBridge]
 * (either shape), composing alongside an unchanged [RuntimeBackingKind.VALUE_CLASS] spec when the primary
 * constructor is public. The sidecar round-trips it losslessly.
 */
class ValueClassMemberBridgeRuntimeBackingTest {
    private val PKG = "kettle.sample"
    private val metersRef = KTypeRef(PKG, "Meters", isValueClass = true, valueClassUnderlying = KTypeRef("kotlin", "Double"))

    /** Builds a value class named Meters, with a Comparable<Meters> supertype when [withComparable]. */
    private fun mapMeters(
        visibility: KVisibility = KVisibility.INTERNAL,
        withComparable: Boolean = true,
        functions: (metersSelfRef: KTypeRef) -> List<KFunctionDecl> = { emptyList() },
    ): Scala3SourceUnit {
        val metersSelfRef = metersRef.copy(valueClassHasExtraSupertype = withComparable)
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = "Meters",
            kind = KDeclKind.CLASS,
            isValueClass = true,
            primaryConstructorVisibility = visibility,
            primaryConstructorParams = listOf(KValueParam("v", KTypeRef("kotlin", "Double"))),
            superInterfaces = if (withComparable) {
                listOf(KTypeRef("kotlin", "Comparable", typeArguments = listOf(metersSelfRef)))
            } else {
                emptyList()
            },
            functions = functions(metersSelfRef),
        )
        val file = KFileDecl(PKG, "Meters.kt", classes = listOf(meters))
        val mapped = KModule(listOf(file)).map()
        return mapped.units.single().unit
    }

    /** `plus(other: Meters): Meters` (twin=false), `scaled(factor: Int): Double` (twin=false),
     *  `compareTo(other: Meters): Int` (twin=true), `toString(): String` (twin=true), in declaration order. */
    private fun standardMembers(metersSelfRef: KTypeRef): List<KFunctionDecl> = listOf(
        KFunctionDecl(
            "plus",
            metersSelfRef,
            valueParameters = listOf(KValueParam("other", metersSelfRef)),
            hasDispatchableTwin = false,
        ),
        KFunctionDecl(
            "scaled",
            KTypeRef("kotlin", "Double"),
            valueParameters = listOf(KValueParam("factor", KTypeRef("kotlin", "Int"))),
            hasDispatchableTwin = false,
        ),
        KFunctionDecl(
            "compareTo",
            KTypeRef("kotlin", "Int"),
            valueParameters = listOf(KValueParam("other", metersSelfRef)),
            hasDispatchableTwin = true,
        ),
        KFunctionDecl(
            "toString",
            KTypeRef("kotlin", "String"),
            hasDispatchableTwin = true,
        ),
    )

    @Test
    fun `allFor builds one root-direct VALUE_CLASS_MEMBER_BRIDGE spec for both bridge shapes`() {
        val unit = mapMeters(visibility = KVisibility.INTERNAL, functions = ::standardMembers)
        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE }
        assertEquals("kettle/sample/Meters", spec.rootInternalName)
        assertEquals("", spec.moduleInternalName)
        assertEquals(
            listOf(
                RuntimeBackingSpec.ValueClassMemberBridge("plus", "(D)D", "kettle/sample/Meters", "plus", "v"),
                RuntimeBackingSpec.ValueClassMemberBridge("scaled", "(I)D", "kettle/sample/Meters", "scaled", "v"),
                RuntimeBackingSpec.ValueClassMemberBridge("compareTo", "(D)I", "kettle/sample/Meters", "compareTo", "v"),
            ),
            spec.valueClassMemberBridges,
        )
        assertTrue(
            spec.valueClassMemberBridges.none { it.name == "toString" },
            "toString has an unmangled dispatchable twin and must not be bridged: ${spec.valueClassMemberBridges}",
        )
    }

    @Test
    fun `a value class with only unmangled dispatchable members gets no VALUE_CLASS_MEMBER_BRIDGE spec`() {
        val unit = mapMeters(
            visibility = KVisibility.INTERNAL,
            withComparable = false,
            functions = {
                listOf(
                    KFunctionDecl("toString", KTypeRef("kotlin", "String"), hasDispatchableTwin = true),
                    KFunctionDecl("hashCode", KTypeRef("kotlin", "Int"), hasDispatchableTwin = true),
                    KFunctionDecl(
                        "equals",
                        KTypeRef("kotlin", "Boolean"),
                        valueParameters = listOf(KValueParam("other", KTypeRef("kotlin", "Any", isNullable = true))),
                        hasDispatchableTwin = true,
                    ),
                )
            },
        )
        assertNull(RuntimeBackingSpec.allFor(unit).firstOrNull { it.kind == RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE })
    }

    @Test
    fun `a public-constructor value class with a marked member gets both VALUE_CLASS and the member-bridge spec`() {
        val plusOnly: (KTypeRef) -> List<KFunctionDecl> = { self -> listOf(standardMembers(self)[0]) }
        val internalUnit = mapMeters(visibility = KVisibility.INTERNAL, functions = plusOnly)
        val publicUnit = mapMeters(visibility = KVisibility.PUBLIC, functions = plusOnly)

        val internalValueClassSpec = RuntimeBackingSpec.allFor(internalUnit)
            .singleOrNull { it.kind == RuntimeBackingKind.VALUE_CLASS }
        assertNull(internalValueClassSpec, "an internal-constructor value class must not get a VALUE_CLASS spec")

        val publicSpecs = RuntimeBackingSpec.allFor(publicUnit)
        val publicValueClassSpec = publicSpecs.single { it.kind == RuntimeBackingKind.VALUE_CLASS }
        assertEquals("kettle/sample/Meters\$", publicValueClassSpec.moduleInternalName)
        assertEquals(listOf(RuntimeBackingSpec.Accessor("v", "D")), publicValueClassSpec.accessors)

        val bridgeSpec = publicSpecs.single { it.kind == RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE }
        assertEquals(
            listOf(RuntimeBackingSpec.ValueClassMemberBridge("plus", "(D)D", "kettle/sample/Meters", "plus", "v")),
            bridgeSpec.valueClassMemberBridges,
        )
    }

    @Test
    fun `a VALUE_CLASS_MEMBER_BRIDGE spec round-trips through render and parse`() {
        val spec = RuntimeBackingSpec(
            kind = RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE,
            rootInternalName = "kettle/sample/Meters",
            moduleInternalName = "",
            simpleName = "Meters",
            valueClassMemberBridges = listOf(
                RuntimeBackingSpec.ValueClassMemberBridge("plus", "(D)D", "kettle/sample/Meters", "plus", "v"),
                RuntimeBackingSpec.ValueClassMemberBridge("scaled", "(I)D", "kettle/sample/Meters", "scaled", "v"),
                RuntimeBackingSpec.ValueClassMemberBridge("compareTo", "(D)I", "kettle/sample/Meters", "compareTo", "v"),
            ),
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }
}
