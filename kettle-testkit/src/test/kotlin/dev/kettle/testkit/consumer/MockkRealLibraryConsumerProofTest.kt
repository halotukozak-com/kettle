package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `io.mockk:mockk-jvm:1.14.11` jar is derived through the real production
 * [DerivedJarAssembler] (headline jar only), and a real Scala 3 consumer builds, stubs and verifies a real
 * mock against it, with every value asserted.
 *
 * Neither headline construction function is reachable from Scala: `mockk<T>()` has a reified type parameter
 * and `mockkClass` has a vararg parameter that is not last. Construction therefore goes through
 * `MockKDsl.INSTANCE.internalMockkClass`, which takes an explicit `KClass<T>` and its extra interfaces as a
 * plain array. `MockKDsl` lives in the `mockk-dsl-jvm` sibling, which stays un-derived on the consumer
 * classpath, so those calls are ordinary Java-classfile calls. The headline's own derived surface is
 * exercised by the top-level `every`/`verify` defs, and the headline jar carries the runtime behind every
 * call either way: `JvmMockKGateway`, the Byte Buddy inline mock maker and the call recorder. Both consumers
 * run inside the derived `MockK.useImpl`, which installs `JvmMockKGateway` as the gateway implementation the
 * same way MockK's own sugar does before delegating to `MockKDsl`.
 *
 * `mockk-dsl-jvm` is additionally derived in the first test, only to measure how Kettle classifies the
 * `MockKDsl` entry points themselves.
 */
