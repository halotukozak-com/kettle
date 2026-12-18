package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.pickle.namesWithLeadingTypeClause
import halotukozak.kettle.emitter.support.EmittedDependency
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.model.scala3.Scala3CapturedSuperclassInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.SuspendClause
import halotukozak.kettle.runtime.reflect.Boxed
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import halotukozak.kettle.util.NES
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.Paths

/**
 * The `inline` face of a function that captures its type in an object expression is pickled as scalac pickles
 * `inline Boxed.of[T] match case _: Boxed[x] => flat(...)(new Super[x] {}.asInstanceOf[Super[T]])`: tasty-query reads
 * the declarations back, and a real Scala 3 consumer expands it with the type it chose.
 */
class CapturedSuperclassInlineAcceptanceTest {
    @Test
    fun `tasty-query reads the flat method and its inline twin back`(
        @TempDir tmp: Path,
    ) {
        val dep = dependency(tmp)
        val inspector = TastyInspector.open(listOf(dep, library(tmp), reflectJar) + ScalaOracle.classpathEntries)
        val names = inspector.declaredNames(inspector.moduleClass($$"kettle.sample.Probe$package"))

        names shouldContainAll ["bind", FLAT_NAME, "load", SUSPEND_FLAT_NAME, "pair", PAIR_FLAT_NAME]
        inspector.signedNamesOf(inspector.moduleClass($$"kettle.sample.Probe$package"), "bind").size shouldEqual 1
    }

