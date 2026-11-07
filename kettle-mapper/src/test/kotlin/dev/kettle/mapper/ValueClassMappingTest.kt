package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KEnumClass
import dev.kettle.model.intermediate.KEnumEntry
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValueClassConstructor
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * A top-level Kotlin function taking/returning a table-stakes `@JvmInline value class` (single
 * primitive/`String` field, direct non-nullable position) erases the value-class reference to its
 * underlying type in the emitted `Scala3DefDef` and flags `valueClassMangledHost`. Every other value-class
 * shape stays refused with a located diagnostic, unchanged.
 */
class ValueClassMappingTest {
    private val metersRef =
        KTypeRef(PKG, NES("Meters"), isValueClass = true, valueClassUnderlying = KTypeRef.DOUBLE)
    private val nameRef =
        KTypeRef(PKG, NES("Name"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)

    // A trivial always-supported sibling so the module still emits a unit even when every value-class
    // function under test is refused.
    private val sanity = KFunctionDecl(
        NES("sanity"),
        KTypeRef.INT,
        valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
    )

    private fun mapTopLevel(vararg fns: KFunctionDecl) = KModule(
        [
            KFileDecl(
                PKG,
                NES("VC.kt"),
                topLevelFunctions = fns.toList() + sanity,
            ),
        ],
    ).mapped()

    @Test
    fun `stretch(Meters) Meters erases both param and return to Double and flags the mangled host`() {
        val result =
            mapTopLevel(KFunctionDecl(NES("stretch"), metersRef, valueParameters = [KValueParam(NES("m"), metersRef)]))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("stretch") }
        assertEquals(listOf(Scala3TypeRef.DOUBLE), method.params.map { it.type })
        assertEquals(Scala3TypeRef.DOUBLE, method.returnType)
        assertTrue(method.valueClassMangledHost, "stretch must flag valueClassMangledHost")
    }

