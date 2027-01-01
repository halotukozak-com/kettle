package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.testing.shouldHaveDiagnosticContaining
import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KInterface
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.Scala3AnyValClass
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValueClassConstructor
import halotukozak.kettle.model.scala3.erasesAnyVal
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

private val SAMPLE = NES("kettle.sample")
private val PERCENT = KTypeRef(SAMPLE, NES("Percent"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
private val ON = KettleFeatures(valueClassAnyVal = true)

class AnyValMappingTest {
    private val sanity =
        KFunctionDecl(NES("sanity"), KTypeRef.INT, valueParameters = [KValueParam(NES("x"), KTypeRef.INT)])

    private fun percentClass(visibility: KVisibility = KVisibility.PUBLIC, functions: List<KFunctionDecl> = [],) =
        KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Percent"),
            shape = KPlainClass(isValueClass = true),
            functions = functions,
            properties = [KPropertyDecl(NES("value"), KTypeRef.INT, visibility = visibility)],
            primaryConstructorParams = [KValueParam(NES("value"), KTypeRef.INT)],
        )

    private fun map(
        features: KettleFeatures,
        classes: List<KClassDecl> = [],
        vararg fns: KFunctionDecl
    ) = KModule(
        [KFileDecl(SAMPLE, NES("Lib.kt"), classes = classes, topLevelFunctions = fns.toList() + sanity)],
    ).mapped(features)

    private fun MappedModule.facadeMethods(): List<Scala3DefDef> = units
        .single {
            it.unit.objectDef
                ?.simpleName
                ?.toString()
                ?.endsWith("\$package") == true
        }.unit.objectDef
        .shouldNotBeNull()
        .methods

    private fun fn(
        name: String,
        returnType: KTypeRef = PERCENT,
        isSuspend: Boolean = false,
        params: List<KValueParam> = [KValueParam(NES("p"), PERCENT)],
        receiver: KValueParam? = null,
        context: List<KValueParam> = [],
    ) = KFunctionDecl(
        NES(name),
        returnType,
        valueParameters = params,
        extensionReceiver = receiver,
        contextParameters = context,
        isSuspend = isSuspend,
    )

    @Test
    fun `a value class of a supported shape is an AnyVal class with a private constructor `() {
        val result = map(ON, [percentClass()])
        result.diagnostics.shouldBeEmpty()
        val unit = result.units.single { it.unit.classDef?.simpleName == NES("Percent") }.unit
        val classDef = unit.classDef.shouldNotBeNull()
        classDef.kind
            .shouldBeInstanceOf<Scala3AnyValClass>()
            .underlyingIsPrivate
            .shouldBeFalse()
        classDef.classParent shouldEqual Scala3TypeRef.ANY_VAL
        classDef.isAbstract.shouldBeFalse()
        classDef.constructorIsPrivate.shouldBeTrue()
        classDef.ctorParams.map { it.name to it.type } shouldEqual [NES("value") to Scala3TypeRef.INT]
        classDef.methods.shouldBeEmpty()
        classDef.values.shouldBeEmpty()
    }

    @Test
    fun `the companion apply returns the class erased to its underlying type`() {
        val unit = map(ON, [percentClass()]).units.single { it.unit.classDef?.simpleName == NES("Percent") }.unit
        val apply = unit.objectDef
            .shouldNotBeNull()
            .methods
            .single { it.synthesis is Scala3ValueClassConstructor }
        apply.returnType.descriptor().toString() shouldEqual "I"
        apply.params.single().type shouldEqual Scala3TypeRef.INT
    }

    @Test
    fun `a private underlying property is flagged private`() {
        val unit = map(ON, [percentClass(visibility = KVisibility.PRIVATE)])
            .units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit
        unit.classDef
            .shouldNotBeNull()
            .kind
            .shouldBeInstanceOf<Scala3AnyValClass>()
            .underlyingIsPrivate
            .shouldBeTrue()
    }

    @Test
    fun `without the feature a value class stays abstract`() {
        val result = map(KettleFeatures.DEFAULT, [percentClass()])
        val classDef = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
        classDef.isAnyValClass.shouldBeFalse()
        classDef.isAbstract.shouldBeTrue()
    }

    @Test
    fun `a top-level function takes and returns the class erased and keeps the mangled host`() {
        val def = map(ON, [], fn("twice")).facadeMethods().single { it.name == NES("twice") }
        def.params
            .single()
            .type
            .descriptor()
            .toString() shouldEqual "I"
        def.returnType.descriptor().toString() shouldEqual "I"
        def.params
            .single()
            .type.dottedName
            .toString() shouldEqual "kettle.sample.Percent"
        def.valueClassMangledHost.shouldBeTrue()
        def.hasDirectBridge.shouldBeFalse()
    }

    @Test
    fun `a nullable position pickles as the class or null and erases to Object`() {
        val nullable = PERCENT.copy(isNullable = true)
        val result = map(
            ON,
            [],
            fn("nullableReturn", returnType = nullable),
            fn("nullableParam", params = [KValueParam(NES("p"), nullable)]),
        )
        result.diagnostics.shouldBeEmpty()
        val def = result.facadeMethods().single { it.name == NES("nullableParam") }
        def.params
            .single()
            .type.isNullableAnyVal
            .shouldBeTrue()
        def.erasesAnyVal().shouldBeTrue()
        result
            .facadeMethods()
            .single { it.name == NES("nullableReturn") }
            .returnType.isNullableAnyVal
            .shouldBeTrue()
    }

    @Test
    fun `a context parameter of the class is erased and marks the host name as mangled`() {
        val result = map(ON, [], fn("scaled", params = [], context = [KValueParam(NES("scale"), PERCENT)]))
        result.diagnostics.shouldBeEmpty()
        val def = result.facadeMethods().single { it.name == NES("scaled") }
        def.contextParams
            .single()
            .type
            .descriptor()
            .toString() shouldEqual "I"
        def.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a suspend or defaulted function over the class is derived`() {
        val result = map(
            ON,
            [],
            fn("suspending", isSuspend = true),
            fn("defaulted", params = [KValueParam(NES("p"), PERCENT, hasDefault = true)]),
        )
        result.diagnostics.shouldBeEmpty()
        result.facadeMethods().map { it.name.toString() }.shouldContain("suspending")
        result.facadeMethods().map { it.name.toString() }.shouldContain("defaulted")
    }

    @Test
    fun `a public member of the class takes and returns the class erased and is marked for a companion forwarder`() {
        val result = map(
            ON,
            [
                percentClass(
                    functions = [
                        fn("plus", params = [KValueParam(NES("o"), PERCENT)]),
                        fn("toString", returnType = KTypeRef.STRING, params = []),
                    ],
                ),
            ],
        )
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
        val plus = classDef.methods.single { it.name == NES("plus") }
        plus.valueClassMemberBridge.shouldBeTrue()
        plus.valueClassMangledHost.shouldBeTrue()
        plus.returnType.descriptor().toString() shouldEqual "I"
        classDef.methods
            .map { it.name.toString() }
            .contains("toString")
            .shouldBeFalse()
    }

    @Test
    fun `a member of the class that holds a nullable value class over a primitive not derived as AnyVal is derived`() {
        val other = KTypeRef(
            NES("kotlin.time"),
            NES("Duration"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.LONG,
            isNullable = true,
        )
        val result = map(
            ON,
            [percentClass(functions = [fn("holdsOther", params = [KValueParam(NES("o"), other)])])],
        )
        result.diagnostics.shouldBeEmpty()
    }

    @Test
    fun `a member of the class that holds a kotlin Result derives, bridging only the direct positions`() {
        val plain = KTypeRef(NES("kotlin"), NES("Result"), isValueClass = true, typeArguments = [KTypeRef.INT])
        val nullable = plain.copy(isNullable = true)
        val result = map(
            ON,
            [
                percentClass(
                    functions = [
                        fn("holdsResult", params = [KValueParam(NES("r"), plain)]),
                        fn("holdsNullable", params = [KValueParam(NES("r"), nullable)]),
                        fn("load", returnType = plain, isSuspend = true),
                        fn("loadNullable", returnType = nullable, isSuspend = true),
                    ],
                ).copy(
                    properties = [
                        KPropertyDecl(NES("value"), KTypeRef.INT),
                        KPropertyDecl(NES("outcome"), plain),
                        KPropertyDecl(NES("stored"), plain, isMutable = true),
                        KPropertyDecl(NES("maybe"), nullable, isMutable = true),
                    ],
                ),
            ],
        )
        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .associateBy { it.name.toString() }
        methods.getValue("holdsResult").directBridgeParamIndices shouldEqual setOf(0)
        methods.getValue("holdsNullable").directBridgeParamIndices shouldEqual emptySet()
        methods.getValue("load").directBridgeReturn.shouldBeTrue()
        methods.getValue("loadNullable").directBridgeReturn.shouldBeFalse()
        methods.getValue("outcome").directBridgeReturn.shouldBeTrue()
        methods.getValue("stored").directBridgeReturn.shouldBeTrue()
        methods.getValue("stored_=").directBridgeParamIndices shouldEqual setOf(0)
        methods.getValue("maybe").directBridgeReturn.shouldBeFalse()
        methods.getValue("maybe_=").directBridgeParamIndices shouldEqual emptySet()
    }

    @Test
    fun `a var of the class typed by a value class not derived as AnyVal bridges its setter`() {
        val other = KTypeRef(SAMPLE, NES("Other"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
        val result = map(
            ON,
            [
                percentClass().copy(
                    properties = [
                        KPropertyDecl(NES("value"), KTypeRef.INT),
                        KPropertyDecl(NES("other"), other, isMutable = true),
                    ],
                ),
            ],
        )
        result.diagnostics.shouldBeEmpty()
        val setter = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("other_=") }
        setter.directBridgeParamIndices shouldEqual setOf(0)
    }

    @Test
    fun `a member of the class that holds a nullable value class over a reference keeps the underlying type`() {
        val other = KTypeRef(
            SAMPLE,
            NES("Other"),
            isValueClass = true,
            valueClassUnderlying = KTypeRef.STRING,
            isNullable = true,
        )
        val result = map(
            ON,
            [percentClass(functions = [fn("holdsOther", returnType = other, params = [KValueParam(NES("o"), other)])])],
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("holdsOther") }
        method.directBridgeReturn.shouldBeFalse()
        method.returnType.descriptor().toString() shouldEqual "Ljava/lang/String;"
    }

    @Test
    fun `a member of the class that holds a value class not derived as AnyVal is derived and bridged`() {
        val other = KTypeRef(SAMPLE, NES("Other"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
        val result = map(
            ON,
            [percentClass(functions = [fn("holdsOther", returnType = other, params = [KValueParam(NES("o"), other)])])],
        )
        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single { it.name == NES("holdsOther") }
        method.directBridgeReturn.shouldBeTrue()
        method.directBridgeParamIndices shouldEqual setOf(0)
    }

    @Test
    fun `suspend, generic and extension members of the class are derived as bridged members`() {
        val result = map(
            ON,
            [
                percentClass(
                    functions = [
                        fn("suspending", isSuspend = true, params = []),
                        fn("generic", returnType = KTypeRef.INT, params = [])
                            .copy(typeParameters = [KTypeParam(NES("T"))]),
                        fn(
                            "scaled",
                            returnType = KTypeRef.INT,
                            params = [],
                            receiver = KValueParam(NES("\$this\$scaled"), KTypeRef.INT),
                        ),
                    ],
                ),
            ],
        )
        result.diagnostics.shouldBeEmpty()
        val members = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
        members.map { it.name.toString() } shouldContain "suspending"
        members.map { it.name.toString() } shouldContain "generic"
        members.map { it.name.toString() } shouldContain "scaled"
        members.all { it.valueClassMemberBridge }.shouldBeTrue()
    }

    @Test
    fun `a var of the class derives a getter and a setter def`() {
        val result = map(
            ON,
            [
                percentClass().copy(
                    properties = [
                        KPropertyDecl(NES("value"), KTypeRef.INT),
                        KPropertyDecl(NES("level"), KTypeRef.INT, isMutable = true),
                    ],
                ),
            ],
        )
        result.diagnostics.shouldBeEmpty()
        val members = result.units
            .single { it.unit.classDef?.simpleName == NES("Percent") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
        members.map { it.name.toString() } shouldContain "level"
        val setter = members.single { it.name == NES("level_=") }
        setter.hostSourceName shouldEqual NES("setLevel")
        setter.params.single().type shouldEqual Scala3TypeRef.INT
        setter.returnType shouldEqual Scala3TypeRef.UNIT
    }

    @Test
    fun `a top-level var typed by the class is derived without a diagnostic`() {
        val result = KModule(
            [
                KFileDecl(
                    SAMPLE,
                    NES("Lib.kt"),
                    classes = [percentClass()],
                    topLevelFunctions = [sanity],
                    topLevelProperties = [KPropertyDecl(NES("current"), PERCENT, isMutable = true)],
                ),
            ],
        ).mapped(ON)
        result.diagnostics.shouldBeEmpty()
        result.units
            .single {
                it.unit.objectDef
                    ?.simpleName
                    ?.toString()
                    ?.endsWith("\$package") == true
            }.unit.objectDef
            .shouldNotBeNull()
            .values
            .single { it.name == NES("current") }
            .isMutable
            .shouldBeTrue()
    }

    @Test
    fun `a class type parameter bounded by the class is refused and a method one is derived`() {
        val bounded = listOf(KTypeParam(NES("T"), upperBounds = [PERCENT]))
        val holder = KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            typeParameters = bounded,
        )
        val tools = KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Tools"),
            shape = KPlainClass(),
            functions = [fn("keep").copy(typeParameters = bounded)],
        )
        val result = map(ON, [holder, tools])
        result.diagnostics.shouldHaveDiagnosticContaining(
            "kettle.sample.Holder.T",
            "is bounded by a value class derived as a Scala AnyVal class",
        )
        result.units
            .single { it.unit.classDef?.simpleName == NES("Tools") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldContain "keep"
    }

    @Test
    fun `an interface member with a body that takes the class is refused and an abstract one is derived`() {
        val sink = KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Sink"),
            shape = KInterface(),
            functions = [
                fn("put", params = [KValueParam(NES("p"), PERCENT)]).copy(isAbstract = true),
                fn("twice"),
            ],
        )
        val result = map(ON, [sink])
        result.diagnostics.shouldHaveDiagnosticContaining("kettle.sample.Sink.twice", "not supported yet")
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Sink") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual ["put"]
    }

    @Test
    fun `an open interface member with a body over the class is derived open and marked for dispatch`() {
        val sink = KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Sink"),
            shape = KInterface(),
            functions = [
                fn("twice").copy(isFinal = false),
                fn("spread", params = [KValueParam(NES("p"), PERCENT)]).copy(isFinal = false, isSuspend = true),
            ],
        )
        val result = map(ON, [sink])
        result.diagnostics.shouldHaveDiagnosticContaining("kettle.sample.Sink.spread", "not supported yet")
        val twice = result.units
            .single { it.unit.classDef?.simpleName == NES("Sink") }
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single()
        twice.name shouldEqual NES("twice")
        twice.anyValDispatch.shouldBeTrue()
        twice.isFinal.shouldBeFalse()
    }

    @Test
    fun `an abstract interface property of the class is derived`() {
        val holder = KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Holder"),
            shape = KInterface(),
            properties = [KPropertyDecl(NES("p"), PERCENT, isAbstract = true)],
        )
        val result = map(ON, [percentClass(), holder])
        result.diagnostics.shouldBeEmpty()
        result.units
            .single { it.unit.classDef?.simpleName == NES("Holder") }
            .unit.classDef
            .shouldNotBeNull()
            .values
            .map { it.name.toString() } shouldEqual ["p"]
    }

    @Test
    fun `an overload of a top level function over the class gets its own JVM name beside a plain one`() {
        val result = map(
            ON,
            [],
            fn("describe", returnType = KTypeRef.STRING),
            KFunctionDecl(
                NES("describe"),
                KTypeRef.STRING,
                valueParameters = [KValueParam(NES("raw"), KTypeRef.INT)],
            ),
        )
        result.diagnostics.shouldBeEmpty()
        val describe = result.facadeMethods().filter { it.name == NES("describe") }
        describe.map { it.targetName?.toString() } shouldEqual ["describe\$Percent", null]
    }

    @Test
    fun `a class property and constructor parameter of the class are unboxed, also a nullable one`() {
        val box = KClassDecl(
            packageName = SAMPLE,
            simpleName = NES("Box"),
            shape = KPlainClass(),
            properties = [
                KPropertyDecl(NES("m"), PERCENT),
                KPropertyDecl(NES("mutM"), PERCENT, isMutable = true),
            ],
            primaryConstructorParams = [KValueParam(NES("m"), PERCENT)],
        )
        val result = map(ON, [percentClass(), box])
        result.diagnostics.shouldBeEmpty()
        val classDef = result.units
            .single { it.unit.classDef?.simpleName == NES("Box") }
            .unit
            .classDef
            .shouldNotBeNull()
        val ctorType = classDef.ctorParams.single().type
        ctorType
            .shouldBeInstanceOf<Scala3TypeRef.TopLevel>()
            .valueErasure
            .shouldNotBeNull()
        classDef.values.map { it.name.toString() } shouldEqual ["m", "mutM"]

        val nullable = box.copy(
            simpleName = NES("NullableBox"),
            properties = [KPropertyDecl(NES("m"), PERCENT.copy(isNullable = true))],
            primaryConstructorParams = [KValueParam(NES("m"), PERCENT.copy(isNullable = true))],
        )
        val nullableResult = map(ON, [percentClass(), nullable])
        nullableResult.diagnostics.shouldBeEmpty()
        nullableResult.units
            .single { it.unit.classDef?.simpleName == NES("NullableBox") }
            .unit
            .classDef
            .shouldNotBeNull()
            .ctorParams
            .single()
            .type.isNullableAnyVal
            .shouldBeTrue()
    }

    @Test
    fun `a value class with a supertype, a type parameter, a reference underlying or in the kotlin package keeps its representation`() {
        val withSupertype = PERCENT.copy(valueClassHasExtraSupertype = true)
        val stringBacked = KTypeRef(SAMPLE, NES("Name"), isValueClass = true, valueClassUnderlying = KTypeRef.STRING)
        val unsigned = KTypeRef(NES("kotlin"), NES("UInt"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
        val nested = KTypeRef(SAMPLE, NES("Outer.Inner"), isValueClass = true, valueClassUnderlying = KTypeRef.INT)
        val result = map(
            ON,
            [],
            fn("a", returnType = withSupertype, params = [KValueParam(NES("p"), withSupertype)]),
            fn("b", returnType = stringBacked, params = [KValueParam(NES("p"), stringBacked)]),
            fn("c", returnType = unsigned, params = [KValueParam(NES("p"), unsigned)]),
            fn("d", returnType = nested, params = [KValueParam(NES("p"), nested)]),
        )
        result.diagnostics.shouldBeEmpty()
        result.facadeMethods().filter { it.name != NES("sanity") }.forEach { it.erasesAnyVal().shouldBeFalse() }
    }
}
