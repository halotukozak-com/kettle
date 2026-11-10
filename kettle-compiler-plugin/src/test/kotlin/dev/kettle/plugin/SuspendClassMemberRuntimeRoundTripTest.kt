package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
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
 * Ground truth for class/interface-body suspend members: measures kotlinc's own real compiled
 * descriptors and access flags for every fixture shape (concrete class member, abstract interface member,
 * generic interface member, interface default member, open/override pair), then measures what call-site
 * descriptors a real Scala consumer's scalac derives from Kettle's emitted TASTY for the same members, and
 * checks every one resolves on kotlinc's real class hierarchy.
 */
/** One class's shape, as ASM measured it, without visiting any method bodies. */
data class SuspendClassMemberClassShape(
    val superName: String?,
    val interfaces: List<String>,
    val methods: Map<String, Int>,
)

class SuspendClassMemberRuntimeRoundTripTest {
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

        // Negative control, measured not assumed: a class-body suspend member taking a @JvmInline value
        // class parameter, plus its non-suspend twin -- kept separate from the clean FIXTURE_SOURCE above
        // so `out.kettleWarnings.isEmpty()` (asserted by `run`) stays meaningful.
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
            @Language("kotlin") source: String = FIXTURE_SOURCE,
        ): KettleEmittedOutput = KettleEmittedClasspath.from(tmp, "SuspendMembers.kt" to source.trimIndent())

        /** Every `.class` file under [classesDir], keyed by internal name. */
        fun compiledClasses(classesDir: Path): Map<String, SuspendClassMemberClassShape> =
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
                        internalName to SuspendClassMemberClassShape(superName, interfaces, methods)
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

        /** Whether [owner] (or an ancestor reachable through [SuspendClassMemberClassShape.superName]/[SuspendClassMemberClassShape.interfaces]
         *  within [classes]) declares [nameDesc]. */
        fun resolves(
            classes: Map<String, SuspendClassMemberClassShape>,
            owner: String,
            nameDesc: String,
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
        val fixtureMemberNames = [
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
        ]
        val namesToPrint = [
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
        ]
        for (className in namesToPrint) {
            val shape = classes[className]
            println("class $className superName=${shape?.superName} interfaces=${shape?.interfaces}")
            shape
                ?.methods
                ?.filter { (nameDesc, _) -> fixtureMemberNames.any { nameDesc.startsWith("$it ") } }
                ?.forEach { (nameDesc, access) -> println("  $nameDesc flags=${renderFlags(access)}") }
        }
        val defaultImplsClasses = classes.keys.filter { "DefaultImpls" in it }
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
        [
            "answer (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "plus (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "label (Ljava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "answerLater (Lkettle/sample/Gate;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ].forEach { nameDesc ->
            val flags = access(counter, nameDesc) ?: error("missing $nameDesc")
            assertTrue(flags and Opcodes.ACC_STATIC == 0, "$nameDesc unexpectedly static: ${renderFlags(flags)}")
        }

        val userDao = "kettle/sample/UserDao"
        [
            "count (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "findName (ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            "deleteAll (Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
        ].forEach { nameDesc ->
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
            extraClasspath = [out.classesDir, kotlinStdlibJar, kettleRuntimeJar],
            options = ["-Werror"],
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

        val daoCountSite = sites.singleOrNull { " kettle/sample/UserDao.count " in it }
        assertTrue(daoCountSite != null, "expected a dao.count() call site; sites were: $sites")
        assertTrue(
            daoCountSite!!.startsWith("INVOKEINTERFACE"),
            "expected dao.count() to be INVOKEINTERFACE on UserDao; was: $daoCountSite",
        )

        val repoLoadSite = sites.singleOrNull { " kettle/sample/Repo.load " in it }
        assertTrue(repoLoadSite != null, "expected an r.load(\"k\") call site; sites were: $sites")
        assertTrue(
            repoLoadSite!!.startsWith("INVOKEVIRTUAL"),
            "expected r.load(\"k\") to be INVOKEVIRTUAL on Repo; was: $repoLoadSite",
        )
    }

    @Test
    fun `runtime backing verified every class and interface suspend member in the fixture`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )
        val verified = out.attribution.runtimeBacking.verified
            .toSet()
        val expectedKeys = [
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
        ]
        expectedKeys.forEach { key ->
            assertTrue(
                key in verified,
                "expected verified list to contain '$key'; full verified list was: $verified",
            )
        }
        assertTrue(
            verified.none { "DefaultGreeting" in it },
            "expected no verified entry naming DefaultGreeting (it declares no suspend member of its own); " +
                "full verified list was: $verified",
        )
    }

    /**
     * The refusal of `suspend fun lengthPlusOneSuspend(m: Meters)` (one SUSPEND-02 warning, no runtime-backing
     * skip, absent from the derived facade) is the `suspendmember-value-class-*` fixture folder. What stays here
     * is what that folder cannot express: no verified runtime-backing entry for the refused member, and the
     * non-suspend twin's mangled `lengthPlusOne-<hash>` host method in kotlinc's own class.
     */
    @Test
    fun `value-class class member -- a suspend member taking a value class is refused, its non-suspend twin compiles`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, VALUE_CLASS_MEMBER_FIXTURE_SOURCE)
        assertTrue(
            out.attribution.runtimeBacking.verified
                .none { "lengthPlusOneSuspend" in it },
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
    }
}
