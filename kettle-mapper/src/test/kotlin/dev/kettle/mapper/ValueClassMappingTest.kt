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
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Assertions.assertEquals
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("stretch") }
        assertEquals(listOf(Scala3TypeRef.DOUBLE), method.params.map { it.type })
        assertEquals(Scala3TypeRef.DOUBLE, method.returnType)
        withClue("stretch must flag valueClassMangledHost") {
            method.valueClassMangledHost.shouldBeTrue()
        }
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
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a String-underlying value class round-trips through the mapper`() {
        val result =
            mapTopLevel(KFunctionDecl(NES("greet"), nameRef, valueParameters = [KValueParam(NES("n"), nameRef)]))
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("greet") }
        val stringRef = KTypeRef.STRING.toScala3()
        assertEquals(listOf(stringRef), method.params.map { it.type })
        assertEquals(stringRef, method.returnType)
        method.valueClassMangledHost.shouldBeTrue()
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
        method.valueClassMangledHost.shouldBeFalse()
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
        withClue("inList must not be refused") {
            result.diagnostics.filter { "inList" in it }.shouldBeEmpty()
        }
        result.units
            .single()
            .unit.objectDef!!
            .methods
            .shouldExist { it.name == NES("inList") }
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
        withClue("boxNullable must not be refused") {
            result.diagnostics.filter { "boxNullable" in it }.shouldBeEmpty()
        }
    }

    private val innerRef = KTypeRef(PKG, NES("Inner"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
    private val outerRef = KTypeRef(PKG, NES("Outer"), isValueClass = true, valueClassUnderlying = innerRef)
    private val outer2Ref = KTypeRef(PKG, NES("Outer2"), isValueClass = true, valueClassUnderlying = outerRef)

    @Test
    fun `a two-level nested value class at a direct position round-trips through the underlying Int`() {
        val result = mapTopLevel(
            KFunctionDecl(NES("wrap"), outerRef, valueParameters = [KValueParam(NES("x"), outerRef)]),
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("wrap") }
        val intRef = KTypeRef.INT.toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        withClue("wrap must flag valueClassMangledHost") {
            method.valueClassMangledHost.shouldBeTrue()
        }
    }

    @Test
    fun `a three-level nested value class at a direct position round-trips through the underlying Int`() {
        val result = mapTopLevel(
            KFunctionDecl(NES("wrap2"), outer2Ref, valueParameters = [KValueParam(NES("x"), outer2Ref)]),
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("wrap2") }
        val intRef = KTypeRef.INT.toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        withClue("wrap2 must flag valueClassMangledHost") {
            method.valueClassMangledHost.shouldBeTrue()
        }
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("wrapIface") }
        val intRef = KTypeRef.INT.toScala3()
        assertEquals(listOf(intRef), method.params.map { it.type })
        assertEquals(intRef, method.returnType)
        withClue("wrapIface must flag valueClassMangledHost") {
            method.valueClassMangledHost.shouldBeTrue()
        }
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
            withClue("Outer must derive with zero diagnostics") {
                result.diagnostics.shouldBeEmpty()
            }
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
        withClue("a value-class fun with a default param must be refused with a FUTURE-05 diagnostic") {
            result.diagnostics.shouldExist { "scaled" in it && "FUTURE-05" in it }
        }
    }

    @Test
    fun `a value-class param with a kotlin Any return maps -- the param erases, the return stays Any`() {
        val anyRef = KTypeRef.ANY
        val result =
            mapTopLevel(KFunctionDecl(NES("asAny"), anyRef, valueParameters = [KValueParam(NES("m"), metersRef)]))
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("asAny") }
        assertEquals(listOf(KTypeRef.DOUBLE.toScala3()), method.params.map { it.type })
        assertEquals(anyRef.toScala3(), method.returnType)
        withClue("asAny must flag valueClassMangledHost") {
            method.valueClassMangledHost.shouldBeTrue()
        }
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
        withClue("asT must stay refused") {
            result.diagnostics.shouldExist { "asT" in it && "FUTURE-05" in it }
        }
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
        withClue("Box must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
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
        withClue("Lane must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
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
        withClue("Outer must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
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
        withClue("Box must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
        val classDef = result.units
            .single()
            .unit.classDef!!
        withClue("Box must flag valueClassErasedCtor") {
            classDef.valueClassErasedCtor.shouldBeTrue()
        }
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
        withClue("Plain must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
        val classDef = result.units
            .single()
            .unit.classDef!!
        withClue("Plain must keep valueClassErasedCtor false") {
            classDef.valueClassErasedCtor.shouldBeFalse()
        }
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
        withClue("Outer must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
        val classDef = result.units
            .single()
            .unit.classDef!!
        withClue("a value class's own ctor param stays unerased, so the flag stays false") {
            classDef.valueClassErasedCtor.shouldBeFalse()
        }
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
        withClue("Lane must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
        val classDef = result.units
            .single()
            .unit.classDef!!
        withClue("mapEnumClass never sets valueClassErasedCtor") {
            classDef.valueClassErasedCtor.shouldBeFalse()
        }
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
        withClue("Box must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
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
        withClue("neither plus nor compareTo should be refused") {
            result.diagnostics.filter {
                "plus" in it || "compareTo" in it || "VALCLASS-07" in it
            }.shouldBeEmpty()
        }
        withClue("Meters itself must NOT be class-level refused") {
            result.diagnostics.filter { "Meters" in it && "FUTURE-05" in it }.shouldBeEmpty()
        }
        val classDef = result.units
            .single()
            .unit.classDef!!
        withClue("a derived value class must be abstract -- no public constructor") {
            classDef.isAbstract.shouldBeTrue()
        }
        val doubleRef = KTypeRef.DOUBLE.toScala3()
        val intRef = KTypeRef.INT.toScala3()
        val plus = classDef.methods.single { it.name == NES("plus") }
        withClue("plus (shape 1) must be marked valueClassMemberBridge") {
            plus.valueClassMemberBridge.shouldBeTrue()
        }
        assertEquals(listOf(doubleRef), plus.params.map { it.type })
        assertEquals(doubleRef, plus.returnType)
        val compareTo = classDef.methods.single { it.name == NES("compareTo") }
        withClue("compareTo (shape 2) must be marked valueClassMemberBridge") {
            compareTo.valueClassMemberBridge.shouldBeTrue()
        }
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef!!
        val between = classDef.methods.single { it.name == NES("between") }
        withClue("between must be marked valueClassMemberBridge") {
            between.valueClassMemberBridge.shouldBeTrue()
        }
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef!!
        val scaled = classDef.methods.single { it.name == NES("scaled") }
        withClue("scaled must be marked valueClassMemberBridge") {
            scaled.valueClassMemberBridge.shouldBeTrue()
        }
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef!!
        withClue("equals must stay unmarked") {
            classDef.methods.single { it.name == NES("equals") }.valueClassMemberBridge.shouldBeFalse()
        }
        withClue("hashCode must stay unmarked") {
            classDef.methods.single { it.name == NES("hashCode") }.valueClassMemberBridge.shouldBeFalse()
        }
        withClue("toString must stay unmarked") {
            classDef.methods.single { it.name == NES("toString") }.valueClassMemberBridge.shouldBeFalse()
        }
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
        withClue("a top-level function must stay unmarked") {
            topLevelMethod.valueClassMemberBridge.shouldBeFalse()
        }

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
        withClue("an ordinary class's member must stay unmarked") {
            classMethod.valueClassMemberBridge.shouldBeFalse()
        }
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
            memberName in it &&
                "VALCLASS-07" in it
        }

        reasonFor("scaled") shouldContain "default-valued parameter"
        reasonFor("sum") shouldContain "vararg parameter"
        reasonFor("ping") shouldContain "suspend"
        reasonFor("scaleBy") shouldContain "extension receiver"
        reasonFor("withContext") shouldContain "context parameter"
        reasonFor("attempt") shouldContain "kotlin.Result"

        val classDef = result.units
            .single()
            .unit.classDef!!
        listOf("scaled", "sum", "ping", "scaleBy", "withContext", "attempt").forEach { refusedName ->
            withClue("$refusedName must not be emitted") {
                classDef.methods.filter { it.name == NES(refusedName) }.shouldBeEmpty()
            }
        }
        val plus = classDef.methods.single { it.name == NES("plus") }
        withClue("plus must still ship marked as a sibling bridgeable member") {
            plus.valueClassMemberBridge.shouldBeTrue()
        }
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

        val combineDiag = result.diagnostics.single { "combine" in it && "VALCLASS-07" in it }
        combineDiag shouldContain "name-mangled"
        combineDiag shouldContain "vararg parameter"

        val rankDiag = result.diagnostics.single { "rank" in it && "VALCLASS-07" in it }
        rankDiag shouldContain "name-mangled"
        rankDiag shouldContain "context parameter"

        val classDef = result.units
            .single()
            .unit.classDef!!
        classDef.methods.filter { it.name == NES("combine") }.shouldBeEmpty()
        classDef.methods.filter { it.name == NES("rank") }.shouldBeEmpty()
        val compareTo = classDef.methods.single { it.name == NES("compareTo") }
        withClue("compareTo must still ship marked as a sibling dispatchable member") {
            compareTo.valueClassMemberBridge.shouldBeTrue()
        }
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef!!
        val get = classDef.methods.single { it.name == NES("get") }
        get.valueClassMemberBridge.shouldBeTrue()
        withClue("no operator alias must target a bridge-only method") {
            classDef.methods.filter { it.name == NES("apply") }.shouldBeEmpty()
        }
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef!!
        val get = classDef.methods.single { it.name == NES("get") }
        get.valueClassMemberBridge.shouldBeTrue()
        withClue("no operator alias must target a bridge-only method") {
            classDef.methods.filter { it.name == NES("apply") }.shouldBeEmpty()
        }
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
        withClue("UserId must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
        val classDef = result.units
            .single()
            .unit.classDef!!
        classDef.isAbstract.shouldBeTrue()
        classDef.methods.shouldBeEmpty()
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
        withClue("a generic value class must be refused at the class level") {
            result.diagnostics.shouldExist { "Box" in it && "FUTURE-05" in it }
        }
        withClue("Box must not be emitted at all") {
            result.units.shouldBeEmpty()
        }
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
        withClue("kotlin.Result must not be class-level refused") {
            mapped.diagnostics.filter { "kotlin.Result" in it && "VALUE_CLASS" in it }.shouldBeEmpty()
        }
        val classDef = mapped.units
            .single()
            .unit.classDef!!
        withClue("kotlin.Result must still derive forced-abstract") {
            classDef.isAbstract.shouldBeTrue()
        }
        // Construction still correctly declines via the pre-existing not-public-constructor path -- Result's
        // real primary constructor is private, unrelated to this plan's class-level relaxation.
        withClue("construction must still decline via the not-public-constructor diagnostic") {
            mapped.diagnostics.shouldExist { "kotlin.Result" in it && "not public" in it }
        }
        val objectDef = mapped.units
            .single()
            .unit.objectDef
        withClue("kotlin.Result's companion must NOT get a synthesized apply -- its constructor is private") {
            objectDef?.methods.orEmpty().filter { it.name == NES("apply") }.shouldBeEmpty()
        }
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
        withClue("a non-Result generic value class must still be refused at the class level") {
            result.diagnostics.shouldExist { "Box" in it && "FUTURE-05" in it }
        }
        withClue("Box must not be emitted at all") {
            result.units.shouldBeEmpty()
        }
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
        withClue("UserId must derive with zero diagnostics") {
            result.diagnostics.shouldBeEmpty()
        }
        val objectDef = result.units
            .single()
            .unit.objectDef
        withClue("UserId must get a synthesized companion") {
            objectDef.shouldNotBeNull()
        }
        val applyMember = withClue("UserId's companion must declare an apply member") {
            objectDef!!.methods.singleOrNull { it.name == NES("apply") }.shouldNotBeNull()
        }
        withClue("the synthesized apply must be marked with a Scala3ValueClassConstructor synthesis") {
            applyMember.synthesis.shouldBeInstanceOf<Scala3ValueClassConstructor>()
        }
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
        withClue("a non-public-constructor value class must be refused for construction") {
            result.diagnostics.shouldExist { "UserId" in it && "not public" in it }
        }
        val objectDef = result.units
            .single()
            .unit.objectDef
        withClue("UserId's companion must NOT declare an apply member when its constructor is not public") {
            objectDef?.methods.orEmpty().filter { it.name == NES("apply") }.shouldBeEmpty()
        }
        val classDef = result.units
            .single()
            .unit.classDef!!
        withClue("UserId itself must still derive and ship") {
            classDef.isAbstract.shouldBeTrue()
        }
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
        withClue("a non-public-constructor value class must be refused for construction") {
            result.diagnostics.shouldExist { "UserId" in it && "not public" in it }
        }
        val objectDef = result.units
            .single()
            .unit.objectDef
        withClue("the existing companion must still be mapped") {
            objectDef.shouldNotBeNull()
        }
        withClue("no apply must be synthesized for a non-public-constructor value class") {
            objectDef!!.methods.filter { it.name == NES("apply") }.shouldBeEmpty()
        }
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
        result.diagnostics.shouldBeEmpty()
        val objectDef = result.units.single().unit.objectDef!!
        val names = objectDef.methods.map { it.name }
        names shouldContain NES("describe")
        names shouldContain NES("apply")
        objectDef.traitParents.shouldBeEmpty()
        objectDef.typeAliases.shouldBeEmpty()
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
        (applyMember.synthesis is Scala3ValueClassConstructor).shouldBeFalse()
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("f") }
        withClue("f must flag directBridgeReturn") {
            method.directBridgeReturn.shouldBeTrue()
        }
        method.directBridgeParamIndices.shouldBeEmpty()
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
        method.directBridgeReturn.shouldBeFalse()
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
        withClue("a nullable Result<Int>? return must not be bridged") {
            method.directBridgeReturn.shouldBeFalse()
        }
        method.directBridgeParamIndices.shouldBeEmpty()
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
        method.directBridgeReturn.shouldBeFalse()
        withClue("the nested Result inside List<Result<Int>> must not be bridged") {
            method.directBridgeParamIndices.shouldBeEmpty()
        }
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
        method.directBridgeReturn.shouldBeFalse()
        method.directBridgeParamIndices.shouldBeEmpty()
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("flatMapR") }
        withClue("flatMapR's receiver is a direct, non-nullable kotlin.Result") {
            method.directBridgeReceiver.shouldBeTrue()
        }
        method.directBridgeReturn.shouldBeTrue()
        withClue("the Function1 parameter's own nested Result argument stays unmarked") {
            method.directBridgeParamIndices.shouldBeEmpty()
        }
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("tagged") }
        method.directBridgeReceiver.shouldBeTrue()
        method.directBridgeReturn.shouldBeFalse()
        method.directBridgeParamIndices.shouldBeEmpty()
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("maybeDescribe") }
        withClue("a nullable Result<Int>? receiver must not be bridged -- kotlinc already boxes it") {
            method.directBridgeReceiver.shouldBeFalse()
        }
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.classDef!!
            .methods
            .single { it.name == NES("peek") }
        withClue("an abstract member has no forwarder to bridge") {
            method.directBridgeReceiver.shouldBeFalse()
        }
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
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single { it.name == NES("asResult") }
        method.directBridgeReceiver.shouldBeFalse()
        withClue("the Result RETURN position is still direct-bridged independently of the receiver") {
            method.directBridgeReturn.shouldBeTrue()
        }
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
        result.diagnostics.shouldBeEmpty()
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
        primary.valueClassMangledHost.shouldBeFalse()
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
        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
            .filter { it.name != NES("sanity") }
        assertEquals(listOf("mint", "mintMeters"), methods.map { it.name.toString() })
        val primary = methods.single { it.name == NES("mint") }
        primary.valueClassMangledHost.shouldBeFalse()
    }

    companion {
        private val PKG = NES("kettle.sample")
    }
}
