package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3In
import halotukozak.kettle.mapper.testing.shouldHaveDiagnosticContaining
import halotukozak.kettle.mapper.testing.shouldHaveNoDiagnosticContaining
import halotukozak.kettle.mapper.testing.shouldHaveNoMethodNamed
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KEnumClass
import halotukozak.kettle.model.intermediate.KEnumEntry
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValueClassConstructor
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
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
    fun `stretch(Meters) Meters keeps Meters at both positions and flags the mangled host`() {
        val result =
            mapTopLevel(KFunctionDecl(NES("stretch"), metersRef, valueParameters = [KValueParam(NES("m"), metersRef)]))
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("stretch") }
        method.params.map { it.type } shouldEqual listOf(metersRef.toScala3In([]))
        method.returnType shouldEqual metersRef.toScala3In([])
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `raw(Meters) Double keeps the Meters param, keeps the ordinary return, still flags the mangled host`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("raw"),
                KTypeRef.DOUBLE,
                valueParameters = [KValueParam(NES("m"), metersRef)],
            ),
        )
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("raw") }
        method.params.map { it.type } shouldEqual listOf(metersRef.toScala3In([]))
        method.returnType shouldEqual Scala3TypeRef.DOUBLE
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a String-underlying value class keeps its own type through the mapper`() {
        val result =
            mapTopLevel(KFunctionDecl(NES("greet"), nameRef, valueParameters = [KValueParam(NES("n"), nameRef)]))
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("greet") }
        val stringRef = nameRef.toScala3In([])
        method.params.map { it.type } shouldEqual listOf(stringRef)
        method.returnType shouldEqual stringRef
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
            .unit.objectDef
            .shouldNotBeNull()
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
        result.diagnostics.shouldHaveNoDiagnosticContaining("inList")
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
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
        result.diagnostics.shouldHaveNoDiagnosticContaining("boxNullable")
    }

    private val innerRef = KTypeRef(PKG, NES("Inner"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
    private val outerRef = KTypeRef(PKG, NES("Outer"), isValueClass = true, valueClassUnderlying = innerRef)
    private val outer2Ref = KTypeRef(PKG, NES("Outer2"), isValueClass = true, valueClassUnderlying = outerRef)

    @Test
    fun `a two-level nested value class at a direct position keeps its own type and unboxes to the root Int`() {
        val result = mapTopLevel(
            KFunctionDecl(NES("wrap"), outerRef, valueParameters = [KValueParam(NES("x"), outerRef)]),
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("wrap") }
        val intRef = outerRef.toScala3In([])
        method.params.map { it.type } shouldEqual listOf(intRef)
        method.returnType shouldEqual intRef
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a three-level nested value class at a direct position keeps its own type and unboxes to the root Int`() {
        val result = mapTopLevel(
            KFunctionDecl(NES("wrap2"), outer2Ref, valueParameters = [KValueParam(NES("x"), outer2Ref)]),
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("wrap2") }
        val intRef = outer2Ref.toScala3In([])
        method.params.map { it.type } shouldEqual listOf(intRef)
        method.returnType shouldEqual intRef
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a nested value class with an interface-implementing intermediate level keeps its own type at a direct position`() {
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("wrapIface") }
        val intRef = outerOverComparableInner.toScala3In([])
        method.params.map { it.type } shouldEqual listOf(intRef)
        method.returnType shouldEqual intRef
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a nested value class's companion apply takes the chain's flattened root type`() {
        val intRef = KTypeRef.INT.toScala3In([])
        for (inner in [innerRef, innerRef.copy(valueClassHasExtraSupertype = true)]) {
            val outer = KClassDecl(
                packageName = PKG,
                simpleName = NES("Outer"),
                shape = KPlainClass(isValueClass = true),
                primaryConstructorParams = [KValueParam(NES("i"), inner)],
            )
            val result = mapModuleWithClass(outer)
            result.diagnostics.shouldBeEmpty()
            val applyMember = result.units
                .single()
                .unit.objectDef
                .shouldNotBeNull()
                .methods
                .single { it.name == NES("apply") }
            applyMember.params.map { it.type } shouldEqual listOf(intRef)
        }
    }

    @Test
    fun `a value-class function with a trailing default parameter maps with a mangled default forwarder`() {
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
        result.diagnostics.shouldBeEmpty()
        val scaled = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("scaled") }
        scaled shouldHaveSize 2
        val reduced = scaled.single { it.synthesis is Scala3DefaultForward }
        reduced.params.map { it.type } shouldEqual listOf(metersRef.toScala3In([]))
        reduced.returnType shouldEqual metersRef.toScala3In([])
        reduced.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a value-class function with a non-trailing default and a defaulted value-class parameter maps`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("mix"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("a"), KTypeRef.INT, hasDefault = true),
                    KValueParam(NES("m"), metersRef, hasDefault = true),
                    KValueParam(NES("b"), KTypeRef.STRING),
                ],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val forwarders = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("mix") && it.synthesis is Scala3DefaultForward }
        forwarders.map { (it.synthesis as Scala3DefaultForward).mask }.sorted() shouldEqual listOf(1, 2, 3)
        forwarders.forAll { it.valueClassMangledHost.shouldBeTrue() }
    }

    @Test
    fun `a value-class class member with a default parameter maps with a mangled default forwarder`() {
        val scaler = KClassDecl(
            packageName = PKG,
            simpleName = NES("Scaler"),
            shape = KPlainClass(),
            functions = [
                KFunctionDecl(
                    NES("scale"),
                    metersRef,
                    valueParameters = [
                        KValueParam(NES("m"), metersRef),
                        KValueParam(NES("by"), KTypeRef.DOUBLE, hasDefault = true),
                    ],
                ),
            ],
        )
        val result = mapModuleWithClass(scaler)
        result.diagnostics.shouldBeEmpty()
        val reduced = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.synthesis is Scala3DefaultForward }
        reduced.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a value-class function with a default parameter and a bare type-parameter return maps`() {
        val tRef = KTypeRef(packageName = null, simpleName = NES("T"), isTypeParameterRef = true)
        val result = mapTopLevel(
            KFunctionDecl(
                NES("asT"),
                tRef,
                typeParameters = [KTypeParam(NES("T"))],
                valueParameters = [
                    KValueParam(NES("m"), metersRef),
                    KValueParam(NES("by"), KTypeRef.INT, hasDefault = true),
                ],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("asT") } shouldHaveSize 2
    }

    @Test
    fun `a value-class param with a kotlin Any return maps -- the param erases, the return stays Any`() {
        val anyRef = KTypeRef.ANY
        val result =
            mapTopLevel(KFunctionDecl(NES("asAny"), anyRef, valueParameters = [KValueParam(NES("m"), metersRef)]))
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("asAny") }
        method.params.map { it.type } shouldEqual listOf(metersRef.toScala3In([]))
        method.returnType shouldEqual anyRef.toScala3In([])
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a value-class param with a bare type-parameter return maps with a generic result and a mangled host`() {
        val tRef = KTypeRef(packageName = null, simpleName = NES("T"), isTypeParameterRef = true)
        val result = mapTopLevel(
            KFunctionDecl(
                NES("asT"),
                tRef,
                typeParameters = [KTypeParam(NES("T"))],
                valueParameters = [KValueParam(NES("m"), metersRef)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("asT") }
        method.params.map { it.type } shouldEqual listOf(metersRef.toScala3In([]))
        method.returnType shouldEqual tRef.toScala3In([])
        method.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a value-class-bounded type parameter maps with the parameter and return bridged to the bound`() {
        val tRef = KTypeRef(packageName = null, simpleName = NES("T"), isTypeParameterRef = true)
        val result = mapTopLevel(
            KFunctionDecl(
                NES("boundT"),
                tRef,
                typeParameters = [KTypeParam(NES("T"), upperBounds = [metersRef])],
                valueParameters = [KValueParam(NES("m"), tRef)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("boundT") }
        method.params.map { it.type } shouldEqual listOf(metersRef.toScala3In([]))
        method.returnType shouldEqual metersRef.toScala3In([])
    }

    @Test
    fun `a type-parameter return without a value class in the signature keeps its plain host name`() {
        val tRef = KTypeRef(packageName = null, simpleName = NES("T"), isTypeParameterRef = true)
        val result = mapTopLevel(
            KFunctionDecl(
                NES("plainT"),
                tRef,
                typeParameters = [KTypeParam(NES("T"))],
                valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("plainT") }
            .valueClassMangledHost
            .shouldBeFalse()
    }

    // Property and primary-constructor-parameter positions: a table-stakes value class erases to its
    // underlying type everywhere KFunctionDecl.map already does, EXCEPT a value class's own ctor
    // param/property -- mapValueClassCompanion needs that one unerased.

    @Test
    fun `a value-class-typed class property erases to its underlying type`() {
        val doubleRef = KTypeRef.DOUBLE.toScala3In([])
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.ctorParams.single().type shouldEqual doubleRef
        classDef.values.map { it.type } shouldEqual listOf(doubleRef, doubleRef)
    }

    @Test
    fun `a value-class-typed enum constructor parameter and property erase to the underlying type`() {
        val doubleRef = KTypeRef.DOUBLE.toScala3In([])
        val lane = KClassDecl(
            packageName = PKG,
            simpleName = NES("Lane"),
            shape = KEnumClass(entries = [KEnumEntry(NES("A"))]),
            primaryConstructorParams = [KValueParam(NES("w"), metersRef)],
            properties = [KPropertyDecl(NES("w"), metersRef)],
        )
        val result = mapModuleWithClass(lane)
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.ctorParams.single().type shouldEqual doubleRef
        classDef.values.map { it.type } shouldEqual listOf(doubleRef)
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.ctorParams.single().type shouldEqual innerRef.toScala3In([])
        classDef.values.single().type shouldEqual innerRef.toScala3In([])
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.valueClassErasedCtor.shouldBeTrue()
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.valueClassErasedCtor.shouldBeFalse()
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.valueClassErasedCtor.shouldBeFalse()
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.values.single().type shouldEqual metersRef.toScala3In([])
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
        result.diagnostics
            .filter {
                "plus" in it || "compareTo" in it || "no instance-dispatchable form" in it
            }.shouldBeEmpty()
        result.diagnostics.shouldHaveNoDiagnosticContaining("Meters", "@JvmInline value class")
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        withClue("a derived value class must be abstract -- no public constructor") {
            classDef.isAbstract.shouldBeTrue()
        }
        val metersScala = metersRef.toScala3In([])
        val intRef = KTypeRef.INT.toScala3In([])
        val plus = classDef.methods.single { it.name == NES("plus") }
        plus.valueClassMemberBridge.shouldBeTrue()
        plus.params.map { it.type } shouldEqual listOf(metersScala)
        plus.returnType shouldEqual metersScala
        val compareTo = classDef.methods.single { it.name == NES("compareTo") }
        compareTo.valueClassMemberBridge.shouldBeTrue()
        compareTo.params.map { it.type } shouldEqual listOf(metersScala)
        compareTo.returnType shouldEqual intRef
        classDef.traitParents shouldHaveSize 1
        classDef.traitParents.single().simpleName shouldEqual NES("Comparable")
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
            .unit.classDef
            .shouldNotBeNull()
        val between = classDef.methods.single { it.name == NES("between") }
        between.valueClassMemberBridge.shouldBeTrue()
        val metersScala = metersRef.toScala3In([])
        between.params.map { it.type } shouldEqual listOf(metersScala, metersScala)
        between.returnType shouldEqual nameRef.toScala3In([])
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
            .unit.classDef
            .shouldNotBeNull()
        val scaled = classDef.methods.single { it.name == NES("scaled") }
        scaled.valueClassMemberBridge.shouldBeTrue()
        scaled.params.map { it.type } shouldEqual listOf(KTypeRef.INT.toScala3In([]))
        scaled.returnType shouldEqual KTypeRef.DOUBLE.toScala3In([])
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
            .unit.classDef
            .shouldNotBeNull()
        classDef.methods
            .single { it.name == NES("equals") }
            .valueClassMemberBridge
            .shouldBeFalse()
        classDef.methods
            .single { it.name == NES("hashCode") }
            .valueClassMemberBridge
            .shouldBeFalse()
        classDef.methods
            .single { it.name == NES("toString") }
            .valueClassMemberBridge
            .shouldBeFalse()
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("measure") }
        topLevelMethod.valueClassMemberBridge.shouldBeFalse()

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
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("measure") }
        classMethod.valueClassMemberBridge.shouldBeFalse()
    }

    // Task 2: shapes the member bridge cannot soundly cover stay refused per-member, for both shapes; a
    // sibling bridgeable/dispatchable member in the same class is unaffected.

    @Test
    fun `shape-1 value-class member shapes with an extension receiver, context parameter, suspend, default, vararg or Result all ship bridge-marked`() {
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
        result.diagnostics.shouldBeEmpty()

        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        listOf("plus", "scaled", "sum", "ping", "scaleBy", "withContext", "attempt").forAll { name ->
            classDef.methods
                .single { it.name == NES(name) && it.synthesis == null }
                .valueClassMemberBridge
                .shouldBeTrue()
        }
        classDef.methods
            .single { it.name == NES("scaleBy") }
            .receiverParam
            .shouldNotBeNull()
        classDef.methods
            .single { it.name == NES("withContext") }
            .contextParams.size shouldEqual 1
        classDef.methods
            .single { it.name == NES("ping") }
            .suspendClause
            .shouldNotBeNull()
    }

    @Test
    fun `shape-2 value-class member shapes with a vararg or a context parameter ship bridge-marked`() {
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
        result.diagnostics.shouldBeEmpty()

        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        listOf("compareTo", "combine", "rank").forAll { name ->
            classDef.methods
                .single { it.name == NES(name) }
                .valueClassMemberBridge
                .shouldBeTrue()
        }
    }

    @Test
    fun `suspend value-class members with a default parameter or with kotlin Result ship bridge-marked`() {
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
                    NES("pingDefault"),
                    KTypeRef.INT,
                    isSuspend = true,
                    valueParameters = listOf(KValueParam(NES("n"), KTypeRef.INT, hasDefault = true)),
                    hasDispatchableTwin = false,
                ),
                KFunctionDecl(
                    NES("pingResult"),
                    resultRef(KTypeRef.INT),
                    isSuspend = true,
                    hasDispatchableTwin = false,
                ),
            ),
        )
        val result = mapModuleWithClass(meters)

        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.methods
            .single { it.name == NES("pingDefault") && it.synthesis == null }
            .valueClassMemberBridge
            .shouldBeTrue()
        classDef.methods
            .single { it.name == NES("pingResult") && it.synthesis == null }
            .valueClassMemberBridge
            .shouldBeTrue()
        classDef.methods
            .single { it.name == NES("plus") }
            .valueClassMemberBridge
            .shouldBeTrue()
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
            .unit.classDef
            .shouldNotBeNull()
        val get = classDef.methods.single { it.name == NES("get") }
        get.valueClassMemberBridge.shouldBeTrue()
        classDef.methods shouldHaveNoMethodNamed NES("apply")
    }

    @Test
    fun `a name-mangled dispatchable operator member ships as a bridge-marked method with its operator alias`() {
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
            .unit.classDef
            .shouldNotBeNull()
        val get = classDef.methods.single { it.name == NES("get") }
        get.valueClassMemberBridge.shouldBeTrue()
        classDef.methods.map { it.name.toString() } shouldContain "apply"
    }

    @Test
    fun `a dispatchable operator member whose jvm name is the static -impl twin aliases the instance method`() {
        val list = KClassDecl(
            packageName = PKG,
            simpleName = NES("Listy"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorParams = listOf(KValueParam(NES("all"), KTypeRef.STRING)),
            functions = listOf(
                KFunctionDecl(
                    NES("get"),
                    KTypeRef.STRING,
                    valueParameters = listOf(KValueParam(NES("index"), KTypeRef.INT)),
                    isOperator = true,
                    hasDispatchableTwin = true,
                    jvmMethodName = NES("get-impl"),
                ),
            ),
        )
        val result = mapModuleWithClass(list)
        result.diagnostics.shouldBeEmpty()
        val apply = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("apply") }
        apply.jvmMethodName shouldEqual null
        apply.synthesis.shouldBeInstanceOf<Scala3OperatorAlias>().realMethodName shouldEqual NES("get")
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
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.isAbstract.shouldBeTrue()
        classDef.methods.shouldBeEmpty()
    }

    @Test
    fun `a value class declaring its own type parameter derives an abstract generic class with a generic companion apply`() {
        val box = KClassDecl(
            packageName = PKG,
            simpleName = NES("Box"),
            shape = KPlainClass(isValueClass = true),
            typeParameters = listOf(KTypeParam(NES("T"))),
            primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.typeParameter(NES("T")))),
        )
        val result = mapModuleWithClass(box)
        result.diagnostics.shouldBeEmpty()
        val unit = result.units.single().unit
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.isAbstract.shouldBeTrue()
        classDef.typeParams.map { it.name } shouldEqual listOf(NES("T"))
        val apply = unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("apply") }
        apply.synthesis.shouldBeInstanceOf<Scala3ValueClassConstructor>()
        apply.typeParams.map { it.name } shouldEqual listOf(NES("T"))
        apply.params.single().type shouldEqual Scala3TypeRef.typeParam(NES("T"))
        apply.returnType.simpleName shouldEqual NES("Box")
        apply.returnType.typeArguments shouldEqual listOf(Scala3TypeRef.typeParam(NES("T")))
    }

    private val boxOfStringRef = KTypeRef(
        PKG,
        NES("Box"),
        isValueClass = true,
        typeArguments = [KTypeRef.STRING],
        valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
    )

    private fun topLevelMethod(result: MappedModule, name: String) = result.units
        .single()
        .unit.objectDef
        .shouldNotBeNull()
        .methods
        .single { it.name == NES(name) }

    @Test
    fun `a generic value class in a direct parameter position keeps its Scala view and ships bridge-marked`() {
        val result = mapTopLevel(
            KFunctionDecl(NES("take"), KTypeRef.INT, valueParameters = [KValueParam(NES("b"), boxOfStringRef)]),
        )
        result.diagnostics.shouldBeEmpty()
        val take = topLevelMethod(result, "take")
        take.params.single().type shouldEqual boxOfStringRef.toScala3In([])
        take.directBridgeParamIndices shouldEqual setOf(0)
        take.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a generic value class in a direct return position keeps its Scala view and ships bridge-marked`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("make"),
                boxOfStringRef,
                valueParameters = [KValueParam(NES("s"), KTypeRef.STRING)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val make = topLevelMethod(result, "make")
        make.returnType shouldEqual boxOfStringRef.toScala3In([])
        make.directBridgeReturn.shouldBeTrue()
    }

    @Test
    fun `a vararg function returning a generic value class keeps the repeated parameter and ships bridge-marked`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("makeAll"),
                boxOfStringRef,
                valueParameters = [
                    KValueParam(NES("head"), KTypeRef.STRING),
                    KValueParam(NES("tail"), KTypeRef.STRING, varargElementType = KTypeRef.STRING),
                ],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val makeAll = topLevelMethod(result, "makeAll")
        makeAll.returnType shouldEqual boxOfStringRef.toScala3In([])
        makeAll.directBridgeReturn.shouldBeTrue()
        val tail = makeAll.params.last()
        tail.isVararg.shouldBeTrue()
    }

    @Test
    fun `a generic value class receiver ships bridge-marked`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("shout"),
                KTypeRef.STRING,
                extensionReceiver = KValueParam(NES("receiver"), boxOfStringRef),
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val shout = topLevelMethod(result, "shout")
        shout.receiverParam.shouldNotBeNull().type shouldEqual boxOfStringRef.toScala3In([])
        shout.directBridgeReceiver.shouldBeTrue()
    }

    private fun genericBoxWithMembers(vararg members: KFunctionDecl) = KClassDecl(
        packageName = PKG,
        simpleName = NES("Box"),
        shape = KPlainClass(isValueClass = true),
        typeParameters = listOf(KTypeParam(NES("T"))),
        primaryConstructorParams = listOf(KValueParam(NES("v"), KTypeRef.typeParameter(NES("T")))),
        functions = members.toList(),
    )

    private fun memberOf(result: MappedModule, name: String) = result.units
        .single()
        .unit.classDef
        .shouldNotBeNull()
        .methods
        .single { it.name == NES(name) }

    @Test
    fun `a member of a generic value class taking and returning a generic value class keeps its Scala view and ships bridge-marked`() {
        val result = mapModuleWithClass(
            genericBoxWithMembers(
                KFunctionDecl(
                    NES("join"),
                    boxOfStringRef,
                    valueParameters = [KValueParam(NES("other"), boxOfStringRef)],
                ),
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val join = memberOf(result, "join")
        join.returnType shouldEqual boxOfStringRef.toScala3In([])
        join.params.single().type shouldEqual boxOfStringRef.toScala3In([])
        join.directBridgeReturn.shouldBeTrue()
        join.directBridgeParamIndices shouldEqual setOf(0)
        join.valueClassMemberBridge.shouldBeTrue()
    }

    @Test
    fun `an override of a generic value class member returning a generic value class still gets a member bridge`() {
        val result = mapModuleWithClass(
            genericBoxWithMembers(
                KFunctionDecl(NES("again"), boxOfStringRef, hasDispatchableTwin = true),
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val again = memberOf(result, "again")
        again.directBridgeReturn.shouldBeTrue()
        withClue("the real twin returns the interface type, so the box-returning method must be patched in") {
            again.valueClassMemberBridge.shouldBeTrue()
        }
    }

    @Test
    fun `a member of a generic value class that is suspend, defaulted or vararg keeps the unchanged refusal`() {
        val shapes = listOf(
            KFunctionDecl(NES("susp"), boxOfStringRef, isSuspend = true),
            KFunctionDecl(
                NES("dflt"),
                boxOfStringRef,
                valueParameters = [KValueParam(NES("x"), KTypeRef.INT, hasDefault = true)],
            ),
            KFunctionDecl(
                NES("vararged"),
                boxOfStringRef,
                valueParameters = [KValueParam(NES("xs"), KTypeRef.INT, varargElementType = KTypeRef.INT)],
            ),
        )
        for (shape in shapes) {
            val result = mapModuleWithClass(genericBoxWithMembers(shape))
            withClue("${shape.name} must stay refused") {
                result.diagnostics.shouldHaveDiagnosticContaining("declaring its own type parameter(s)")
            }
        }
    }

    @Test
    fun `a nullable generic value class parameter keeps the boxed class and only flags the mangled host`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("nullableP"),
                KTypeRef.STRING,
                valueParameters = [KValueParam(NES("b"), boxOfStringRef.copy(isNullable = true))],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val fn = topLevelMethod(result, "nullableP")
        fn.directBridgeParamIndices.shouldBeEmpty()
        fn.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a nullable generic value class parameter of a suspend function derives with no bridge`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("loadMaybe"),
                KTypeRef.STRING,
                isSuspend = true,
                valueParameters = [KValueParam(NES("b"), boxOfStringRef.copy(isNullable = true))],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        topLevelMethod(result, "loadMaybe").directBridgeParamIndices.shouldBeEmpty()
    }

    @Test
    fun `a non-null generic value class parameter of a suspend function is bridged`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("load"),
                KTypeRef.STRING,
                isSuspend = true,
                valueParameters = [KValueParam(NES("b"), boxOfStringRef)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val fn = topLevelMethod(result, "load")
        fn.directBridgeParamIndices shouldEqual setOf(0)
        fn.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a non-null generic value class parameter of a suspend function with a default derives`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("load"),
                KTypeRef.STRING,
                isSuspend = true,
                valueParameters = [
                    KValueParam(NES("b"), boxOfStringRef),
                    KValueParam(NES("n"), KTypeRef.INT, hasDefault = true),
                ],
            ),
        )
        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `a non-null generic value class receiver and context parameter of a suspend function derive`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("shift"),
                KTypeRef.STRING,
                isSuspend = true,
                extensionReceiver = KValueParam(NES("receiver"), boxOfStringRef),
                contextParameters = [KValueParam(NES("ctx"), KTypeRef.STRING)],
                valueParameters = [KValueParam(NES("n"), KTypeRef.INT, hasDefault = true)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `a nullable generic value class parameter beside a default derives with no bridge`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("withDefault"),
                KTypeRef.STRING,
                valueParameters = [
                    KValueParam(NES("b"), boxOfStringRef.copy(isNullable = true), hasDefault = true),
                    KValueParam(NES("n"), KTypeRef.INT, hasDefault = true),
                ],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("withDefault") }
            .forEach { it.directBridgeParamIndices.shouldBeEmpty() }
    }

    @Test
    fun `a nullable generic value class parameter of an abstract function stays refused`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("put"),
                KTypeRef.STRING,
                isAbstract = true,
                valueParameters = [KValueParam(NES("b"), boxOfStringRef.copy(isNullable = true))],
            ),
        )
        result.diagnostics.shouldHaveDiagnosticContaining("put", "direct parameter, return, receiver and property")
    }

    @Test
    fun `a nullable generic value class return keeps the boxed class with no bridge`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("maybe"),
                boxOfStringRef.copy(isNullable = true),
                valueParameters = [KValueParam(NES("s"), KTypeRef.STRING)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val fn = topLevelMethod(result, "maybe")
        fn.returnType shouldEqual boxOfStringRef.toScala3In([])
        fn.directBridgeReturn.shouldBeFalse()
    }

    @Test
    fun `a nullable generic value class return on a class member flags the mangled host`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [
                KFunctionDecl(
                    NES("give"),
                    boxOfStringRef.copy(isNullable = true),
                    valueParameters = [KValueParam(NES("s"), KTypeRef.STRING)],
                ),
            ],
        )
        val result = mapModuleWithClass(holder)
        result.diagnostics.shouldBeEmpty()
        val give = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("give") }
        give.returnType shouldEqual boxOfStringRef.toScala3In([])
        give.directBridgeReturn.shouldBeFalse()
        give.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a nullable generic value class receiver keeps the boxed class and only flags the mangled host`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("shoutMaybe"),
                KTypeRef.STRING,
                extensionReceiver = KValueParam(NES("receiver"), boxOfStringRef.copy(isNullable = true)),
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val fn = topLevelMethod(result, "shoutMaybe")
        fn.receiverParam.shouldNotBeNull().type shouldEqual boxOfStringRef.toScala3In([])
        fn.directBridgeReceiver.shouldBeFalse()
        fn.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a generic value class var property keeps the boxed class with a bridged getter and setter`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            properties = [KPropertyDecl(NES("b"), boxOfStringRef, isMutable = true)],
        )
        val result = mapModuleWithClass(holder)
        result.diagnostics.shouldBeEmpty()
        val property = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("b") }
        property.type shouldEqual boxOfStringRef.toScala3In([])
        property.isMutable.shouldBeTrue()
        property.directBridgeGetter.shouldBeTrue()
    }

    @Test
    fun `a nullable generic value class property keeps the boxed class with no bridged getter`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            properties = [KPropertyDecl(NES("maybe"), boxOfStringRef.copy(isNullable = true))],
        )
        val result = mapModuleWithClass(holder)
        result.diagnostics.shouldBeEmpty()
        val property = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("maybe") }
        property.type shouldEqual boxOfStringRef.toScala3In([])
        property.directBridgeGetter.shouldBeFalse()
    }

    private val nullableListBoxRef = KTypeRef(
        PKG,
        NES("NonEmptyList"),
        isValueClass = true,
        isNullable = true,
        typeArguments = [KTypeRef.STRING],
        valueClassUnderlying = KTypeRef(
            NES("kotlin.collections"),
            NES("List"),
            typeArguments = [KTypeRef.typeParameter(NES("A"))],
        ),
    )

    @Test
    fun `a nullable generic value class return over a non-null reference type is bridged with a null pass-through`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("maybeList"),
                nullableListBoxRef,
                valueParameters = [KValueParam(NES("s"), KTypeRef.STRING)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val fn = topLevelMethod(result, "maybeList")
        fn.returnType shouldEqual nullableListBoxRef.copy(isNullable = false).toScala3In([])
        fn.directBridgeReturn.shouldBeTrue()
        fn.directBridgeReturnNullable.shouldBeTrue()
        fn.directBridgeUnderlying[Scala3DefDef.BRIDGE_RETURN].shouldNotBeNull()
    }

    @Test
    fun `a non-null generic value class return is bridged without a null pass-through`() {
        val result = mapTopLevel(KFunctionDecl(NES("make"), boxOfStringRef))
        val fn = topLevelMethod(result, "make")
        fn.directBridgeReturn.shouldBeTrue()
        fn.directBridgeReturnNullable.shouldBeFalse()
    }

    @Test
    fun `a nullable generic value class over a non-null reference type is bridged as a parameter with a null pass-through`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("takeList"),
                KTypeRef.STRING,
                valueParameters = [KValueParam(NES("b"), nullableListBoxRef)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val fn = topLevelMethod(result, "takeList")
        fn.directBridgeParamIndices shouldEqual setOf(0)
        fn.directBridgeNullableParamIndices shouldEqual setOf(0)
    }

    @Test
    fun `a nullable generic value class over a non-null reference type stays refused as a receiver`() {
        val asReceiver = mapTopLevel(
            KFunctionDecl(
                NES("onList"),
                KTypeRef.STRING,
                extensionReceiver = KValueParam(NES("receiver"), nullableListBoxRef),
            ),
        )
        asReceiver.diagnostics
            .shouldHaveDiagnosticContaining("onList", "direct parameter, return, receiver and property")
    }

    @Test
    fun `a nullable generic value class return over a non-null reference type stays refused for a suspend function`() {
        val result = mapTopLevel(KFunctionDecl(NES("suspended"), nullableListBoxRef, isSuspend = true))
        result.diagnostics
            .shouldHaveDiagnosticContaining("suspended", "direct parameter, return, receiver and property")
    }

    @Test
    fun `a generic value class constructor parameter of a data class with a default keeps its boxed type and is marked bridged`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(isData = true),
            primaryConstructorParams = [
                KValueParam(NES("b"), boxOfStringRef),
                KValueParam(NES("label"), KTypeRef.STRING, hasDefault = true),
            ],
        )
        val result = mapModuleWithClass(holder)
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.ctorParams.first().type shouldEqual boxOfStringRef.toScala3In([])
        classDef.genericValueClassCtorParams.keys shouldEqual setOf(0)
    }

    @Test
    fun `a generic value class constructor parameter of an ordinary class keeps its boxed type and is marked bridged`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("b"), boxOfStringRef), KValueParam(NES("n"), KTypeRef.INT)],
        )
        val result = mapModuleWithClass(holder)
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.ctorParams.map { it.type } shouldEqual
            listOf(boxOfStringRef.toScala3In([]), KTypeRef.INT.toScala3In([]))
        classDef.genericValueClassCtorParams.keys shouldEqual setOf(0)
        classDef.valueClassErasedCtor.shouldBeFalse()
    }

    @Test
    fun `a nullable generic value class constructor parameter is not marked bridged`() {
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            primaryConstructorParams = [KValueParam(NES("b"), boxOfStringRef.copy(isNullable = true))],
        )
        val bridged = mapModuleWithClass(holder)
            .units
            .singleOrNull()
            ?.unit
            ?.classDef
            ?.genericValueClassCtorParams
        bridged.orEmpty().keys shouldEqual emptySet()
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
        mapped.diagnostics.shouldHaveNoDiagnosticContaining("kotlin.Result", "VALUE_CLASS")
        val classDef = mapped.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
        classDef.isAbstract.shouldBeTrue()
        // Result's real primary constructor is private, so construction is declined without a diagnostic.
        mapped.diagnostics.shouldHaveNoDiagnosticContaining("kotlin.Result", "not public")
        val objectDef = mapped.units
            .single()
            .unit.objectDef
        withClue("kotlin.Result's companion must NOT get a synthesized apply -- its constructor is private") {
            objectDef?.methods.orEmpty() shouldHaveNoMethodNamed NES("apply")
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
        result.diagnostics.shouldBeEmpty()
        val objectDef = result.units
            .single()
            .unit.objectDef
        objectDef.shouldNotBeNull()
        val applyMember = objectDef.methods.singleOrNull { it.name == NES("apply") }.shouldNotBeNull()
        applyMember.synthesis.shouldBeInstanceOf<Scala3ValueClassConstructor>()
        applyMember.params shouldHaveSize 1
        applyMember.returnType.simpleName shouldEqual NES("UserId")
    }

    @Test
    fun `an internal-constructor value class gets a package-qualified companion apply and no refusal`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = KVisibility.INTERNAL,
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val result = mapModuleWithClass(userId)
        result.diagnostics.none { it.contains("not public") }.shouldBeTrue()
        val apply = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("apply") }
        apply.privateWithin shouldEqual PKG
    }

    @Test
    fun `an internal-constructor value class in the empty package gets an apply private to the empty package and no refusal`() {
        val count = KClassDecl(
            packageName = null,
            simpleName = NES("Count"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = KVisibility.INTERNAL,
            primaryConstructorParams = [KValueParam(NES("n"), KTypeRef.INT)],
        )
        val result = KModule(listOf(KFileDecl(null, NES("VC.kt"), classes = listOf(count)))).mapped()
        result.diagnostics.shouldBeEmpty()
        val apply = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("apply") }
        apply.privateWithin shouldEqual ScalaRuntimeMemberNames.EMPTY_PACKAGE
    }

    @Test
    fun `a public-constructor value class gets an unqualified companion apply`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = KVisibility.PUBLIC,
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val apply = mapModuleWithClass(userId)
            .units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("apply") }
        apply.privateWithin.shouldBeNull()
    }

    @Test
    fun `a private-constructor value class gets no companion apply and no diagnostic`() {
        val userId = KClassDecl(
            packageName = PKG,
            simpleName = NES("UserId"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = KVisibility.PRIVATE,
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.STRING)],
        )
        val result = mapModuleWithClass(userId)
        result.diagnostics.shouldHaveNoDiagnosticContaining("UserId", "not public")
        result.units
            .single()
            .unit.objectDef
            ?.methods
            .orEmpty() shouldHaveNoMethodNamed NES("apply")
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
        result.diagnostics.shouldHaveNoDiagnosticContaining("UserId", "not public")
        val objectDef = result.units
            .single()
            .unit.objectDef
        objectDef.shouldNotBeNull()
        objectDef.methods shouldHaveNoMethodNamed NES("apply")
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
        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val names = objectDef.methods.map { it.name }
        names shouldContain NES("describe")
        names shouldContain NES("apply")
        objectDef.traitParents.shouldBeEmpty()
        objectDef.typeAliases.shouldBeEmpty()
    }

    private fun valueClassWithCompanionApply(applyParam: KTypeRef): KClassDecl = KClassDecl(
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
                        valueParameters = [KValueParam(NES("raw"), applyParam)],
                    ),
                ],
            ),
        ],
    )

    @Test
    fun `a value class companion declaring apply with the same erased signature keeps it and reports the construction-entry-point wording`() {
        val result = mapModuleWithClass(valueClassWithCompanionApply(KTypeRef.STRING))
        val objectDef = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
        val applyMember = objectDef.methods.single { it.name == NES("apply") }
        (applyMember.synthesis is Scala3ValueClassConstructor).shouldBeFalse()
        val collision = result.unsupported.single { it.construct == UnsupportedConstruct.MEMBER_NAME_COLLISION }
        collision.declarationKind shouldEqual NES("value class")
        collision.declarationName shouldEqual NES("$PKG.UserId")
        collision.reason shouldEqual
            NES(
                "its companion already declares 'apply' with the same erased signature; Kettle's synthesized " +
                    "value-class construction entry point was not emitted",
            )
    }

    @Test
    fun `a value class companion declaring apply with a distinct signature keeps it beside the construction entry point`() {
        val result = mapModuleWithClass(valueClassWithCompanionApply(KTypeRef.INT))

        result.unsupported.shouldBeEmpty()
        val applies = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name == NES("apply") }
        applies shouldHaveSize 2
        applies.single { it.synthesis is Scala3ValueClassConstructor }.params.map { it.type } shouldEqual
            listOf(KTypeRef.STRING.toScala3In([]))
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("f") }
        method.directBridgeReturn.shouldBeTrue()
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("g") }
        method.directBridgeParamIndices shouldEqual setOf(0)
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("h") }
        method.directBridgeReturn.shouldBeFalse()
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("k") }
        method.directBridgeReturn.shouldBeFalse()
        method.directBridgeParamIndices.shouldBeEmpty()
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
            .unit.objectDef
            .shouldNotBeNull()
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("flatMapR") }
        method.directBridgeReceiver.shouldBeTrue()
        method.directBridgeReturn.shouldBeTrue()
        method.directBridgeParamIndices.shouldBeEmpty()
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
            .unit.objectDef
            .shouldNotBeNull()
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("maybeDescribe") }
        withClue("a nullable Result<Int>? receiver must not be bridged -- kotlinc already boxes it") {
            method.directBridgeReceiver.shouldBeFalse()
        }
    }

    @Test
    fun `a nullable Result constructor parameter keeps its type and is not bridged`() {
        val result = mapModuleWithClass(
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Handler"),
                shape = KPlainClass(),
                primaryConstructorParams = [KValueParam(NES("result"), resultRef(KTypeRef.INT, nullable = true))],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .ctorParams
            .map { it.name } shouldEqual [NES("result")]
    }

    @Test
    fun `a data class with a Result constructor parameter derives without a diagnostic`() {
        val result = mapModuleWithClass(
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Box"),
                shape = KPlainClass(isData = true),
                primaryConstructorParams = [KValueParam(NES("result"), resultRef(KTypeRef.INT))],
            ),
        )
        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `an abstract class with a Result constructor parameter derives without a diagnostic`() {
        val result = mapModuleWithClass(
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Base"),
                shape = KPlainClass(),
                isAbstract = true,
                primaryConstructorParams = [KValueParam(NES("result"), resultRef(KTypeRef.INT))],
            ),
        )
        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `an inner class with a Result constructor parameter derives without a diagnostic`() {
        val result = mapModuleWithClass(
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Inner"),
                shape = KPlainClass(isInner = true),
                primaryConstructorParams = [KValueParam(NES("result"), resultRef(KTypeRef.INT))],
            ),
        )
        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `an abstract property of a nullable Result derives without a diagnostic`() {
        val result = mapModuleWithClass(
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Slot"),
                shape = KPlainClass(),
                properties = [
                    KPropertyDecl(NES("pending"), resultRef(KTypeRef.INT, nullable = true), isAbstract = true),
                ],
                isAbstract = true,
            ),
        )
        result.diagnostics.shouldBeEmpty()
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
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("peek") }
        withClue("an abstract member has no forwarder to bridge") {
            method.directBridgeReceiver.shouldBeFalse()
        }
    }

    @Test
    fun `an abstract interface property of a generic value class keeps its Scala view and ships getter-bridge-marked`() {
        val result = mapModuleWithClass(
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Named"),
                shape = KInterface(),
                properties = [KPropertyDecl(NES("label"), boxOfStringRef, isAbstract = true)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val label = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .values
            .single()
        label.type shouldEqual boxOfStringRef.toScala3In([])
        label.directBridgeGetter.shouldBeTrue()
        withClue("the typed getter is bridged, not aliased to the mangled JVM name") {
            label.targetName.shouldBeNull()
        }
    }

    @Test
    fun `an abstract interface var of a generic value class stays refused`() {
        val result = mapModuleWithClass(
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Cell"),
                shape = KInterface(),
                properties = [KPropertyDecl(NES("b"), boxOfStringRef, isAbstract = true, isMutable = true)],
            ),
        )
        result.diagnostics.shouldHaveDiagnosticContaining("b", "direct parameter, return, receiver and property")
    }

    private fun mapInterfaceMember(function: KFunctionDecl): Pair<MappedModule, Scala3DefDef?> {
        val result = mapModuleWithClass(
            KClassDecl(packageName = PKG, simpleName = NES("Sink"), shape = KInterface(), functions = [function]),
        )
        val def = result.units
            .singleOrNull()
            ?.unit
            ?.classDef
            ?.methods
            ?.singleOrNull { it.name == function.name }
        return result to def
    }

    @Test
    fun `an abstract interface member taking a generic value class keeps its Scala view and ships bridge-marked`() {
        val (result, def) = mapInterfaceMember(
            KFunctionDecl(
                NES("put"),
                KTypeRef.STRING,
                isAbstract = true,
                valueParameters = [KValueParam(NES("b"), boxOfStringRef)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val put = def.shouldNotBeNull()
        put.isAbstract.shouldBeTrue()
        put.params.single().type shouldEqual boxOfStringRef.toScala3In([])
        put.directBridgeParamIndices shouldEqual setOf(0)
        put.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `an abstract interface member returning a generic value class keeps its Scala view and ships bridge-marked`() {
        val (result, def) = mapInterfaceMember(
            KFunctionDecl(
                NES("make"),
                boxOfStringRef,
                isAbstract = true,
                valueParameters = [KValueParam(NES("s"), KTypeRef.STRING)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val make = def.shouldNotBeNull()
        make.returnType shouldEqual boxOfStringRef.toScala3In([])
        make.directBridgeReturn.shouldBeTrue()
    }

    @Test
    fun `an abstract interface member with a generic value class receiver keeps its Scala view and ships bridge-marked`() {
        val (result, def) = mapInterfaceMember(
            KFunctionDecl(
                NES("peek"),
                KTypeRef.STRING,
                isAbstract = true,
                extensionReceiver = KValueParam(NES("receiver"), boxOfStringRef),
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val peek = def.shouldNotBeNull()
        peek.isAbstract.shouldBeTrue()
        peek.receiverParam?.type shouldEqual boxOfStringRef.toScala3In([])
        peek.directBridgeReceiver.shouldBeTrue()
        peek.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `an abstract interface member with a generic value class context parameter ships bridge-marked`() {
        val (result, def) = mapInterfaceMember(
            KFunctionDecl(
                NES("peek"),
                KTypeRef.STRING,
                isAbstract = true,
                contextParameters = [KValueParam(NES("b"), boxOfStringRef)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val peek = def.shouldNotBeNull()
        peek.contextParams.single().type shouldEqual boxOfStringRef.toScala3In([])
        peek.directBridgeContextIndices shouldEqual setOf(0)
        peek.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `an abstract interface member with a nullable generic value class receiver stays refused`() {
        val (result, def) = mapInterfaceMember(
            KFunctionDecl(
                NES("peek"),
                KTypeRef.STRING,
                isAbstract = true,
                extensionReceiver = KValueParam(NES("receiver"), boxOfStringRef.copy(isNullable = true)),
            ),
        )
        def.shouldBeNull()
        result.diagnostics.shouldHaveDiagnosticContaining("peek", "direct parameter, return, receiver and property")
    }

    @Test
    fun `a generic value class context parameter keeps its Scala view and ships bridge-marked`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("ctx"),
                KTypeRef.STRING,
                contextParameters = [KValueParam(NES("b"), boxOfStringRef)],
                valueParameters = [KValueParam(NES("n"), KTypeRef.INT)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val fn = topLevelMethod(result, "ctx")
        fn.contextParams.single().type shouldEqual boxOfStringRef.toScala3In([])
        fn.directBridgeContextIndices shouldEqual setOf(0)
        fn.directBridgeParamIndices.shouldBeEmpty()
        fn.valueClassMangledHost.shouldBeTrue()
        fn.directBridgeUnderlying[Scala3DefDef.contextBridgeKey(0)].shouldNotBeNull()
    }

    @Test
    fun `a nullable generic value class context parameter stays refused`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("ctx"),
                KTypeRef.STRING,
                contextParameters = [KValueParam(NES("b"), boxOfStringRef.copy(isNullable = true))],
            ),
        )
        result.diagnostics.shouldHaveDiagnosticContaining("ctx", "direct parameter, return, receiver and property")
    }

    @Test
    fun `a suspend function with a generic value class context parameter stays refused`() {
        val result = mapTopLevel(
            KFunctionDecl(
                NES("ctx"),
                KTypeRef.STRING,
                isSuspend = true,
                contextParameters = [KValueParam(NES("b"), boxOfStringRef)],
            ),
        )
        result.diagnostics.shouldHaveDiagnosticContaining("ctx", "direct parameter, return, receiver and property")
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("asResult") }
        method.directBridgeReceiver.shouldBeFalse()
        method.directBridgeReturn.shouldBeTrue()
    }

    @Test
    fun `an operator whose only value-class position is its return gets the operator alias and an unmangled host name`() {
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name != NES("sanity") }
        methods.map { it.name.toString() } shouldEqual listOf("plus", "+")
        val primary = methods.single { it.name == NES("plus") }
        primary.returnType shouldEqual metersRef.toScala3In([])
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
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .filter { it.name != NES("sanity") }
        methods.map { it.name.toString() } shouldEqual listOf("mint", "mintMeters")
        val primary = methods.single { it.name == NES("mint") }
        primary.valueClassMangledHost.shouldBeFalse()
    }

    companion {
        private val PKG = NES("kettle.sample")
    }
}
