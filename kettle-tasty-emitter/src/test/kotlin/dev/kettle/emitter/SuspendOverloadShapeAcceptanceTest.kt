package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.SuspendClause
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.Paths
import dev.kettle.util.Name

/**
 * Byte-level proof, below the mapper, that Kettle's own pickler keeps a same-named suspend/non-suspend
 * pair as two independent DEFDEFs -- the shapes [SuspendMappingTest] proved survive mapping, hand-built
 * here directly as [Scala3DefDef]s so this measures the pickler in isolation.
 */
class SuspendOverloadShapeAcceptanceTest {
    private fun decodedFacadeRoots(): List<AstNode> {
        val bytes = Scala3TastyEmitter().emit(PAIR_FACADE_UNIT).tastyBytes
        val layout = TastyDump.parse(bytes)
        return AstDecoder.decode(layout.section("ASTs")!!.bytes, layout.names)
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

    /** The parameter-clause marker tags of a DEFDEF, in written order. */
    private fun AstNode.clauseTags(): List<Int> = children
        .map { it.tag }
        .filter {
            it == TastyFormat.PARAM() || it == TastyFormat.EMPTYCLAUSE() || it == TastyFormat.SPLITCLAUSE()
        }

    private fun AstNode.paramFlagTags(): List<Int> = children.map { it.tag }.filter { it == TastyFormat.GIVEN() }

    private fun AstNode.hasGivenParam(): Boolean = children
        .filter {
            it.tag == TastyFormat.PARAM()
        }.any { it.paramFlagTags().contains(TastyFormat.GIVEN()) }

    private fun AstNode.containsTag(tag: Int): Boolean = this.tag == tag || children.any { it.containsTag(tag) }

    @Test
    fun `Kettle's own TASTY carries exactly two DEFDEFs per suspend-overloaded name`() {
        val roots = decodedFacadeRoots()
        listOf("load", "edge", "tally").forEach { name ->
            val defs = defDefsNamed(roots, name)
            assertEquals(2, defs.size, "expected exactly two DEFDEFs named $name, found ${defs.size}")
        }
    }

    @Test
    fun `only the suspend member of each pair carries a GIVEN trailing param and an ORtype return`() {
        val roots = decodedFacadeRoots()
        listOf("load", "edge", "tally").forEach { name ->
            val defs = defDefsNamed(roots, name)
            assertEquals(2, defs.size)
            val givenCarriers = defs.filter { it.hasGivenParam() }
            assertEquals(1, givenCarriers.size, "expected exactly one GIVEN-carrying $name member")
            val suspendNode = givenCarriers.single()
            val plainNode = defs.single { it !== suspendNode }

            assertTrue(suspendNode.containsTag(TastyFormat.ORtype()), "$name suspend member missing ORtype return")
            assertFalse(plainNode.containsTag(TastyFormat.ORtype()), "$name plain member unexpectedly has ORtype")
            assertTrue(
                suspendNode.clauseTags() != plainNode.clauseTags(),
                "$name clauseTags did not diverge between the pair",
            )
        }
    }

    @Test
    fun `descriptorsOf yields distinct host descriptors per pair and targetNames renames nothing`() {
        val methods = PAIR_FACADE_UNIT.objectDef!!.methods

        fun hostOf(name: String, suspend: Boolean): String {
            val def = methods.single { it.name == Name(name) && (it.suspendClause != null) == suspend }
            return requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def)).host.toString()
        }

        assertEquals("(I)Ljava/lang/String;", hostOf("load", false))
        assertEquals(
            "(ILjava/lang/String;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            hostOf("load", true),
        )
        assertEquals("(Lkotlin/coroutines/Continuation;)Ljava/lang/String;", hostOf("edge", false))
        assertEquals("(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", hostOf("edge", true))
        assertEquals("(Ljava/util/List;)I", hostOf("tally", false))
        assertEquals(
            "(Ljava/util/List;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            hostOf("tally", true),
        )

        val keys = methods.map { VarargOverloadDisambiguation.keyOf(it) }
        assertEquals(6, keys.toSet().size, "expected 6 distinct keyOf values, got: $keys")
        assertTrue(VarargOverloadDisambiguation.targetNames(methods).isEmpty())

        val edgePlainHost = hostOf("edge", false)
        val edgeSuspendHost = hostOf("edge", true)
        assertEquals(
            edgePlainHost.substringBefore(')'),
            edgeSuspendHost.substringBefore(')'),
            "the edge pair's own param list should be byte-identical",
        )
        assertTrue(edgePlainHost != edgeSuspendHost, "the edge pair should still diverge, by return only")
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
            import dev.kettle.runtime.CoroutineSuspended
            import kettle.emitted.PairFacade

