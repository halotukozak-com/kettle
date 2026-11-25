package halotukozak.kettle.plugin

import halotukozak.kettle.metadata.MetadataExtractionResult
import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.testing.shouldContainFunctionNamed
import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * This differential test compiles ONE fixture ONCE through the shipped IR-plugin path (the IR
 * oracle) and points the metadata front-end at that same compile's `.class` output, per this repo's
 * [InnerClassDifferentialTest] / [DataEnumSealedDifferentialTest] convention. The flag checked here
 * (`KFunctionDecl.isSuspend`) is a DECLARATION fact only — nothing downstream consumes it yet.
 *
 * The SC4 tests measure a suspend function TYPE, as opposed to a suspend function declaration.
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
        result.shouldCompile()
        oracle = result.extractedModules.single()
        metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, [kotlinStdlibJar])
    }

    @Test
    fun `SC3 -- both front-ends report isSuspend true for a real top-level suspend fun`() {
        functionNamed(oracle, "plainSuspend").isSuspend.shouldBeTrue()
        functionNamed(metadata.module, "plainSuspend").isSuspend.shouldBeTrue()
    }

    @Test
    fun `SC3 falsifiability control -- both front-ends report isSuspend false for an ordinary fun`() {
        functionNamed(oracle, "plainOrdinary").isSuspend.shouldBeFalse()
        functionNamed(metadata.module, "plainOrdinary").isSuspend.shouldBeFalse()
    }

    @Test
    fun `SC3 -- a suspend member function is detected on both paths too`() {
        functionNamed(oracle, "memberSuspend").isSuspend.shouldBeTrue()
        functionNamed(metadata.module, "memberSuspend").isSuspend.shouldBeTrue()
        functionNamed(oracle, "memberOrdinary").isSuspend.shouldBeFalse()
        functionNamed(metadata.module, "memberOrdinary").isSuspend.shouldBeFalse()
    }

    // --- SC4: the suspend-function-TYPE construct, as a parameter type -----------------------------------
    //
    // kotlinc compiles `suspend (Int) -> String` to `kotlin.jvm.functions.Function2<Int, Continuation<String>, Any?>`.
    // The metadata front end reads that arity-bumped type; the IR front end sees the pre-lowering
    // `kotlin.coroutines.SuspendFunction1<Int, String>`, which has no class file, and maps it to the same shape.

    @Test
    fun `SC4 -- IR front-end -- a suspend function TYPE parameter is the arity-bumped kotlin_Function2`() {
        val t = functionNamed(oracle, "higherOrder").valueParameters.single().type
        t.packageName shouldEqual NES("kotlin")
        t.simpleName shouldEqual NES("Function2")
        t.typeArguments shouldHaveSize 3
        t.typeArguments shouldExist { it.simpleName == NES("Continuation") }
    }

    @Test
    fun `SC4 -- metadata front-end -- the same parameter is the arity-bumped kotlin_Function2`() {
        val t = functionNamed(metadata.module, "higherOrder").valueParameters.single().type
        t.packageName shouldEqual NES("kotlin")
        t.simpleName shouldEqual NES("Function2")
        t.typeArguments shouldHaveSize 3
        t.typeArguments shouldExist { it.simpleName == NES("Continuation") }
    }

    @Test
    fun `SC4 -- the two front-ends agree on a suspend function TYPE parameter`() {
        val ir = functionNamed(oracle, "higherOrder").valueParameters.single().type
        val md = functionNamed(metadata.module, "higherOrder").valueParameters.single().type
        ir shouldEqual md
        val irOrd = functionNamed(oracle, "ordinaryHigherOrder").valueParameters.single().type
        val mdOrd = functionNamed(metadata.module, "ordinaryHigherOrder").valueParameters.single().type
        irOrd.dottedName shouldEqual NES("kotlin.Function1")
        mdOrd shouldEqual irOrd
    }

    @Test
    fun `SC4 -- a suspend-typed PARAMETER does not make its enclosing declaration suspend`() {
        // This is the assertion that makes "not silently absorbed as suspend support for a structurally
        // different construct" mechanically checkable.
        functionNamed(oracle, "higherOrder").isSuspend.shouldBeFalse()
        functionNamed(metadata.module, "higherOrder").isSuspend.shouldBeFalse()
    }

    // --- helpers -------------------------------------------------------------------------------------

    private fun functionNamed(module: KModule, name: String): KFunctionDecl = module shouldContainFunctionNamed name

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
