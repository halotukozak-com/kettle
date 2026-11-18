package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Real library 3/3: the real, unmodified `io.ktor:ktor-client-core-jvm:3.6.0` jar is derived through
 * the REAL production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`,
 * and executed on a real JVM. Exercises `actual object` (`ProxyBuilder`), `actual fun` (`socks`), `actual
 * typealias` (`ProxyConfig = java.net.Proxy`, `SocketTimeoutException = java.net.SocketTimeoutException`)
 * and `actual class` + `actual constructor` (`ConnectTimeoutException`).
 *
 * `ProxyConfig.type` (an `actual val` extension property) is not exercised through the Scala probe.
 *
 * This consumer deliberately NEVER calls `HttpClient { }` -- `ktor-client-core` ships no engine of its own,
 * and the real `ServiceLoader` lookup that zero-arg factory performs throws at runtime when no engine is on
 * the classpath; unrelated to Kettle, confirmed by this plan's own research before writing this test.
 */
class KtorClientCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = withClue(
        "kettle.ktorClientCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.ktorClientCoreJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = withClue({
        "expected exactly one ktor-client-core-jvm-*.jar in the resolved file list: $files"
    }) {
        files.singleOrNull { it.fileName.toString().startsWith("ktor-client-core-jvm") }.shouldNotBeNull()
    }

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("ktor-client-core-jvm-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[KtorClientCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[KtorClientCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KtorClientCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KtorClientCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KtorClientCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KtorClientCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KtorClientCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KtorClientCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives with every targeted actual declaration present`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        tastyKeys shouldContainAll listOf(
            $$"io/ktor/client/engine/ProxyConfigJvm$package.tasty",
            "io/ktor/client/engine/ProxyBuilder.tasty",
            "io/ktor/client/network/sockets/ConnectTimeoutException.tasty",
            $$"io/ktor/client/network/sockets/TimeoutExceptions$package.tasty",
        )
        // The two dotted units each have exactly one public top-level member (measured via javap): record
        // whether they derived a facade of their own, either way.
        val platformStaticConfigKey = $$"io/ktor/client/io/PlatformStaticConfig_jvm$package.tasty"
        val dispatcherSwitchingKey = $$"io/ktor/client/statement/DispatcherSwitching_jvm$package.tasty"
        println("KMP-06-KTOR-PLATFORMSTATICCONFIG-TASTY-PRESENT: ${platformStaticConfigKey in tastyKeys}")
        println("KMP-06-KTOR-DISPATCHERSWITCHING-TASTY-PRESENT: ${dispatcherSwitchingKey in tastyKeys}")

        val forbidden = [
            "ProxyBuilder",
            "ProxyConfig",
            "ProxyType",
            "resolveAddress",
            "getType",
            "SocketTimeoutException",
            "ConnectTimeoutException",
            $$"jvm$package",
        ]
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KMP-06-KTOR-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KMP-06-KTOR-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        // Scoped to each entry's own declaration name (see AtomicfuRealLibraryConsumerProofTest's
        // declarationNameOf for the identical rationale).
        forbidden.forAll { term ->
            d.skipped.filter { term in declarationNameOf(it).substringAfterLast('.') }.shouldBeEmpty()
            mapperUnsupportedText.filter { term in declarationNameOf(it).substringAfterLast('.') }.shouldBeEmpty()
        }
    }
}