            object UsePairs:
              val cs: Continuation[String] = null.asInstanceOf[Continuation[String]]
              val ci: Continuation[Int] = null.asInstanceOf[Continuation[Int]]
              def plainLoad(): String = PairFacade.load(1)
              def suspLoad(): String | CoroutineSuspended = PairFacade.load(1, "t")(using cs)
              def plainEdge(): String = PairFacade.edge(ci)
              def suspEdge(): Int | CoroutineSuspended = PairFacade.edge()(using ci)
              def plainTally(): Int = PairFacade.tally(java.util.List.of[String]("a"))
              def suspTally(): Int | CoroutineSuspended = PairFacade.tally(java.util.List.of[java.lang.Integer](1))(using ci)
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("UsePairs.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = listOf(dep, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(ok.success, "scalac rejected a consumer calling both members of every suspend pair:\n" + ok.output)
    }

    private fun writeUnits(tmp: Path): Path {
        val outDir = tmp.resolve("dep")
        listOf(COROUTINE_SUSPENDED_UNIT, PAIR_FACADE_UNIT).forEach {
            Scala3TastyEmitter().writeTo(it, outDir, createRootClassFile = true)
        }
        return outDir
    }

    companion {
        val PKG = Name("kettle.emitted")
        const val JVM_OWNER = "kettle/emitted/PairFacadeKt"

        val kotlinStdlibJar: Path = Paths.get(
            Class
                .forName("kotlin.jvm.internal.Intrinsics")
                .protectionDomain.codeSource.location
                .toURI(),
        )

        /** Same hand-emitted stand-in [UnionReturnTypeShapeAcceptanceTest] uses -- see its own KDoc for why. */
        val COROUTINE_SUSPENDED_UNIT = Scala3SourceUnit(
            Scala3TypeRef.COROUTINE_SUSPENDED.packageName,
            Scala3TypeRef.COROUTINE_SUSPENDED.simpleName,
            classDef = Scala3ClassDef(
                Scala3TypeRef.COROUTINE_SUSPENDED.packageName,
                Scala3TypeRef.COROUTINE_SUSPENDED.simpleName,
                kind = Scala3Trait,
                traitParents = listOf(Scala3TypeRef.OBJECT),
            ),
        )

        val JAVA_UTIL_LIST_OF_STRING = Scala3TypeRef(Name("java.util"), Name("List"), typeArguments = listOf(Scala3TypeRef.STRING))
        val JAVA_UTIL_LIST_OF_INTEGER = Scala3TypeRef(
            Name("java.util"),
            Name("List"),
            typeArguments = listOf(Scala3TypeRef.INTEGER),
        )

        fun forwarder(def: Scala3DefDef): Scala3DefDef =
            def.copy(jvmOwnerInternalName = Name(JVM_OWNER), jvmOwnerIsStatic = true)

        val PAIR_FACADE_UNIT = Scala3SourceUnit(
            PKG,
            Name("PairFacade"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = Name("PairFacade"),
                methods = listOf(
                    forwarder(
                        Scala3DefDef(
                            name = Name("load"),
                            returnType = Scala3TypeRef.STRING,
                            params = listOf(Scala3Param(Name("id"), Scala3TypeRef.INT)),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = Name("load"),
                            returnType = Scala3TypeRef.STRING,
                            params = listOf(
                                Scala3Param(Name("id"), Scala3TypeRef.INT),
                                Scala3Param(Name("tag"), Scala3TypeRef.STRING),
                            ),
                            suspendClause = SuspendClause(
                                Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.STRING)),
                            ),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = Name("edge"),
                            returnType = Scala3TypeRef.STRING,
                            params = listOf(Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT))),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = Name("edge"),
                            returnType = Scala3TypeRef.INT,
                            params = emptyList(),
                            hasParamClause = true,
                            suspendClause = SuspendClause(
                                Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                            ),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = Name("tally"),
                            returnType = Scala3TypeRef.INT,
                            params = listOf(Scala3Param(Name("xs"), JAVA_UTIL_LIST_OF_STRING)),
                        ),
                    ),
                    forwarder(
                        Scala3DefDef(
                            name = Name("tally"),
                            returnType = Scala3TypeRef.INT,
                            params = listOf(Scala3Param(Name("xs"), JAVA_UTIL_LIST_OF_INTEGER)),
                            suspendClause = SuspendClause(
                                Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                            ),
                        ),
                    ),
                ),
            ),
        )
    }
}