class MockkRealLibraryConsumerProofTest {
    private val mockkFiles: List<Path> = (
        System.getProperty("kettle.mockkJvm.files")
            ?: error("kettle.mockkJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private fun exactlyOne(fileName: String): Path =
        mockkFiles.singleOrNull { it.fileName.toString() == fileName }
            ?: error("expected exactly one $fileName (exact filename) in the resolved mockk file list: $mockkFiles")

    private val libJar: Path = exactlyOne("mockk-jvm-1.14.11.jar")
    private val dslJar: Path = exactlyOne("mockk-dsl-jvm-1.14.11.jar")
    private val siblings: List<Path> = mockkFiles.filterNot { it == libJar }

    private fun assemble(plainJar: Path, tmp: Path, label: String): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = mockkFiles.filterNot { it == plainJar },
            workRoot = tmp.resolve("$label-work"),
            outJar = tmp.resolve("$label-derived.jar"),
        )
        val prefix = "[MockkRealLibraryConsumerProofTest] $label"
        println(
            buildString {
                appendLine("[MockkRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("$prefix plain jar: $plainJar")
                appendLine("$prefix classpath: ${mockkFiles.filterNot { it == plainJar }}")
                appendLine("$prefix derived jar: ${d.jar}")
                appendLine("$prefix frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("$prefix skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine("$prefix mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("$prefix derived .tasty entries: ${DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()}")
            },
        )
        return d
    }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = assemble(libJar, tmp, "mockk")

    private fun refusedNames(d: DerivedJarAssembler.DerivedJar): List<String> =
        d.mapperUnsupported.map { it.declarationName.toString() }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives skip-free and the entry points this test drives are not refused`(@TempDir tmp: Path) {
        val headline = derive(tmp)
        val dsl = assemble(dslJar, tmp, "mockk-dsl")

        println("MOCKK-SKIPPED: ${headline.skipped.size}")
        println("MOCKK-UNSUPPORTED: ${headline.mapperUnsupported.size}")
        println("MOCKK-FRONTEND-DIAGNOSTICS: ${headline.frontEndDiagnostics.size}")
        println("MOCKK-DSL-SKIPPED: ${dsl.skipped.size}")
        println("MOCKK-DSL-UNSUPPORTED: ${dsl.mapperUnsupported.size}")
        println("MOCKK-DSL-FRONTEND-DIAGNOSTICS: ${dsl.frontEndDiagnostics.size}")

        headline.skipped.shouldBeEmpty()

        // The headline's top-level functions are reported under their source file stem. mockk and mockkClass
        // really are refused, so a non-empty MockK.* set proves the exact-name check below can match.
        val headlineRefusals = refusedNames(headline).filter { it.startsWith("MockK.") }.distinct()
        println("MOCKK-HEADLINE-REFUSALS: $headlineRefusals")
        withClue("expected the MockK.* refusal key format to match") {
            headlineRefusals.shouldNotBeEmpty()
        }
        withClue("the headline every is refused") {
            refusedNames(headline) shouldNotContain "MockK.every"
        }
        val headlineVerifyConstructs = headline.mapperUnsupported
            .filter { it.declarationName.toString() == "MockK.verify" }
            .map { it.construct }
            .toSet()
        println("MOCKK-HEADLINE-VERIFY-REFUSAL-CONSTRUCTS: $headlineVerifyConstructs")
        // Only the default-omitting overloads whose JVM signature collides with another overload are refused;
        // the full-arity verify this test calls is still emitted.
        withClue("verify is refused for something other than a colliding default-omitting overload: $headlineVerifyConstructs") {
            headlineVerifyConstructs.forAll { it shouldBe UnsupportedConstruct.DEFAULT_ARGUMENT }
        }
        val headlineConstruction = headline.mapperUnsupported
            .filter { it.declarationName.toString() in listOf("MockK.mockk", "MockK.mockkClass") }
            .map { "${it.declarationName}=${it.construct}" }
            .distinct()
        println("MOCKK-HEADLINE-CONSTRUCTION-REFUSALS: $headlineConstruction")

        // Class members are reported under their fully qualified owner.
        val dslRefusals = refusedNames(dsl).filter { it.startsWith("io.mockk.MockKDsl.") }.distinct()
        println("MOCKK-DSL-MOCKKDSL-REFUSALS: $dslRefusals")
        withClue("expected the io.mockk.MockKDsl.* refusal key format to match") {
            dslRefusals.shouldNotBeEmpty()
        }
        withClue("internalMockkClass or internalEvery is refused: ${dsl.mapperUnsupported.map { it.render() }}") {
            refusedNames(dsl).filter {
                it in listOf("io.mockk.MockKDsl.internalMockkClass", "io.mockk.MockKDsl.internalEvery")
            }.shouldBeEmpty()
        }
        val internalVerifyConstructs = dsl.mapperUnsupported
            .filter { it.declarationName.toString() == "io.mockk.MockKDsl.internalVerify" }
            .map { it.construct }
            .toSet()
        println("MOCKK-DSL-INTERNALVERIFY-REFUSAL-CONSTRUCTS: $internalVerifyConstructs")
        withClue(
            "internalVerify is refused for something other than a colliding default-omitting overload: " +
                "$internalVerifyConstructs",
        ) {
            internalVerifyConstructs.forAll { it shouldBe UnsupportedConstruct.DEFAULT_ARGUMENT }
        }
        dsl.skipped.filter { "io/mockk/MockKDsl." in it }.shouldBeEmpty()

        val internalMockkRefusal = dsl.mapperUnsupported.filter {
            it.declarationName.toString() == "io.mockk.MockKDsl.internalMockk" &&
                it.construct == UnsupportedConstruct.REIFIED_TYPE_PARAMETER
        }
        println(
            "MOCKK-INTERNALMOCKK-REIFIED-MEASURED (informational, not locked at planning time): " +
                "refused=${internalMockkRefusal.isNotEmpty()}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer mocks, stubs and verifies through MockKDsl's non-reified entry points`(@TempDir tmp: Path) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = siblings)

        val sources = mapOf(
            "MockkDslConsumer.scala" to """
                package kettle.consumer.mockk

                import java.util.function.Supplier
                import io.mockk.{MockK, MockKDsl, MockKMatcherScope, MockKVerificationScope, Ordering}

                object MockkDslConsumer:
                  private def verifyFails(mock: Supplier[String], exactly: Int): Boolean =
                    try
                      MockKDsl.INSTANCE.internalVerify(
                        Ordering.UNORDERED, false, 1, Integer.MAX_VALUE, exactly, 0L,
                        (_: MockKVerificationScope) => { mock.get(); kotlin.Unit.INSTANCE })
                      false
                    catch case _: AssertionError => true

                  def run(): String = MockK.useImpl[String](() => {
                    val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Supplier[String]])
                    val mock: Supplier[String] = MockKDsl.INSTANCE.internalMockkClass(
                      kClass, null, false, Array.empty, false, (_: Supplier[String]) => kotlin.Unit.INSTANCE)
                    MockKDsl.INSTANCE
                      .internalEvery[String]((_: MockKMatcherScope) => mock.get())
                      .returns("stubbed-value")
                    val value = mock.get()
                    value + "|verifyFailed=" + verifyFails(mock, -1) + "|wrongCountFailed=" + verifyFails(mock, 3)
                  })
            """.trimIndent(),
        )

        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("dsl-out"),
            derived = derived,
            objectFqn = "kettle.consumer.mockk.MockkDslConsumer",
            methodName = "run",
            expected = "stubbed-value|verifyFailed=false|wrongCountFailed=true",
        )
        println("MOCKK-DSL-RESULT: $value")
        assertEquals("stubbed-value|verifyFailed=false|wrongCountFailed=true", value)
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer stubs and verifies through the headline jar's derived every and verify`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = siblings)

        val sources = mapOf(
            "MockkHeadlineConsumer.scala" to """
                package kettle.consumer.mockk

                import java.util.function.Supplier
                import io.mockk.{MockK, MockKDsl, MockKMatcherScope, MockKVerificationScope, Ordering, every, verify}

                object MockkHeadlineConsumer:
                  private def verifyFails(mock: Supplier[String], exactly: Int): Boolean =
                    try
                      verify(Ordering.UNORDERED, false, 1, Integer.MAX_VALUE, exactly, 0L,
                        (_: MockKVerificationScope) => { mock.get(); () })
                      false
                    catch case _: AssertionError => true

                  def run(): String = MockK.useImpl[String](() => {
                    val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Supplier[String]])
                    val mock: Supplier[String] = MockKDsl.INSTANCE.internalMockkClass(
                      kClass, null, false, Array.empty, false, (_: Supplier[String]) => kotlin.Unit.INSTANCE)
                    every[String]((_: MockKMatcherScope) => mock.get()).returns("headline-stub")
                    val first = mock.get()
                    val second = mock.get()
                    first + "," + second + "|verifyFailed=" + verifyFails(mock, 2) +
                      "|wrongCountFailed=" + verifyFails(mock, 5)
                  })
            """.trimIndent(),
        )

        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("headline-out"),
            derived = derived,
            objectFqn = "kettle.consumer.mockk.MockkHeadlineConsumer",
            methodName = "run",
            expected = "headline-stub,headline-stub|verifyFailed=false|wrongCountFailed=true",
        )
        println("MOCKK-HEADLINE-RESULT: $value")
        assertEquals("headline-stub,headline-stub|verifyFailed=false|wrongCountFailed=true", value)
    }
}
