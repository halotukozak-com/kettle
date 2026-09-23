package dev.kettle.plugin

import dev.kettle.metadata.MetadataExtractionResult
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertFalse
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
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, listOf(kotlinStdlibJar))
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
        assertTrue(functionNamed(oracle, "memberSuspend").isSuspend, "IR oracle must read IrSimpleFunction.isSuspend for a member")
        assertTrue(
            functionNamed(metadata.module, "memberSuspend").isSuspend,
            "metadata path must read KmFunction.isSuspend for a member",
        )
        assertFalse(functionNamed(oracle, "memberOrdinary").isSuspend)
        assertFalse(functionNamed(metadata.module, "memberOrdinary").isSuspend)
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun functionNamed(module: KModule, name: String): KFunctionDecl {
        val found = mutableListOf<String>()
        for (file in module.files) {
            for (fn in file.topLevelFunctions) {
                found += fn.name
                if (fn.name == name) return fn
            }
            for (c in file.classes) {
                search(c, name, found)?.let { return it }
            }
        }
        error("function '$name' not found (found: $found)")
    }

    private fun search(c: KClassDecl, name: String, found: MutableList<String>): KFunctionDecl? {
        for (fn in c.functions) {
            found += fn.name
            if (fn.name == name) return fn
        }
        for (nested in c.nested) {
            search(nested, name, found)?.let { return it }
        }
        return null
    }

    companion object {
        private const val SOURCE = """
package kettle.suspenddetect

suspend fun plainSuspend(x: Int): String = "v=${'$'}x"

fun plainOrdinary(x: Int): String = "v=${'$'}x"

fun higherOrder(cb: suspend (Int) -> String): String = "unused"

fun ordinaryHigherOrder(cb: (Int) -> String): String = "unused"

class Holder {
    suspend fun memberSuspend(x: Int): String = "v=${'$'}x"
    fun memberOrdinary(x: Int): String = "v=${'$'}x"
}
"""
    }
}
