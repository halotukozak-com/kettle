package dev.kettle.plugin

import dev.kettle.mapper.mapped
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.plugin.support.KettleCompilation
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.plugin.support.callSites
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Real-pipeline inspection of a same-named suspend/non-suspend pair derived through the real
 * kotlinc -> Kettle compiler-plugin pipeline: kotlinc host descriptors, TASTY signed names of the derived
 * facade, front-end agreement, and the consumer call-site bytecode. The real JVM execution of both members
 * of every pair lives in the `suspendoverload-*` plugin-derive fixture folders.
 */
/** One class's shape, as ASM measured it, without visiting any method bodies. */
class SuspendOverloadClassShape(
    val superName: String?,
    val interfaces: List<String>,
    val methods: Map<String, Int>,
)

class SuspendOverloadRuntimeRoundTripTest {
    companion {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        val kettleRuntimeJar: Path by lazy {
            Paths.get(
                Class
                    .forName("dev.kettle.runtime.FutureContinuation")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        // FIXTURE_SOURCE must produce ZERO Kettle warnings and ZERO runtime-backing skips -- reusing the
        // real fixture shapes measured earlier (load/tally pairs), plus class/interface member pairs.
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            import java.util.concurrent.CountDownLatch
            import kotlin.coroutines.resume
            import kotlin.coroutines.suspendCoroutine

            class Gate {
                private val latch = CountDownLatch(1)
                fun open() { latch.countDown() }
                fun awaitOpen() { latch.await() }
            }

            fun load(id: Int): String = "sync:" + id
            suspend fun load(id: Int, tag: String): String = "async:" + id + tag

            fun tally(xs: List<String>): Int = xs.size
            suspend fun tally(xs: List<Int>): Int = xs.sum()

            fun fetch(id: Int): String = "sync-fetch:" + id
            suspend fun fetch(id: Int, gate: Gate): String = suspendCoroutine { cont ->
                Thread({ gate.awaitOpen(); cont.resume("async-fetch:" + id + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
            }

            class Svc(val base: Int) {
                fun get(): Int = base
                suspend fun get(x: Int): Int = base + x
                fun describe(): String = "plain:" + base
                suspend fun describe(gate: Gate): String = suspendCoroutine { cont ->
                    Thread({ gate.awaitOpen(); cont.resume("suspended:" + base + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
                }
            }

            interface Api {
                fun ping(): String
                suspend fun ping(n: Int): String
            }

            class ApiImpl : Api {
                override fun ping(): String = "pong"
                override suspend fun ping(n: Int): String = "pong" + n
            }
        """

        // Kept separate so FIXTURE_SOURCE's zero-warning assertion stays meaningful.
        //language=kotlin
        const val EDGE_FIXTURE_SOURCE = """
            package kettle.sample
            import kotlin.coroutines.Continuation
            fun edge(c: Continuation<Int>): String = "plain-edge"
            suspend fun edge(): Int = 7
        """

        // Outcome C control: the plain `edge` twin alone, with no suspend sibling.
        //language=kotlin
        const val EDGE_CONTROL_FIXTURE_SOURCE = """
            package kettle.sample
            import kotlin.coroutines.Continuation
            fun edge(c: Continuation<Int>): String = "plain-edge"
        """

        //language=kotlin
        const val CONFLICTING_FIXTURE_SOURCE = """
            package kettle.sample
            fun same(id: Int): String = "a"
            suspend fun same(id: Int): String = "b"
        """

        fun fixture(
            tmp: Path,
            @Language("kotlin") source: String = FIXTURE_SOURCE,
        ): KettleEmittedOutput = KettleEmittedClasspath.from(tmp, "SuspendOverloads.kt" to source.trimIndent())

        fun compileConsumer(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
            classesDir: Path,
            werror: Boolean = true,
        ): ScalaCompileResult {
            val consumerOut = Files.createDirectories(tmp.resolve(name))
            return ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = [classesDir, kotlinStdlibJar, kettleRuntimeJar],
                options = if (werror) ["-Werror"] else [],
            )
        }

        /** Every `.class` file under [classesDir], keyed by internal name. */
        fun compiledClasses(classesDir: Path): Map<String, SuspendOverloadClassShape> =
            Files.walk(classesDir).use { paths ->
                paths
                    .filter { it.toString().endsWith(".class") }
                    .toList()
                    .associate { classFile ->
                        var internalName = ""
                        var superName: String? = null
                        var interfaces: List<String> = []
                        val methods = mutableMapOf<String, Int>()
                        ClassReader(Files.readAllBytes(classFile)).accept(
                            object : ClassVisitor(Opcodes.ASM9) {
                                override fun visit(
                                    version: Int,
                                    access: Int,
                                    name: String,
                                    signature: String?,
                                    superNm: String?,
                                    ifaces: Array<out String>?,
                                ) {
                                    internalName = name
                                    superName = superNm
                                    interfaces = ifaces?.toList().orEmpty()
                                }

                                override fun visitMethod(
                                    access: Int,
                                    name: String,
                                    descriptor: String,
                                    signature: String?,
                                    exceptions: Array<out String>?,
                                ): MethodVisitor? {
                                    methods["$name $descriptor"] = access
                                    return null
                                }
                            },
                            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
                        )
                        internalName to SuspendOverloadClassShape(superName, interfaces, methods)
                    }
            }

        /**
         * Locates the `.tasty`-emitted top-level facade's fully-qualified BASE name (including the literal
         * `$package` suffix, which is the facade object's own name -- not a tastyquery object-suffix
         * convention) from real output files. This is the fqn [TastyInspector.moduleClass] expects: it
         * appends the module-suffix `$` itself.
         */
        fun facadeModuleFqn(out: KettleEmittedOutput): String {
            val facadeTastyFile = out.files.singleOrNull { it.endsWith($$"$package.tasty") }
                ?: error($$"expected exactly one $package.tasty facade; files were: $${out.files}")
            return facadeTastyFile.removeSuffix(".tasty").replace('/', '.')
        }

        fun openInspector(out: KettleEmittedOutput): TastyInspector = TastyInspector.open(
            listOf(out.classesDir, kotlinStdlibJar, kettleRuntimeJar) + ScalaOracle.classpathEntries,
        )

        /** Asserts exactly one suspend/one non-suspend [KFunctionDecl] named [name], returns them. */
        fun assertIrPair(decls: List<KFunctionDecl>, name: String) {
            withClue("expected exactly two '$name' declarations, got: $decls") { decls shouldHaveSize 2 }
            withClue("expected isSuspend {true, false} for '$name', got: ${decls.map { it.isSuspend }}") {
                decls.map { it.isSuspend }.toSet() shouldBe setOf(true, false)
            }
        }

        /** Asserts exactly one suspend/one non-suspend [Scala3DefDef] named [name] survived mapping. */
        fun assertMappedPair(methods: List<Scala3DefDef>, name: String) {
            val matches = methods.filter { it.name == NES(name) }
            withClue("expected exactly two mapped members named '$name', got: $matches") { matches shouldHaveSize 2 }
            withClue("expected exactly one suspend member named '$name', got: $matches") {
                matches.count { it.suspendClause != null } shouldBe 1
            }
        }

        fun topLevelFunctionsNamed(module: KModule, name: String): List<KFunctionDecl> =
            module.files.flatMap { it.topLevelFunctions }.filter { it.name == NES(name) }

        fun classFunctionsNamed(
            module: KModule,
            className: String,
            name: String,
        ): List<KFunctionDecl> {
            val cls: KClassDecl = module.files.flatMap { it.classes }.single { it.simpleName == NES(className) }
            return cls.functions.filter { it.name == NES(name) }
        }

        fun mappedFacadeMethods(module: KModule): List<Scala3DefDef> = module
            .mapped()
            .units
            .single { it.unit.objectDef != null }
            .unit.objectDef!!
            .methods

        fun mappedClassMethods(module: KModule, simpleName: String): List<Scala3DefDef> = module
            .mapped()
            .units
            .single { it.unit.classDef?.simpleName == NES(simpleName) }
            .unit.classDef!!
            .methods
    }


    @Test
    fun `kotlinc rejects a suspend and non-suspend pair with identical own params`(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile(
            "Conflicting.kt" to CONFLICTING_FIXTURE_SOURCE.trimIndent(),
            workingDir = tmp.toFile(),
            outputDir = tmp.resolve("classes").toFile(),
        )
        println("conflicting-overloads compile messages:\n${result.messages}")
        withClue("expected kotlinc to reject an identical-own-params suspend/non-suspend pair") {
            result.success.shouldBeFalse()
        }
        withClue("expected a conflicting-overloads diagnostic") {
            result.messages shouldContain "onflicting overloads"
        }
    }

    @Test
    fun `ground truth -- kotlinc host descriptors for every pair`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        out.kettleWarnings.shouldBeEmpty()
        out.attribution.runtimeBacking.skipped
            .shouldBeEmpty()

        val classes = compiledClasses(out.classesDir)
        println("classes: ${classes.keys}")
        val facade = withClue("expected facade kettle/sample/SuspendOverloadsKt; classes were: ${classes.keys}") {
            classes["kettle/sample/SuspendOverloadsKt"].shouldNotBeNull()
        }
        println("facade methods: ${facade.methods.keys}")
        for (nameDesc in [
            "load (I)Ljava/lang/String;",
            "load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "tally (Ljava/util/List;)I",
            "tally (Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "fetch (I)Ljava/lang/String;",
            "fetch (ILkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ]) {
            facade.methods shouldContainKey nameDesc
        }

        val svc = withClue("expected class kettle/sample/Svc; classes were: ${classes.keys}") {
            classes["kettle/sample/Svc"].shouldNotBeNull()
        }
        println("Svc methods: ${svc.methods.keys}")
        svc.methods shouldContainKey "get ()I"
        svc.methods shouldContainKey "get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"
    }

    @Test
    fun `SC1 -- the real derived facade carries two distinct signed declarations per pair name`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        val facadeFqn = facadeModuleFqn(out)
        println("facade fqn: $facadeFqn")
        val inspector = openInspector(out)
        val facade = inspector.moduleClass(facadeFqn)

        for (name in ["load", "tally", "fetch"]) {
            val signed = inspector.signedNamesOf(facade, name)
            println("signedNamesOf(facade, \"$name\") = $signed")
            withClue("expected two signed names for '$name'; got: $signed") { signed shouldHaveSize 2 }
            withClue("expected two DISTINCT signed names for '$name'; got: $signed") { signed.toSet() shouldHaveSize 2 }
            val suspendOne = signed.singleOrNull { "kotlin.coroutines.Continuation" in it }
            withClue("expected exactly one '$name' signed name to carry kotlin.coroutines.Continuation; got: $signed") {
                suspendOne.shouldNotBeNull()
            }
            withClue("expected the suspend '$name' signed name to end in java.lang.Object") {
                suspendOne shouldContain "java.lang.Object"
            }
        }

        val svc = inspector.topLevelClass("kettle.sample.Svc")
        for (name in ["get", "describe"]) {
            val signed = inspector.signedNamesOf(svc, name)
            println("signedNamesOf(Svc, \"$name\") = $signed")
            withClue("expected two signed names for Svc.'$name'; got: $signed") { signed shouldHaveSize 2 }
            withClue("expected two DISTINCT signed names for Svc.'$name'; got: $signed") {
                signed.toSet() shouldHaveSize 2
            }
            val suspendOne = signed.singleOrNull { "kotlin.coroutines.Continuation" in it }
            withClue(
                "expected exactly one Svc.'$name' signed name to carry kotlin.coroutines.Continuation; got: $signed",
            ) {
                suspendOne.shouldNotBeNull()
            }
            withClue("expected the suspend Svc.'$name' signed name to end in java.lang.Object") {
                suspendOne shouldContain "java.lang.Object"
            }
        }

        val api = inspector.topLevelClass("kettle.sample.Api")
        val pingSigned = inspector.signedNamesOf(api, "ping")
        println("signedNamesOf(Api, \"ping\") = $pingSigned")
        withClue("expected two signed names for Api.ping; got: $pingSigned") { pingSigned shouldHaveSize 2 }
        withClue("expected two DISTINCT signed names for Api.ping; got: $pingSigned") {
            pingSigned.toSet() shouldHaveSize 2
        }
        val pingSuspend = pingSigned.singleOrNull { "kotlin.coroutines.Continuation" in it }
        withClue(
            "expected exactly one Api.ping signed name to carry kotlin.coroutines.Continuation; got: $pingSigned",
        ) {
            pingSuspend.shouldNotBeNull()
        }
        withClue("expected the suspend Api.ping signed name to end in java.lang.Object") {
            pingSuspend shouldContain "java.lang.Object"
        }
    }

    @Test
    fun `both front-ends report the same suspend pair for every name`(
        @TempDir tmp: Path,
    ) {
        val result = KettleCompilation.compile(
            "F.kt" to FIXTURE_SOURCE.trimIndent(),
            workingDir = tmp.toFile(),
            outputDir = tmp.resolve("classes").toFile(),
        )
        check(result.success) { "fixture did not compile:\n" + result.messages }
        val oracle = result.extractedModules.single()
        val metadata = MetadataModuleExtractor.extractFrom(result.outputDirectoryPath, [kotlinStdlibJar]).module

        for ([label, module] in ["IR oracle" to oracle, "metadata" to metadata]) {
            assertIrPair(topLevelFunctionsNamed(module, "load"), "$label load")
            assertIrPair(topLevelFunctionsNamed(module, "tally"), "$label tally")
            assertIrPair(topLevelFunctionsNamed(module, "fetch"), "$label fetch")
            assertIrPair(classFunctionsNamed(module, "Svc", "get"), "$label Svc.get")
            assertIrPair(classFunctionsNamed(module, "Svc", "describe"), "$label Svc.describe")
            assertIrPair(classFunctionsNamed(module, "Api", "ping"), "$label Api.ping")

            val facadeMethods = mappedFacadeMethods(module)
            assertMappedPair(facadeMethods, "load")
            assertMappedPair(facadeMethods, "tally")
            assertMappedPair(facadeMethods, "fetch")
            assertMappedPair(mappedClassMethods(module, "Svc"), "get")
            assertMappedPair(mappedClassMethods(module, "Svc"), "describe")
            assertMappedPair(mappedClassMethods(module, "Api"), "ping")
        }
    }

    @Test
    fun `edge case -- a non-suspend twin taking an ordinary Continuation next to a zero-arg suspend fun`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, EDGE_FIXTURE_SOURCE)
        val edgeWarnings = out.kettleWarnings.filter { "edge" in it }
        val edgeSkips = out.attribution.runtimeBacking.skipped
            .filter { "edge" in it }

        val classes = compiledClasses(out.classesDir)
        val facadeClass = withClue("expected facade kettle/sample/SuspendOverloadsKt; classes were: ${classes.keys}") {
            classes["kettle/sample/SuspendOverloadsKt"].shouldNotBeNull()
        }
        val edgeDescriptors = facadeClass.methods.keys.filter { it.startsWith("edge ") }
        withClue("expected two real kotlinc 'edge' descriptors; got: $edgeDescriptors") {
            edgeDescriptors shouldHaveSize 2
        }

        val facadeFqn = facadeModuleFqn(out)
        val inspector = openInspector(out)
        val edgeSignedNames = inspector.signedNamesOf(inspector.moduleClass(facadeFqn), "edge")

        withClue("the edge case measured NOT clean (skips=$edgeSkips, signedNames=$edgeSignedNames)") {
            edgeWarnings.shouldBeEmpty()
            edgeSkips.shouldBeEmpty()
            edgeSignedNames shouldHaveSize 2
            edgeSignedNames.toSet() shouldHaveSize 2
        }
    }

    @Test
    fun `SC2 -- consumer call sites target two distinct real host methods`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        out.kettleWarnings.shouldBeEmpty()

        //language=Scala
        val loadSource = $$"""
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object Load:
              def run: String =
                val plain = load(7)
                val f = Future.fromSuspend(load(7, "x"))
                s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
        """.trimIndent()
        val loadCompiled = compileConsumer(tmp, "Load", loadSource, out.classesDir)
        withClue("Load consumer failed:\n" + loadCompiled.output) { loadCompiled.success.shouldBeTrue() }
        val loadSites = callSites(loadCompiled.outDir)
        println("Load call sites: $loadSites")
        withClue("expected a plain load call site; sites were: $loadSites") {
            loadSites shouldExist { it.endsWith(".load (I)Ljava/lang/String;") }
        }
        withClue("expected a suspend load call site; sites were: $loadSites") {
            loadSites shouldExist {
                it.endsWith(
                    ".load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                )
            }
        }

        //language=Scala
        val svcGetSource = $$"""
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object SvcGet:
              def run: String =
                val s = new Svc(40)
                val plain = s.get()
                val f = Future.fromSuspend(s.get(2))
                s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
        """.trimIndent()
        val svcGetCompiled = compileConsumer(tmp, "SvcGet", svcGetSource, out.classesDir)
        withClue("SvcGet consumer failed:\n" + svcGetCompiled.output) { svcGetCompiled.success.shouldBeTrue() }
        val svcGetSites = callSites(svcGetCompiled.outDir)
        println("SvcGet call sites: $svcGetSites")
        withClue("expected a plain Svc.get call site; sites were: $svcGetSites") {
            svcGetSites shouldExist { it.endsWith(".get ()I") }
        }
        withClue("expected a suspend Svc.get call site; sites were: $svcGetSites") {
            svcGetSites shouldExist { it.endsWith(".get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;") }
        }
    }
}