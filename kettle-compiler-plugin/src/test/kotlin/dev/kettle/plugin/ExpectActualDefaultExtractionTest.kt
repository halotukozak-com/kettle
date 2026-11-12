package dev.kettle.plugin

import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleCompilationResult
import dev.kettle.plugin.support.shouldCompile
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/**
 * Differential regression: does real `-Xmulti-platform`/`-Xcommon-sources` `hasDefault` extraction for an
 * expect-only default match a plain (non-multiplatform) control, across nine shapes? Run against the
 * UNMODIFIED codebase.
 */
class ExpectActualDefaultExtractionTest {
    companion {
        //language=kotlin
        const val COMMON_SOURCE = """
            package kettle.kmpdefault
            @JvmInline value class Meters(val v: Int)
            expect val fallbackName: String
            expect fun greet(name: String = "world"): String
            expect fun greetFallback(name: String = fallbackName): String
            expect fun sum3(a: Int, b: Int = 10, c: Int = 100): Int
            expect fun middle(a: Int, b: Int = 1, c: Int): Int
            expect suspend fun fetch(id: Int, retries: Int = 3): String
            expect fun scale(m: Meters, factor: Int = 2): Int
            expect class Greeter(prefix: String = "hi") { fun hello(name: String = "common-default"): String }
            expect class Conn(host: String) { constructor(host: String, port: Int = 80); fun describe(): String }
            """

        // No `${'$'}`-style string templates in these bodies -- this constant is itself a Kotlin string
        // literal in THIS file, so a literal `$name` here would try to interpolate a variable in this
        // file's own scope rather than landing as text in the generated fixture; plain concatenation sidesteps
        // that entirely and matches every other acceptance-test fixture in this module.
        //language=kotlin
        const val JVM_SOURCE = """
            package kettle.kmpdefault
            actual fun greet(name: String): String = "hello, " + name
            actual val fallbackName: String = "fallback"
            actual fun greetFallback(name: String): String = "hey, " + name
            actual fun sum3(a: Int, b: Int, c: Int): Int = a + b + c
            actual fun middle(a: Int, b: Int, c: Int): Int = a + b + c
            actual suspend fun fetch(id: Int, retries: Int): String = id.toString() + "/" + retries.toString()
            actual fun scale(m: Meters, factor: Int): Int = m.v * factor
            actual class Greeter actual constructor(private val prefix: String) {
                actual fun hello(name: String): String = prefix + ", " + name
            }
            actual class Conn actual constructor(private val host: String) {
                private var port: Int = 0
                actual constructor(host: String, port: Int) : this(host) { this.port = port }
                actual fun describe(): String = host + ":" + port.toString()
            }
            """

        //language=kotlin
        const val PLAIN_SOURCE = """
            package kettle.kmpdefault
            @JvmInline value class Meters(val v: Int)
            val fallbackName: String = "fallback"
            fun greet(name: String = "world"): String = "hello, " + name
            fun greetFallback(name: String = fallbackName): String = "hey, " + name
            fun sum3(a: Int, b: Int = 10, c: Int = 100): Int = a + b + c
            fun middle(a: Int, b: Int = 1, c: Int): Int = a + b + c
            suspend fun fetch(id: Int, retries: Int = 3): String = id.toString() + "/" + retries.toString()
            fun scale(m: Meters, factor: Int = 2): Int = m.v * factor
            class Greeter(private val prefix: String = "hi") {
                fun hello(name: String = "common-default"): String = prefix + ", " + name
            }
            class Conn(private val host: String) {
                private var port: Int = 0
                constructor(host: String, port: Int = 80) : this(host) { this.port = port }
                fun describe(): String = host + ":" + port.toString()
            }
            """
    }

    /** Both real compiles of the same declarations: multiplatform (expect/actual) vs. plain control. */
    private data class CompiledPair(val mppResult: KettleCompilationResult, val plainResult: KettleCompilationResult) {
        val mppModule: KModule get() = mppResult.extractedModules.single()
        val plainModule: KModule get() = plainResult.extractedModules.single()
    }

