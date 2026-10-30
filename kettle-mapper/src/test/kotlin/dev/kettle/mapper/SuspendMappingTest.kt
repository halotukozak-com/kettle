package dev.kettle.mapper

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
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
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val PKG = "kettle.sample"
private val INT_REF = KTypeRef("kotlin", "Int")
private val STRING_REF = KTypeRef("kotlin", "String")
private val UNIT_REF = KTypeRef("kotlin", "Unit")
private val DOUBLE_REF = KTypeRef("kotlin", "Double")
private val LOGGER_REF = KTypeRef(PKG, "Logger")
private val T_REF = KTypeRef.typeParameter("T")
private val METERS_REF =
    KTypeRef(PKG, "Meters", isValueClass = true, valueClassUnderlying = KTypeRef("kotlin", "Double"))
private val LIST_OF_STRING_REF = KTypeRef("kotlin.collections", "List", typeArguments = listOf(STRING_REF))
private val LIST_OF_INT_REF = KTypeRef("kotlin.collections", "List", typeArguments = listOf(INT_REF))
private val CONTINUATION_OF_INT_REF = KTypeRef("kotlin.coroutines", "Continuation", typeArguments = listOf(INT_REF))

/** Asserts exactly one suspend/one non-suspend member named [name] survived mapping, returns (suspend, plain). */
private fun pairNamed(methods: List<Scala3DefDef>, name: String): Pair<Scala3DefDef, Scala3DefDef> {
    val matches = methods.filter { it.name == name }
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
        val fn = KFunctionDecl("answer", INT_REF, isSuspend = true)
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.suspendClause != null)
        assertEquals(Scala3TypeRef.INT, method.returnType)
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.INT), method.suspendClause?.param?.type)
        assertEquals("\$completion", method.suspendClause?.param?.name)
    }

    @Test
    fun `a suspend generic function maps params and typeParams unchanged with a Continuation of the type param`() {
        val fn = KFunctionDecl(
            "identity",
            T_REF,
            typeParameters = listOf(KTypeParam("T")),
            valueParameters = listOf(KValueParam("x", T_REF)),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("T"), method.typeParams.map { it.name })
        assertEquals(listOf("x"), method.params.map { it.name })
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.typeParam("T")), method.suspendClause?.param?.type)
    }

    @Test
    fun `a suspend function returning Unit maps a Continuation of Unit`() {
        val fn = KFunctionDecl("fireAndForget", UNIT_REF, isSuspend = true)
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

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
        val fn = KFunctionDecl("plain", INT_REF)
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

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
            "described",
            STRING_REF,
            contextParameters = listOf(KValueParam("logger", LOGGER_REF)),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name })
        assertTrue(method.suspendClause != null)
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.STRING), method.suspendClause?.param?.type)
    }

    @Test
    fun `a suspend object-member function maps identically to the top-level case`() {
        val fn = KFunctionDecl("answer", INT_REF, isSuspend = true)
        val helpers = KClassDecl(packageName = PKG, simpleName = "Helpers", shape = KObject(), functions = listOf(fn))
        val file = KFileDecl(PKG, Name("Suspend.kt"), classes = listOf(helpers))
        val result = mapModule(KModule(listOf(file)))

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
            "greet",
            STRING_REF,
            valueParameters = listOf(KValueParam("name", STRING_REF, hasDefault = true)),
            isSuspend = true,
        )
        val fine = KFunctionDecl("plain", INT_REF)
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(broken, fine))
        val result = mapModule(KModule(listOf(file)))

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING, unsupported.construct)
        assertTrue(unsupported.render().contains("greet"))
        val methods = result.units
            .single()
            .unit.objectDef!!
            .methods
        assertEquals(listOf("plain"), methods.map { it.name })
    }

    @Test
    fun `a non-suspend function with a default-valued parameter is unaffected -- default-forward synthesis still fires`() {
        val fn = KFunctionDecl(
            "greet",
            STRING_REF,
            valueParameters = listOf(KValueParam("name", STRING_REF, hasDefault = true)),
        )
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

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
            "doubledSuspend",
            INT_REF,
            extensionReceiver = KValueParam("self", INT_REF),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertTrue(method.suspendClause != null)
        assertTrue(method.isExtension)
        assertEquals("self", method.receiverParam?.name)
        assertEquals(Scala3TypeRef.INT, method.receiverParam?.type)
        assertTrue(method.params.isEmpty())
        assertEquals("\$completion", method.suspendClause?.param?.name)
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.INT), method.suspendClause?.param?.type)
        assertEquals(Scala3TypeRef.INT, method.returnType)
    }

    /** The mapper-produced analogue of VarargOverloadDisambiguationSuspendTest's hand-built `described` def. */
    @Test
    fun `a suspend extension function with a leading context param and own params keeps all three clauses`() {
        val fn = KFunctionDecl(
            "described",
            STRING_REF,
            valueParameters = listOf(KValueParam("x", INT_REF)),
            extensionReceiver = KValueParam("self", STRING_REF),
            contextParameters = listOf(KValueParam("logger", LOGGER_REF)),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(fn))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        val method = result.units
            .single()
            .unit.objectDef!!
            .methods
            .single()
        assertEquals(listOf("logger"), method.contextParams.map { it.name })
        assertEquals("self", method.receiverParam?.name)
        assertEquals(listOf("x"), method.params.map { it.name })
        assertEquals(Scala3TypeRef.continuation(Scala3TypeRef.STRING), method.suspendClause?.param?.type)
        assertTrue(method.suspendClause != null)
    }

    /**
     * Negative control: [KFunctionDecl.map] is the SAME call site for top-level, object,
     * AND class/interface members ([KotlinToScala3Mapper.mapClassDef]'s `functions.flatMap { it.map(...) }`),
     * so the existing `isSuspend && valueClassMangledHost` refusal already fires here too -- re-measured
     * on a class-body member rather than assumed from the top-level/extension precedent.
     */
    @Test
    fun `a suspend class member taking a value class is refused with SUSPEND_VALUE_CLASS_COMPOUNDING, and the class keeps its other members`() {
        val lengthSuspend = KFunctionDecl(
            "lengthSuspend",
            DOUBLE_REF,
            valueParameters = listOf(KValueParam("m", METERS_REF)),
            isSuspend = true,
        )
        val ok = KFunctionDecl("ok", INT_REF, isSuspend = true)
        val track =
            KClassDecl(
                packageName = PKG,
                simpleName = "Track",
                shape = KPlainClass(),
                functions = listOf(lengthSuspend, ok),
            )
        val file = KFileDecl(PKG, Name("Suspend.kt"), classes = listOf(track))
        val result = mapModule(KModule(listOf(file)))

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING, unsupported.construct)
        assertTrue(unsupported.render().contains("lengthSuspend"))
        val methods = result.units
            .single { it.unit.classDef?.simpleName == "Track" }
            .unit.classDef!!
            .methods
        assertEquals(listOf("ok"), methods.map { it.name })
    }

    @Test
    fun `a suspend interface member returning a value class is refused the same way`() {
        val lengthSuspend = KFunctionDecl("lengthSuspend", METERS_REF, isSuspend = true)
        val ok = KFunctionDecl("ok", INT_REF, isSuspend = true)
        val track =
            KClassDecl(
                packageName = PKG,
                simpleName = "Track",
                shape = KInterface(),
                functions = listOf(lengthSuspend, ok),
            )
        val file = KFileDecl(PKG, Name("Suspend.kt"), classes = listOf(track))
        val result = mapModule(KModule(listOf(file)))

        val unsupported = result.unsupported.single()
        assertEquals(UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING, unsupported.construct)
        assertTrue(unsupported.render().contains("lengthSuspend"))
        val methods = result.units
            .single { it.unit.classDef?.simpleName == "Track" }
            .unit.classDef!!
            .methods
        assertEquals(listOf("ok"), methods.map { it.name })
    }

    @Test
    fun `a same-named suspend and non-suspend top-level pair with differing own params both survive mapping`() {
        val plain = KFunctionDecl("load", STRING_REF, valueParameters = listOf(KValueParam("id", INT_REF)))
        val suspend = KFunctionDecl(
            "load",
            STRING_REF,
            valueParameters = listOf(KValueParam("id", INT_REF), KValueParam("tag", STRING_REF)),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(plain, suspend))
        val result = mapModule(KModule(listOf(file)))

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
        assertEquals(listOf("id", "tag"), suspendDef.params.map { it.name })
        assertNull(plainDef.suspendClause?.param)
        assertTrue(plainDef.suspendClause == null)
        assertEquals(listOf("id"), plainDef.params.map { it.name })
    }

    @Test
    fun `a suspend and non-suspend pair whose own params erase identically get distinct overloadKeys and both are kept`() {
        val plain = KFunctionDecl("tally", INT_REF, valueParameters = listOf(KValueParam("xs", LIST_OF_STRING_REF)))
        val suspend = KFunctionDecl(
            "tally",
            INT_REF,
            valueParameters = listOf(KValueParam("xs", LIST_OF_INT_REF)),
            isSuspend = true,
        )
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(plain, suspend))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val (suspendDef, plainDef) = pairNamed(
            result.units
                .single()
                .unit.objectDef!!
                .methods,
            "tally",
        )
        val suspendKey = jvmOverloadKey(suspendDef)
        val plainKey = jvmOverloadKey(plainDef)
        assertNotEquals(plainKey, suspendKey, "the trailing Continuation must distinguish the suspend twin")
        assertEquals(plainKey.dropLast(1) + "Lkotlin/coroutines/Continuation;)", suspendKey)
        assertTrue(plainDef.synthesis !is Scala3DefaultForward)
        assertTrue(suspendDef.synthesis !is Scala3DefaultForward)
    }

    @Test
    fun `a non-suspend twin taking an ordinary Continuation param and a zero-arg suspend fun both survive mapping`() {
        val plain = KFunctionDecl(
            "edge",
            STRING_REF,
            valueParameters = listOf(KValueParam("c", CONTINUATION_OF_INT_REF)),
        )
        val suspend = KFunctionDecl("edge", INT_REF, isSuspend = true)
        val file = KFileDecl(PKG, Name("Suspend.kt"), topLevelFunctions = listOf(plain, suspend))
        val result = mapModule(KModule(listOf(file)))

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
        assertEquals("edge(Lkotlin/coroutines/Continuation;)", jvmOverloadKey(plainDef))
        assertEquals(jvmOverloadKey(plainDef), jvmOverloadKey(suspendDef))
    }

    @Test
    fun `a same-named suspend and non-suspend class member pair both survive mapClassDef`() {
        val plain = KFunctionDecl("get", INT_REF)
        val suspend = KFunctionDecl(
            "get",
            INT_REF,
            valueParameters = listOf(KValueParam("x", INT_REF)),
            isSuspend = true,
        )
        val svc =
            KClassDecl(packageName = PKG, simpleName = "Svc", shape = KPlainClass(), functions = listOf(plain, suspend))
        val file = KFileDecl(PKG, Name("Suspend.kt"), classes = listOf(svc))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val methods = result.units
            .single { it.unit.classDef?.simpleName == "Svc" }
            .unit.classDef!!
            .methods
        pairNamed(methods, "get")
    }

    @Test
    fun `a same-named suspend and non-suspend interface member pair both survive mapClassDef`() {
        val plain = KFunctionDecl("get", INT_REF, isAbstract = true)
        val suspend = KFunctionDecl(
            "get",
            INT_REF,
            valueParameters = listOf(KValueParam("x", INT_REF)),
            isSuspend = true,
            isAbstract = true,
        )
        val svc =
            KClassDecl(packageName = PKG, simpleName = "Svc", shape = KInterface(), functions = listOf(plain, suspend))
        val file = KFileDecl(PKG, Name("Suspend.kt"), classes = listOf(svc))
        val result = mapModule(KModule(listOf(file)))

        assertTrue(result.diagnostics.isEmpty(), "unexpected diagnostics: " + result.diagnostics)
        assertTrue(result.unsupported.isEmpty(), "unexpected unsupported: " + result.unsupported)
        val methods = result.units
            .single { it.unit.classDef?.simpleName == "Svc" }
            .unit.classDef!!
            .methods
        pairNamed(methods, "get")
    }
}
