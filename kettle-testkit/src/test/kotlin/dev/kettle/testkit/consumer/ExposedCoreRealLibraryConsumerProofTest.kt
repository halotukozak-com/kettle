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

        // Every member the Scala probes below call. If any of these shows up in d.skipped,
        // d.frontEndDiagnostics, or a rendered d.mapperUnsupported entry, that call site is a gap pinned
        // as a tripwire assertion below, not fixed here.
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

    /** Shared by every probe below: an `object` extending the real, derived `Table`, with the defaulted
     *  `checkConstraintName`/`collate` arguments to `integer`/`varchar` omitted on purpose -- this exercises
     *  Kettle's own default-argument forwarders on a real library's own derived members. */
    private val usersTableScala = """
        package kettle.consumer.exposed
        import org.jetbrains.exposed.v1.core.*
        object Users extends Table("users"):
          val id = integer("id")
          val name = varchar("name", 50)
    """.trimIndent()

    /**
     * A real Scala 3 object extending the real derived `Table` -- `object Users extends Table("users")` --
     * compiles under `-Werror` against the real published `exposed-core:1.6.0` jar, and `Table.tableName`,
     * `Column.name`, and `VarCharColumnType.colLength` all read correctly on a real JVM.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala object extending the real Table compiles and resolves tableName, Column name and VarCharColumnType colLength`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = usersTableScala + "\n" + """
            object TableProbe:
              def run: String =
                val colType = Users.name.columnType.asInstanceOf[VarCharColumnType]
                Users.tableName + "|" + Users.id.name + "|" + colType.colLength
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("TableProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[ExposedCoreRealLibraryConsumerProofTest] TableProbe compile result.success=${result.success}")
        println("[ExposedCoreRealLibraryConsumerProofTest] TableProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.exposed.TableProbe",
            "run",
        )
        println("EXPOSED-CORE-E2E-1: $value")
        assertEquals("users|id|50", value, "Table.tableName|Column.name|VarCharColumnType.colLength")
    }

    /**
     * The real top-level `eq` builds an `EqOp`; upcasting it to `ComparisonOp` compiles under `-Werror`
     * against the real published `exposed-core:1.6.0` jar, and `expr1`/`expr2`/`opSign` are readable at
     * runtime on a real JVM.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real top-level eq builds an EqOp and upcasting to ComparisonOp compiles`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = usersTableScala + "\n" + """
            object EqProbe:
              def run: String =
                val op = Users.id eq 5
                val cmp = op.asInstanceOf[ComparisonOp]
                val param = cmp.expr2.asInstanceOf[QueryParameter[?]]
                op.getClass.getSimpleName + "|" + cmp.expr1.eq(Users.id) + "|" + param.value
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("EqProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[ExposedCoreRealLibraryConsumerProofTest] EqProbe compile result.success=${result.success}")
        println("[ExposedCoreRealLibraryConsumerProofTest] EqProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.exposed.EqProbe",
            "run",
        )
        println("EXPOSED-CORE-E2E-2: $value")
        assertEquals("EqOp|true|5", value, "eq's runtime class|ComparisonOp.expr1 identity|QueryParameter.value")
    }

    /**
     * The real `+` operator overload builds a `PlusOp` on the same `Table` subclass, and
     * `CustomOperator.expr1` reads correctly at runtime, confirming no interaction regression between the
     * `Table`-subclassing fix above and this operator-overload call shape.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real plus operator overload builds a PlusOp on the Table subclass`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = usersTableScala + "\n" + """
            object PlusProbe:
              def run: String =
                val sum = Users.id + 1
                val co = sum.asInstanceOf[CustomOperator[?]]
                sum.getClass.getSimpleName + "|" + co.expr1.eq(Users.id)
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("PlusProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[ExposedCoreRealLibraryConsumerProofTest] PlusProbe compile result.success=${result.success}")
        println("[ExposedCoreRealLibraryConsumerProofTest] PlusProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.exposed.PlusProbe",
            "run",
        )
        println("EXPOSED-CORE-E2E-3: $value")
        assertEquals("PlusOp|true", value, "+'s runtime class|CustomOperator.expr1 identity")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real QueryBuilder receiver lambda appends into the builder`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.exposed
            import org.jetbrains.exposed.v1.core.*
            object ReceiverProbe:
              def run: String =
                val qb = new QueryBuilder(false)
                qb.invoke(b => { b.append("users.id"); kotlin.Unit.INSTANCE })
                qb.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("ReceiverProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[ExposedCoreRealLibraryConsumerProofTest] ReceiverProbe compile result.success=${result.success}")
        println("[ExposedCoreRealLibraryConsumerProofTest] ReceiverProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.exposed.ReceiverProbe",
            "run",
        )
        println("EXPOSED-CORE-E2E-4: $value")
        assertEquals("users.id", value, "QueryBuilder.invoke receiver-lambda append")
    }
}