    private fun compileBoth(tmp: Path): CompiledPair {
        val common = Files.createDirectories(tmp.resolve("common")).resolve("Api.kt")
        val jvm = Files.createDirectories(tmp.resolve("jvm")).resolve("ApiJvm.kt")
        Files.writeString(common, COMMON_SOURCE.trimIndent())
        Files.writeString(jvm, JVM_SOURCE.trimIndent())

        val mppResult = KettleCompilation.compileFiles([common, jvm], workingDir = tmp.resolve("mpp-work").toFile())
        mppResult.shouldCompile()

        val plainResult = KettleCompilation.compile(
            "Api.kt" to PLAIN_SOURCE.trimIndent(),
            workingDir = tmp.resolve("plain-work").toFile(),
        )
        plainResult.shouldCompile()

        return CompiledPair(mppResult, plainResult)
    }

    private fun KModule.function(name: String): KFunctionDecl = files
        .asSequence()
        .flatMap { it.topLevelFunctions.asSequence() }
        .first { it.name == NES(name) }

    private fun KModule.classDecl(name: String): KClassDecl =
        files.asSequence().flatMap { it.classes.asSequence() }.first { it.simpleName == NES(name) }

    private fun List<KValueParam>.flags(): List<Pair<String, Boolean>> = map { it.name.toString() to it.hasDefault }

    /** Method names declared directly on one real compiled `.class`, read back via ASM (no code/debug/frames). */
    private fun classMethodNames(outputDir: Path, internalClassPath: String): List<String> {
        val classFile = outputDir.resolve("$internalClassPath.class")
        withClue(
            "found: " +
                Files.walk(outputDir).use { paths ->
                    paths
                        .filter { it.toString().endsWith(".class") }
                        .map { outputDir.relativize(it).toString() }
                        .toList()
                },
        ) {
            classFile.shouldExist()
        }
        val names = mutableListOf<String>()
        ClassReader(Files.readAllBytes(classFile)).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    names += name
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return names
    }

    @Test
    fun `hasDefault extraction is identical between the multiplatform compile and a plain control, across nine shapes`(
        @TempDir tmp: Path,
    ) {
        val compiled = compileBoth(tmp)
        val mpp = compiled.mppModule
        val plain = compiled.plainModule

        val shapes = [
            "top-level greet.name" to (
                mpp.function("greet").valueParameters.flags() to plain.function("greet").valueParameters.flags()
                ),
            "class-member Greeter.hello.name" to (
                mpp
                    .classDecl("Greeter")
                    .functions
                    .single { it.name == NES("hello") }
                    .valueParameters
                    .flags() to
                    plain
                        .classDecl("Greeter")
                        .functions
                        .single { it.name == NES("hello") }
                        .valueParameters
                        .flags()
                ),
            "primary ctor Greeter.prefix" to (
                mpp.classDecl("Greeter").primaryConstructorParams.flags() to
                    plain.classDecl("Greeter").primaryConstructorParams.flags()
                ),
            "multi-trailing sum3" to (
                mpp.function("sum3").valueParameters.flags() to plain.function("sum3").valueParameters.flags()
                ),
            "non-trailing middle" to (
                mpp.function("middle").valueParameters.flags() to plain.function("middle").valueParameters.flags()
                ),
            "default-referencing-expect-val greetFallback" to (
                mpp.function("greetFallback").valueParameters.flags() to
                    plain.function("greetFallback").valueParameters.flags()
                ),
            "suspend fetch" to (
                mpp.function("fetch").valueParameters.flags() to plain.function("fetch").valueParameters.flags()
                ),
            "value-class-host scale" to (
                mpp.function("scale").valueParameters.flags() to plain.function("scale").valueParameters.flags()
                ),
            "secondary ctor Conn" to (
                mpp
                    .classDecl("Conn")
                    .secondaryConstructors
                    .single()
                    .params
                    .flags() to
                    plain
                        .classDecl("Conn")
                        .secondaryConstructors
                        .single()
                        .params
                        .flags()
                ),
        ]

        println("name | mpp flags | plain flags")
        shapes.forEach { [name, pair] -> println("$name | ${pair.first} | ${pair.second}") }

        shapes.forAll { (_, pair) -> pair.first shouldBe pair.second }
    }

