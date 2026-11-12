package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KInterface
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.testing.shouldHaveConstruct
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val LOGGER_REF = KTypeRef(PKG, NES("Logger"))
private val T_REF = KTypeRef.typeParameter(NES("T"))
private val METERS_REF =
    KTypeRef(PKG, NES("Meters"), isValueClass = true, valueClassUnderlying = KTypeRef.DOUBLE)
private val LIST_OF_STRING_REF =
    KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.STRING])
private val LIST_OF_INT_REF =
    KTypeRef(NES("kotlin.collections"), NES("List"), typeArguments = [KTypeRef.INT])
private val CONTINUATION_OF_INT_REF =
    KTypeRef(NES("kotlin.coroutines"), NES("Continuation"), typeArguments = [KTypeRef.INT])

/** Asserts exactly one suspend/one non-suspend member named [name] survived mapping, returns (suspend, plain). */
private fun pairNamed(methods: List<Scala3DefDef>, name: String): Pair<Scala3DefDef, Scala3DefDef> {
    val matches = methods.filter { it.name == NES(name) }
    withClue("expected exactly two members named $name, got: $matches") {
        matches shouldHaveSize 2
    }
    matches.count { it.suspendClause != null } shouldBe 1
    val suspendDef = matches.single { it.suspendClause != null }
    val plainDef = matches.single { it.suspendClause == null }
    return suspendDef to plainDef
}

/**
 * Coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked -- this is the first point in the
 * whole pipeline where `isSuspend` changes `KFunctionDecl.map`'s output at all. Structured exactly like
 * [ContextParameterMappingTest]. TASTY/JVM proof happens elsewhere (`kettle-tasty-emitter`'s suspend tests).
 */
class SuspendMappingTest {
    private fun mapModule(module: KModule) = module.mapped()

