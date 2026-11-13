package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaCompileResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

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
        withClue("kettle.sqldelightRuntimeJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test") {
            System.getProperty("kettle.sqldelightRuntimeJvm.files").shouldNotBeNull()
        }
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = withClue({
        "expected exactly one runtime-jvm-2.4.1.jar in the resolved file list: $files"
    }) {
        files.singleOrNull { it.fileName.toString() == "runtime-jvm-2.4.1.jar" }.shouldNotBeNull()
    }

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
                appendLine(
                    "[SqldelightRuntimeRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}",
                )
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[SqldelightRuntimeRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[SqldelightRuntimeRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  ${it.subject}: ${it.reason}") }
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
            "app.cash.sqldelight.db.SqlDriver.addListener",
            "app.cash.sqldelight.db.SqlDriver.removeListener",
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
        forbiddenDeclarations.forAll { fqn ->
            d.skipped.filter { declarationNameOf(it) == fqn }.shouldBeEmpty()
            mapperUnsupportedNames shouldNotContain fqn
            frontEndSubjects shouldNotContain fqn
        }

        // Measured refusal, pinned rather than fixed: the companion property `QueryResult.Unit` is typed with
        // the generic @JvmInline value class `QueryResult.Value<Unit>` in a direct position, which has no
        // representable box/unbox bridge.
        val pinnedRefusals = ["app.cash.sqldelight.db.Companion.Unit"]
        mapperUnsupportedNames shouldContainAll pinnedRefusals
        d.mapperUnsupported
            .single { it.declarationName.toString() == "app.cash.sqldelight.db.Companion.Unit" }
            .construct shouldBe UnsupportedConstruct.VALUE_CLASS

        // QueryResult derives as a sealed type, with no sealed-to-open downgrade and no refusal of its own.
        mapperUnsupportedNames shouldNotContain "app.cash.sqldelight.db.QueryResult"
    }

    /**
     * kettle-runtime's own jar. `QueryResult.await` is a suspend member whose derived signature returns
     * `T | halotukozak.kettle.runtime.CoroutineSuspended`, so a Scala class implementing `QueryResult` needs this
     * marker type on its compile and runtime classpath.
     */
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    /** Compiles Scala sources `-Werror` against the derived jar plus the underived siblings, printing the
     *  full compiler output before the caller asserts anything. */
    private fun compile(
        d: DerivedJarAssembler.DerivedJar,
        tmp: Path,
        sources: Map<String, String>,
        extraJars: List<Path> = [],
    ): ScalaCompileResult {
        val result = ConsumerJarOracle.compileAgainst(sources, tmp.resolve("out"), [d.jar] + siblings + extraJars)
        println(
            "[SqldelightRuntimeRealLibraryConsumerProofTest] ${sources.keys} compile success=${result.success}:\n${result.output}",
        )
        return result
    }

    private fun compile(
        d: DerivedJarAssembler.DerivedJar,
        tmp: Path,
        fileName: String,
        src: String
    ): ScalaCompileResult = compile(d, tmp, mapOf(fileName to src))

    private fun run(
        d: DerivedJarAssembler.DerivedJar,
        tmp: Path,
        objectFqn: String,
        extraJars: List<Path> = []
    ): Any? = ConsumerJarOracle.run(
        DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + extraJars),
        tmp.resolve("out"),
        objectFqn,
        "run",
    )

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `EnumColumnAdapter of T round-trips encode and decode against a real enum constant array`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src = """
            package kettle.consumer.sqldelight
            import app.cash.sqldelight.EnumColumnAdapter

            enum Suit extends java.lang.Enum[Suit] {
              case Hearts, Spades
            }

            object EnumColumnAdapterConsumer {
              def run(): String = {
                val adapter = new EnumColumnAdapter[Suit](Array(Suit.Hearts, Suit.Spades))
                val encoded = adapter.encode(Suit.Hearts)
                val decoded = adapter.decode("Spades")
                encoded + "|" + decoded.name()
              }
            }
        """.trimIndent()
        val result = compile(d, tmp, "EnumColumnAdapterConsumer.scala", src)
        result.shouldCompile()
        val value = run(d, tmp, "kettle.consumer.sqldelight.EnumColumnAdapterConsumer") as String
        println("SQLDELIGHT-RUNTIME-E2E-1: $value")
        val (encoded, decoded) = value.split("|")
        encoded shouldBe "Hearts"
        decoded shouldBe "Spades"
    }

    // KNOWN-GAP: QueryResult.Value[T] cannot be constructed from Scala (no companion apply for class nested in companion); flips when companion apply exists for nested value classes
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `QueryResult Value of T is a nameable type but has no companion apply to construct it from Scala`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val src = """
            package kettle.consumer.sqldelight
            import app.cash.sqldelight.db.QueryResult

            object QueryResultValueConsumer {
              def run(): String = {
                val v1 = QueryResult.Value[Int](42)
                val v2 = QueryResult.Value[String]("ok")
                v1.getValue().toString + "|" + v2.getValue()
              }
            }
        """.trimIndent()
        val result = compile(d, tmp, "QueryResultValueConsumer.scala", src)
        // The nested generic @JvmInline value class derives, so it is no longer refused, but a class nested in
        // an owner's companion gets no value-class companion carrying `apply`: the term `QueryResult.Value`
        // does not exist and no Scala-visible construction path remains.
        d.mapperUnsupported.map { it.declarationName.toString() } shouldNotContain "app.cash.sqldelight.db.Value"
        result.success.shouldBeFalse()
        result.output shouldContain "value Value is not a member of object app.cash.sqldelight.db.QueryResult"
        val typeProbe = """
            package kettle.consumer.sqldelight
            import app.cash.sqldelight.db.QueryResult

            object QueryResultValueTypeConsumer {
              def isValue(q: QueryResult[Int]): Boolean = q match {
                case _: QueryResult.Value[?] => true
                case _ => false
              }
            }
        """.trimIndent()
        compile(d, tmp, mapOf("QueryResultValueTypeConsumer.scala" to typeProbe), [kettleRuntimeJar]).shouldCompile()
        println("SQLDELIGHT-RUNTIME-E2E-2: PINNED-GAP QueryResult.Value is a type but not constructible from Scala")
    }

    /**
     * Hand-written Scala implementations of the derived Kotlin interfaces: a canned `SqlCursor`, a
     * `SqlDriver` with every member its derived trait declares, a `Query[String]` with its 3 overrides, and
     * a `QueryResult` factory. `QueryResult` derives sealed and `QueryResult.Value` has no constructor, so
     * Scala source cannot extend it: a `java.lang.reflect.Proxy` over the derived interface is the only way
     * to hand a real instance back to the library. The `SqlDriver` listener methods carry a Kotlin vararg that the derived trait encodes as an
     * `Array[String]` parameter, so the stub overrides them with that shape.
     */
    private val interfaceStubs = """
        package kettle.consumer.sqldelight
        import app.cash.sqldelight.{Query, Transacter}
        import app.cash.sqldelight.db.{QueryResult, SqlCursor, SqlDriver, SqlPreparedStatement}
        import kotlin.jvm.functions.Function1

        object Canned {
          def apply[T](v: T): QueryResult[T] =
            java.lang.reflect.Proxy
              .newProxyInstance(
                classOf[QueryResult[?]].getClassLoader,
                Array[Class[?]](classOf[QueryResult[?]]),
                (_: Object, method: java.lang.reflect.Method, _: Array[Object]) =>
                  method.getName match {
                    case "getValue" | "value" | "await" => v.asInstanceOf[Object]
                    case other => throw new UnsupportedOperationException(other)
                  },
              )
              .asInstanceOf[QueryResult[T]]
        }

        final class CannedCursor extends SqlCursor {
          private var rows = 1
          override def next(): QueryResult[Boolean] = {
            val hasRow = rows > 0
            rows -= 1
            Canned[Boolean](hasRow)
          }
          override def getString(index: Int): String = "hello"
          override def getLong(index: Int): java.lang.Long = java.lang.Long.valueOf(7L)
          override def getBytes(index: Int): Array[Byte] = Array.emptyByteArray
          override def getDouble(index: Int): java.lang.Double = java.lang.Double.valueOf(1.5)
          override def getBoolean(index: Int): java.lang.Boolean = java.lang.Boolean.TRUE
        }

        final class StubDriver(cursor: SqlCursor) extends SqlDriver {
          val notified = scala.collection.mutable.ListBuffer.empty[String]
          val listened = scala.collection.mutable.ListBuffer.empty[String]
          var closed = false
          override def executeQuery[R](
            identifier: Integer,
            sql: String,
            mapper: Function1[SqlCursor, QueryResult[R]],
            parameters: Int,
            binders: Function1[SqlPreparedStatement, Unit],
          ): QueryResult[R] = mapper.invoke(cursor)
          override def execute(
            identifier: Integer,
            sql: String,
            parameters: Int,
            binders: Function1[SqlPreparedStatement, Unit],
          ): QueryResult[Long] = Canned[Long](0L)
          override def newTransaction(): QueryResult[Transacter.Transaction] = Canned[Transacter.Transaction](null)
          override def currentTransaction(): Transacter.Transaction = null
          override def notifyListeners(queryKeys: Array[String]): Unit = notified ++= queryKeys
          override def close(): Unit = closed = true
          override def addListener(queryKeys: Array[String], listener: Query.Listener): Unit = listened ++= queryKeys
          override def removeListener(queryKeys: Array[String], listener: Query.Listener): Unit = ()
        }

        final class HelloQuery(driver: SqlDriver) extends Query[String]((c: SqlCursor) => c.getString(0)) {
          override def execute[R](mapper: Function1[SqlCursor, QueryResult[R]]): QueryResult[R] =
            driver.executeQuery(null, "SELECT 1", mapper, 0, (_: SqlPreparedStatement) => ())
          override def addListener(listener: Query.Listener): Unit = ()
          override def removeListener(listener: Query.Listener): Unit = ()
        }
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala SqlDriver stub's currentTransaction and inherited close dispatch through the derived interface`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val probe = """
            package kettle.consumer.sqldelight
            import app.cash.sqldelight.db.SqlDriver

            object DriverStubProbe {
              def run(): String = {
                val stub = new StubDriver(new CannedCursor)
                val driver: SqlDriver = stub
                val transaction = String.valueOf(driver.currentTransaction())
                driver.close()
                transaction + "|" + stub.closed
              }
            }
        """.trimIndent()
        val result = compile(
            d,
            tmp,
            mapOf("InterfaceStubs.scala" to interfaceStubs, "DriverStubProbe.scala" to probe),
            [kettleRuntimeJar],
        )
        result.shouldCompile()
        val value = run(d, tmp, "kettle.consumer.sqldelight.DriverStubProbe", [kettleRuntimeJar]) as String
        println("SQLDELIGHT-RUNTIME-E2E-3: $value")
        val (transaction, closed) = value.split("|")
        transaction shouldBe "null"
        closed shouldBe "true"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real vararg notifyListeners is overridden and called with an Array of String that reaches the Java method`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val probe = """
            package kettle.consumer.sqldelight
            import app.cash.sqldelight.db.SqlDriver

            object NotifyOverrideShape {
              def run(): String = {
                classOf[StubDriver].getDeclaredMethods.toList
                  .filter(_.getName == "notifyListeners")
                  .map(_.getParameterTypes.map(_.getName).mkString(","))
                  .mkString(";")
              }
            }

            object NotifyCallProbe {
              def run(): String = {
                val stub = new StubDriver(new CannedCursor)
                val driver: SqlDriver = stub
                driver.notifyListeners(Array("a", "b"))
                stub.notified.mkString(",")
              }
            }
        """.trimIndent()
        val result = compile(
            d,
            tmp,
            mapOf("InterfaceStubs.scala" to interfaceStubs, "NotifyProbe.scala" to probe),
            [kettleRuntimeJar],
        )
        result.shouldCompile()
        // The derived trait encodes the Kotlin vararg as an Array[String] parameter, so the override implements
        // notifyListeners(String[]) and the call site targets the method the real interface declares.
        val overrideShape = run(d, tmp, "kettle.consumer.sqldelight.NotifyOverrideShape", [kettleRuntimeJar])
        println("SQLDELIGHT-RUNTIME-E2E-5: override parameter types = $overrideShape")
        overrideShape shouldBe "[Ljava.lang.String;"
        val notified = run(d, tmp, "kettle.consumer.sqldelight.NotifyCallProbe", [kettleRuntimeJar])
        println("SQLDELIGHT-RUNTIME-E2E-6: notified = $notified")
        notified shouldBe "a,b"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala Query of String subclass runs executeAsOne through the stubs with a proxy-backed QueryResult`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val probe = """
            package kettle.consumer.sqldelight

            object QueryStubProbe {
              def run(): String = new HelloQuery(new StubDriver(new CannedCursor)).executeAsOne()
            }
        """.trimIndent()
        val result = compile(
            d,
            tmp,
            mapOf("InterfaceStubs.scala" to interfaceStubs, "QueryStubProbe.scala" to probe),
            [kettleRuntimeJar],
        )
        result.shouldCompile()
        val value =
            run(d, tmp, "kettle.consumer.sqldelight.QueryStubProbe", [kettleRuntimeJar])
        println("SQLDELIGHT-RUNTIME-E2E-4: $value")
        value shouldBe "hello"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    @Suppress("ktlint:standard:max-line-length")
    fun `SqlDriver addListener is callable through the derived interface with an Array of String -- non-last vararg lifted`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val probe = """
            package kettle.consumer.sqldelight
            import app.cash.sqldelight.db.SqlDriver

            object ListenerProbe {
              def run(): String = {
                val stub = new StubDriver(new CannedCursor)
                val driver: SqlDriver = stub
                driver.addListener(Array("k1", "k2"), null)
                stub.listened.mkString(",")
              }
            }
        """.trimIndent()
        val result = compile(
            d,
            tmp,
            mapOf("InterfaceStubs.scala" to interfaceStubs, "ListenerProbe.scala" to probe),
            [kettleRuntimeJar],
        )
        // The mapper encodes a Kotlin vararg that is not the last parameter as a plain Array at its position.
        d.mapperUnsupported.map { it.declarationName.toString() } shouldNotContain
            "app.cash.sqldelight.db.SqlDriver.addListener"
        result.shouldCompile()
        val listened = run(d, tmp, "kettle.consumer.sqldelight.ListenerProbe", [kettleRuntimeJar])
        println("SQLDELIGHT-RUNTIME-E2E-7: listened = $listened")
        listened shouldBe "k1,k2"
    }
}