    @Test
    fun `a consumer expands the twin with each concrete type, primitive arguments included`(
        @TempDir tmp: Path,
    ) {
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kettle.sample.*

            object Use {
              def run(): String = {
                val a = bind[List[Int]]("a")
                val b = bind[Map[String, Array[Int]]]("b")
                val c = bind[Long]("c")
                a + b + c
              }
            }
        """.trimIndent()

        ScalaOracle
            .compile(
                mapOf("Use.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = [dependency(tmp), library(tmp), reflectJar],
            ).shouldCompile()
    }

    @Test
    fun `a consumer expands the suspend twin and passes its continuation on`(
        @TempDir tmp: Path,
    ) {
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kettle.sample.*
            import kotlin.coroutines.Continuation

            object Use {
              def list(using Continuation[String]): Any = load[List[Int]]("a")
              def long(using Continuation[String]): Any = load[Long]("b")
              def map(using Continuation[String]): Any = load[Map[String, Array[Int]]]("c")
            }
        """.trimIndent()

        ScalaOracle
            .compile(
                mapOf("Use.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = [dependency(tmp), library(tmp), reflectJar, kotlinStdlibJar, runtimeJar],
            ).shouldCompile()
    }

    @Test
    fun `a consumer expands a twin of two reified parameters with the type of each`(
        @TempDir tmp: Path,
    ) {
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kettle.sample.*

            object Use {
              def run(): String = pair[List[Int], Map[String, Long]]("p")
            }
        """.trimIndent()

        ScalaOracle
            .compile(
                mapOf("Use.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = [dependency(tmp), library(tmp), reflectJar],
            ).shouldCompile()
    }

    @Test
    fun `a plain generic caller is a compile error, because its type argument is abstract`(
        @TempDir tmp: Path,
    ) {
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kettle.sample.*

            object Use {
              def generic[T](value: String): String = bind[T](value)
            }
        """.trimIndent()

        val result = ScalaOracle.compile(
            mapOf("Use.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dependency(tmp), library(tmp), reflectJar],
        )

        result.success.shouldBeFalse()
        result.output shouldContain "cannot capture the abstract type T"
    }

    @Test
    fun `the flat method keeps the type clause layout of its twin when the name is overloaded`() {
        val receiver = Scala3Param(NES("self"), Scala3TypeRef.STRING)
        val overload = Scala3DefDef(name = NES("bind"), returnType = Scala3TypeRef.STRING, receiverParam = receiver)
        val flat = FLAT.copy(receiverParam = receiver)
        val twin = TWIN.copy(receiverParam = receiver)

        val names = namesWithLeadingTypeClause([flat, twin, overload])

        names shouldContain NES(FLAT_NAME)
        namesWithLeadingTypeClause([flat, twin]) shouldNotContain NES(FLAT_NAME)
    }

    private fun dependency(tmp: Path): Path = EmittedDependency.write([UNIT], tmp.resolve("dep"))

    /** The library's `Reference[T]`, which a real library reads its type back from. */
    private fun library(tmp: Path): Path {
        //language=Scala
        val source = """
            package kettle.sample

            abstract class Reference[T]

            abstract class OtherReference[T]
        """.trimIndent()
        val out = tmp.resolve("lib")
        ScalaOracle.compile(mapOf("Reference.scala" to source), out).shouldCompile()
        return out
    }

    companion {
        private val reflectJar: Path = Paths.get(
            Boxed::class.java.protectionDomain.codeSource.location
                .toURI(),
        )
        private val kotlinStdlibJar: Path = Paths.get(
            Class
                .forName("kotlin.jvm.internal.Intrinsics")
                .protectionDomain.codeSource.location
                .toURI(),
        )
        private val runtimeJar: Path = Paths.get(System.getProperty("kettle.kettleRuntime.jar").shouldNotBeNull())
        private val PKG = NES("kettle.sample")
        private val T = Scala3TypeRef.typeParam(NES("T"))
        private val REFERENCE = Scala3TypeRef(PKG, NES("Reference"))
        private val FLAT_NAME = "bind\$captured\$1"

        private val FLAT = Scala3DefDef(
            name = NES(FLAT_NAME),
            returnType = Scala3TypeRef.STRING,
            typeParams = [Scala3TypeParam(NES("T"))],
            params = [Scala3Param(NES("value"), Scala3TypeRef.STRING)],
            reifiedClassParams = [NES("T")],
            reifiedCapturedSuperclasses = mapOf(NES("T") to REFERENCE),
            jvmMethodName = NES("bind"),
        )

        private val TWIN = FLAT.copy(
            name = NES("bind"),
            jvmMethodName = null,
            synthesis = Scala3CapturedSuperclassInline(NES(FLAT_NAME), [REFERENCE.withTypeArguments([T])]),
            reifiedClassParams = [],
            reifiedCapturedSuperclasses = emptyMap(),
        )

        private val U = Scala3TypeRef.typeParam(NES("U"))
        private val OTHER_REFERENCE = Scala3TypeRef(PKG, NES("OtherReference"))
        private const val PAIR_FLAT_NAME = "pair\$captured\$1"

        private val PAIR_FLAT = Scala3DefDef(
            name = NES(PAIR_FLAT_NAME),
            returnType = Scala3TypeRef.STRING,
            typeParams = [Scala3TypeParam(NES("T")), Scala3TypeParam(NES("U"))],
            params = [Scala3Param(NES("value"), Scala3TypeRef.STRING)],
            reifiedClassParams = [NES("T"), NES("U")],
            reifiedCapturedSuperclasses = mapOf(NES("T") to REFERENCE, NES("U") to OTHER_REFERENCE),
            jvmMethodName = NES("pair"),
        )

        private val PAIR_TWIN = PAIR_FLAT.copy(
            name = NES("pair"),
            jvmMethodName = null,
            synthesis = Scala3CapturedSuperclassInline(
                NES(PAIR_FLAT_NAME),
                [REFERENCE.withTypeArguments([T]), OTHER_REFERENCE.withTypeArguments([U])],
            ),
            reifiedClassParams = [],
            reifiedCapturedSuperclasses = emptyMap(),
        )

        private val SUSPEND_FLAT_NAME = "load\$captured\$2"
        private val COMPLETION = Scala3Param(NES("\$completion"), Scala3TypeRef.continuation(Scala3TypeRef.STRING))

        private val SUSPEND_FLAT = FLAT.copy(
            name = NES(SUSPEND_FLAT_NAME),
            jvmMethodName = NES("load"),
            suspendClause = SuspendClause(COMPLETION, null),
        )

        private val SUSPEND_TWIN = TWIN.copy(
            name = NES("load"),
            synthesis = Scala3CapturedSuperclassInline(NES(SUSPEND_FLAT_NAME), [REFERENCE.withTypeArguments([T])]),
            suspendClause = SuspendClause(COMPLETION, null),
        )

        private val UNIT = Scala3ObjectUnit(
            packageName = PKG,
            rootName = NES("Probe\$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("Probe\$package"),
                isSynthetic = true,
                methods = [FLAT, TWIN, SUSPEND_FLAT, SUSPEND_TWIN, PAIR_FLAT, PAIR_TWIN],
            ),
        )
    }
}
