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
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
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
    assertEquals(2, matches.size, "expected exactly two members named $name, got: $matches")
    assertEquals(1, matches.count { it.suspendClause != null }, "expected exactly one suspend member named $name")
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.suspendClause != null)
        assertEquals(Scala3TypeRef.INT, method.returnType)
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.INT), method.suspendClause?.param?.type)
        assertEquals(
            $$"$completion",
            method.suspendClause
                ?.param
                ?.name
                ?.toString(),
        )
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf(NES("T")), method.typeParams.map { it.name })
        assertEquals(listOf("x"), method.params.map { it.name.toString() })
        assertEquals(
            Scala3TypeRef.continuation(Scala3TypeRef.typeParam(NES("T"))),
            method.suspendClause?.param?.type,
        )
    }

    @Test
    fun `a suspend function returning Unit maps a Continuation of Unit`() {
        val fn = KFunctionDecl(NES("fireAndForget"), KTypeRef.UNIT, isSuspend = true)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.UNIT), method.suspendClause?.param?.type)
    }

    @Test
    fun `a non-suspend function maps byte-for-byte as before -- regression`() {
        val fn = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [fn])
        val result = mapModule(KModule([file]))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.suspendClause == null)
        assertNull(method.suspendClause?.param)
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name.toString() })
        assertTrue(method.suspendClause != null)
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.STRING), method.suspendClause?.param?.type)
    }

    @Test
    fun `a suspend object-member function maps identically to the top-level case`() {
        val fn = KFunctionDecl(NES("answer"), KTypeRef.INT, isSuspend = true)
        val helpers =
            KClassDecl(packageName = PKG, simpleName = NES("Helpers"), shape = KObject(), functions = [fn])
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [helpers])
        val result = mapModule(KModule([file]))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.suspendClause != null)
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.INT), method.suspendClause?.param?.type)
    }

    @Test
    fun `a suspend function with a default-valued parameter is refused, and the module still maps every other declaration`() {
        val broken = KFunctionDecl(
            NES("greet"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("name"), KTypeRef.STRING, hasDefault = true)],
            isSuspend = true,
        )
        val fine = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [broken, fine])
        val result = mapModule(KModule([file]))

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING, unsupported.construct)
        assertTrue(unsupported.render().contains("greet"))
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plain"), methods.map { it.name.toString() })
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(2, methods.size)
        assertTrue(methods.none { it.suspendClause != null })
    }

    /** SUSPEND-03: a suspend extension function composes receiverParam and the trailing Continuation on one def. */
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.suspendClause != null)
        assertTrue(method.isExtension)
        assertEquals("self", method.receiverParam?.name?.toString())
        assertEquals(Scala3TypeRef.INT, method.receiverParam?.type)
        assertTrue(method.params.isEmpty())
        assertEquals(
            $$"$completion",
            method.suspendClause
                ?.param
                ?.name
                ?.toString(),
        )
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.INT), method.suspendClause?.param?.type)
        assertEquals(Scala3TypeRef.INT, method.returnType)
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name.toString() })
        assertEquals("self", method.receiverParam?.name?.toString())
        assertEquals(listOf("x"), method.params.map { it.name.toString() })
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.STRING), method.suspendClause?.param?.type)
        assertTrue(method.suspendClause != null)
    }

    /**
     * Negative control: [KFunctionDecl.toScala3] is the SAME call site for top-level, object,
     * AND class/interface members ([KotlinToScala3Mapper.mapClassDef]'s `functions.flatMap { it.map(...) }`),
     * so the existing `isSuspend && valueClassMangledHost` refusal already fires here too -- re-measured
     * on a class-body member rather than assumed from the top-level/extension precedent.
     */
    @Test
    fun `a suspend class member taking a value class is refused with SUSPEND_VALUE_CLASS_COMPOUNDING, and the class keeps its other members`() {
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

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING, unsupported.construct)
        assertTrue(unsupported.render().contains("lengthSuspend"))
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Track") }
            .unit.classDef!!
            .methods
        assertEquals(listOf("ok"), methods.map { it.name.toString() })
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

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING, unsupported.construct)
        assertTrue(unsupported.render().contains("lengthSuspend"))
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Track") }
            .unit.classDef!!
            .methods
        assertEquals(listOf("ok"), methods.map { it.name.toString() })
    }

    @Test
    fun `a same-named suspend and non-suspend top-level pair with differing own params both survive mapping`() {
        val plain =
            KFunctionDecl(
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
                ), KValueParam(NES("tag"), KTypeRef.STRING),
            ],
            isSuspend = true,
        )
        val file = KFileDecl(PKG, NES("Suspend.kt"), topLevelFunctions = [plain, suspend])
        val result = mapModule(KModule([file]))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val (suspendDef, plainDef) = pairNamed(
            result.units
                .single()
                .unit.objectDef!!
                .methods,
            "load",
        )
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.STRING), suspendDef.suspendClause?.param?.type)
        assertEquals(listOf("id", "tag"), suspendDef.params.map { it.name.toString() })
        assertNull(plainDef.suspendClause?.param)
        assertTrue(plainDef.suspendClause == null)
        assertEquals(listOf("id"), plainDef.params.map { it.name.toString() })
    }

    @Test
    fun `a suspend and non-suspend pair whose own params erase identically get distinct overloadKeys and both are kept`() {
        val plain =
            KFunctionDecl(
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val (suspendDef, plainDef) = pairNamed(
            result.units
                .single()
                .unit.objectDef!!
                .methods,
            "tally",
        )
        val suspendKey = suspendDef.jvmOverloadKey
        val plainKey = plainDef.jvmOverloadKey
        assertNotEquals(plainKey, suspendKey, "the trailing Continuation must distinguish the suspend twin")
        assertEquals(NES(plainKey.toString().dropLast(1) + "Lkotlin/coroutines/Continuation;)"), suspendKey)
        assertTrue(plainDef.synthesis !is Scala3DefaultForward)
        assertTrue(suspendDef.synthesis !is Scala3DefaultForward)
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

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val (suspendDef, plainDef) = pairNamed(
            result.units
                .single()
                .unit.objectDef!!
                .methods,
            "edge",
        )
        assertEquals(1, plainDef.params.size)
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.INT), plainDef.params.single().type)
        assertNull(plainDef.suspendClause?.param)
        assertTrue(suspendDef.params.isEmpty())
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.INT), suspendDef.suspendClause?.param?.type)
        assertEquals(NES("edge(Lkotlin/coroutines/Continuation;)"), plainDef.jvmOverloadKey)
        assertEquals(plainDef.jvmOverloadKey, suspendDef.jvmOverloadKey)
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
        val svc =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Svc"),
                shape = KPlainClass(),
                functions = [plain, suspend],
            )
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [svc])
        val result = mapModule(KModule([file]))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Svc") }
            .unit.classDef!!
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
        val svc =
            KClassDecl(
                packageName = PKG,
                simpleName = NES("Svc"),
                shape = KInterface(),
                functions = [plain, suspend],
            )
        val file = KFileDecl(PKG, NES("Suspend.kt"), classes = [svc])
        val result = mapModule(KModule([file]))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val methods = result.units
            .single { it.unit.classDef?.simpleName == NES("Svc") }
            .unit.classDef!!
            .methods
        pairNamed(methods, "get")
    }
}
