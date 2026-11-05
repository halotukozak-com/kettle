package dev.kettle.plugin

import dev.kettle.metadata.MetadataExtractionResult
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * The SUSPEND-01 differential test. Compiles ONE fixture ONCE through the shipped IR-plugin path (the IR
 * oracle) and points the metadata front-end at that same compile's `.class` output, per this repo's
 * [InnerClassDifferentialTest] / [DataEnumSealedDifferentialTest] convention. The flag checked here
 * (`KFunctionDecl.isSuspend`) is a DECLARATION fact only — nothing downstream consumes it yet.
 *
 * The SC4 tests below measure a SEPARATE construct -- a suspend function TYPE, as opposed to a suspend
 * function declaration -- and are unaffected by this phase's own SC3 change: `isSuspend` is added to
 * `KFunctionDecl` only, and neither `IrModuleExtractor`'s `IrType.toKotlin()` nor `MetadataTypeMapper`'s
 * classifier logic appears anywhere in this phase's diff. A reader can check that claim directly with
 * `git diff` over this phase's own commits against `kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin
 * /ir/IrModuleExtractor.kt` and `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata
 * /MetadataTypeMapper.kt`.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class SuspendDetectionDifferentialTest {
    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private lateinit var oracle: KModule
    private lateinit var metadata: MetadataExtractionResult

    @BeforeAll
    fun compileOnce(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile(
            "SuspendDetect.kt" to SOURCE,
            workingDir = tmp.toFile(),
            outputDir = tmp.resolve("classes").toFile(),
        )
        check(result.success) { "suspend-detection fixture compilation failed:\n" + result.messages }
        oracle = result.extractedModules.single()
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, [kotlinStdlibJar])
    }

    @Test
    fun `SC3 -- both front-ends report isSuspend true for a real top-level suspend fun`() {
        assertTrue(functionNamed(oracle, "plainSuspend").isSuspend, "IR oracle must read IrSimpleFunction.isSuspend")
        assertTrue(
            functionNamed(metadata.module, "plainSuspend").isSuspend,
            "metadata path must read KmFunction.isSuspend",
        )
    }

    @Test
    fun `SC3 falsifiability control -- both front-ends report isSuspend false for an ordinary fun`() {
        assertFalse(functionNamed(oracle, "plainOrdinary").isSuspend, "IR oracle must read IrSimpleFunction.isSuspend")
        assertFalse(
            functionNamed(metadata.module, "plainOrdinary").isSuspend,
            "metadata path must read KmFunction.isSuspend",
        )
    }

    @Test
    fun `SC3 -- a suspend member function is detected on both paths too`() {
        assertTrue(
            functionNamed(oracle, "memberSuspend").isSuspend,
            "IR oracle must read IrSimpleFunction.isSuspend for a member",
        )
        assertTrue(
            functionNamed(metadata.module, "memberSuspend").isSuspend,
            "metadata path must read KmFunction.isSuspend for a member",
        )
        assertFalse(functionNamed(oracle, "memberOrdinary").isSuspend)
        assertFalse(functionNamed(metadata.module, "memberOrdinary").isSuspend)
    }

    // --- SC4: the suspend-function-TYPE construct is measured and pinned SEPARATELY per front-end --------
    //
    // Measured (see 49-02-suspend-detection.txt's "## Measured classifier shapes"): neither `IrModuleExtractor
    // .IrType.toKotlin()` nor `MetadataTypeMapper`'s classifier logic appears in this phase's diff (`git diff`
    // over this phase's own attribution-filtered commits touches only `KFunctionDecl`, `IrModuleExtractor
    // .extractFunction`'s one added line, `MetadataMemberExtractor.extractFunction`'s one added line/import,
    // and this test file) -- this measurement is therefore of PRE-EXISTING, untouched behaviour, not of
    // anything SUSPEND-01 changed.

    @Test
    fun `SC4 -- IR front-end -- a suspend function TYPE parameter is the kotlin_coroutines SuspendFunctionN classifier, unrefused and unmapped`() {
        // This classifier has no real .class file on any classpath -- real kotlinc emits the arity-bumped
        // `kotlin.jvm.functions.Function2` instead (pinned by plan 49-01's SuspendAbiGroundTruthTest).
        // `Scala3TypeMapping.isKotlinFunctionType()` checks `packageName == "kotlin"` and therefore does not
        // match this `kotlin.coroutines` classifier; no `unrepresentableConstruct`/`unrepresentableReason`
        // branch names it either, so it is passed through as if representable. This assertion PINS that
        // pre-existing gap; it does not endorse it.
        val t = functionNamed(oracle, "higherOrder").valueParameters.single().type
        assertEquals(NES("kotlin.coroutines"), t.packageName)
        assertEquals(NES("SuspendFunction1"), t.simpleName)
        assertEquals(2, t.typeArguments.size)
    }

    @Test
    fun `SC4 -- metadata front-end -- the same parameter is the arity-bumped kotlin_Function2, with the suspend bit dropped`() {
        // Metadata stores the POST-transform representation (`KmType.isSuspend`'s own KDoc,
        // kotlin/metadata/Attributes.kt:445-459, pinned 2.4.0). `MetadataTypeMapper`'s own
        // `KOTLIN_FUNCTION_TYPE_CLASSIFIER = Regex("^kotlin/Function[0-9]+$")` MATCHES `kotlin/Function2`, so
        // this silently becomes an ordinary function type and `KmType.isSuspend` is never read anywhere in
        // this codebase. Usable-by-accident is not support.
        val t = functionNamed(metadata.module, "higherOrder").valueParameters.single().type
        assertEquals(NES("kotlin"), t.packageName)
        assertEquals(NES("Function2"), t.simpleName)
        assertEquals(3, t.typeArguments.size)
        assertTrue(
            t.typeArguments.any { it.simpleName == NES("Continuation") },
            "expected one of $t's type arguments to be a Continuation, per the measured probe output",
        )
    }

    @Test
    fun `SC4 -- the two front-ends genuinely DISAGREE on this construct, and that disagreement is the finding`() {
        val ir = functionNamed(oracle, "higherOrder").valueParameters.single().type
        val md = functionNamed(metadata.module, "higherOrder").valueParameters.single().type
        assertNotEquals(
            ir.dottedName,
            md.dottedName,
            "SC4 pins a real, honest divergence: if these ever agree, the boundary has moved and " +
                "49-GATE-EVIDENCE.md's SC4 verdict must be re-derived rather than silently inherited",
        )
        // Control: an ordinary (non-suspend) higher-order parameter is NOT a source of divergence -- both
        // front-ends already agree there, so the suspend case's divergence is shown to be specific to
        // `suspend`, not an artifact of function types in general.
        val irOrd = functionNamed(oracle, "ordinaryHigherOrder").valueParameters.single().type
        val mdOrd = functionNamed(metadata.module, "ordinaryHigherOrder").valueParameters.single().type
        assertEquals(NES("kotlin.Function1"), irOrd.dottedName)
        assertEquals(irOrd.dottedName, mdOrd.dottedName)
    }

    @Test
    fun `SC4 -- a suspend-typed PARAMETER does not make its enclosing declaration suspend`() {
        // This is the assertion that makes "not silently absorbed as suspend support for a structurally
        // different construct" mechanically checkable.
        assertFalse(functionNamed(oracle, "higherOrder").isSuspend)
        assertFalse(functionNamed(metadata.module, "higherOrder").isSuspend)
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun functionNamed(module: KModule, name: String): KFunctionDecl {
        val found = mutableListOf<NonEmptyString>()
        for ([_, _, classes, topLevelFunctions] in module.files) {
            for (fn in topLevelFunctions) {
                found += fn.name
                if (fn.name.toString() == name) return fn
            }
            for (c in classes) {
                search(c, name, found)?.let { return it }
            }
        }
        error("function '$name' not found (found: $found)")
    }

    private fun search(
        c: KClassDecl,
        name: String,
        found: MutableList<NonEmptyString>,
    ): KFunctionDecl? {
        for (fn in c.functions) {
            found += fn.name
            if (fn.name == NES(name)) return fn
        }
        for (nested in c.nested) {
            search(nested, name, found)?.let { return it }
        }
        return null
    }

    companion {
        private const val SOURCE = $$"""
package kettle.suspenddetect

suspend fun plainSuspend(x: Int): String = "v=$x"

fun plainOrdinary(x: Int): String = "v=$x"

fun higherOrder(cb: suspend (Int) -> String): String = "unused"

fun ordinaryHigherOrder(cb: (Int) -> String): String = "unused"

class Holder {
    suspend fun memberSuspend(x: Int): String = "v=$x"
    fun memberOrdinary(x: Int): String = "v=$x"
}
"""
    }
}
