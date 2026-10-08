package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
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
 * Wave 0 ground truth for class/interface-body suspend members: measures kotlinc's own real compiled
 * descriptors and access flags for every fixture shape (concrete class member, abstract interface member,
 * generic interface member, interface default member, open/override pair), then measures what call-site
 * descriptors a real Scala consumer's scalac derives from Kettle's emitted TASTY for the same members, and
 * checks every one resolves on kotlinc's real class hierarchy.
 */
class SuspendClassMemberRuntimeRoundTripTest {
    private companion object {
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

            class Counter(val start: Int) {
                suspend fun answer(): Int = 42
                suspend fun plus(x: Int): Int = start + x
                suspend fun label(prefix: String): String = prefix + start
                suspend fun answerLater(gate: Gate): Int = suspendCoroutine { cont ->
                    Thread({ gate.awaitOpen(); cont.resume(start * 2) }, "kettle-resumer").start()
                }
            }

            interface UserDao {
                suspend fun count(): Int
                suspend fun findName(id: Int): String
                suspend fun deleteAll()
            }

            class InMemoryUserDao : UserDao {
                override suspend fun count(): Int = 3
                override suspend fun findName(id: Int): String = "user" + id
                override suspend fun deleteAll() {}
            }

            class SlowUserDao(private val gate: Gate) : UserDao {
                override suspend fun count(): Int = 0
                override suspend fun findName(id: Int): String = suspendCoroutine { cont ->
                    Thread({ gate.awaitOpen(); cont.resume("slow" + id + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
                }
                override suspend fun deleteAll() {}
            }

            interface Store<T> {
                suspend fun get(id: Int): T
            }

            class StringStore : Store<String> {
                override suspend fun get(id: Int): String = "item" + id
            }

            interface Greeting {
                suspend fun greet(name: String): String = "hello, " + name
                suspend fun greetLater(gate: Gate, name: String): String = suspendCoroutine { cont ->
                    Thread({ gate.awaitOpen(); cont.resume("later, " + name + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
                }
                fun plainGreet(name: String): String = "plain, " + name
            }

            class DefaultGreeting : Greeting

            class LoudGreeting : Greeting {
                override suspend fun greet(name: String): String = "HELLO, " + name.uppercase()
            }

            open class Repo {
                open suspend fun load(key: String): String = "base:" + key
                open suspend fun loadLater(gate: Gate, key: String): String = suspendCoroutine { cont ->
                    Thread({ gate.awaitOpen(); cont.resume("base-later:" + key) }, "kettle-resumer").start()
                }
                open fun describe(): String = "base"
            }

            class CachedRepo : Repo() {
                override suspend fun load(key: String): String = "cached:" + key + "|" + super.load(key)
                override suspend fun loadLater(gate: Gate, key: String): String = suspendCoroutine { cont ->
                    Thread({ gate.awaitOpen(); cont.resume("cached-later:" + key + "@" + Thread.currentThread().name) }, "kettle-resumer").start()
                }
                override fun describe(): String = "cached"
            }
        """

        // SUSPEND-04 negative control (53-03 Task 1), measured not assumed: a class-body suspend member
        // taking a @JvmInline value class parameter, plus its non-suspend twin -- kept separate from the
        // clean FIXTURE_SOURCE above so `out.kettleWarnings.isEmpty()` (asserted by `run`) stays meaningful.
        //language=kotlin
        const val VALUE_CLASS_MEMBER_FIXTURE_SOURCE = """
            package kettle.sample

            @JvmInline
            value class Meters(val value: Double)

            class Track {
                fun lengthPlusOne(m: Meters): Double = m.value + 1.0
                suspend fun lengthPlusOneSuspend(m: Meters): Double = m.value + 1.0
                suspend fun ok(): Int = 1
            }
        """

        fun fixture(
            tmp: Path,
            @Language("kotlin") source: String = FIXTURE_SOURCE
        ): KettleEmittedOutput = KettleEmittedClasspath.from(tmp, "SuspendMembers.kt" to source.trimIndent())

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
                extraClasspath = listOf(classesDir, kotlinStdlibJar, kettleRuntimeJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )
        }

        fun run(
            tmp: Path,
            name: String,
            @Language("Scala") source: String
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
            // kctfork needs the plain jar first; the derived-only synthetic facades (e.g. EmptyCoroutineContext$)
            // still need to be reachable via fallthrough (BISECT: reordering derived-first, or excluding plain
            // entirely, both make things WORSE -- the derived-stdlib jar has an internal AbstractCollection/
            // AbstractList inconsistency that only misbehaves once something actually resolves those classes
            // from it; plain-first never exercises that path at all).
            return ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar, kettleRuntimeJar) +
                    kettleRuntimeDerivedStdlibJars,
                "kettle.consumer.suspend.$name",
                "run",
            )
        }

        /** One class's shape, as ASM measured it, without visiting any method bodies. */
        data class ClassShape(
            val superName: String?,
            val interfaces: List<String>,
            val methods: Map<String, Int>
        )

        /** Every `.class` file under [classesDir], keyed by internal name. */
        fun compiledClasses(classesDir: Path): Map<String, ClassShape> = Files.walk(classesDir).use { paths ->
            paths
                .filter { it.toString().endsWith(".class") }
                .toList()
                .associate { classFile ->
                    var internalName = ""
                    var superName: String? = null
                    var interfaces: List<String> = emptyList()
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
                    internalName to ClassShape(superName, interfaces, methods)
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

        /** Whether [owner] (or an ancestor reachable through [ClassShape.superName]/[ClassShape.interfaces]
         *  within [classes]) declares [nameDesc]. */
        fun resolves(
            classes: Map<String, ClassShape>,
            owner: String,
            nameDesc: String
        ): Boolean {
            val shape = classes[owner] ?: return false
            if (shape.methods.containsKey(nameDesc)) return true
            if (shape.superName != null && resolves(classes, shape.superName, nameDesc)) return true
            return shape.interfaces.any { resolves(classes, it, nameDesc) }
        }

        fun renderFlags(access: Int): List<String> {
            val flags = mutableListOf<String>()
            if (access and Opcodes.ACC_ABSTRACT != 0) flags += "ABSTRACT"
            if (access and Opcodes.ACC_STATIC != 0) flags += "STATIC"
            if (access and Opcodes.ACC_FINAL != 0) flags += "FINAL"
            if (access and Opcodes.ACC_SYNTHETIC != 0) flags += "SYNTHETIC"
            if (access and Opcodes.ACC_BRIDGE != 0) flags += "BRIDGE"
            return flags
        }
    }

    @Test
    fun `ground truth -- kotlinc's real member descriptors and the Scala call sites derived from Kettle's TASTY agree, all four member shapes`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        println("kettleWarnings: ${out.kettleWarnings}")
        println("runtimeBacking.skipped: ${out.attribution.runtimeBacking.skipped}")
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val classes = compiledClasses(out.classesDir)
        val fixtureMemberNames = setOf(
            "answer",
            "plus",
            "label",
            "answerLater",
            "count",
            "findName",
            "deleteAll",
            "get",
            "greet",
            "greetLater",
            "plainGreet",
            "load",
            "loadLater",
            "describe",
        )
        val namesToPrint = listOf(
            "kettle/sample/Counter",
            "kettle/sample/UserDao",
            "kettle/sample/InMemoryUserDao",
            "kettle/sample/SlowUserDao",
            "kettle/sample/Store",
            "kettle/sample/StringStore",
            "kettle/sample/Greeting",
            "kettle/sample/DefaultGreeting",
            "kettle/sample/LoudGreeting",
            "kettle/sample/Repo",
            "kettle/sample/CachedRepo",
        )
        for (className in namesToPrint) {
            val shape = classes[className]
            println("class $className superName=${shape?.superName} interfaces=${shape?.interfaces}")
            shape
                ?.methods
                ?.filter { (nameDesc, _) -> fixtureMemberNames.any { nameDesc.startsWith("$it ") } }
                ?.forEach { (nameDesc, access) -> println("  $nameDesc flags=${renderFlags(access)}") }
        }
        val defaultImplsClasses = classes.keys.filter { it.contains("DefaultImpls") }
        println("DefaultImpls classes: $defaultImplsClasses")

        fun access(className: String, nameDesc: String): Int? = classes[className]?.methods?.get(nameDesc)

        val counter = "kettle/sample/Counter"
        assertTrue(
            access(counter, "answer (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;") != null,
            "expected Counter.answer real descriptor; measured: ${classes[counter]?.methods}",
        )
        assertTrue(access(counter, "plus (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;") != null)
        assertTrue(
            access(counter, "label (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;") != null,
        )
        assertTrue(
            access(
                counter,
                "answerLater (Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            ) != null,
        )
        listOf(
            "answer (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "plus (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "label (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "answerLater (Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ).forEach { nameDesc ->
            val flags = access(counter, nameDesc) ?: error("missing $nameDesc")
            assertTrue(flags and Opcodes.ACC_STATIC == 0, "$nameDesc unexpectedly static: ${renderFlags(flags)}")
        }

        val userDao = "kettle/sample/UserDao"
        listOf(
            "count (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "findName (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "deleteAll (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ).forEach { nameDesc ->
            val flags = access(userDao, nameDesc) ?: error("missing $nameDesc on UserDao")
            assertTrue(flags and Opcodes.ACC_ABSTRACT != 0, "$nameDesc expected ACC_ABSTRACT: ${renderFlags(flags)}")
        }

        val store = "kettle/sample/Store"
        val storeGet = access(store, "get (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;")
            ?: error("missing Store.get")
        assertTrue(storeGet and Opcodes.ACC_ABSTRACT != 0, "Store.get expected ACC_ABSTRACT: ${renderFlags(storeGet)}")

        val greeting = "kettle/sample/Greeting"
        val greet = access(greeting, "greet (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
            ?: error("missing Greeting.greet")
        val greetLater = access(
            greeting,
            "greetLater (Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ) ?: error("missing Greeting.greetLater")
        assertTrue(
            greet and Opcodes.ACC_ABSTRACT == 0,
            "Greeting.greet expected ACC_ABSTRACT NOT set (real JVM default method); measured: ${renderFlags(greet)}",
        )
        assertTrue(
            greetLater and Opcodes.ACC_ABSTRACT == 0,
            "Greeting.greetLater expected ACC_ABSTRACT NOT set; measured: ${renderFlags(greetLater)}",
        )

        val repo = "kettle/sample/Repo"
        val cachedRepo = "kettle/sample/CachedRepo"
        val repoLoad = access(repo, "load (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
            ?: error("missing Repo.load")
        val cachedRepoLoad = access(
            cachedRepo,
            "load (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ) ?: error("missing CachedRepo.load")
        assertTrue(repoLoad and Opcodes.ACC_STATIC == 0, "Repo.load unexpectedly static")
        assertTrue(cachedRepoLoad and Opcodes.ACC_STATIC == 0, "CachedRepo.load unexpectedly static")
        assertTrue(
            repoLoad and Opcodes.ACC_FINAL == 0,
            "Repo.load expected ACC_FINAL NOT set (open); measured: ${renderFlags(repoLoad)}",
        )

        //language=Scala
        val consumerSource = """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future

            object CallSites:
              def run: String =
                val gate = new Gate()
                val c = new Counter(40)
                Future.fromSuspend(c.answer())
                Future.fromSuspend(c.plus(2))
                Future.fromSuspend(c.label("n="))
                Future.fromSuspend(c.answerLater(gate))
                val dao: UserDao = new InMemoryUserDao()
                Future.fromSuspend(dao.count())
                Future.fromSuspend(dao.findName(7))
                Future.fromSuspend(dao.deleteAll())
                val store: Store[String] = new StringStore()
                Future.fromSuspend(store.get(5))
                val g: Greeting = new DefaultGreeting()
                Future.fromSuspend(g.greet("bob"))
                Future.fromSuspend(g.greetLater(gate, "bob"))
                Future.fromSuspend(new DefaultGreeting().greet("bob"))
                val r: Repo = new CachedRepo()
                Future.fromSuspend(r.load("k"))
                Future.fromSuspend(r.loadLater(gate, "k"))
                "compiled"
        """.trimIndent()

        val consumerOut = Files.createDirectories(tmp.resolve("CallSites"))
        val compiled = ScalaOracle.compile(
            mapOf("CallSites.scala" to consumerSource),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar, kettleRuntimeJar),
            options = listOf("-Werror"),
        )
        println("consumer compile success: ${compiled.success}")
        println("consumer compile output:\n${compiled.output}")
        assertTrue(compiled.success, "consumer compilation failed:\n" + compiled.output)

        val sites = callSites(compiled.outDir)
        println("call sites: $sites")
        sites.forEach { site ->
            val (_, ownerAndName, descriptor) = site.split(" ", limit = 3)
            val owner = ownerAndName.substringBeforeLast('.')
            val name = ownerAndName.substringAfterLast('.')
            if (name in fixtureMemberNames) {
                assertTrue(
                    resolves(classes, owner, "$name $descriptor"),
                    "expected $owner.$name$descriptor to resolve on kotlinc's real class hierarchy; site was: $site",
                )
            }
        }

        val daoCountSite = sites.singleOrNull { it.contains(" kettle/sample/UserDao.count ") }
        assertTrue(daoCountSite != null, "expected a dao.count() call site; sites were: $sites")
        assertTrue(
            daoCountSite!!.startsWith("INVOKEINTERFACE"),
            "expected dao.count() to be INVOKEINTERFACE on UserDao; was: $daoCountSite",
        )

        val repoLoadSite = sites.singleOrNull { it.contains(" kettle/sample/Repo.load ") }
        assertTrue(repoLoadSite != null, "expected an r.load(\"k\") call site; sites were: $sites")
        assertTrue(
            repoLoadSite!!.startsWith("INVOKEVIRTUAL"),
            "expected r.load(\"k\") to be INVOKEVIRTUAL on Repo; was: $repoLoadSite",
        )
    }

    @Test
    fun `SC1 did-not-suspend -- arity-0 primitive-returning class member returns 42`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "CounterAnswer",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object CounterAnswer:
              def run: String =
                val f = Future.fromSuspend(new Counter(40).answer())
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:42", result)
    }

    @Test
    fun `SC1 did-not-suspend -- class member reading constructor state with a param`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "CounterPlus",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object CounterPlus:
              def run: String =
                val f = Future.fromSuspend(new Counter(40).plus(2))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:42", result)
    }

    @Test
    fun `SC1 did-not-suspend -- reference-returning class member`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "CounterLabel",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object CounterLabel:
              def run: String =
                val f = Future.fromSuspend(new Counter(40).label("n="))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:n=40", result)
    }

    @Test
    fun `SC1 did-suspend-and-resumed -- class member suspends and resumes on another thread`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "CounterLater",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object CounterLater:
              def run: String =
                val gate = new Gate()
                val f = Future.fromSuspend(new Counter(40).answerLater(gate))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("false:80", result)
    }

    @Test
    fun `SC2 did-not-suspend -- abstract interface member through the interface type`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "DaoCount",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object DaoCount:
              def run: String =
                val dao: UserDao = new InMemoryUserDao()
                val f = Future.fromSuspend(dao.count())
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:3", result)
    }

    @Test
    fun `SC2 did-not-suspend -- abstract interface member with a param`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "DaoFind",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object DaoFind:
              def run: String =
                val f = Future.fromSuspend((new InMemoryUserDao(): UserDao).findName(7))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:user7", result)
    }

    @Test
    fun `SC2 did-not-suspend -- Unit-returning abstract interface member`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "DaoDeleteAll",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object DaoDeleteAll:
              def run: String =
                val f = Future.fromSuspend((new InMemoryUserDao(): UserDao).deleteAll())
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:()", result)
    }

    @Test
    fun `SC2 did-not-suspend -- generic interface member through Store of String`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "StoreGet",
            //language=Scala 3
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object StoreGet:
              def run: String =
                val store: Store[String] = new StringStore()
                val f = Future.fromSuspend(store.get(5))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:item5", result)
    }

    @Test
    fun `SC2 did-suspend-and-resumed -- abstract interface member whose implementation suspends`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "DaoSlow",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object DaoSlow:
              def run: String =
                val gate = new Gate()
                val dao: UserDao = new SlowUserDao(gate)
                val f = Future.fromSuspend(dao.findName(7))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("false:slow7@kettle-resumer", result)
    }

    @Test
    fun `runtime backing verified every class and interface suspend member in the fixture`(
        @TempDir tmp: Path
    ) {
        val out = fixture(tmp)
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        val verified = out.attribution.runtimeBacking.verified
            .toSet()
        val expectedKeys = listOf(
            "kettle/sample/Counter.answer(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Counter.plus(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Counter.label(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Counter.answerLater(Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/UserDao.count(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/UserDao.findName(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/UserDao.deleteAll(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/InMemoryUserDao.count(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/InMemoryUserDao.findName(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/InMemoryUserDao.deleteAll(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/SlowUserDao.count(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/SlowUserDao.findName(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/SlowUserDao.deleteAll(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Store.get(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/StringStore.get(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Greeting.greet(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Greeting.greetLater(Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/LoudGreeting.greet(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Repo.load(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/Repo.loadLater(Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/CachedRepo.load(Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "kettle/sample/CachedRepo.loadLater(Lkettle/sample/Gate;Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        )
        expectedKeys.forEach { key ->
            assertTrue(
                verified.contains(key),
                "expected verified list to contain '$key'; full verified list was: $verified",
            )
        }
        assertTrue(
            verified.none { it.contains("DefaultGreeting") },
            "expected no verified entry naming DefaultGreeting (it declares no suspend member of its own); " +
                "full verified list was: $verified",
        )
    }

    @Test
    fun `SC3 did-not-suspend -- default method called directly on an implementing class that does not override it`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "GreetDirect",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object GreetDirect:
              def run: String =
                val f = Future.fromSuspend(new DefaultGreeting().greet("bob"))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:hello, bob", result)
    }

    @Test
    fun `SC3 did-not-suspend -- default method called through the interface type`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "GreetViaInterface",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object GreetViaInterface:
              def run: String =
                val g: Greeting = new DefaultGreeting()
                val f = Future.fromSuspend(g.greet("bob"))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:hello, bob", result)
    }

    @Test
    fun `SC3 did-not-suspend -- overridden default method dispatches to the override through the interface type`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "GreetOverride",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object GreetOverride:
              def run: String =
                val g: Greeting = new LoudGreeting()
                val f = Future.fromSuspend(g.greet("bob"))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:HELLO, BOB", result)
    }

    @Test
    fun `SC3 did-suspend-and-resumed -- default method that suspends`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "GreetLater",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object GreetLater:
              def run: String =
                val gate = new Gate()
                val g: Greeting = new DefaultGreeting()
                val f = Future.fromSuspend(g.greetLater(gate, "bob"))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("false:later, bob@kettle-resumer", result)
    }

    @Test
    fun `SC3 control -- non-suspend default method on the same interface`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "PlainGreet",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*

            object PlainGreet:
              def run: String = (new DefaultGreeting(): Greeting).plainGreet("bob")
            """.trimIndent(),
        )
        assertEquals("plain, bob", result)
    }

    @Test
    fun `SC4 did-not-suspend -- open suspend fun through the base type runs the subclass override`(
        @TempDir tmp: Path,
    ) {
        val result = run(
            tmp,
            "RepoOverride",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object RepoOverride:
              def run: String =
                val r: Repo = new CachedRepo()
                val f = Future.fromSuspend(r.load("k"))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:cached:k|base:k", result)
    }

    @Test
    fun `SC4 did-not-suspend -- the base implementation still runs on a real base instance`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "RepoBase",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object RepoBase:
              def run: String =
                val r: Repo = new Repo()
                val f = Future.fromSuspend(r.load("k"))
                val completedOnReturn = f.isCompleted
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("true:base:k", result)
    }

    @Test
    fun `SC4 did-suspend-and-resumed -- a suspending override dispatched through the base type`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "RepoLater",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*
            import dev.kettle.runtime.fromSuspend
            import scala.concurrent.Future
            import scala.concurrent.Await
            import scala.concurrent.duration.DurationInt

            object RepoLater:
              def run: String =
                val gate = new Gate()
                val r: Repo = new CachedRepo()
                val f = Future.fromSuspend(r.loadLater(gate, "k"))
                val completedOnReturn = f.isCompleted
                gate.open()
                s"${'$'}completedOnReturn:${'$'}{Await.result(f, 10.seconds)}"
            """.trimIndent(),
        )
        assertEquals("false:cached-later:k@kettle-resumer", result)
    }

    @Test
    fun `SC4 control -- non-suspend open override dispatch through the base type`(
        @TempDir tmp: Path
    ) {
        val result = run(
            tmp,
            "RepoDescribe",
            //language=Scala
            """
            package kettle.consumer.suspend
            import kettle.sample.*

            object RepoDescribe:
              def run: String = (new CachedRepo(): Repo).describe()
            """.trimIndent(),
        )
        assertEquals("cached", result)
    }

    /**
     * SUSPEND-04 value-class class-member edge (53-03 Task 1), MEASURED, not assumed from `51-RESEARCH.md`'s
     * argument: `suspend fun lengthPlusOneSuspend(m: Meters): Double`, a class-body suspend member taking a
     * `@JvmInline value class` parameter. [KotlinToScala3Mapper.mapClassDef]'s own `functions.flatMap { it.map
     * (...) }` is the SAME call site the existing top-level/extension `SUSPEND_VALUE_CLASS_COMPOUNDING`
     * refusal (51-02) already guards inside `KFunctionDecl.map` -- there is no member-specific bypass. Outcome
     * A (per this plan's own classification): refused with a located warning naming
     * `lengthPlusOneSuspend`, tracked `SUSPEND-02`, no runtime-backing skip, no verified entry, and a real
     * consumer call site fails to resolve. The non-suspend twin `lengthPlusOne` is recorded as-is (kotlinc
     * compiles it fine, real ASM confirms its mangled `lengthPlusOne-<hash>` host method) -- not asserted
     * working end-to-end, since `Meters`'s own synthetic constructor is private off a real `Track` receiver
     * and constructing one is outside this edge's own scope. No `src/main` change.
     */
    @Test
    fun `value-class class member -- a suspend member taking a value class is refused, its non-suspend twin compiles`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, VALUE_CLASS_MEMBER_FIXTURE_SOURCE)
        val warning = out.kettleWarnings.singleOrNull { it.contains("lengthPlusOneSuspend") }
        assertTrue(
            warning != null,
            "expected a Kettle warning naming lengthPlusOneSuspend (SUSPEND_VALUE_CLASS_COMPOUNDING); got: ${out.kettleWarnings}",
        )
        assertTrue(
            warning!!.contains("SUSPEND-02"),
            "expected the warning to be tracked as SUSPEND-02; got: $warning",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .none { it.contains("lengthPlusOneSuspend") },
            "expected NO runtime-backing skip for lengthPlusOneSuspend -- refused up front at the mapper " +
                "level; skips were: ${out.attribution.runtimeBacking.skipped}",
        )
        assertTrue(
            out.attribution.runtimeBacking.verified
                .none { it.contains("lengthPlusOneSuspend") },
            "expected NO verified entry for lengthPlusOneSuspend; verified were: ${out.attribution.runtimeBacking.verified}",
        )

        // The non-suspend twin is recorded as-is, not asserted broken: kotlinc's own real host class carries
        // a real, mangled lengthPlusOne-<hash> method for it.
        val trackShape = compiledClasses(out.classesDir)["kettle/sample/Track"]
        val lengthPlusOneEntry = trackShape?.methods?.keys?.singleOrNull { it.startsWith("lengthPlusOne-") }
        assertTrue(
            lengthPlusOneEntry != null,
            "expected kotlinc's real host class to carry a mangled lengthPlusOne-<hash> method; methods " +
                "were: ${trackShape?.methods?.keys}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("MissingLengthPlusOneSuspend"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "MissingLengthPlusOneSuspend.scala" to
                    //language=Scala
                    """
                    package kettle.consumer.suspend
                    import kettle.sample.Track

                    object MissingLengthPlusOneSuspend:
                      def run: String =
                        val t = new Track()
                        t.lengthPlusOneSuspend(???).toString
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar, kettleRuntimeJar),
            options = emptyList(),
        )
        assertFalse(
            compiled.success,
            "expected lengthPlusOneSuspend to be absent from the derived Track facade (call site must fail " +
                "to resolve):\n" + compiled.output,
        )
        assertTrue(
            compiled.output.contains("lengthPlusOneSuspend"),
            "expected the diagnostic to name lengthPlusOneSuspend:\n" + compiled.output,
        )
    }
}
