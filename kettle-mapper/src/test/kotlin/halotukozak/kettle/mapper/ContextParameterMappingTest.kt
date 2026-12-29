package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.testing.shouldHaveConstruct
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

private val PKG = NES("kettle.sample")
private val LOGGER_REF = KTypeRef(PKG, NES("Logger"))
private val BOX_REF = KTypeRef(PKG, NES("Box"))

/**
 * Coverage at the MAPPER level ONLY: hand-built [KModule] fixtures run straight through
 * [KotlinToScala3Mapper], no TASTY bytes involved and no scalac invoked.
 *
 * Structured exactly like [ExtensionMappingTest]: build a [KModule]/[KFileDecl] by hand, run the mapper,
 * assert on the resulting [halotukozak.kettle.model.scala3.Scala3SourceUnit] and on `result.unsupported`.
 */
class ContextParameterMappingTest {
    @Test
    fun `a function with one representable context parameter maps into contextParams`() {
        val fn = KFunctionDecl(
            NES("greet"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.contextParams.map { it.name.toString() } shouldEqual listOf("logger")
        method.contextParams.single().type shouldEqual Scala3TypeRef(PKG, NES("Logger"))
        method.params.shouldBeEmpty()
    }

    @Test
    fun `two context parameters map in order, preserved`() {
        val fn = KFunctionDecl(
            NES("greetTwo"),
            KTypeRef.STRING,
            contextParameters = [
                KValueParam(
                    NES("logger"),
                    LOGGER_REF,
                ),
                KValueParam(NES("extra"), KTypeRef.STRING),
            ],
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.contextParams.map { it.name.toString() } shouldEqual listOf("logger", "extra")
    }

    @Test
    fun `a context parameter whose type is unrepresentable is refused, and the module still maps every other declaration`() {
        // Same "nested reference with a non-identifier path segment" idiom ExtensionMappingTest's own
        // unrepresentable-receiver test uses -- still genuinely unrepresentable in v1.
        val nestedType = KTypeRef(PKG, NES("Outer.9Inner"))
        val broken = KFunctionDecl(
            NES("greet"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), nestedType)],
        )
        val fine = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [broken, fine])
        val result = KModule([file]).mapped()

        val unsupported = result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.NESTED_TYPE_REFERENCE
        unsupported.render() shouldContain "greet"
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("plain")
    }

