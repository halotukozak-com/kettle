package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.jvmDefaultAllIsCompilerDefault
import halotukozak.kettle.plugin.support.shouldCompile
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.maps.shouldContainKey
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * MEASUREMENT test against the real pinned kotlinc -- changes NO production code.
 *
 * Freezes where kotlinc places the synthetic static `$default` bridge for an ABSTRACT member
 * (an interface's own abstract member, and an abstract class's own abstract member) that declares
 * a default parameter value, at two real JVM targets plus one informational
 * `-Xjvm-default=disable` leg. Every measured host is proven callable by real reflective execution,
 * not just read back from the descriptor.
 */
class AbstractMemberDefaultGroundTruthTest {
    /** One class's shape plus every `$default` method (name+descriptor, static flag) it declares. */
    private data class ClassFacts(
        val internalName: String,
        val isInterface: Boolean,
        val majorVersion: Int,
        val staticDefaults: List<String>,
    )

    /**
     * Compiles the fixture for one leg, reads back every `.class` with ASM (mirrors
     * `DefaultArgumentGroundTruthTest`'s idiom), and copies the whole output tree to
     * `build/ground-truth/abstract-default/<leg>` for the javap transcript task to consume.
     */
    private fun measureLeg(
        tmp: Path,
        leg: String,
        jvmTarget: String,
        extraArgs: List<String> = [],
    ): Pair<Path, Map<String, ClassFacts>> {
        val legDir = Files.createDirectories(tmp.resolve(leg))
        val classesDir = Files.createDirectories(legDir.resolve("classes"))
        val result = KettleCompilation.compile(
            "AbstractDefaults.kt" to FIXTURE_SOURCE,
            workingDir = legDir.toFile(),
            outputDir = classesDir.toFile(),
            jvmTarget = jvmTarget,
            extraArgs = extraArgs,
        )
        result.shouldCompile()

        val classFiles = Files.walk(classesDir).use { paths ->
            paths.filter { it.name.endsWith(".class") }.toList()
        }
        val facts = classFiles.associate { classFile ->
            val bytes = Files.readAllBytes(classFile)
            var internalName = ""
            var isInterface = false
            val staticDefaults = mutableListOf<String>()
            ClassReader(bytes).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visit(
                        version: Int,
                        access: Int,
                        name: String,
                        signature: String?,
                        superName: String?,
                        interfaces: Array<out String>?,
                    ) {
                        internalName = name
                        isInterface = access and Opcodes.ACC_INTERFACE != 0
                    }

                    override fun visitMethod(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        if (name.endsWith($$"$default") && access and Opcodes.ACC_STATIC != 0) {
                            staticDefaults += "$name $descriptor"
                        }
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
            val majorVersion = ClassReader(bytes).readShort(6).toInt()
            internalName to ClassFacts(internalName, isInterface, majorVersion, staticDefaults)
        }

        println("LEG=$leg")
        facts.values.forEach { c ->
            println("LEG=$leg CLASS=${c.internalName} MAJOR=${c.majorVersion} INTERFACE=${c.isInterface}")
            c.staticDefaults.forEach { println("  DEFAULT $it static=true") }
        }

        val groundTruthDir = Path.of("build/ground-truth/abstract-default", leg)
        if (Files.exists(groundTruthDir)) groundTruthDir.toFile().deleteRecursively()
        Files.createDirectories(groundTruthDir)
        classFiles.forEach { classFile ->
            val rel = classesDir.relativize(classFile)
            val dest = groundTruthDir.resolve(rel.toString())
            Files.createDirectories(dest.parent)
            Files.copy(classFile, dest)
        }

        return classesDir to facts
    }

    companion {
        //language=kotlin
        private val FIXTURE_SOURCE = """
            package kettle.sample

            interface Svc {
                fun bar(x: Int = 5): String
                fun two(a: String, b: Int = 3): String
            }

            class SvcImpl : Svc {
                override fun bar(x: Int): String = "impl:" + x
                override fun two(a: String, b: Int): String = a + b
            }

            abstract class Base {
                abstract fun baz(x: Int = 7): Int
            }

            class BaseImpl : Base() {
                override fun baz(x: Int): Int = x * 2
            }
        """.trimIndent()

        private const val SVC_CLASS_NAME = "kettle/sample/Svc"
        private const val SVC_DEFAULT_IMPLS_CLASS_NAME = $$"kettle/sample/Svc$DefaultImpls"
        private const val BASE_CLASS_NAME = "kettle/sample/Base"

        // MEASURED (kotlinc 1.9.25 .. 2.4.21, through the harness): from 2.3 the default `-jvm-default=all` puts a real interface
        // default method AND its static `$default` bridge on the interface itself (`Svc$DefaultImpls` keeps a
        // binary-compatibility copy); up to 2.2 the bridges live only in `Svc$DefaultImpls`.
        private val SVC_DEFAULT_HOST: String =
            if (jvmDefaultAllIsCompilerDefault) SVC_CLASS_NAME else SVC_DEFAULT_IMPLS_CLASS_NAME
        val BAR_DEFAULT_HOST_JVM18: String = SVC_DEFAULT_HOST
        val BAR_DEFAULT_HOST_JVM21: String = SVC_DEFAULT_HOST
        const val BAR_DEFAULT_DESCRIPTOR: String = "(Lkettle/sample/Svc;IILjava/lang/Object;)Ljava/lang/String;"

        val TWO_DEFAULT_HOST_JVM18: String = SVC_DEFAULT_HOST
        val TWO_DEFAULT_HOST_JVM21: String = SVC_DEFAULT_HOST
        const val TWO_DEFAULT_DESCRIPTOR: String =
            "(Lkettle/sample/Svc;Ljava/lang/String;IILjava/lang/Object;)Ljava/lang/String;"

        // MEASURED: an abstract class's own abstract member's `$default` bridge lives directly on the
        // abstract class, on every leg (no `$DefaultImpls`-shaped fallback exists for classes).
        const val BAZ_DEFAULT_HOST_JVM18: String = BASE_CLASS_NAME
        const val BAZ_DEFAULT_HOST_JVM21: String = BASE_CLASS_NAME
        const val BAZ_DEFAULT_DESCRIPTOR: String = "(Lkettle/sample/Base;IILjava/lang/Object;)I"

        // MEASURED (informational leg, `-Xjvm-default=disable`): the interface itself no longer
        // carries `bar$default`/`two$default` at all -- only `Svc$DefaultImpls` does. `baz$default`
        // is unaffected (the flag is interface-default-method-specific).
        const val BAR_DEFAULT_HOST_JVM21_DISABLE: String = SVC_DEFAULT_IMPLS_CLASS_NAME
        const val TWO_DEFAULT_HOST_JVM21_DISABLE: String = SVC_DEFAULT_IMPLS_CLASS_NAME
        const val BAZ_DEFAULT_HOST_JVM21_DISABLE: String = BASE_CLASS_NAME
    }

    @Test
    fun `jvmTarget = 1_8 -- bar$default and two$default live on the interface or its DefaultImpls, baz$default on the abstract class`(
        @TempDir tmp: Path,
    ) {
        val [classesDir, facts] = measureLeg(tmp, "jvm1.8", jvmTarget = "1.8")
        assertHostAndDescriptor(facts, BAR_DEFAULT_HOST_JVM18, $$"bar$default $$BAR_DEFAULT_DESCRIPTOR")
        assertHostAndDescriptor(facts, TWO_DEFAULT_HOST_JVM18, $$"two$default $$TWO_DEFAULT_DESCRIPTOR")
        assertHostAndDescriptor(facts, BAZ_DEFAULT_HOST_JVM18, $$"baz$default $$BAZ_DEFAULT_DESCRIPTOR")

        proveReflectively(
            classesDir,
            barHost = BAR_DEFAULT_HOST_JVM18,
            twoHost = TWO_DEFAULT_HOST_JVM18,
            bazHost = BAZ_DEFAULT_HOST_JVM18,
        )
    }

    @Test
    fun `jvmTarget = 21 -- both bridges live where the compiler line's default -jvm-default mode puts them`(
        @TempDir tmp: Path,
    ) {
        val [classesDir, facts] = measureLeg(tmp, "jvm21", jvmTarget = "21")
        assertHostAndDescriptor(facts, BAR_DEFAULT_HOST_JVM21, $$"bar$default $$BAR_DEFAULT_DESCRIPTOR")
        assertHostAndDescriptor(facts, TWO_DEFAULT_HOST_JVM21, $$"two$default $$TWO_DEFAULT_DESCRIPTOR")
        assertHostAndDescriptor(facts, BAZ_DEFAULT_HOST_JVM21, $$"baz$default $$BAZ_DEFAULT_DESCRIPTOR")

        proveReflectively(
            classesDir,
            barHost = BAR_DEFAULT_HOST_JVM21,
            twoHost = TWO_DEFAULT_HOST_JVM21,
            bazHost = BAZ_DEFAULT_HOST_JVM21,
        )
    }

    @Test
    fun `jvmTarget = 21 with -Xjvm-default=disable -- informational leg, the bridge moves to Svc DefaultImpls`(
        @TempDir tmp: Path,
    ) {
        val [classesDir, facts] = measureLeg(
            tmp,
            "jvm21-disable",
            jvmTarget = "21",
            extraArgs = ["-Xjvm-default=disable"],
        )
        assertHostAndDescriptor(facts, BAR_DEFAULT_HOST_JVM21_DISABLE, $$"bar$default $$BAR_DEFAULT_DESCRIPTOR")
        assertHostAndDescriptor(facts, TWO_DEFAULT_HOST_JVM21_DISABLE, $$"two$default $$TWO_DEFAULT_DESCRIPTOR")
        assertHostAndDescriptor(facts, BAZ_DEFAULT_HOST_JVM21_DISABLE, $$"baz$default $$BAZ_DEFAULT_DESCRIPTOR")
        withClue("measured: -Xjvm-default=disable removes both default bridges from the interface itself") {
            facts.getValue(SVC_CLASS_NAME).staticDefaults.shouldBeEmpty()
        }

        proveReflectively(
            classesDir,
            barHost = BAR_DEFAULT_HOST_JVM21_DISABLE,
            twoHost = TWO_DEFAULT_HOST_JVM21_DISABLE,
            bazHost = BAZ_DEFAULT_HOST_JVM21_DISABLE,
        )
    }

    private fun assertHostAndDescriptor(
        facts: Map<String, ClassFacts>,
        host: String,
        member: String
    ) {
        facts shouldContainKey host
        val staticDefaults = facts.getValue(host).staticDefaults
        withClue("expected static '$member' on $host") { staticDefaults shouldContain member }
    }

    /**
     * Loads the leg's real compiled classes and calls each measured host's static `$default` bridge
     * directly, proving it is the real, callable bridge -- not just a descriptor read back with ASM.
     */
    private fun proveReflectively(
        classesDir: Path,
        barHost: String,
        twoHost: String,
        bazHost: String
    ) {
        urlClassLoaderOf([classesDir], javaClass.classLoader).use { loader ->
            val svcClass = loader.loadClass("kettle.sample.Svc")
            val baseClass = loader.loadClass("kettle.sample.Base")
            val svcImpl = loader.loadClass("kettle.sample.SvcImpl").getConstructor().newInstance()
            val baseImpl = loader.loadClass("kettle.sample.BaseImpl").getConstructor().newInstance()

            val barDefault = loader
                .loadClass(barHost.replace('/', '.'))
                .getMethod($$"bar$default", svcClass, Int::class.java, Int::class.java, Any::class.java)
            barDefault.invoke(null, svcImpl, 0, 1, null) shouldEqual "impl:5"

            val twoDefault = loader
                .loadClass(twoHost.replace('/', '.'))
                .getMethod(
                    $$"two$default",
                    svcClass,
                    String::class.java,
                    Int::class.java,
                    Int::class.java,
                    Any::class.java,
                )
            twoDefault.invoke(null, svcImpl, "a", 0, 2, null) shouldEqual "a3"

            val bazDefault = loader
                .loadClass(bazHost.replace('/', '.'))
                .getMethod($$"baz$default", baseClass, Int::class.java, Int::class.java, Any::class.java)
            bazDefault.invoke(null, baseImpl, 0, 1, null) shouldEqual 14
        }
    }
}
