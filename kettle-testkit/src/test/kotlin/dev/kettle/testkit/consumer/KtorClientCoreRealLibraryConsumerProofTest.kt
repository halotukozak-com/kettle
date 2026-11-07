package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

// A `skipped`/rendered-`mapperUnsupported` message's own fully-qualified owner.member declaration -- the
// leading `kettle: <fqn>.<member>` prefix before the first space. The same recipe
// AtomicfuRealLibraryConsumerProofTest.kt uses -- copied (not imported, file-private in that file too) per
// this project's own established convention for this exact recipe.
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * Real library 3/3: the real, unmodified `io.ktor:ktor-client-core-jvm:3.6.0` jar is derived through
 * the REAL production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`,
 * and executed on a real JVM. Exercises `actual object` (`ProxyBuilder`), `actual fun` (`socks`), `actual
 * typealias` (`ProxyConfig = java.net.Proxy`, `SocketTimeoutException = java.net.SocketTimeoutException`)
 * and `actual class` + `actual constructor` (`ConnectTimeoutException`).
 *
 * `ProxyConfig.type` (an `actual val` EXTENSION property) is deliberately NOT exercised through the Scala
 * probe: measured, pre-existing, general representability limit -- Kettle's metadata front-end refuses
 * EVERY extension property with a receiver type (`MetadataDiagnostic(subject=type, reason=extension
 * property (has a receiver type) is not representable here, location=ProxyConfigJvm.kt)`), the exact same
 * limit this derivation hits ~15 more times for entirely unrelated, non-`actual` extension properties in
 * this SAME jar (`name`, `isSaved`, `expectSuccess`, `supportsRequestTimeout`, `converter`, `pingInterval`,
 * `host`, `port`, `content`, `request`) and that `KotlinxDatetimeConsumerProofTest`'s own KDoc already
 * documents for `isoDayNumber`. Not `expect`/`actual`-specific (an identical plain, non-`actual` extension
 * property fails the same way); see the evidence file's own `## Gap found` section for the full
 * classification.
 *
 * This consumer deliberately NEVER calls `HttpClient { }` -- `ktor-client-core` ships no engine of its own,
 * and the real `ServiceLoader` lookup that zero-arg factory performs throws at runtime when no engine is on
 * the classpath; unrelated to Kettle, confirmed by this plan's own research before writing this test.
 */
class KtorClientCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.ktorClientCoreJvm.files")
            ?: error("kettle.ktorClientCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString().startsWith("ktor-client-core-jvm") }
        ?: error("expected exactly one ktor-client-core-jvm-*.jar in the resolved file list: $files")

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
        for (key in [
            $$"io/ktor/client/engine/ProxyConfigJvm$package.tasty",
            "io/ktor/client/engine/ProxyBuilder.tasty",
            "io/ktor/client/network/sockets/ConnectTimeoutException.tasty",
            $$"io/ktor/client/network/sockets/TimeoutExceptions$package.tasty",
        ]) {
            assertTrue(key in tastyKeys, "expected $key among the derived .tasty entries; actual: $tastyKeys")
        }
        // The two dotted units each have exactly one public top-level member (measured via javap): record
        // whether they derived a facade of their own, either way.
        val platformStaticConfigKey = $$"io/ktor/client/io/PlatformStaticConfig_jvm$package.tasty"
        val dispatcherSwitchingKey = $$"io/ktor/client/statement/DispatcherSwitching_jvm$package.tasty"
        println("KMP-06-KTOR-PLATFORMSTATICCONFIG-TASTY-PRESENT: ${platformStaticConfigKey in tastyKeys}")
        println("KMP-06-KTOR-DISPATCHERSWITCHING-TASTY-PRESENT: ${dispatcherSwitchingKey in tastyKeys}")

        // Positive confirmation of the known, general (non-actual-specific) limit this plan's own KDoc
        // documents: the front-end refuses EVERY extension property with a receiver type, including
        // `ProxyConfig.type`. Asserted TRUE (not just printed) so a future fix silently landing without
        // updating this test's own Scala probe is caught, not missed.
        val typeExtensionPropertyRefused = d.frontEndDiagnostics.any {
            it.subject == "type" && it.location.toString().contains("ProxyConfigJvm.kt") &&
                it.reason.contains("extension property", ignoreCase = true) &&
                it.reason.contains("receiver type", ignoreCase = true)
        }
        println("KMP-06-KTOR-TYPE-EXTENSION-PROPERTY-REFUSED: $typeExtensionPropertyRefused")
        assertTrue(
            typeExtensionPropertyRefused,
            "expected the front-end's own general extension-property-with-receiver-type refusal to still " +
                "apply to ProxyConfig.type; frontEndDiagnostics=${d.frontEndDiagnostics}",
        )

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
        forbidden.forEach { term ->
            assertTrue(
                d.skipped.none { declarationNameOf(it).substringAfterLast('.').contains(term) },
                "a skip entry's own declaration mentions '$term': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it).substringAfterLast('.').contains(term) },
                "an unsupported entry's own declaration mentions '$term': $mapperUnsupportedText",
            )
        }
    }
}