    @Test
    fun `a context parameter whose name is not a plain identifier maps under its own name`() {
        val fn = KFunctionDecl(
            NES("greet"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("my logger"), LOGGER_REF)],
        )
        val fine = KFunctionDecl(NES("plain"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn, fine])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("greet", "plain")
        methods.first().contextParams.map { it.name.toString() } shouldEqual listOf("my logger")
    }

    @Test
    fun `a top-level function whose name is not a plain identifier maps under its own name`() {
        val spaced = KFunctionDecl(NES("parses empty input"), KTypeRef.INT)
        val unicode = KFunctionDecl(NES("größe"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Names.kt"), topLevelFunctions = [spaced, unicode])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldEqual listOf("parses empty input", "größe")
    }

    @Test
    fun `a class-member function whose name is not a plain identifier maps under its own name`() {
        val fn = KFunctionDecl(NES("add one"), KTypeRef.INT)
        val holder = KClassDecl(packageName = PKG, simpleName = NES("Holder"), shape = KPlainClass(), functions = [fn])
        val file = KFileDecl(PKG, NES("Holder.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldEqual listOf("add one")
    }

    @Test
    fun `two members whose names encode to the same JVM name are refused as MEMBER_NAME_COLLISION and the other member stays`() {
        val spaced = KFunctionDecl(NES("a b"), KTypeRef.INT)
        val escaped = KFunctionDecl(NES("a\$u0020b"), KTypeRef.INT)
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [spaced, escaped],
        )
        val file = KFileDecl(PKG, NES("Holder.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        val unsupported = result.unsupported.single() shouldHaveConstruct UnsupportedConstruct.MEMBER_NAME_COLLISION
        unsupported.render() shouldContain "a b"
        result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() } shouldEqual listOf("a\$u0020b")
    }

    /**
     * The context + extension-receiver combination: 10-02's `ContextParameterGroundTruthTest` measured
     * `EXTENSION_WITH_USING_IS_REPRODUCIBLE == true` -- real scalac's own `[PARAM(GIVEN), SPLITCLAUSE,
     * PARAM]` shape for `extension (using ...)(...)` is exactly what Kettle's existing pickler clause
     * machinery already produces once a leading context clause is prepended. The mapper therefore MAPS
     * this combination rather than refusing it -- both fields are populated together.
     */
    @Test
    fun `a context parameter plus an extension receiver both map together, not refused`() {
        val fn = KFunctionDecl(
            NES("described"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            extensionReceiver = KValueParam(NES("self"), BOX_REF),
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.contextParams.map { it.name.toString() } shouldEqual listOf("logger")
        method.receiverParam?.name?.toString() shouldEqual "self"
        method.receiverParam?.type shouldEqual Scala3TypeRef(PKG, NES("Box"))
        method.isExtension.shouldBeTrue()
        method.usingLast.shouldBeTrue()
    }

    @Test
    fun `a contextual extension function without defaults takes its using clause after the receiver`() {
        val fn = KFunctionDecl(
            NES("tag"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("value"), KTypeRef.ANY)],
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            extensionReceiver = KValueParam(NES("self"), KTypeRef.INT),
        )
        val result = KModule([KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.usingLast.shouldBeTrue()
        method.isExtension.shouldBeTrue()
    }

    @Test
    fun `a contextual function without a receiver keeps its using clause first`() {
        val fn = KFunctionDecl(
            NES("tag"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("value"), KTypeRef.ANY)],
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
        )
        val result = KModule([KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])]).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
            .usingLast shouldEqual false
    }

    @Test
    fun `an open contextual extension function keeps its using clause first`() {
        val fn = KFunctionDecl(
            NES("tag"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            extensionReceiver = KValueParam(NES("self"), KTypeRef.INT),
            isFinal = false,
        )
        val result = KModule([KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])]).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
            .usingLast shouldEqual false
    }

    @Test
    fun `contextual overloads of one name share a layout when one of them cannot take the using clause last`() {
        val trailing = KFunctionDecl(
            NES("tag"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            extensionReceiver = KValueParam(NES("self"), KTypeRef.INT),
        )
        val leading = KFunctionDecl(
            NES("tag"),
            KTypeRef.STRING,
            valueParameters = [KValueParam(NES("n"), KTypeRef.INT)],
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            extensionReceiver = KValueParam(NES("self"), KTypeRef.STRING),
            isFinal = false,
        )
        val result = KModule([KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [trailing, leading])]).mapped()

        result.diagnostics.shouldBeEmpty()
        result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { it.usingLast }
            .toSet() shouldEqual
            setOf(false)
    }

    @Test
    fun `a function with no context parameters maps byte-for-byte as before -- regression`() {
        val fn = KFunctionDecl(NES("triple"), KTypeRef.INT)
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .single()
        method.contextParams.shouldBeEmpty()
    }

    /**
     * Class-level fixture, in case a future reader wants a KClassDecl-routed variant nearby -- mirrors
     * ExtensionMappingTest's own object/class-member coverage pattern, kept minimal since mapFunction is
     * the SAME single shared mapping point for all three routings (top-level facade, class member, object
     * member) per its own KDoc.
     */
    @Test
    fun `a class-member function with a context parameter maps identically to the top-level case`() {
        val fn = KFunctionDecl(
            NES("greet"),
            KTypeRef.STRING,
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
        )
        val holder = KClassDecl(
            packageName = PKG,
            simpleName = NES("Holder"),
            shape = KPlainClass(),
            functions = [fn],
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), classes = [holder])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val method = result.units
            .single()
            .unit.classDef
            .shouldNotBeNull()
            .methods
            .single()
        method.contextParams.map { it.name.toString() } shouldEqual listOf("logger")
    }

    @Test
    fun `a leading using clause suppresses default overloads, the operator alias and the JvmName alias together`() {
        val fn = KFunctionDecl(
            NES("plus"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("other"), KTypeRef.INT, hasDefault = true)],
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            isOperator = true,
            jvmMethodName = NES("add"),
            isFinal = false,
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.single() shouldContain "defaulted parameters must be supplied explicitly"
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() } shouldEqual listOf("plus")
        methods.single().params shouldHaveSize 1
    }

    @Test
    fun `a trailing using clause gives a final contextual operator its overloads and aliases`() {
        val fn = KFunctionDecl(
            NES("plus"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("other"), KTypeRef.INT, hasDefault = true)],
            contextParameters = [KValueParam(NES("logger"), LOGGER_REF)],
            isOperator = true,
            jvmMethodName = NES("add"),
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val methods = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
        methods.map { it.name.toString() }.toSet() shouldEqual setOf("plus", "+", "add")
        methods.map { it.usingLast }.toSet() shouldEqual setOf(true)
    }

    @Test
    fun `the same operator without a context parameter does get default overloads, the operator alias and the JvmName alias`() {
        val fn = KFunctionDecl(
            NES("plus"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("other"), KTypeRef.INT, hasDefault = true)],
            isOperator = true,
            jvmMethodName = NES("add"),
        )
        val file = KFileDecl(PKG, NES("Ctx.kt"), topLevelFunctions = [fn])
        val result = KModule([file]).mapped()

        result.diagnostics.shouldBeEmpty()
        val names = result.units
            .single()
            .unit.objectDef
            .shouldNotBeNull()
            .methods
            .map { it.name.toString() }
        // Proves the previous test's negative assertion is not vacuous: the SAME shape, minus the
        // context parameter, really does produce all three suppressed members.
        names shouldContain "+"
        names shouldContain "add"
        names.count { it == "plus" } shouldBeGreaterThanOrEqualTo 2
    }
}
