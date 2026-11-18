package halotukozak.kettle.emitter

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.support.AstDecoder
import halotukozak.kettle.emitter.support.AstNode
import halotukozak.kettle.emitter.support.TastyDump
import halotukozak.kettle.emitter.support.clauseTags
import halotukozak.kettle.emitter.support.paramFlagTags
import halotukozak.kettle.emitter.testing.shouldCompile
import halotukozak.kettle.emitter.testing.shouldContainTag
import halotukozak.kettle.emitter.testing.shouldNotContainTag
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3Trait
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.SuspendClause
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Byte-level proof, below the mapper, that Kettle's own pickler keeps a same-named suspend/non-suspend
 * pair as two independent DEFDEFs -- the shapes [SuspendMappingTest] proved survive mapping, hand-built
 * here directly as [Scala3DefDef]s so this measures the pickler in isolation.
 */
class SuspendOverloadShapeAcceptanceTest {
    private fun decodedFacadeRoots(): List<AstNode> {
        val bytes = Scala3TastyEmitter().emit(PAIR_FACADE_UNIT).tastyBytes
        val layout = TastyDump.parse(bytes)
        return AstDecoder.decode(layout.section("ASTs").shouldNotBeNull().bytes, layout.names)
    }

    private fun defDefsNamed(roots: List<AstNode>, defName: String): List<AstNode> {
        val found = mutableListOf<AstNode>()

        fun visit(n: AstNode) {
            if (n.tag == TastyFormat.DEFDEF() && n.name == defName) found += n
            n.children.forEach(::visit)
        }
        roots.forEach(::visit)
        return found
    }

    private fun AstNode.hasGivenParam(): Boolean = children
        .filter {
            it.tag == TastyFormat.PARAM()
        }.any { it.paramFlagTags().contains(TastyFormat.GIVEN()) }

    @Test
    fun `Kettle's own TASTY carries exactly two DEFDEFs per suspend-overloaded name`() {
        val roots = decodedFacadeRoots()
        listOf("load", "edge", "tally").forAll { name ->
            defDefsNamed(roots, name) shouldHaveSize 2
        }
    }

    @Test
    fun `only the suspend member of each pair carries a GIVEN trailing param and an ORtype return`() {
        val roots = decodedFacadeRoots()
        listOf("load", "edge", "tally").forAll { name ->
            val defs = defDefsNamed(roots, name)
            defs shouldHaveSize 2
            val givenCarriers = defs.filter { it.hasGivenParam() }
            givenCarriers shouldHaveSize 1
            val suspendNode = givenCarriers.single()
            val plainNode = defs.single { it !== suspendNode }

            suspendNode shouldContainTag TastyFormat.ORtype()
            plainNode shouldNotContainTag TastyFormat.ORtype()
            suspendNode.clauseTags() shouldNotEqual plainNode.clauseTags()
        }
    }

    @Test
    fun `descriptorsOf yields distinct host descriptors per pair and targetNames renames nothing`() {
        val methods = PAIR_FACADE_UNIT.objectDef.shouldNotBeNull().methods

        fun hostOf(name: String, suspend: Boolean): String {
            val def = methods.single { it.name == NES(name) && (it.suspendClause != null) == suspend }
            return VarargOverloadDisambiguation
                .descriptorsOf(def)
                .shouldNotBeNull()
                .host
                .toString()
        }

        hostOf("load", false) shouldEqual "(I)Ljava/lang/String;"
        hostOf("load", true) shouldEqual "(ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        hostOf("edge", false) shouldEqual "(Lkotlin/coroutines/Continuation;)Ljava/lang/String;"
        hostOf("edge", true) shouldEqual "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"
        hostOf("tally", false) shouldEqual "(Ljava/util/List;)I"
        hostOf("tally", true) shouldEqual "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"

        val keys = methods.map { VarargOverloadDisambiguation.keyOf(it) }
        keys.toSet() shouldHaveSize 6
        VarargOverloadDisambiguation.targetNames(methods).shouldBeEmpty()

        val edgePlainHost = hostOf("edge", false)
        val edgeSuspendHost = hostOf("edge", true)
        edgeSuspendHost.substringBefore(')') shouldEqual edgePlainHost.substringBefore(')')
        edgePlainHost shouldNotEqual edgeSuspendHost
    }

