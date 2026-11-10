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
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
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
 * Real-pipeline proof that a same-named suspend/non-suspend pair, compiled through the real
 * kotlinc -> Kettle compiler-plugin -> real scalac -> real JVM pipeline, keeps both members independently
 * callable. SC1 is proven by direct TASTY inspection of the real derived facade; SC2 by real JVM execution
 * of both members of every pair, on both CPS outcomes.
 */
/** One class's shape, as ASM measured it, without visiting any method bodies. */
data class SuspendOverloadClassShape(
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

        val kettleRuntimeDerivedStdlibJars: List<Path> by lazy {
            (System.getProperty("kettle.runtime.derivedStdlibJar") ?: "")
                .split(java.io.File.pathSeparator)
                .filter { it.isNotBlank() }
                .map(Paths::get)
        }

        // FIXTURE_SOURCE must produce ZERO Kettle warnings and ZERO runtime-backing skips -- reusing the
        // real fixture shapes 54-01 measured (load/tally pairs), plus class/interface member pairs.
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

        fun run(
            tmp: Path,
            name: String,
            @Language("Scala") source: String,
        ): Any? {
            val out = fixture(tmp)
            assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
            assertTrue(
                out.attribution.runtimeBacking.skipped
                    .isEmpty(),
                "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
            )
            val compiled = compileConsumer(tmp, name, source, out.classesDir)
            assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)
            return ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar) +
                    kettleRuntimeDerivedStdlibJars,
                "kettle.consumer.suspend.$name",
                "run",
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

        private val OPCODE_NAMES = mapOf(
            Opcodes.INVOKEVIRTUAL to "INVOKEVIRTUAL",
            Opcodes.INVOKEINTERFACE to "INVOKEINTERFACE",
            Opcodes.INVOKESPECIAL to "INVOKESPECIAL",
            Opcodes.INVOKESTATIC to "INVOKESTATIC",
        )

        /** Every call site under [consumerOutDir] targeting a `kettle/sample/` owner, as "OPCODE owner.name descriptor". */
        fun callSites(consumerOutDir: Path): List<String> {
            val sites = mutableListOf<String>()
            Files.walk(consumerOutDir).use { paths ->
                paths
                    .filter { it.toString().endsWith(".class") }
                    .toList()
                    .forEach { classFile ->
                        ClassReader(Files.readAllBytes(classFile)).accept(
                            object : ClassVisitor(Opcodes.ASM9) {
                                override fun visitMethod(
                                    access: Int,
                                    name: String,
                                    descriptor: String,
                                    signature: String?,
                                    exceptions: Array<out String>?,
                                ): MethodVisitor = object : MethodVisitor(Opcodes.ASM9) {
                                    override fun visitMethodInsn(
                                        opcode: Int,
                                        owner: String,
                                        insnName: String,
                                        insnDescriptor: String,
                                        isInterface: Boolean,
                                    ) {
                                        if (owner.startsWith("kettle/sample/")) {
                                            val opcodeName = OPCODE_NAMES[opcode] ?: opcode.toString()
                                            sites += "$opcodeName $owner.$insnName $insnDescriptor"
                                        }
                                    }
                                }
                            },
                            0,
                        )
                    }
            }
            return sites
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
            assertEquals(2, decls.size, "expected exactly two '$name' declarations, got: $decls")
            assertEquals(
                setOf(true, false),
                decls.map { it.isSuspend }.toSet(),
                "expected isSuspend {true, false} for '$name', got: ${decls.map { it.isSuspend }}",
            )
        }

        /** Asserts exactly one suspend/one non-suspend [Scala3DefDef] named [name] survived mapping. */
        fun assertMappedPair(methods: List<Scala3DefDef>, name: String) {
            val matches = methods.filter { it.name == NES(name) }
            assertEquals(2, matches.size, "expected exactly two mapped members named '$name', got: $matches")
            assertEquals(
                1,
                matches.count { it.suspendClause != null },
                "expected exactly one suspend member named '$name', got: $matches",
            )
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

    // ---- Task 1: real-pipeline ground truth, SC1, front-end differential, edge case -------------------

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
        assertFalse(result.success, "expected kotlinc to reject an identical-own-params suspend/non-suspend pair")
        assertTrue(
            result.messages.contains("onflicting overloads", ignoreCase = false),
            "expected a conflicting-overloads diagnostic; got:\n${result.messages}",
        )
    }

    @Test
    fun `ground truth -- kotlinc host descriptors for every pair`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val classes = compiledClasses(out.classesDir)
        println("classes: ${classes.keys}")
        val facade = classes["kettle/sample/SuspendOverloadsKt"]
        assertTrue(facade != null, "expected facade kettle/sample/SuspendOverloadsKt; classes were: ${classes.keys}")
        println("facade methods: ${facade!!.methods.keys}")
        for (nameDesc in [
            "load (I)Ljava/lang/String;",
            "load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "tally (Ljava/util/List;)I",
            "tally (Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "fetch (I)Ljava/lang/String;",
            "fetch (ILkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ]) {
            assertTrue(
                facade.methods.containsKey(nameDesc),
                "expected facade to declare $nameDesc; had: ${facade.methods.keys}",
            )
        }

        val svc = classes["kettle/sample/Svc"]
        assertTrue(svc != null, "expected class kettle/sample/Svc; classes were: ${classes.keys}")
        println("Svc methods: ${svc!!.methods.keys}")
        assertTrue(svc.methods.containsKey("get ()I"), "expected Svc.get ()I; had: ${svc.methods.keys}")
        assertTrue(
            svc.methods.containsKey("get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            "expected Svc.get suspend descriptor; had: ${svc.methods.keys}",
        )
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
            assertEquals(2, signed.size, "expected two signed names for '$name'; got: $signed")
            assertEquals(2, signed.toSet().size, "expected two DISTINCT signed names for '$name'; got: $signed")
            val suspendOne = signed.singleOrNull { "kotlin.coroutines.Continuation" in it }
            assertTrue(
                suspendOne != null,
                "expected exactly one '$name' signed name to carry kotlin.coroutines.Continuation; got: $signed",
            )
            assertTrue(
                "java.lang.Object" in suspendOne!!,
                "expected the suspend '$name' signed name to end in java.lang.Object; got: $suspendOne",
            )
        }

        val svc = inspector.topLevelClass("kettle.sample.Svc")
        for (name in ["get", "describe"]) {
            val signed = inspector.signedNamesOf(svc, name)
            println("signedNamesOf(Svc, \"$name\") = $signed")
            assertEquals(2, signed.size, "expected two signed names for Svc.'$name'; got: $signed")
            assertEquals(2, signed.toSet().size, "expected two DISTINCT signed names for Svc.'$name'; got: $signed")
            val suspendOne = signed.singleOrNull { "kotlin.coroutines.Continuation" in it }
            assertTrue(
                suspendOne != null,
                "expected exactly one Svc.'$name' signed name to carry kotlin.coroutines.Continuation; got: $signed",
            )
            assertTrue(
                "java.lang.Object" in suspendOne!!,
                "expected the suspend Svc.'$name' signed name to end in java.lang.Object; got: $suspendOne",
            )
        }

        val api = inspector.topLevelClass("kettle.sample.Api")
        val pingSigned = inspector.signedNamesOf(api, "ping")
        println("signedNamesOf(Api, \"ping\") = $pingSigned")
        assertEquals(2, pingSigned.size, "expected two signed names for Api.ping; got: $pingSigned")
        assertEquals(2, pingSigned.toSet().size, "expected two DISTINCT signed names for Api.ping; got: $pingSigned")
        val pingSuspend = pingSigned.singleOrNull { "kotlin.coroutines.Continuation" in it }
        assertTrue(
            pingSuspend != null,
            "expected exactly one Api.ping signed name to carry kotlin.coroutines.Continuation; got: $pingSigned",
        )
        assertTrue(
            "java.lang.Object" in pingSuspend!!,
            "expected the suspend Api.ping signed name to end in java.lang.Object; got: $pingSuspend",
        )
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
        val edgeVerified = out.attribution.runtimeBacking.verified
            .filter { "edge" in it }
        println("edge kettleWarnings (all): ${out.kettleWarnings}")
        println("edge warnings naming 'edge': $edgeWarnings")
        println("edge runtimeBacking.skipped naming 'edge': $edgeSkips")
        println("edge runtimeBacking.verified naming 'edge': $edgeVerified")

        val classes = compiledClasses(out.classesDir)
        val facadeClass = classes["kettle/sample/SuspendOverloadsKt"]
        assertTrue(
            facadeClass != null,
            "expected facade kettle/sample/SuspendOverloadsKt; classes were: ${classes.keys}",
        )
        val edgeDescriptors = facadeClass!!.methods.keys.filter { it.startsWith("edge ") }
        println("kotlinc's real edge descriptors: $edgeDescriptors")
        assertEquals(2, edgeDescriptors.size, "expected two real kotlinc 'edge' descriptors; got: $edgeDescriptors")

        val facadeFqn = facadeModuleFqn(out)
        val inspector = openInspector(out)
        val edgeSignedNames = inspector.signedNamesOf(inspector.moduleClass(facadeFqn), "edge")
        println("signedNamesOf(facade, \"edge\") = $edgeSignedNames")

        // Passing a literal `null` here NPEs on kotlinc's own `Intrinsics.checkNotNullParameter` for the
        // plain member's non-null `Continuation<Int>` parameter -- an ordinary Kotlin-interop fact about
        // calling any non-null-typed function with null, unrelated to this test's own overload concern. A real (unused) instance
        // is passed instead, matching what the plain `edge` body actually does with it (nothing).
        //language=Scala
        val edgeConsumer = $$"""
            package kettle.consumer.suspend
            import kettle.sample.edge
            import dev.kettle.runtime.fromSuspend
            import kotlin.coroutines.{Continuation, CoroutineContext, EmptyCoroutineContext}
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            private object DiscardContinuation extends Continuation[Int]:
              def getContext: CoroutineContext = EmptyCoroutineContext.INSTANCE
              def resumeWith(result: Any): Unit = ()

            object EdgePair:
              def run: String =
                val plain = edge(DiscardContinuation)
                val f = Future.fromSuspend(edge())
                s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
        """.trimIndent()
        val compiled = compileConsumer(tmp, "EdgePair", edgeConsumer, out.classesDir)
        println("edge consumer compile success: ${compiled.success}")
        println("edge consumer compile output:\n${compiled.output}")

        val clean = edgeWarnings.isEmpty() && edgeSkips.isEmpty() &&
            edgeSignedNames.size == 2 && edgeSignedNames.toSet().size == 2

        if (clean) {
            // Outcome A: no warning, no skip, two distinct signed names, and the consumer returns
            // "plain-edge|true:7" -- pin exactly that. No src/main change.
            assertTrue(compiled.success, "Outcome A expects the -Werror consumer to compile:\n" + compiled.output)
            val result = ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar) +
                    kettleRuntimeDerivedStdlibJars,
                "kettle.consumer.suspend.EdgePair",
                "run",
            )
            assertEquals("plain-edge|true:7", result, "Outcome A: both edge members independently callable")
        } else {
            error(
                "the edge case measured NOT clean (warnings=$edgeWarnings, skips=$edgeSkips, " +
                    "signedNames=$edgeSignedNames) -- this must be classified B or C by hand from the " +
                    "printed measurements above, not silently assumed A",
            )
        }
    }

    // ---- Task 2: SC2 -- both members of every pair, real JVM execution, both CPS outcomes -------------

    @Test
    fun `SC2 -- top-level load pair, plain and suspend each return their own result`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "Load",
            //language=Scala
            $$"""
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
            """.trimIndent(),
        )
        assertEquals("sync:7|true:async:7x", result)
    }

    @Test
    fun `SC2 -- erasure-colliding tally pair dispatches by element type`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "Tally",
            //language=Scala
            $$"""
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt
            import java.util.{List as JList}

            object Tally:
              def run: String =
                val plain = tally(JList.of("a", "b", "c"))
                val f = Future.fromSuspend(tally(JList.of(1, 2, 3)))
                s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("3|true:6", result)
    }

    @Test
    fun `SC2 -- top-level fetch pair, suspend member genuinely suspends and resumes`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "Fetch",
            //language=Scala
            $$"""
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object Fetch:
              def run: String =
                val plain = fetch(5)
                val gate = new Gate()
                val f = Future.fromSuspend(fetch(5, gate))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"$plain|$completedOnReturn:${Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("sync-fetch:5|false:async-fetch:5@kettle-resumer", result)
    }

    @Test
    fun `SC2 -- class member get pair`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "SvcGet",
            //language=Scala
            $$"""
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
            """.trimIndent(),
        )
        assertEquals("40|true:42", result)
    }

    @Test
    fun `SC2 -- class member describe pair, suspend member genuinely suspends and resumes`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "SvcDescribe",
            //language=Scala
            $$"""
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object SvcDescribe:
              def run: String =
                val s = new Svc(40)
                val plain = s.describe()
                val gate = new Gate()
                val f = Future.fromSuspend(s.describe(gate))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"$plain|$completedOnReturn:${Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("plain:40|false:suspended:40@kettle-resumer", result)
    }

    @Test
    fun `SC2 -- interface pair dispatched through the interface type`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "ApiPing",
            //language=Scala
            $$"""
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.{Await, Future}
            import scala.concurrent.duration.DurationInt

            object ApiPing:
              def run: String =
                val api: Api = new ApiImpl()
                val plain = api.ping()
                val f = Future.fromSuspend(api.ping(3))
                s"$plain|${f.isCompleted}:${Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("pong|true:pong3", result)
    }

    @Test
    fun `SC2 -- consumer call sites target two distinct real host methods`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")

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
        assertTrue(loadCompiled.success, "Load consumer failed:\n" + loadCompiled.output)
        val loadSites = callSites(loadCompiled.outDir)
        println("Load call sites: $loadSites")
        assertTrue(
            loadSites.any { it.endsWith(".load (I)Ljava/lang/String;") },
            "expected a plain load call site; sites were: $loadSites",
        )
        assertTrue(
            loadSites.any {
                it.endsWith(
                    ".load (ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
                )
            },
            "expected a suspend load call site; sites were: $loadSites",
        )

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
        assertTrue(svcGetCompiled.success, "SvcGet consumer failed:\n" + svcGetCompiled.output)
        val svcGetSites = callSites(svcGetCompiled.outDir)
        println("SvcGet call sites: $svcGetSites")
        assertTrue(
            svcGetSites.any { it.endsWith(".get ()I") },
            "expected a plain Svc.get call site; sites were: $svcGetSites",
        )
        assertTrue(
            svcGetSites.any { it.endsWith(".get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;") },
            "expected a suspend Svc.get call site; sites were: $svcGetSites",
        )
    }
}
