package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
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
 * KMP-06, real library 3/3: the real, unmodified `io.ktor:ktor-client-core-jvm:3.6.0` jar is derived through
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
                appendLine("[KtorClientCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):")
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
        listOf(
            "io/ktor/client/engine/ProxyConfigJvm\$package.tasty",
            "io/ktor/client/engine/ProxyBuilder.tasty",
            "io/ktor/client/network/sockets/ConnectTimeoutException.tasty",
            "io/ktor/client/network/sockets/TimeoutExceptions\$package.tasty",
        ).forEach { key ->
            assertTrue(key in tastyKeys, "expected $key among the derived .tasty entries; actual: $tastyKeys")
        }
        // The two dotted units each have exactly one public top-level member (measured via javap): record
        // whether they derived a facade of their own, either way.
        val platformStaticConfigKey = "io/ktor/client/io/PlatformStaticConfig_jvm\$package.tasty"
        val dispatcherSwitchingKey = "io/ktor/client/statement/DispatcherSwitching_jvm\$package.tasty"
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

        val forbidden = listOf(
            "ProxyBuilder",
            "ProxyConfig",
            "ProxyType",
            "resolveAddress",
            "getType",
            "SocketTimeoutException",
            "ConnectTimeoutException",
            $$"jvm$package",
        )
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

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer exercises actual object, fun, typealias and class on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // `kotlinx.atomicfu.atomic(...)`-style extension-property call (ktor's own `actual val
        // ProxyConfig.type`) is deliberately NOT called here -- the front-end refuses every extension
        // property with a receiver type (confirmed by the previous test's own assertion), so Kettle never
        // derives ANY callable form of it; there is no "closest equivalent call" because nothing was ever
        // emitted. `p.type()` below is instead java.net.Proxy's OWN native method (a real JDK API, not
        // ktor's extension) -- it independently also returns "SOCKS" for a SOCKS proxy, which is why it
        // alone carries this probe's "SOCKS" value.
        //language=Scala
        val src = """
            package kettle.consumer.ktor
            object KtorProbe:
              def run: String =
                val p: io.ktor.client.engine.ProxyConfig = io.ktor.client.engine.ProxyBuilder.socks("localhost", 1080)
                val addr = io.ktor.client.engine.resolveAddress(p)()
                val ste: io.ktor.client.network.sockets.SocketTimeoutException =
                  io.ktor.client.network.sockets.SocketTimeoutException("t", null)
                val cte = new io.ktor.client.network.sockets.ConnectTimeoutException("c", null)
                s"${'$'}{p.`type`()}|${'$'}{addr.toString.contains("1080")}|${'$'}{ste.getMessage}|${'$'}{cte.getMessage}|${'$'}{cte.isInstanceOf[java.net.ConnectException]}"
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("KtorProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KtorClientCoreRealLibraryConsumerProofTest] compile result.success=${result.success}")
        println("[KtorClientCoreRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.ktor.KtorProbe",
            "run",
        )
        println("KMP-06-KTOR-E2E: $value")
        assertEquals("SOCKS|true|t|c|true", value)

        // Anti-vacuity: this consumer never calls the zero-arg HttpClient { } factory (no engine shipped by
        // this jar -- the ServiceLoader lookup would throw at runtime, unrelated to Kettle).
        assertTrue(
            !src.contains("HttpClient {") && !src.contains("HttpClient()"),
            "expected the compiled source to never call the zero-arg HttpClient factory",
        )
    }
}
