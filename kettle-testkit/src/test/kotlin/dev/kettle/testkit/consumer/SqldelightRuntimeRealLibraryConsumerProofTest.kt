package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * A `skipped`/rendered-`mapperUnsupported` message's own fully-qualified owner.member declaration -- the
 * leading `kettle: <fqn>.<member>` prefix before the first space. Falls back to the whole message if it
 * does not match that shape, so an unexpected message shape never silently passes a forbidden-term check
 * for the wrong reason. Copied (not imported) per this project's own established per-file convention.
 */
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * The real, unmodified `app.cash.sqldelight:runtime-jvm:2.4.1` jar is derived through the REAL production
 * [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and executed on a
 * real JVM. DSL construction only: the lower-risk, directly-constructible `EnumColumnAdapter`/
 * `QueryResult.Value` constructs, plus a hand-written `SqlDriver`/`SqlCursor`/`Query` stub implementing a
 * derived Kotlin interface from Scala for the first time in this harness. Never a live DB, JDBC driver, or
 * the SQLDelight Gradle code-generation plugin.
 */
class SqldelightRuntimeRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.sqldelightRuntimeJvm.files")
            ?: error("kettle.sqldelightRuntimeJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "runtime-jvm-2.4.1.jar" }
        ?: error("expected exactly one runtime-jvm-2.4.1.jar in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("sqldelight-runtime-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[SqldelightRuntimeRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[SqldelightRuntimeRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Every member the Scala probes in this file call, across both the lower-risk and interface-stub
        // directions, in the dotted owner.member shape the mapper's own declarationName uses. A rendered
        // entry leads with its declaration KIND, so it is matched on the structured field, not the text.
        val forbiddenDeclarations = [
            "app.cash.sqldelight.EnumColumnAdapter",
            "app.cash.sqldelight.EnumColumnAdapter.decode",
            "app.cash.sqldelight.EnumColumnAdapter.encode",
            "app.cash.sqldelight.db.QueryResult.getValue",
            "app.cash.sqldelight.db.SqlDriver",
            "app.cash.sqldelight.db.SqlDriver.executeQuery",
            "app.cash.sqldelight.db.SqlDriver.notifyListeners",
            "app.cash.sqldelight.db.SqlDriver.currentTransaction",
            "app.cash.sqldelight.db.SqlCursor",
            "app.cash.sqldelight.db.SqlCursor.getString",
            "app.cash.sqldelight.ExecutableQuery",
            "app.cash.sqldelight.ExecutableQuery.executeAsOne",
            "app.cash.sqldelight.Query",
            "app.cash.sqldelight.Query.execute",
            "app.cash.sqldelight.Query.addListener",
            "app.cash.sqldelight.Query.removeListener",
        ]
        val mapperUnsupportedNames = d.mapperUnsupported.map { it.declarationName.toString() }
        val frontEndSubjects = d.frontEndDiagnostics.map { it.subject }
        println("SQLDELIGHT-RUNTIME-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("SQLDELIGHT-RUNTIME-UNSUPPORTED: ${d.mapperUnsupported.size}")
        d.mapperUnsupported.forEach { println("  ${it.render()}") }
        forbiddenDeclarations.forEach { fqn ->
            assertTrue(
                d.skipped.none { declarationNameOf(it) == fqn },
                "a skip entry's own declaration is '$fqn': ${d.skipped}",
            )
            assertTrue(fqn !in mapperUnsupportedNames, "an unsupported entry's own declaration is '$fqn'")
            assertTrue(fqn !in frontEndSubjects, "a front-end diagnostic's own subject is '$fqn'")
        }

        // Measured refusals on members a smoke probe touches, pinned rather than fixed: the generic
        // @JvmInline value class QueryResult.Value (reported under its simple nested name) has no
        // representable box/unbox ABI, and SqlDriver's two listener methods carry a non-last vararg.
        val pinnedRefusals = [
            "app.cash.sqldelight.db.Value",
            "app.cash.sqldelight.db.SqlDriver.addListener",
            "app.cash.sqldelight.db.SqlDriver.removeListener",
        ]
        pinnedRefusals.forEach { fqn ->
            assertTrue(fqn in mapperUnsupportedNames, "expected the measured refusal of '$fqn' to still fire")
        }

        // QueryResult itself still derives: its only entry is the sealed-to-open downgrade, never a refusal.
        val queryResultEntries = d.mapperUnsupported.filter {
            it.declarationName.toString() == "app.cash.sqldelight.db.QueryResult"
        }
        assertEquals(
            [UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE],
            queryResultEntries.map { it.construct },
        )
    }
}
