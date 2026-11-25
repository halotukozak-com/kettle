package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.testing.metadataVersion
import halotukozak.kettle.testkit.testing.shouldBeFreeOfKettleMarkers
import halotukozak.kettle.testkit.testing.shouldBeSingleReleaseJar
import halotukozak.kettle.testkit.testing.shouldBeUnsignedJar
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldEndWith
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * Grep-hard proof that the version-skew fixture (`kettle.skew.*`) is a genuinely un-Kettled, plain-kotlinc
 * jar -- built once per Kotlin-matrix line by genuinely different kotlinc builds (the pinned kotlinc, via
 * the ordinary Kotlin Gradle Plugin build, plus real `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler`
 * `JavaExec` invocations for the older lines) -- and that every build carries a pairwise-different
 * `@Metadata` format version. Every jar also carries one curated fixture per construct category: data
 * class, enum, generics, sealed hierarchy, suspend fn, value class, and KMP expect/actual. Ships in CI as a
 * regression guard.
 */
class SkewFixtureHygieneTest {
    private val kt25JarPath: Path = Path.of(
        withClue(
            "kettle.skewFixture.kt25.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.skewFixture.kt25.jar").shouldNotBeNull()
        },
    )

    private val kt24JarPath: Path = Path.of(
        withClue(
            "kettle.skewFixture.kt24.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.skewFixture.kt24.jar").shouldNotBeNull()
        },
    )

    private val kt23JarPath: Path = Path.of(
        withClue(
            "kettle.skewFixture.kt23.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.skewFixture.kt23.jar").shouldNotBeNull()
        },
    )

    private val kt22JarPath: Path = Path.of(
        withClue(
            "kettle.skewFixture.kt22.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.skewFixture.kt22.jar").shouldNotBeNull()
        },
    )

    private val kt21JarPath: Path = Path.of(
        withClue(
            "kettle.skewFixture.kt21.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.skewFixture.kt21.jar").shouldNotBeNull()
        },
    )

    private val kt20JarPath: Path = Path.of(
        withClue(
            "kettle.skewFixture.kt20.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.skewFixture.kt20.jar").shouldNotBeNull()
        },
    )

    private val kt19JarPath: Path = Path.of(
        withClue(
            "kettle.skewFixture.kt19.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
        ) {
            System.getProperty("kettle.skewFixture.kt19.jar").shouldNotBeNull()
        },
    )

    private val allJars: List<Pair<String, Path>> = [
        "kt25" to kt25JarPath,
        "kt24" to kt24JarPath,
        "kt23" to kt23JarPath,
        "kt22" to kt22JarPath,
        "kt21" to kt21JarPath,
        "kt20" to kt20JarPath,
        "kt19" to kt19JarPath,
    ]

    /** Category -> the class entries that prove it. Every category must be present in every jar. */
    private val constructCategories: Map<String, List<String>> = linkedMapOf(
        "data class" to ["kettle/skew/Pair2.class"],
        "enum" to ["kettle/skew/Season.class"],
        "generics" to ["kettle/skew/Box.class"],
        "sealed hierarchy" to ["kettle/skew/Node.class", $$"kettle/skew/Node$A.class", $$"kettle/skew/Node$B.class"],
        "suspend fn" to ["kettle/skew/SkewSuspendKt.class"],
        "value class" to ["kettle/skew/Meters.class", "kettle/skew/SkewValueKt.class"],
        "KMP expect/actual" to ["kettle/skew/Tally.class", "kettle/skew/SkewActualKt.class"],
    )

    /** The `mv` array off `Pair2`'s `@kotlin.Metadata` annotation, read straight from the ASM node. */
    private fun metadataVersionOf(jar: Path): List<Int> {
        val node = ClassNode().also {
            ClassReader(classBytes(jar, "kettle/skew/Pair2.class")).accept(it, ClassReader.SKIP_CODE)
        }
        return withClue("kettle/skew/Pair2.class in $jar") { node.metadataVersion() }
    }

    @Test
    fun `every skew jar exists, carries kettle-skew-Pair2 and no dev-kettle entry`() {
        for ([label, jar] in allJars) {
            withClue("$label skew fixture jar") {
                jar.shouldExist()
                val names = ZipFile(jar.toFile()).names
                names shouldContain "kettle/skew/Pair2.class"
                names.filter { "halotukozak/kettle" in it }.shouldBeEmpty()
            }
        }
    }

    @Test
    fun `every jar carries one curated fixture per construct category`() {
        for ([label, jar] in allJars) {
            val names = ZipFile(jar.toFile()).names
            for ([category, entries] in constructCategories) {
                withClue("$label jar, category '$category'") { names shouldContainAll entries }
            }
        }
    }

    /** ASM method descriptors survive `SKIP_CODE`, so this does not need a full class parse. */
    @Test
    fun `the suspend fn is compiled as a real suspend function by every kotlinc line`() {
        allJars.forEach { [label, jar] ->
            val node = ClassNode().also {
                ClassReader(classBytes(jar, "kettle/skew/SkewSuspendKt.class")).accept(it, ClassReader.SKIP_CODE)
            }
            val methodNames = node.methods.orEmpty().map { it.name }
            val method: MethodNode = withClue(
                "$label jar's SkewSuspendKt.class has no method 'answerLater': $methodNames",
            ) {
                node.methods?.firstOrNull { it.name == "answerLater" }.shouldNotBeNull()
            }
            withClue("$label jar's answerLater descriptor must end with the Continuation-param suspend shape") {
                method.desc shouldEndWith "Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
            }
        }
    }

    @Test
    fun `no class in any skew jar was produced by Kettle`() {
        for ([label, jar] in allJars) {
            ZipFile(jar.toFile()).use { zip ->
                for (entry in zip.classFiles()) {
                    val text = zip.getBytes(entry).shouldNotBeNull().toString(StandardCharsets.ISO_8859_1)
                    text shouldBeFreeOfKettleMarkers "$label:$entry"
                }
            }
        }
    }

    @Test
    fun `every skew jar is genuinely unsigned and single-release`() {
        for ([label, jar] in allJars) {
            val names = ZipFile(jar.toFile()).names
            withClue("$label jar must be unsigned") {
                names.shouldBeUnsignedJar()
            }
            withClue("$label jar must be single-release") {
                names.shouldBeSingleReleaseJar()
            }
        }
    }

    /**
     * The same `kettle/skew/Pair2` source compiled by every kotlinc line carries a pairwise-different
     * `@Metadata` format version.
     */
    @Test
    fun `every kotlinc line's build carries a pairwise-different @Metadata mv array`() {
        val kt25Mv = metadataVersionOf(kt25JarPath)
        val kt24Mv = metadataVersionOf(kt24JarPath)
        val kt23Mv = metadataVersionOf(kt23JarPath)
        val kt22Mv = metadataVersionOf(kt22JarPath)
        val kt21Mv = metadataVersionOf(kt21JarPath)
        val kt20Mv = metadataVersionOf(kt20JarPath)
        val kt19Mv = metadataVersionOf(kt19JarPath)

        println("[SkewFixtureHygieneTest] MEASURED @Metadata mv on kettle/skew/Pair2:")
        println("  pinned kotlinc              -> mv=$kt25Mv")
        println("  real K2JVMCompiler 2.4.x    -> mv=$kt24Mv")
        println("  real K2JVMCompiler 2.3.x    -> mv=$kt23Mv")
        println("  real K2JVMCompiler 2.2.x    -> mv=$kt22Mv")
        println("  real K2JVMCompiler 2.1.x    -> mv=$kt21Mv")
        println("  real K2JVMCompiler 2.0.x    -> mv=$kt20Mv")
        println("  real K2JVMCompiler 1.9.x    -> mv=$kt19Mv")

        kt25Mv.shouldNotBeNull()
        kt24Mv.shouldNotBeNull()
        kt23Mv.shouldNotBeNull()
        kt22Mv.shouldNotBeNull()
        kt21Mv.shouldNotBeNull()
        kt20Mv.shouldNotBeNull()
        kt19Mv.shouldNotBeNull()
        withClue("expected the pinned kotlinc build's mv to start with major 2, got $kt25Mv") {
            kt25Mv.first() shouldEqual 2
        }
        kt24Mv shouldEqual listOf(2, 4, 0)
        kt23Mv shouldEqual listOf(2, 3, 0)
        kt22Mv shouldEqual listOf(2, 2, 0)
        kt21Mv shouldEqual listOf(2, 1, 0)
        kt20Mv shouldEqual listOf(2, 0, 0)
        kt19Mv shouldEqual listOf(1, 9, 0)
        withClue(
            "expected all seven mv arrays to be pairwise different: kt25=$kt25Mv kt24=$kt24Mv kt23=$kt23Mv kt22=$kt22Mv kt21=$kt21Mv kt20=$kt20Mv kt19=$kt19Mv",
        ) {
            setOf(kt25Mv, kt24Mv, kt23Mv, kt22Mv, kt21Mv, kt20Mv, kt19Mv) shouldHaveSize 7
        }
        // Every mv must sit at or below the pinned reader ceiling so readLenient reads them cleanly.
        withClue("every mv major must be <= 2 (the pinned reader ceiling)") {
            kt25Mv.first() shouldBeLessThanOrEqual 2
            kt24Mv.first() shouldBeLessThanOrEqual 2
            kt23Mv.first() shouldBeLessThanOrEqual 2
            kt22Mv.first() shouldBeLessThanOrEqual 2
            kt21Mv.first() shouldBeLessThanOrEqual 2
            kt20Mv.first() shouldBeLessThanOrEqual 2
            kt19Mv.first() shouldBeLessThanOrEqual 2
        }
    }
}