    @Test
    fun `real scalac compiles a consumer calling both members of every pair`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnits(tmp)
        //language=Scala
        val consumer = """
            package kettle.consumer

            import kotlin.coroutines.Continuation
            import halotukozak.kettle.runtime.CoroutineSuspended
            import kettle.emitted.PairFacade

            object UsePairs {
              val cs: Continuation[String] = null.asInstanceOf[Continuation[String]]
              val ci: Continuation[Int] = null.asInstanceOf[Continuation[Int]]
              def plainLoad(): String = PairFacade.load(1)
              def suspLoad(): String | CoroutineSuspended = PairFacade.load(1, "t")(using cs)
              def plainEdge(): String = PairFacade.edge(ci)
              def suspEdge(): Int | CoroutineSuspended = PairFacade.edge()(using ci)
              def plainTally(): Int = PairFacade.tally(java.util.List.of[String]("a"))
              def suspTally(): Int | CoroutineSuspended = PairFacade.tally(java.util.List.of[java.lang.Integer](1))(using ci)
            }
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UsePairs.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = listOf(dep, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        ok.shouldCompile()
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(COROUTINE_SUSPENDED_UNIT, PAIR_FACADE_UNIT).forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    companion {
        val PKG = NES("kettle.emitted")
        const val JVM_OWNER = "kettle/emitted/PairFacadeKt"

        val kotlinStdlibJar: Path = Paths.get(
            Class
                .forName("kotlin.jvm.internal.Intrinsics")
                .protectionDomain.codeSource.location
                .toURI(),
        )

        /** Same hand-emitted stand-in [UnionReturnTypeShapeAcceptanceTest] uses -- see its own KDoc for why. */
        val COROUTINE_SUSPENDED_UNIT = Scala3ClassUnit(
            Scala3TypeRef.COROUTINE_SUSPENDED.packageName,
            Scala3TypeRef.COROUTINE_SUSPENDED.simpleName,
            classDef = Scala3ClassDef(
                Scala3TypeRef.COROUTINE_SUSPENDED.packageName,
                Scala3TypeRef.COROUTINE_SUSPENDED.simpleName,
                kind = Scala3Trait,
                traitParents = listOf(Scala3TypeRef.OBJECT),
            ),
        )

        val JAVA_UTIL_LIST_OF_STRING =
            Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = listOf(Scala3TypeRef.STRING))
        val JAVA_UTIL_LIST_OF_INTEGER = Scala3TypeRef(
            NES("java.util"),
            NES("List"),
            typeArguments = listOf(Scala3TypeRef.INTEGER),
        )

        fun forwarder(def: Scala3DefDef): Scala3DefDef =
            def.copy(jvmOwnerInternalName = JvmInternalName(JVM_OWNER), jvmOwnerIsStatic = true)

        val PAIR_FACADE_UNIT = Scala3ObjectUnit(
            PKG,
            NES("PairFacade"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES("PairFacade"),
                methods = listOf(
                    forwarder(
                        Scala3DefDef(
                            name = NES("load"),
                            returnType = Scala3TypeRef.STRING,
                            params = listOf(Scala3Param(NES("id"), Scala3TypeRef.INT)),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = NES("load"),
                            returnType = Scala3TypeRef.STRING,
                            params = listOf(
                                Scala3Param(NES("id"), Scala3TypeRef.INT),
                                Scala3Param(NES("tag"), Scala3TypeRef.STRING),
                            ),
                            suspendClause = SuspendClause(
                                Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.STRING)),
                            ),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = NES("edge"),
                            returnType = Scala3TypeRef.STRING,
                            params = listOf(Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT))),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = NES("edge"),
                            returnType = Scala3TypeRef.INT,
                            params = emptyList(),
                            hasParamClause = true,
                            suspendClause = SuspendClause(
                                Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                            ),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = NES("tally"),
                            returnType = Scala3TypeRef.INT,
                            params = listOf(Scala3Param(NES("xs"), JAVA_UTIL_LIST_OF_STRING)),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = NES("tally"),
                            returnType = Scala3TypeRef.INT,
                            params = listOf(Scala3Param(NES("xs"), JAVA_UTIL_LIST_OF_INTEGER)),
                            suspendClause = SuspendClause(
                                Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                            ),
                        ),
                    ),
                ),
            ),
        )
    }
}