    @Test
    fun `raw(Meters) Double erases the param, keeps the ordinary return, still flags the mangled host`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("raw"),
                KTypeRef.DOUBLE,
                valueParameters = [KValueParam(NES("m"), metersRef)],
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("raw") }
        assertEquals(listOf(Scala3TypeRef.DOUBLE), method.params.map { it.type })
        assertEquals(Scala3TypeRef.DOUBLE, method.returnType)
        assertTrue(method.valueClassMangledHost)
    }

    @Test
    fun `a String-underlying value class round-trips through the mapper`() {
        val result =
            mapTopLevel(KFunctionDecl(NES("greet"), nameRef, valueParameters = [KValueParam(NES("n"), nameRef)]))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("greet") }
        val stringRef = KTypeRef.STRING.toScala3()
        assertEquals(listOf(stringRef), method.params.map { it.type })
        assertEquals(stringRef, method.returnType)
        assertTrue(method.valueClassMangledHost)
    }

    @Test
    fun `an ordinary function is untouched - valueClassMangledHost stays false`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("plainAdd"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT),
                    KValueParam(NES("b"), KTypeRef.INT),
                ],
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("plainAdd") }
        assertFalse(method.valueClassMangledHost)
    }

    @Test
    fun `a value class at a generic position is now representable, once it derives as a real class`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("inList"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(
                        NES("xs"),
                        KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [metersRef]),
                    ),
                ],
            ),
        )
        assertTrue(
            result.diagnostics.none { it.contains("inList") },
            "inList must not be refused: ${result.diagnostics}",
        )
        assertTrue(
            result.units
                .single()
                .unit.objectDef!!
                .methods
                .any { it.name == NES("inList") },
        )
    }

    @Test
    fun `a nullable value class is now representable, once it derives as a real class`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("boxNullable"),
                metersRef.copy(isNullable = true),
                valueParameters = [KValueParam(NES("m"), metersRef.copy(isNullable = true))],
            ),
        )
        assertTrue(
            result.diagnostics.none { it.contains("boxNullable") },
            "boxNullable must not be refused: ${result.diagnostics}",
        )
    }

    private val innerRef = KTypeRef(PKG, NES("Inner"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
    private val outerRef = KTypeRef(PKG, NES("Outer"), isValueClass = true, valueClassUnderlying = innerRef)
    private val outer2Ref = KTypeRef(PKG, NES("Outer2"), isValueClass = true, valueClassUnderlying = outerRef)

    @Test
    fun `a two-level nested value class at a direct position round-trips through the underlying Int`() {
        val result = mapTopLevel(
            KFunctionDecl(NES("wrap"), outerRef, valueParameters = [KValueParam(NES("x"), outerRef)]),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("wrap") }
        val intRef = KTypeRef.INT.toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        assertTrue(method.valueClassMangledHost, "wrap must flag valueClassMangledHost")
    }

    @Test
    fun `a three-level nested value class at a direct position round-trips through the underlying Int`() {
        val result = mapTopLevel(
            KFunctionDecl(NES("wrap2"), outer2Ref, valueParameters = [KValueParam(NES("x"), outer2Ref)]),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("wrap2") }
        val intRef = KTypeRef.INT.toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        assertTrue(method.valueClassMangledHost, "wrap2 must flag valueClassMangledHost")
    }

    @Test
    fun `a nested value class with an interface-implementing intermediate level erases to the root Int at a direct position`() {
        val comparableInnerRef = innerRef.copy(valueClassHasExtraSupertype = true)
        val outerOverComparableInner = KTypeRef(
            PKG,
            NES("OuterOverComparableInner"),
            isValueClass = true,
            valueClassUnderlying = comparableInnerRef,
        )
        val result = mapTopLevel(
            KFunctionDecl(
                NES("wrapIface"),
                outerOverComparableInner,
                valueParameters = [KValueParam(NES("x"), outerOverComparableInner)],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("wrapIface") }
        val intRef = KTypeRef.INT.toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        assertTrue(method.valueClassMangledHost, "wrapIface must flag valueClassMangledHost")
    }

    @Test
    fun `a nested value class's companion apply takes the chain's flattened root type`() {
        val intRef = KTypeRef.INT.toScala3()
        for (inner in [innerRef, innerRef.copy(valueClassHasExtraSupertype = true)]) {
            val outer = KClassDecl(
                packageName = PKG,
                simpleName = NES("Outer"),
                shape = KPlainClass(isValueClass = true),
                primaryConstructorParams = [KValueParam(NES("i"), inner)],
            )
            val result = mapModuleWithClass(outer)
            assertTrue(result.diagnostics.isEmpty(), "Outer must derive with zero diagnostics: ${result.diagnostics}")
            val applyMember = result.units
                .single()
                .unit.objectDef!!
                .methods
                .single { it.name == NES("apply") }
            assertEquals(
                listOf(intRef),
                applyMember.params.map { it.type },
                "apply must take the flattened root Int, not Inner",
            )
        }
    }

    @Test
    fun `a value-class function with a default parameter is a documented refused gap`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("scaled"),
                metersRef,
                valueParameters = [
                    KValueParam(NES("m"), metersRef),
                    KValueParam(NES("by"), KTypeRef.DOUBLE, hasDefault = true),
                ],
            ),
        )
        assertTrue(
            result.diagnostics.any { it.contains("scaled") && it.contains("FUTURE-05") },
            "a value-class fun with a default param must be refused with a FUTURE-05 diagnostic: ${result.diagnostics}",
        )
    }

    @Test
    fun `a value-class param with a kotlin Any return maps -- the param erases, the return stays Any`() {
        val anyRef = KTypeRef.ANY
        val result =
            mapTopLevel(KFunctionDecl(NES("asAny"), anyRef, valueParameters = [KValueParam(NES("m"), metersRef)]))
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("asAny") }
        assertEquals(listOf(KTypeRef.DOUBLE.toScala3()), method.params.map { it.type })
        assertEquals(anyRef.toScala3(), method.returnType)
        assertTrue(method.valueClassMangledHost, "asAny must flag valueClassMangledHost")
    }

    @Test
    fun `a value-class param with a bare type-parameter return stays refused`() {
        val tRef = KTypeRef(packageName = null, simpleName = NES("T"), isTypeParameterRef = true)
        val result = mapTopLevel(
            KFunctionDecl(
                NES("asT"),
                tRef,
                typeParameters = [KTypeParam(NES("T"))],
                valueParameters = [KValueParam(NES("m"), metersRef)],
            ),
        )
        assertTrue(
            result.diagnostics.any { it.contains("asT") && it.contains("FUTURE-05") },
            "asT must stay refused: ${result.diagnostics}",
        )
    }

    // Property and primary-constructor-parameter positions: a table-stakes value class erases to its
    // underlying type everywhere KFunctionDecl.map already does, EXCEPT a value class's own ctor
    // param/property -- mapValueClassCompanion needs that one unerased.

    @Test
    fun `a value-class-typed class property erases to its underlying type`() {
        val doubleRef = KTypeRef.DOUBLE.toScala3()
        val box = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("m"), metersRef)],
            properties = [
                KPropertyDecl(NES("m"), metersRef),
                KPropertyDecl(NES("mutM"), metersRef, isMutable = true),
            ],
        )
        val result = mapModuleWithClass(box)
        assertTrue(result.diagnostics.isEmpty(), "Box must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertEquals(doubleRef, classDef.ctorParams.single().type)
        assertEquals(listOf(doubleRef, doubleRef), classDef.values.map { it.type })
    }

    @Test
    fun `a value-class-typed enum constructor parameter and property erase to the underlying type`() {
        val doubleRef = KTypeRef.DOUBLE.toScala3()
        val lane = KClassDecl(
            packageName = PKG,
            simpleName = NES("Lane"),
            shape = KEnumClass(entries = [KEnumEntry(NES("A"))]),
            primaryConstructorParams = [KValueParam(NES("w"), metersRef)],
            properties = [KPropertyDecl(NES("w"), metersRef)],
        )
        val result = mapModuleWithClass(lane)
        assertTrue(result.diagnostics.isEmpty(), "Lane must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertEquals(doubleRef, classDef.ctorParams.single().type)
        assertEquals(listOf(doubleRef), classDef.values.map { it.type })
    }

    @Test
    fun `a value class's own value-class-typed constructor parameter stays unerased`() {
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("i"), innerRef)),
            properties = listOf(KPropertyDecl(NES("i"), innerRef)),
        )
        val result = mapModuleWithClass(outer)
        assertTrue(result.diagnostics.isEmpty(), "Outer must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertEquals(innerRef.toScala3(), classDef.ctorParams.single().type)
        assertEquals(innerRef.toScala3(), classDef.values.single().type)
    }

    // valueClassErasedCtor: the marker ClassFileEditor/ValueClassErasureBridgeRuntimeBacking reads
    // to widen kotlinc's hidden erased-ctor constructor. Set only when an ORDINARY class's own primary
    // constructor erased a value-class parameter -- never for a value class's own ctor param (always
    // unerased) and never for an enum (mapEnumClass never sets it at all).

    @Test
    fun `a class with a value-class-typed ctor param flags valueClassErasedCtor`() {
        val box = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("m"), metersRef)],
            properties = [KPropertyDecl(NES("m"), metersRef)],
        )
        val result = mapModuleWithClass(box)
        assertTrue(result.diagnostics.isEmpty(), "Box must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.valueClassErasedCtor, "Box must flag valueClassErasedCtor")
    }

    @Test
    fun `an ordinary class with no value-class ctor param keeps valueClassErasedCtor false`() {
        val plain = KClassDecl(
            packageName = PKG,
            simpleName = NES("Plain"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("n"), KTypeRef.INT)],
        )
        val result = mapModuleWithClass(plain)
        assertTrue(result.diagnostics.isEmpty(), "Plain must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertFalse(classDef.valueClassErasedCtor, "Plain must keep valueClassErasedCtor false")
    }

    @Test
    fun `a value class's own value-class-typed ctor param keeps valueClassErasedCtor false`() {
        val outer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Outer"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("i"), innerRef)),
            properties = listOf(KPropertyDecl(NES("i"), innerRef)),
        )
        val result = mapModuleWithClass(outer)
        assertTrue(result.diagnostics.isEmpty(), "Outer must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertFalse(
            classDef.valueClassErasedCtor,
            "a value class's own ctor param stays unerased, so the flag stays false",
        )
    }

    @Test
    fun `an enum with a value-class-typed ctor param keeps valueClassErasedCtor false -- mapEnumClass never sets it`() {
        val lane = KClassDecl(
            packageName = PKG,
            simpleName = NES("Lane"),
            shape = KEnumClass(entries = listOf(KEnumEntry(NES("A")))),
            primaryConstructorParams = listOf(KValueParam(NES("w"), metersRef)),
            properties = listOf(KPropertyDecl(NES("w"), metersRef)),
        )
        val result = mapModuleWithClass(lane)
        assertTrue(result.diagnostics.isEmpty(), "Lane must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertFalse(classDef.valueClassErasedCtor, "mapEnumClass never sets valueClassErasedCtor")
    }

    @Test
    fun `a nullable value-class-typed class property stays a boxed value-class reference`() {
        val box = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            properties = listOf(KPropertyDecl(NES("om"), metersRef.copy(isNullable = true))),
        )
        val result = mapModuleWithClass(box)
        assertTrue(result.diagnostics.isEmpty(), "Box must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertEquals(metersRef.toScala3(), classDef.values.single().type)
    }

    // Class-level derivation: a KClassDecl with isValueClass=true now derives as a real Scala3ClassDef
    // instead of hitting the blanket class-level refuse.

    private fun mapModuleWithClass(vararg classes: KClassDecl) =
        KModule(listOf(KFileDecl(PKG, NES("VC.kt"), classes = classes.toList()))).mapped()

    @Test
    fun `an interface-implementing value class derives -- compareTo and plus both ship marked for a member bridge`() {
        val metersSelfRef = metersRef.copy(valueClassHasExtraSupertype = true)
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            superInterfaces = listOf(KTypeRef(NES("kotlin"), NES("Comparable"), typeArguments = listOf(metersSelfRef))),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("compareTo"),
                    KTypeRef.INT,
                    valueParameters = listOf(KValueParam(NES("other"), metersSelfRef)),
                    hasDispatchableTwin = true,
                ),
                KFunctionDecl(
                    NES("plus"),
                    metersSelfRef,
                    valueParameters = listOf(KValueParam(NES("other"), metersSelfRef)),
                    hasDispatchableTwin = false,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)
        assertTrue(
            result.diagnostics.none {
                it.contains("plus") || it.contains("compareTo") || it.contains("VALCLASS-07")
            },
            "neither plus nor compareTo should be refused: ${result.diagnostics}",
        )
        assertTrue(
            result.diagnostics.none { it.contains("Meters") && it.contains("FUTURE-05") },
            "Meters itself must NOT be class-level refused: ${result.diagnostics}",
        )
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isAbstract, "a derived value class must be abstract -- no public constructor")
        val doubleRef = KTypeRef.DOUBLE.toScala3()
        val intRef = KTypeRef.INT.toScala3()
        val plus = classDef.methods.single { it.name == NES("plus") }
        assertTrue(plus.valueClassMemberBridge, "plus (shape 1) must be marked valueClassMemberBridge")
        assertEquals(listOf(doubleRef), plus.params.map { it.type })
        assertEquals(doubleRef, plus.returnType)
        val compareTo = classDef.methods.single { it.name == NES("compareTo") }
        assertTrue(compareTo.valueClassMemberBridge, "compareTo (shape 2) must be marked valueClassMemberBridge")
        assertEquals(listOf(doubleRef), compareTo.params.map { it.type })
        assertEquals(intRef, compareTo.returnType)
        assertEquals(1, classDef.traitParents.size)
        assertEquals(NES("Comparable"), classDef.traitParents.single().simpleName)
    }

    @Test
    fun `a static-only member with two value-class params and a different value-class return is marked and erased`() {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("between"),
                    nameRef,
                    valueParameters = listOf(KValueParam(NES("low"), metersRef), KValueParam(NES("high"), metersRef)),
                    hasDispatchableTwin = false,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        val between = classDef.methods.single { it.name == NES("between") }
        assertTrue(between.valueClassMemberBridge, "between must be marked valueClassMemberBridge")
        val doubleRef = KTypeRef.DOUBLE.toScala3()
        val stringRef = KTypeRef.STRING.toScala3()
        assertEquals(listOf(doubleRef, doubleRef), between.params.map { it.type })
        assertEquals(stringRef, between.returnType)
    }

    @Test
    fun `a static-only member with no value class in its own signature is marked`() {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("scaled"),
                    KTypeRef.DOUBLE,
                    valueParameters = listOf(KValueParam(NES("factor"), KTypeRef.INT)),
                    hasDispatchableTwin = false,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        val scaled = classDef.methods.single { it.name == NES("scaled") }
        assertTrue(scaled.valueClassMemberBridge, "scaled must be marked valueClassMemberBridge")
        assertEquals(listOf(KTypeRef.INT.toScala3()), scaled.params.map { it.type })
        assertEquals(KTypeRef.DOUBLE.toScala3(), scaled.returnType)
    }

    @Test
    fun `dispatchable value-class members with no value-class-typed own position stay unmarked`() {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("equals"),
                    KTypeRef.BOOLEAN,
                    valueParameters = listOf(
                        KValueParam(
                            NES("other"),
                            KTypeRef(NES("kotlin"), NES("Any"), isNullable = true),
                        ),
                    ),
                    hasDispatchableTwin = true,
                ),
                KFunctionDecl(
                    NES("hashCode"),
                    KTypeRef.INT,
                    hasDispatchableTwin = true,
                ),
                KFunctionDecl(
                    NES("toString"),
                    KTypeRef.STRING,
                    hasDispatchableTwin = true,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertFalse(
            classDef.methods.single { it.name == NES("equals") }.valueClassMemberBridge,
            "equals must stay unmarked",
        )
        assertFalse(
            classDef.methods.single { it.name == NES("hashCode") }.valueClassMemberBridge,
            "hashCode must stay unmarked",
        )
        assertFalse(
            classDef.methods.single { it.name == NES("toString") }.valueClassMemberBridge,
            "toString must stay unmarked",
        )
    }

    @Test
    fun `every non-value-class function keeps valueClassMemberBridge false`() {
        val topLevelResult = mapTopLevel(
            KFunctionDecl(
                NES("measure"),
                KTypeRef.DOUBLE,
                valueParameters = listOf(KValueParam(NES("m"), metersRef)),
            ),
        )
        val topLevelMethod = topLevelResult.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("measure") }
        assertFalse(topLevelMethod.valueClassMemberBridge, "a top-level function must stay unmarked")

        val ordinary = KClassDecl(
            packageName = PKG,
            simpleName = NES("Ordinary"),
            shape = KPlainClass(),
            functions = listOf(
                KFunctionDecl(
                    NES("measure"),
                    KTypeRef.DOUBLE,
                    valueParameters = listOf(KValueParam(NES("m"), metersRef)),
                ),
            ),
        )
        val classResult = mapModuleWithClass(ordinary)
        val classMethod = classResult.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == NES("measure") }
        assertFalse(classMethod.valueClassMemberBridge, "an ordinary class's member must stay unmarked")
    }

    // Task 2: shapes the member bridge cannot soundly cover stay refused per-member, for both shapes; a
    // sibling bridgeable/dispatchable member in the same class is unaffected.

    @Test
    fun `shape-1 residual value-class member shapes stay refused, per-member, with a shape-specific reason -- a sibling bridgeable member still ships marked`() {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("plus"),
                    metersRef,
                    valueParameters = listOf(KValueParam(NES("other"), metersRef)),
                    hasDispatchableTwin = false,
                ),
                KFunctionDecl(
                    NES("scaled"),
                    KTypeRef.DOUBLE,
                    valueParameters = listOf(KValueParam(NES("factor"), KTypeRef.INT, hasDefault = true)),
                    hasDispatchableTwin = false,
                ),
                KFunctionDecl(
                    NES("sum"),
                    KTypeRef.DOUBLE,
                    valueParameters = listOf(
                        KValueParam(
                            NES("xs"),
                            KTypeRef(NES("kotlin"), NES("DoubleArray")),
                            varargElementType = KTypeRef.DOUBLE,
                        ),
                    ),
                    hasDispatchableTwin = false,
                ),
                KFunctionDecl(
                    NES("ping"),
                    KTypeRef.INT,
                    isSuspend = true,
                    hasDispatchableTwin = false,
                ),
                KFunctionDecl(
                    NES("scaleBy"),
                    KTypeRef.DOUBLE,
                    extensionReceiver = KValueParam(NES("receiver"), KTypeRef.INT),
                    hasDispatchableTwin = false,
                ),
                KFunctionDecl(
                    NES("withContext"),
                    KTypeRef.INT,
                    contextParameters = listOf(KValueParam(NES("ctx"), KTypeRef.STRING)),
                    hasDispatchableTwin = false,
                ),
                KFunctionDecl(
                    NES("attempt"),
                    resultRef(KTypeRef.INT),
                    hasDispatchableTwin = false,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)

        fun reasonFor(memberName: String) = result.diagnostics.single {
            it.contains(memberName) &&
                it.contains("VALCLASS-07")
        }

        assertTrue(reasonFor("scaled").contains("default-valued parameter"))
        assertTrue(reasonFor("sum").contains("vararg parameter"))
        assertTrue(reasonFor("ping").contains("suspend"))
        assertTrue(reasonFor("scaleBy").contains("extension receiver"))
        assertTrue(reasonFor("withContext").contains("context parameter"))
        assertTrue(reasonFor("attempt").contains("kotlin.Result"))

        val classDef = result.units
            .single()
            .unit.classDef!!
        listOf("scaled", "sum", "ping", "scaleBy", "withContext", "attempt").forEach { refusedName ->
            assertTrue(classDef.methods.none { it.name == NES(refusedName) }, "$refusedName must not be emitted")
        }
        val plus = classDef.methods.single { it.name == NES("plus") }
        assertTrue(plus.valueClassMemberBridge, "plus must still ship marked as a sibling bridgeable member")
    }

    @Test
    fun `shape-2 residual value-class member shapes stay refused, per-member, with a name-mangled reason -- a sibling dispatchable member still ships marked`() {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("compareTo"),
                    KTypeRef.INT,
                    valueParameters = listOf(KValueParam(NES("other"), metersRef)),
                    hasDispatchableTwin = true,
                ),
                KFunctionDecl(
                    NES("combine"),
                    KTypeRef.INT,
                    valueParameters = listOf(
                        KValueParam(NES("other"), metersRef),
                        KValueParam(
                            NES("tags"),
                            KTypeRef(NES("kotlin"), NES("Array"), typeArguments = listOf(KTypeRef.STRING)),
                            varargElementType = KTypeRef.STRING,
                        ),
                    ),
                    hasDispatchableTwin = true,
                ),
                KFunctionDecl(
                    NES("rank"),
                    KTypeRef.INT,
                    valueParameters = listOf(KValueParam(NES("other"), metersRef)),
                    contextParameters = listOf(KValueParam(NES("ctx"), KTypeRef.STRING)),
                    hasDispatchableTwin = true,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)

        val combineDiag = result.diagnostics.single { it.contains("combine") && it.contains("VALCLASS-07") }
        assertTrue(combineDiag.contains("name-mangled"))
        assertTrue(combineDiag.contains("vararg parameter"))

        val rankDiag = result.diagnostics.single { it.contains("rank") && it.contains("VALCLASS-07") }
        assertTrue(rankDiag.contains("name-mangled"))
        assertTrue(rankDiag.contains("context parameter"))

        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.methods.none { it.name == NES("combine") })
        assertTrue(classDef.methods.none { it.name == NES("rank") })
        val compareTo = classDef.methods.single { it.name == NES("compareTo") }
        assertTrue(
            compareTo.valueClassMemberBridge,
            "compareTo must still ship marked as a sibling dispatchable member",
        )
    }

    @Test
    fun `a static-only operator member ships as a bridge-marked plain method with no operator alias`() {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("get"),
                    KTypeRef.DOUBLE,
                    valueParameters = listOf(KValueParam(NES("i"), KTypeRef.INT)),
                    isOperator = true,
                    hasDispatchableTwin = false,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        val get = classDef.methods.single { it.name == NES("get") }
        assertTrue(get.valueClassMemberBridge)
        assertTrue(
            classDef.methods.none { it.name == NES("apply") },
            "no operator alias must target a bridge-only method",
        )
    }

    @Test
    fun `a name-mangled dispatchable operator member ships as a bridge-marked plain method with no operator alias`() {
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.DOUBLE)),
            functions = listOf(
                KFunctionDecl(
                    NES("get"),
                    KTypeRef.DOUBLE,
                    valueParameters = listOf(KValueParam(NES("other"), metersRef)),
                    isOperator = true,
                    hasDispatchableTwin = true,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        val get = classDef.methods.single { it.name == NES("get") }
        assertTrue(get.valueClassMemberBridge)
        assertTrue(
            classDef.methods.none { it.name == NES("apply") },
            "no operator alias must target a bridge-only method",
        )
    }

    @Test
    fun `a plain wrapper value class with no interface derives with zero own-member refusals`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("value"), KTypeRef.STRING)),
        )
        val result = mapModuleWithClass(userId)
        assertTrue(result.diagnostics.isEmpty(), "UserId must derive with zero diagnostics: ${result.diagnostics}")
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isAbstract)
        assertTrue(classDef.methods.isEmpty())
    }

    @Test
    fun `a value class declaring its own type parameter is refused at the class level`() {
        val box = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(isValueClass = true),
            typeParameters = listOf(KTypeParam(NES("T"))),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.typeParameter(NES("T")))),
        )
        val result = mapModuleWithClass(box)
        assertTrue(
            result.diagnostics.any { it.contains("Box") && it.contains("FUTURE-05") },
            "a generic value class must be refused at the class level: ${result.diagnostics}",
        )
        assertTrue(result.units.isEmpty(), "Box must not be emitted at all")
    }

    @Test
    fun `kotlin Result itself derives as a real class with zero class-level diagnostic`() {
        val result = KClassDecl(
            packageName = NES("kotlin"),
            simpleName = NES("Result"),
            shape = KPlainClass(isValueClass = true),
            typeParameters = listOf(KTypeParam(NES("T"))),
            primaryConstructorVisibility = KVisibility.PRIVATE,
            primaryConstructorParams = listOf(
                KValueParam(
                    NES("value"),
                    KTypeRef(NES("kotlin"), NES("Any"), isNullable = true),
                ),
            ),
        )
        val mapped = mapModuleWithClass(result)
        assertTrue(
            mapped.diagnostics.none { it.contains("kotlin.Result") && it.contains("VALUE_CLASS") },
            "kotlin.Result must not be class-level refused: ${mapped.diagnostics}",
        )
        val classDef = mapped.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isAbstract, "kotlin.Result must still derive forced-abstract")
        // Construction still correctly declines via the pre-existing not-public-constructor path -- Result's
        // real primary constructor is private, unrelated to this plan's class-level relaxation.
        assertTrue(
            mapped.diagnostics.any { it.contains("kotlin.Result") && it.contains("not public") },
            "construction must still decline via the not-public-constructor diagnostic: ${mapped.diagnostics}",
        )
        val objectDef = mapped.units
            .single()
            .unit.objectDef
        assertTrue(
            objectDef == null || objectDef.methods.none { it.name == NES("apply") },
            "kotlin.Result's companion must NOT get a synthesized apply -- its constructor is private",
        )
    }

    @Test
    fun `a different generic value class still refuses at the class level -- narrow-scoping guard`() {
        // Regression: the kotlin.Result class-level relaxation is scoped to its own fullName, not
        // generalized to any value class declaring its own type parameter.
        val box = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(isValueClass = true),
            typeParameters = [KTypeParam(NES("T"))],
            primaryConstructorParams = [KValueParam(NES("v"), KTypeRef.typeParameter(NES("T")))],
        )
        val result = mapModuleWithClass(box)
        assertTrue(
            result.diagnostics.any { it.contains("Box") && it.contains("FUTURE-05") },
            "a non-Result generic value class must still be refused at the class level: ${result.diagnostics}",
        )
        assertTrue(result.units.isEmpty(), "Box must not be emitted at all")
    }

    // Construction: a public-primary-constructor value class gets a synthesized companion `apply`
    // forwarding entry point; a non-public one gets none, plus a located diagnostic.

    @Test
    fun `a public-constructor value class gets a synthesized companion apply`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val result = mapModuleWithClass(userId)
        assertTrue(result.diagnostics.isEmpty(), "UserId must derive with zero diagnostics: ${result.diagnostics}")
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef != null, "UserId must get a synthesized companion")
        val applyMember = objectDef!!.methods.singleOrNull { it.name == NES("apply") }
        assertTrue(applyMember != null, "UserId's companion must declare an apply member")
        assertTrue(
            applyMember!!.synthesis is Scala3ValueClassConstructor,
            "the synthesized apply must be marked with a Scala3ValueClassConstructor synthesis",
        )
        assertEquals(1, applyMember.params.size)
        assertEquals(NES("UserId"), applyMember.returnType.simpleName)
    }

    @Test
    fun `an internal-constructor value class gets no companion apply and a located construction-refuse diagnostic`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = KVisibility.INTERNAL,
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val result = mapModuleWithClass(userId)
        assertTrue(
            result.diagnostics.any { it.contains("UserId") && it.contains("not public") },
            "a non-public-constructor value class must be refused for construction: ${result.diagnostics}",
        )
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(
            objectDef == null || objectDef.methods.none { it.name == NES("apply") },
            "UserId's companion must NOT declare an apply member when its constructor is not public",
        )
        val classDef = result.units
            .single()
            .unit.classDef!!
        assertTrue(classDef.isAbstract, "UserId itself must still derive and ship")
    }

    @Test
    fun `a private-constructor value class with an existing companion member keeps that member and gets no apply`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = KVisibility.PRIVATE,
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
            nested = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Companion"),
                    shape = KObject(isCompanion = true),
                    functions = [
                        KFunctionDecl(NES("describe"), KTypeRef.STRING),
                    ],
                ),
            ],
        )
        val result = mapModuleWithClass(userId)
        assertTrue(
            result.diagnostics.any { it.contains("UserId") && it.contains("not public") },
            "a non-public-constructor value class must be refused for construction: ${result.diagnostics}",
        )
        val objectDef = result.units
            .single()
            .unit.objectDef
        assertTrue(objectDef != null, "the existing companion must still be mapped")
        assertTrue(
            objectDef!!.methods.none { it.name == NES("apply") },
            "no apply must be synthesized for a non-public-constructor value class",
        )
    }

    @Test
    fun `a public-constructor value class with an existing companion gains apply but no Mirror surface`() {
        // A value class never synthesizes a Mirror surface, so merging into its companion must append
        // methods only (the data-class companion test is the positive control).
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
            nested = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Companion"),
                    shape = KObject(isCompanion = true),
                    functions = [KFunctionDecl(NES("describe"), KTypeRef.STRING)],
                ),
            ],
        )
        val result = mapModuleWithClass(userId)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val objectDef = result.units.single().unit.objectDef!!
        val names = objectDef.methods.map { it.name }
        assertTrue(names.contains(NES("describe")))
        assertTrue(names.contains(NES("apply")))
        assertTrue(objectDef.traitParents.isEmpty())
        assertTrue(objectDef.typeAliases.isEmpty())
    }

    @Test
    fun `a value class companion already declaring apply keeps it and reports the construction-entry-point wording`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
            nested = [
                KClassDecl(
                    packageName = PKG,
                    simpleName = NES("Companion"),
                    shape = KObject(isCompanion = true),
                    functions = [
                        KFunctionDecl(
                            NES("apply"),
                            KTypeRef.STRING,
                            valueParameters = [KValueParam(NES("raw"), KTypeRef.INT)],
                        ),
                    ],
                ),
            ],
        )
        val result = mapModuleWithClass(userId)
        val objectDef = result.units.single().unit.objectDef!!
        val applyMember = objectDef.methods.single { it.name == NES("apply") }
        assertTrue(applyMember.synthesis !is Scala3ValueClassConstructor)
        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        assertEquals(NES("value class"), collision.declarationKind)
        assertEquals(NES("${PKG}.UserId"), collision.declarationName)
        assertEquals(
            NES(
                "its companion already declares 'apply'; Kettle's synthesized value-class " +
                    "construction entry point was not emitted",
            ),
            collision.reason,
        )
    }

    // directBridgeReturn/directBridgeParamIndices: direct-position kotlin.Result<T> detection, computed
    // from the ORIGINAL KTypeRef before nullability is dropped -- nullable and generic-argument-nested
    // positions must stay unmarked (kotlinc already boxes those itself).

    private fun resultRef(typeArg: KTypeRef, nullable: Boolean = false) =
        KTypeRef(NES("kotlin"), NES("Result"), typeArguments = [typeArg], isNullable = nullable, isValueClass = true)

    @Test
    fun `a direct-position Result return flags directBridgeReturn`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("f"),
                resultRef(KTypeRef.INT),
                valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("f") }
        assertTrue(method.directBridgeReturn, "f must flag directBridgeReturn")
        assertTrue(method.directBridgeParamIndices.isEmpty())
    }

    @Test
    fun `a direct-position Result parameter flags its own index in directBridgeParamIndices`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("g"),
                KTypeRef.BOOLEAN,
                valueParameters = [KValueParam(NES("r"), resultRef(KTypeRef.INT))],
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("g") }
        assertEquals(setOf(0), method.directBridgeParamIndices)
        assertFalse(method.directBridgeReturn)
    }

    @Test
    fun `a nullable direct-position Result return stays unmarked -- kotlinc already boxes it`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("h"),
                resultRef(KTypeRef.INT, nullable = true),
                valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("h") }
        assertFalse(method.directBridgeReturn, "a nullable Result<Int>? return must not be bridged")
        assertTrue(method.directBridgeParamIndices.isEmpty())
    }

    @Test
    fun `a generic-argument-nested Result parameter stays unmarked -- kotlinc already boxes it`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("k"),
                KTypeRef.INT,
                valueParameters = [
                    KValueParam(
                        NES("xs"),
                        KTypeRef(
                            NES("kotlin.collections"),
                            NES("List"),
                            typeArguments = [resultRef(KTypeRef.INT)],
                        ),
                    ),
                ],
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("k") }
        assertFalse(method.directBridgeReturn)
        assertTrue(
            method.directBridgeParamIndices.isEmpty(),
            "the nested Result inside List<Result<Int>> must not be bridged",
        )
    }

    @Test
    fun `an ordinary function untouched by Result carries both new fields at their default`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("plainOrdinary"),
                KTypeRef.INT,
                valueParameters = [KValueParam(NES("a"), KTypeRef.INT)],
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("plainOrdinary") }
        assertFalse(method.directBridgeReturn)
        assertTrue(method.directBridgeParamIndices.isEmpty())
    }

    // directBridgeReceiver: the receiver-position sibling of directBridgeReturn/directBridgeParamIndices --
    // kotlinc compiles a direct, non-nullable kotlin.Result extension receiver to bare Object too, never a
    // box-impl call, so it needs the identical unbox-before-call treatment.

    @Test
    fun `a direct-position Result extension receiver flags directBridgeReceiver`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("flatMapR"),
                resultRef(KTypeRef.INT),
                extensionReceiver = KValueParam(NES("receiver"), resultRef(KTypeRef.INT)),
                valueParameters = [
                    KValueParam(
                        NES("transform"),
                        KTypeRef(
                            NES("kotlin"),
                            NES("Function1"),
                            typeArguments = [KTypeRef.INT, resultRef(KTypeRef.INT)],
                        ),
                    ),
                ],
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("flatMapR") }
        assertTrue(method.directBridgeReceiver, "flatMapR's receiver is a direct, non-nullable kotlin.Result")
        assertTrue(method.directBridgeReturn)
        assertTrue(
            method.directBridgeParamIndices.isEmpty(),
            "the Function1 parameter's own nested Result argument stays unmarked",
        )
    }

    @Test
    fun `a context parameter plus a Result receiver flags only the receiver`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("tagged"),
                KTypeRef.INT,
                contextParameters = [KValueParam(NES("tag"), KTypeRef(PKG, NES("Tag")))],
                extensionReceiver = KValueParam(NES("receiver"), resultRef(KTypeRef.INT)),
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("tagged") }
        assertTrue(method.directBridgeReceiver)
        assertFalse(method.directBridgeReturn)
        assertTrue(method.directBridgeParamIndices.isEmpty())
    }

    @Test
    fun `a nullable Result receiver stays unmarked`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("maybeDescribe"),
                KTypeRef.STRING,
                extensionReceiver = KValueParam(NES("receiver"), resultRef(KTypeRef.INT, nullable = true)),
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("maybeDescribe") }
        assertFalse(
            method.directBridgeReceiver,
            "a nullable Result<Int>? receiver must not be bridged -- kotlinc already boxes it",
        )
    }

    @Test
    fun `an abstract member with a Result receiver stays unmarked`() {
        val peeker = KClassDecl(
            packageName = PKG,
            simpleName = NES("Peeker"),
            shape = KInterface(),
            functions = [
                KFunctionDecl(
                    NES("peek"),
                    KTypeRef.STRING,
                    extensionReceiver = KValueParam(NES("receiver"), resultRef(KTypeRef.INT)),
                    isAbstract = true,
                ),
            ],
        )
        val result = mapModuleWithClass(peeker)
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == NES("peek") }
        assertFalse(method.directBridgeReceiver, "an abstract member has no forwarder to bridge")
    }

    @Test
    fun `a non-Result receiver stays unmarked`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("asResult"),
                resultRef(KTypeRef.INT),
                extensionReceiver = KValueParam(NES("receiver"), KTypeRef.STRING),
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("asResult") }
        assertFalse(method.directBridgeReceiver)
        assertTrue(
            method.directBridgeReturn,
            "the Result RETURN position is still direct-bridged independently of the receiver",
        )
    }

    @Test
    fun `an operator whose only value-class position is its return gets no operator alias and an unmangled host name`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("plus"),
                metersRef,
                valueParameters = [KValueParam(NES("other"), KTypeRef.INT)],
                isOperator = true,
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
            .filter { it.name != NES("sanity") }
        // The alias is withheld because the signature touches a value class at all, even though the
        // real host name is not mangled -- the two facts are deliberately different.
        assertEquals(listOf("plus"), methods.map { it.name.toString() })
        val primary = methods.single { it.name == NES("plus") }
        assertEquals(Scala3TypeRef.DOUBLE, primary.returnType)
        assertFalse(primary.valueClassMangledHost)
    }

    @Test
    fun `a JvmName-renamed function whose only value-class position is its return still gets its real-name alias`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("mint"),
                metersRef,
                valueParameters = [KValueParam(NES("raw"), KTypeRef.DOUBLE)],
                jvmMethodName = NES("mintMeters"),
            ),
        )
        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: ${result.diagnostics}")
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
            .filter { it.name != NES("sanity") }
        assertEquals(listOf("mint", "mintMeters"), methods.map { it.name.toString() })
        val primary = methods.single { it.name == NES("mint") }
        assertFalse(primary.valueClassMangledHost)
    }

    companion {
        private val PKG = NES("kettle.sample")
    }
}