    @Test
    fun `a suspend function with zero params and a primitive return maps isSuspend and a Continuation completion param`() {
        val fn = KFunctionDecl(NES("answer"), KTypeRef.INT, isSuspend = true)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.suspendClause.shouldNotBeNull()
        method.returnType shouldBe Scala3TypeRef.INT
        method.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.INT)
        method.suspendClause?.param?.name?.toString() shouldBe $$"$completion"
    }

    @Test
    fun `a suspend generic function maps params and typeParams unchanged with a Continuation of the type param`() {
        val fn = KFunctionDecl(
            NES("identity"),
            T_REF,
            typeParameters = [KTypeParam(NES("T"))],
            valueParameters = [KValueParam(NES("x"), T_REF)],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.typeParams.map { it.name } shouldBe listOf(NES("T"))
        method.params.map { it.name.toString() } shouldBe listOf("x")
        method.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.typeParam(NES("T")))
    }

    @Test
    fun `a suspend function returning Unit maps a Continuation of Unit`() {
        val fn = KFunctionDecl(NES("fireAndForget"), KTypeRef.UNIT, isSuspend = true)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.UNIT)
    }

    @Test
    fun `a non-suspend function maps byte-for-byte as before -- regression`() {
        val fn = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.suspendClause.shouldBeNull()
        method.suspendClause?.param.shouldBeNull()
    }

    @Test
    fun `a suspend function with a leading context parameter maps both contextParams and trailingUsingParam together`() {
        val fn = KFunctionDecl(
            NES("described"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.contextParams.map { it.name.toString() } shouldBe listOf("logger")
        method.suspendClause.shouldNotBeNull()
        method.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.STRING)
    }

    @Test
    fun `a suspend object-member function maps identically to the top-level case`() {
        val fn = KFunctionDecl(NES("answer"), KTypeRef.INT, isSuspend = true)
        val helpers = KClassDecl(packageName = PKG, simpleName = NES("Helpers"), shape = KObject(), functions = [fn])
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [helpers])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.suspendClause.shouldNotBeNull()
        method.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.INT)
    }

    @Test
    fun `a suspend function with a trailing default-valued parameter gets a reduced-arity overload that keeps the Continuation`() {
        val greet = KFunctionDecl(
            NES("greet"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("name"), KTypeRef.STRING),
                KValueParam(NES("greeting"), KTypeRef.STRING, hasDefault = true),
            ],
            isSuspend = true,
        )
        val fine = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [greet, fine])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
        val greets = methods.filter { it.name == NES("greet") }
        greets shouldHaveSize 2
        greets.forAll { it.suspendClause.shouldNotBeNull() }
        val (full, reduced) = greets.partition { it.synthesis == null }
        full.single().params.map { it.name.toString() } shouldBe listOf("name", "greeting")
        reduced.single().params.map { it.name.toString() } shouldBe listOf("name")
        val forward = reduced.single().synthesis as Scala3DefaultForward
        forward.mask shouldBe 0b10
        forward.droppedParams.map { it.name.toString() } shouldBe listOf("greeting")
        methods.map { it.name.toString() }.contains("plain").shouldBeTrue()
    }

    @Test
    fun `a suspend function with a non-trailing default-valued parameter gets one overload per dropped subset`() {
        val mid = KFunctionDecl(
            NES("mid"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("a"), KTypeRef.INT, hasDefault = true),
                KValueParam(NES("b"), KTypeRef.STRING),
                KValueParam(NES("c"), KTypeRef.INT, hasDefault = true),
            ],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [mid])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
        methods.forAll { it.suspendClause.shouldNotBeNull() }
        methods
            .mapNotNull { (it.synthesis as? Scala3DefaultForward)?.mask }
            .toSet() shouldBe setOf(0b100, 0b001, 0b101)
    }

    @Test
    fun `a suspend class member with a default-valued parameter gets a reduced-arity overload`() {
        val send = KFunctionDecl(
            NES("send"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("to"), KTypeRef.STRING),
                KValueParam(NES("subject"), KTypeRef.STRING, hasDefault = true),
            ],
            isSuspend = true,
        )
        val mailer = KClassDecl(
            packageName = PKG,
            simpleName = NES("Mailer"),
            shape = KPlainClass(),
            functions = [send],
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [mailer])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Mailer") }
            .unit.classDef.shouldNotBeNull()
            .methods
        methods shouldHaveSize 2
        methods.forAll { it.suspendClause.shouldNotBeNull() }
        methods.count { it.synthesis is Scala3DefaultForward } shouldBe 1
    }

    @Test
    fun `a suspend function taking a value class and a default-valued parameter is still refused`() {
        val broken = KFunctionDecl(
            NES("scale"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(NES("m"), METERS_REF),
                KValueParam(NES("by"), KTypeRef.INT, hasDefault = true),
            ],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [broken])
        val result = mapModule(KModule([file]))

        result.unsupported.single().render() shouldContain "scale"
        result.units.flatMap { it.unit.objectDef?.methods.orEmpty() }.shouldBeEmpty()
    }

    @Test
    fun `a suspend function taking a value class parameter maps erased and marks the mangled host`() {
        val fn = KFunctionDecl(
            NES("add"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("m"), METERS_REF)],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.suspendClause.shouldNotBeNull()
        method.valueClassMangledHost.shouldBeTrue()
        method.params.single().type shouldBe Scala3TypeRef.DOUBLE
    }

    @Test
    fun `a suspend extension on a value class receiver maps erased and marks the mangled host`() {
        val fn = KFunctionDecl(
            NES("plusOneSuspend"),
            KTypeRef.DOUBLE,
            extensionReceiver = KValueParam(NES("self"), METERS_REF),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.unsupported.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.suspendClause.shouldNotBeNull()
        method.valueClassMangledHost.shouldBeTrue()
        method.receiverParam?.type shouldBe Scala3TypeRef.DOUBLE
    }

    @Test
    fun `a suspend function returning a value class is still refused -- the result is boxed, not erased`() {
        val fn = KFunctionDecl(NES("fresh"), METERS_REF, isSuspend = true)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING
        result.units.flatMap { it.unit.objectDef?.methods.orEmpty() }.shouldBeEmpty()
    }

    @Test
    fun `a non-suspend function with a default-valued parameter is unaffected -- default-forward synthesis still fires`() {
        val fn = KFunctionDecl(
            NES("greet"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("name"), KTypeRef.STRING, hasDefault = true)],
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
        methods shouldHaveSize 2
        methods.filter { it.suspendClause != null }.shouldBeEmpty()
    }

    /** A suspend extension function composes receiverParam and the trailing Continuation on one def. */
    @Test
    fun `a suspend extension function maps receiverParam and trailingUsingParam together on one def`() {
        val fn = KFunctionDecl(
            NES("doubledSuspend"),
            KTypeRef.INT,
            extensionReceiver = KValueParam(NES("self"), KTypeRef.INT),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.suspendClause.shouldNotBeNull()
        method.isExtension.shouldBeTrue()
        method.receiverParam?.name?.toString() shouldBe "self"
        method.receiverParam?.type shouldBe Scala3TypeRef.INT
        method.params.shouldBeEmpty()
        method.suspendClause?.param?.name?.toString() shouldBe $$"$completion"
        method.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.INT)
        method.returnType shouldBe Scala3TypeRef.INT
    }

    /** The mapper-produced analogue of VarargOverloadDisambiguationSuspendTest's hand-built `described` def. */
    @Test
    fun `a suspend extension function with a leading context param and own params keeps all three clauses`() {
        val fn = KFunctionDecl(
            NES("described"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            extensionReceiver = KValueParam(NES("self"), KTypeRef.STRING),
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef.shouldNotBeNull()
            .methods
            .single()
        method.contextParams.map { it.name.toString() } shouldBe listOf("logger")
        method.receiverParam?.name?.toString() shouldBe "self"
        method.params.map { it.name.toString() } shouldBe listOf("x")
        method.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.STRING)
        method.suspendClause.shouldNotBeNull()
    }

    /** [KFunctionDecl.toScala3] is the same call site for top-level, object and class members. */
    @Test
    fun `a suspend class member taking a value class maps erased next to its other members`() {
        val lengthSuspend = KFunctionDecl(
            NES("lengthSuspend"),
            KTypeRef.DOUBLE,
            valueParameters = [KValueParam(NES("m"), METERS_REF)],
            isSuspend = true,
        )
        val ok = KFunctionDecl(NES("ok"), KTypeRef.INT, isSuspend = true)
        val track = KClassDecl(
            packageName = PKG,
            simpleName = NES("Track"),
            shape = KPlainClass(),
            functions = [lengthSuspend, ok],
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [track])
        val result = mapModule(KModule([file]))

        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Track") }
            .unit.classDef.shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldBe listOf("lengthSuspend", "ok")
        methods.single { it.name == NES("lengthSuspend") }.valueClassMangledHost.shouldBeTrue()
    }

    @Test
    fun `a suspend interface member returning a value class is refused the same way`() {
        val lengthSuspend = KFunctionDecl(NES("lengthSuspend"), METERS_REF, isSuspend = true)
        val ok = KFunctionDecl(NES("ok"), KTypeRef.INT, isSuspend = true)
        val track = KClassDecl(
            packageName = PKG,
            simpleName = NES("Track"),
            shape = KInterface(),
            functions = [lengthSuspend, ok],
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [track])
        val result = mapModule(KModule([file]))

        val unsupported = result.unsupported.single() shouldHaveConstruct
            UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING
        unsupported.render() shouldContain "lengthSuspend"
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Track") }
            .unit.classDef.shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldBe listOf("ok")
    }

    @Test
    fun `a same-named suspend and non-suspend top-level pair with differing own params both survive mapping`() {
        val plain = KFunctionDecl(
            NES("load"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("id"), KTypeRef.INT)],
        )
        val suspend = KFunctionDecl(
            NES("load"),
            KTypeRef.STRING,
            valueParameters = [
                KValueParam(
                    NES("id"),
                    KTypeRef.INT,
                ),
                KValueParam(NES("tag"), KTypeRef.STRING),
            ],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [plain, suspend])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val (suspendDef, plainDef) = pairNamed(
            result.units
                .single()
                .unit.objectDef.shouldNotBeNull()
                .methods,
            "load",
        )
        suspendDef.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.STRING)
        suspendDef.params.map { it.name.toString() } shouldBe listOf("id", "tag")
        plainDef.suspendClause?.param.shouldBeNull()
        plainDef.suspendClause.shouldBeNull()
        plainDef.params.map { it.name.toString() } shouldBe listOf("id")
    }

    @Test
    fun `a suspend and non-suspend pair whose own params erase identically get distinct overloadKeys and both are kept`() {
        val plain = KFunctionDecl(
            NES("tally"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("xs"), LIST_OF_STRING_REF)],
        )
        val suspend = KFunctionDecl(
            NES("tally"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("xs"), LIST_OF_INT_REF)],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [plain, suspend])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val (suspendDef, plainDef) = pairNamed(
            result.units
                .single()
                .unit.objectDef.shouldNotBeNull()
                .methods,
            "tally",
        )
        val suspendKey = suspendDef.jvmOverloadKey
        val plainKey = plainDef.jvmOverloadKey
        suspendKey shouldNotBe plainKey
        suspendKey shouldBe NES(plainKey.toString().dropLast(1) + "Lkotlin/coroutines/Continuation;)")
        (plainDef.synthesis is Scala3DefaultForward).shouldBeFalse()
        (suspendDef.synthesis is Scala3DefaultForward).shouldBeFalse()
    }

    @Test
    fun `a non-suspend twin taking an ordinary Continuation param and a zero-arg suspend fun both survive mapping`() {
        val plain = KFunctionDecl(
            NES("edge"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("c"), CONTINUATION_OF_INT_REF)],
        )
        val suspend = KFunctionDecl(NES("edge"), KTypeRef.INT, isSuspend = true)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [plain, suspend])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val (suspendDef, plainDef) = pairNamed(
            result.units
                .single()
                .unit.objectDef.shouldNotBeNull()
                .methods,
            "edge",
        )
        plainDef.params shouldHaveSize 1
        plainDef.params.single().type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.INT)
        plainDef.suspendClause?.param.shouldBeNull()
        suspendDef.params.shouldBeEmpty()
        suspendDef.suspendClause?.param?.type shouldBe Scala3TypeRef.continuation(Scala3TypeRef.INT)
        plainDef.jvmOverloadKey shouldBe NES("edge(Lkotlin/coroutines/Continuation;)")
        suspendDef.jvmOverloadKey shouldBe plainDef.jvmOverloadKey
    }

    @Test
    fun `a same-named suspend and non-suspend class member pair both survive mapClassDef`() {
        val plain = KFunctionDecl(NES("get"), KTypeRef.INT)
        val suspend = KFunctionDecl(
            NES("get"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            isSuspend = true,
        )
        val svc = KClassDecl(
            packageName = PKG,
            simpleName = NES("Svc"),
            shape = KPlainClass(),
            functions = [plain, suspend],
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [svc])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Svc") }
            .unit.classDef.shouldNotBeNull()
            .methods
        pairNamed(methods, "get")
    }

    @Test
    fun `a same-named suspend and non-suspend interface member pair both survive mapClassDef`() {
        val plain = KFunctionDecl(NES("get"), KTypeRef.INT, isAbstract = true)
        val suspend = KFunctionDecl(
            NES("get"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("x"), KTypeRef.INT)],
            isSuspend = true,
            isAbstract = true,
        )
        val svc = KClassDecl(
            packageName = PKG,
            simpleName = NES("Svc"),
            shape = KInterface(),
            functions = [plain, suspend],
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [svc])
        val result = mapModule(KModule([file]))

        result.diagnostics.shouldBeEmpty()
        result.unsupported.shouldBeEmpty()
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Svc") }
            .unit.classDef.shouldNotBeNull()
            .methods
        pairNamed(methods, "get")
    }
}
