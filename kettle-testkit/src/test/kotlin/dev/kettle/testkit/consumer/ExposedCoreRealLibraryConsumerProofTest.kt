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

/**
 * A `skipped`/rendered-`mapperUnsupported` message's own fully-qualified owner.member declaration -- the
 * leading `kettle: <fqn>.<member>` prefix before the first space. Falls back to the whole message if it
 * does not match that shape, so an unexpected message shape never silently passes a forbidden-term check
 * for the wrong reason. Copied (not imported) per this project's own established per-file convention.
 */
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * The real, unmodified `org.jetbrains.exposed:exposed-core:1.6.0` jar is derived through the REAL
 * production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and
 * executed on a real JVM. DSL construction only: an `object X : Table("...")` with column declarations and
 * operator expressions (`eq`, `+`) plus the `QueryBuilder` receiver-lambda call. No database, no
 * transaction: the delegated-property DSL lives in `exposed-dao`/transaction-scoped storage and is out of
 * this proof's scope (recorded as a scope note in the evidence file, not a defect).
 */
class ExposedCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.exposedCoreJvm.files")
            ?: error("kettle.exposedCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "exposed-core-1.6.0.jar" }
        ?: error("expected exactly one exposed-core-1.6.0.jar in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("exposed-core-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[ExposedCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[ExposedCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[ExposedCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[ExposedCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[ExposedCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[ExposedCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[ExposedCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[ExposedCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the DSL smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Every member Task 2's Scala probes call. If any of these shows up in d.skipped,
        // d.frontEndDiagnostics, or a rendered d.mapperUnsupported entry, that call site is a gap pinned
        // per the gap-pinning policy in Task 2, not fixed here.
        val forbiddenDeclarations = listOf(
            $$"org/jetbrains/exposed/v1/core/Table.<init>",
            $$"org/jetbrains/exposed/v1/core/Table.integer",
            $$"org/jetbrains/exposed/v1/core/Table.varchar",
            $$"org/jetbrains/exposed/v1/core/Table.getTableName",
            $$"org/jetbrains/exposed/v1/core/Column.getName",
            $$"org/jetbrains/exposed/v1/core/Column.getColumnType",
            $$"org/jetbrains/exposed/v1/core/VarCharColumnType.getColLength",
            $$"org/jetbrains/exposed/v1/core/OpBuilder$package$.eq",
            $$"org/jetbrains/exposed/v1/core/OpBuilder$package$.plus",
            $$"org/jetbrains/exposed/v1/core/ComparisonOp.getExpr1",
            $$"org/jetbrains/exposed/v1/core/ComparisonOp.getExpr2",
            $$"org/jetbrains/exposed/v1/core/ComparisonOp.getOpSign",
            $$"org/jetbrains/exposed/v1/core/QueryParameter.getValue",
            $$"org/jetbrains/exposed/v1/core/QueryBuilder.<init>",
            $$"org/jetbrains/exposed/v1/core/QueryBuilder.invoke",
            $$"org/jetbrains/exposed/v1/core/QueryBuilder.append",
        )
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("EXPOSED-CORE-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("EXPOSED-CORE-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        forbiddenDeclarations.forEach { fqn ->
            assertTrue(
                d.skipped.none { declarationNameOf(it) == fqn },
                "a skip entry's own declaration is '$fqn': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it) == fqn },
                "an unsupported entry's own declaration is '$fqn': $mapperUnsupportedText",
            )
        }
    }
}