    @Test
    fun `every expect-only default reads hasDefault true in the multiplatform module -- positive anchor`(
        @TempDir tmp: Path,
    ) {
        val module = compileBoth(tmp).mppModule

        module
            .function("greet")
            .valueParameters
            .single { it.name == NES("name") }
            .hasDefault
            .shouldBeTrue()
        module
            .classDecl("Greeter")
            .functions
            .single { it.name == NES("hello") }
            .valueParameters
            .single { it.name == NES("name") }
            .hasDefault
            .shouldBeTrue()
        module
            .classDecl("Greeter")
            .primaryConstructorParams
            .single { it.name == NES("prefix") }
            .hasDefault
            .shouldBeTrue()
        module
            .function("sum3")
            .valueParameters
            .single { it.name == NES("b") }
            .hasDefault
            .shouldBeTrue()
        module
            .function("sum3")
            .valueParameters
            .single { it.name == NES("c") }
            .hasDefault
            .shouldBeTrue()
        module
            .function("middle")
            .valueParameters
            .single { it.name == NES("b") }
            .hasDefault
            .shouldBeTrue()
        module
            .function("greetFallback")
            .valueParameters
            .single { it.name == NES("name") }
            .hasDefault
            .shouldBeTrue()
    }

    @Test
    fun `the multiplatform output's compiled classes carry the ordinary default-forwarder ABI`(
        @TempDir tmp: Path,
    ) {
        val compiled = compileBoth(tmp)
        val apiJvmMethods = classMethodNames(compiled.mppResult.outputDirectoryPath, "kettle/kmpdefault/ApiJvmKt")
        val greeterMethods = classMethodNames(compiled.mppResult.outputDirectoryPath, "kettle/kmpdefault/Greeter")

        apiJvmMethods shouldContain $$"greet$default"
        greeterMethods shouldContain $$"hello$default"
    }

    @Test
    fun `refusal parity for scale and Conn's secondary constructor, and lifted fetch, matches between the multiplatform and plain compiles`(
        @TempDir tmp: Path,
    ) {
        val compiled = compileBoth(tmp)
        val mppLines = compiled.mppResult.messages
            .lines()
            .filter { "Kettle:" in it }
        val plainLines = compiled.plainResult.messages
            .lines()
            .filter { "Kettle:" in it }

        val cases = [
            "scale" to "AND has a default-valued parameter",
            "Conn" to "would produce the JVM signature",
        ]
        cases.forAll { [declName, reason] ->
            val mppHas = mppLines.any { declName in it && reason in it }
            val plainHas = plainLines.any { declName in it && reason in it }
            withClue("mpp Kettle lines: $mppLines\nplain Kettle lines: $plainLines") {
                mppHas shouldBe plainHas
            }
            withClue("expected a Kettle refusal for $declName containing '$reason'; mpp lines: $mppLines") {
                mppHas.shouldBeTrue()
            }
        }

        // The suspend function with a default parameter is lifted, so the plain compile never refuses it. Kotlin 2.0.x
        // hands the plugin the multiplatform IR before expect/actual resolution, so the expect and actual copy of
        // every function sit in two files with one erased signature and the mapper reports the duplicate as a name
        // collision; later lines hand over actualized IR and report nothing.
        val plainFetchRefusals = plainLines.filter { "fetch" in it }
        withClue("fetch is lifted: expected no Kettle line naming it in the plain compile; got $plainFetchRefusals") {
            plainFetchRefusals.isEmpty().shouldBeTrue()
        }
        val mppFetchRefusals = mppLines.filter { "fetch" in it }
        if (System.getProperty("kettle.kotlinLine") == "19") {
            withClue("Kotlin 2.0.x reports the expect/actual duplicate of fetch as a name collision; got $mppFetchRefusals") {
                mppFetchRefusals.single() shouldContain "member name collision with a synthesized member"
            }
        } else {
            withClue("fetch is lifted: expected no Kettle line naming it in the multiplatform compile; got $mppFetchRefusals") {
                mppFetchRefusals.isEmpty().shouldBeTrue()
            }
        }
    }
}
