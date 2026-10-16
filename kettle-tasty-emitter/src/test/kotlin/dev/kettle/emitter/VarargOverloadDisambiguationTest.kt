package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.Scala3TreePickler
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pins [VarargOverloadDisambiguation] -- the single shared, deterministic decision both
 * [dev.kettle.emitter.classfile.RuntimeBackingSpec] and [dev.kettle.emitter.pickle.Scala3TreePickler]
 * consult to decide which same-named vararg overloads on a facade need a distinct real JVM name -- plus
 * [dev.kettle.emitter.pickle.Scala3TreePickler]'s own byte-level `@targetName` pickling driven by it.
 */
class VarargOverloadDisambiguationTest {
    private val pkg = "kettle.sample"

    private fun ownerStatic(def: Scala3DefDef) = def.copy(
        jvmOwnerInternalName = "kettle/sample/VarargKt",
        jvmOwnerIsStatic = true,
    )

    @Test
    fun `descriptorsOf matches RuntimeBackingSpec's own pre-existing forwarderDescriptors shape for every input`() {
        val nonVararg = ownerStatic(
            Scala3DefDef(
                name = "plain",
                returnType = Scala3TypeRef.STRING,
            ),
        )
        val nonVarargDescriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(nonVararg))
        assertEquals(nonVarargDescriptors.facade, nonVarargDescriptors.host)
        assertEquals(null, nonVarargDescriptors.varargElementInternalName)

        val referenceElementVararg = ownerStatic(
            Scala3DefDef(
                name = "echo",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("parts", Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true)),
            ),
        )
        val refDescriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(referenceElementVararg))
        assertEquals("(Lscala/collection/immutable/Seq;)I", refDescriptors.facade)
        assertEquals("([Ljava/lang/String;)I", refDescriptors.host)
        assertEquals("java/lang/String", refDescriptors.varargElementInternalName)

        val primitiveElementVararg = ownerStatic(
            Scala3DefDef(
                name = "sumInts",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("values", Scala3TypeRef.array(Scala3TypeRef.INT), isVararg = true)),
            ),
        )
        assertEquals(null, VarargOverloadDisambiguation.descriptorsOf(primitiveElementVararg))
    }

    // Arrow's real sort(A, vararg A) shape: a leading bounded param plus a bounded vararg -- kotlinc erases
    // both the leading param and the vararg's own bracketed element to the bound, javap-measured.
    @Test
    fun `descriptorsOf erases a bounded vararg element to its bound in host and element name, matching Arrow's sort shape`() {
        val bounded = ownerStatic(
            Scala3DefDef(
                name = "sort",
                returnType = Scala3TypeRef("java.util", "List", typeArguments = listOf(Scala3TypeRef.typeParam("A"))),
                typeParams = listOf(
                    Scala3TypeParam(
                        "A",
                        upperBound = Scala3TypeRef(
                            "java.lang",
                            "Comparable",
                            typeArguments = listOf(Scala3TypeRef.typeParam("A")),
                        ),
                    ),
                ),
                params = listOf(
                    Scala3Param("a", Scala3TypeRef.typeParam("A")),
                    Scala3Param("aas", Scala3TypeRef.array(Scala3TypeRef.typeParam("A")), isVararg = true),
                ),
            ),
        )
        val d = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(bounded))
        assertEquals("(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;", d.host)
        assertEquals("(Ljava/lang/Comparable;Lscala/collection/immutable/Seq;)Ljava/util/List;", d.facade)
        assertEquals("java/lang/Comparable", d.varargElementInternalName)

        val unbounded = ownerStatic(
            Scala3DefDef(
                name = "sort",
                returnType = Scala3TypeRef("java.util", "List", typeArguments = listOf(Scala3TypeRef.typeParam("A"))),
                typeParams = listOf(Scala3TypeParam("A")),
                params = listOf(
                    Scala3Param("a", Scala3TypeRef.typeParam("A")),
                    Scala3Param("aas", Scala3TypeRef.array(Scala3TypeRef.typeParam("A")), isVararg = true),
                ),
            ),
        )
        val unboundedDescriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(unbounded))
        assertEquals("(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/util/List;", unboundedDescriptors.host)
        assertEquals("java/lang/Object", unboundedDescriptors.varargElementInternalName)
    }

    // scalac 3.9.0 always links a Scala call site against Lscala/runtime/Nothing$; (javap-measured on
    // scala-library-3.9.0), regardless of what the derived facade's host method declares -- the facade must
    // keep that shape while the real kotlinc host erases Nothing to java.lang.Void.
    @Test
    fun `a Nothing return keeps scalac erasure on the facade and kotlinc's Void on the host`() {
        val boom = ownerStatic(
            Scala3DefDef(
                name = "boom",
                returnType = Scala3TypeRef.NOTHING,
                params = listOf(Scala3Param("msg", Scala3TypeRef.STRING)),
            ),
        )
        val d = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(boom))
        assertEquals("(Ljava/lang/String;)Lscala/runtime/Nothing\$;", d.facade)
        assertEquals("(Ljava/lang/String;)Ljava/lang/Void;", d.host)
        assertEquals(null, d.varargElementInternalName)
    }

    // Arrow's real Raise.raise(using Raise<Error>)(r: Error): Nothing shape -- javap of the real
    // arrow-core-jvm-2.2.3 jar measures the host descriptor below.
    @Test
    fun `a context-parameter Nothing return matches Arrow's real raise host descriptor`() {
        val raise = ownerStatic(
            Scala3DefDef(
                name = "raise",
                returnType = Scala3TypeRef.NOTHING,
                typeParams = listOf(Scala3TypeParam("Error")),
                contextParams = listOf(
                    Scala3Param(
                        "raise",
                        Scala3TypeRef(
                            "arrow.core.raise",
                            "Raise",
                            typeArguments = listOf(Scala3TypeRef.typeParam("Error")),
                        ),
                    ),
                ),
                params = listOf(Scala3Param("r", Scala3TypeRef.typeParam("Error"))),
            ),
        )
        val d = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(raise))
        assertEquals("(Larrow/core/raise/Raise;Ljava/lang/Object;)Ljava/lang/Void;", d.host)
        assertEquals("(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing\$;", d.facade)
    }

    @Test
    fun `a Nothing parameter keeps scalac erasure on the facade and Void on the host`() {
        val pick = ownerStatic(
            Scala3DefDef(
                name = "pick",
                returnType = Scala3TypeRef.OBJECT,
                params = listOf(
                    Scala3Param("value", Scala3TypeRef.OBJECT),
                    Scala3Param("thisRef", Scala3TypeRef.NOTHING),
                ),
            ),
        )
        val d = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(pick))
        assertEquals("(Ljava/lang/Object;Lscala/runtime/Nothing\$;)Ljava/lang/Object;", d.facade)
        assertEquals("(Ljava/lang/Object;Ljava/lang/Void;)Ljava/lang/Object;", d.host)
    }

    @Test
    fun `a Nothing-free def keeps facade and host identical`() {
        val plain = ownerStatic(
            Scala3DefDef(
                name = "greet",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("name", Scala3TypeRef.STRING)),
            ),
        )
        val d = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(plain))
        assertEquals("(Ljava/lang/String;)I", d.facade)
        assertEquals(d.facade, d.host)
    }

    @Test
    fun `targetNames on a single vararg def with no collision returns an empty map`() {
        val echo = ownerStatic(
            Scala3DefDef(
                name = "echo",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("parts", Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true)),
            ),
        )
        assertTrue(VarargOverloadDisambiguation.targetNames(listOf(echo)).isEmpty())
    }

    @Test
    fun `targetNames on two colliding vararg overloads returns two distinct entries`() {
        val handlerType = Scala3TypeRef(pkg, "RoutingHttpHandler")
        val pairType = Scala3TypeRef("kotlin", "Pair")
        val byHandler = ownerStatic(
            Scala3DefDef(
                name = "routes",
                returnType = handlerType,
                params = listOf(Scala3Param("handlers", Scala3TypeRef.array(handlerType), isVararg = true)),
            ),
        )
        val byPair = ownerStatic(
            Scala3DefDef(
                name = "routes",
                returnType = handlerType,
                params = listOf(Scala3Param("pairs", Scala3TypeRef.array(pairType), isVararg = true)),
            ),
        )
        val targets = VarargOverloadDisambiguation.targetNames(listOf(byHandler, byPair))
        assertEquals(2, targets.size, "targets was: $targets")
        assertEquals(2, targets.values.toSet().size, "target names must be distinct: $targets")
        assertEquals(
            "routes\$vararg\$RoutingHttpHandler",
            targets[VarargOverloadDisambiguation.keyOf(byHandler)],
        )
        assertEquals(
            "routes\$vararg\$Pair",
            targets[VarargOverloadDisambiguation.keyOf(byPair)],
        )
    }

    @Test
    fun `targetNames is independent of declaration order`() {
        val handlerType = Scala3TypeRef(pkg, "RoutingHttpHandler")
        val pairType = Scala3TypeRef("kotlin", "Pair")
        val stringType = Scala3TypeRef("java.lang", "String")
        val byHandler = ownerStatic(
            Scala3DefDef(
                name = "routes",
                returnType = handlerType,
                params = listOf(Scala3Param("handlers", Scala3TypeRef.array(handlerType), isVararg = true)),
            ),
        )
        val byPair = ownerStatic(
            Scala3DefDef(
                name = "routes",
                returnType = handlerType,
                params = listOf(Scala3Param("pairs", Scala3TypeRef.array(pairType), isVararg = true)),
            ),
        )
        val unrelated = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("parts", Scala3TypeRef.array(stringType), isVararg = true)),
            ),
        )
        val forward = VarargOverloadDisambiguation.targetNames(listOf(unrelated, byHandler, byPair))
        val shuffled = VarargOverloadDisambiguation.targetNames(listOf(byPair, unrelated, byHandler))
        val reversed = VarargOverloadDisambiguation.targetNames(listOf(byPair, byHandler, unrelated))
        assertEquals(forward, shuffled)
        assertEquals(forward, reversed)
    }

    @Test
    fun `two colliding overloads whose vararg element simple names are equal decline -- empty map for that group`() {
        val boxA = Scala3TypeRef("a", "Box")
        val boxB = Scala3TypeRef("b", "Box")
        val returnType = Scala3TypeRef.INT
        val first = ownerStatic(
            Scala3DefDef(
                name = "pack",
                returnType = returnType,
                params = listOf(Scala3Param("xs", Scala3TypeRef.array(boxA), isVararg = true)),
            ),
        )
        val second = ownerStatic(
            Scala3DefDef(
                name = "pack",
                returnType = returnType,
                params = listOf(Scala3Param("ys", Scala3TypeRef.array(boxB), isVararg = true)),
            ),
        )
        assertTrue(VarargOverloadDisambiguation.targetNames(listOf(first, second)).isEmpty())
    }

    @Test
    fun `a proposed target name colliding with an existing sibling method name declines -- empty map for that group`() {
        val stringType = Scala3TypeRef("java.lang", "String")
        val byString = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("xs", Scala3TypeRef.array(stringType), isVararg = true)),
            ),
        )
        val byInteger = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(
                    Scala3Param("ys", Scala3TypeRef.array(Scala3TypeRef("java.lang", "Integer")), isVararg = true),
                ),
            ),
        )
        // A sibling declaration already named exactly what "merge" would be disambiguated to.
        val collidingSibling = ownerStatic(
            Scala3DefDef(
                name = "merge\$vararg\$String",
                returnType = Scala3TypeRef.INT,
            ),
        )
        val targets = VarargOverloadDisambiguation.targetNames(listOf(byString, byInteger, collidingSibling))
        assertTrue(targets.isEmpty(), "targets was: $targets")
    }

    @Test
    fun `a non-vararg def sharing a name and descriptor with a vararg def is never itself renamed`() {
        val stringType = Scala3TypeRef("java.lang", "String")
        val seqType = Scala3TypeRef.SCALA_IMMUTABLE_SEQ
        // A hand-built non-vararg def whose own params ALREADY use the Seq shape directly -- its facade
        // descriptor collides with the vararg overload's Seq-shaped facade descriptor by construction.
        val nonVarargSeq = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("xs", seqType)),
            ),
        )
        val vararg = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("xs", Scala3TypeRef.array(stringType), isVararg = true)),
            ),
        )
        val targets = VarargOverloadDisambiguation.targetNames(listOf(nonVarargSeq, vararg))
        assertTrue(
            targets.keys.none { it == VarargOverloadDisambiguation.keyOf(nonVarargSeq) },
            "the non-vararg def must never receive a target name: $targets",
        )
    }

    @Test
    fun `keyOf is equal for structurally identical defs and differs across a vararg element type change`() {
        val stringType = Scala3TypeRef("java.lang", "String")
        val integerType = Scala3TypeRef("java.lang", "Integer")
        val byString = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("xs", Scala3TypeRef.array(stringType), isVararg = true)),
            ),
        )
        val byStringAgain = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("xs", Scala3TypeRef.array(stringType), isVararg = true)),
            ),
        )
        val byInteger = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("ys", Scala3TypeRef.array(integerType), isVararg = true)),
            ),
        )
        assertEquals(VarargOverloadDisambiguation.keyOf(byString), VarargOverloadDisambiguation.keyOf(byStringAgain))
        assertTrue(VarargOverloadDisambiguation.keyOf(byString) != VarargOverloadDisambiguation.keyOf(byInteger))
    }

    private fun facadeUnit(methods: List<Scala3DefDef>): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = $$"Target$package",
            isSynthetic = true,
            methods = methods,
            jvmFacadeInternalName = "kettle/sample/TargetKt",
        )
        return Scala3SourceUnit(pkg, $$"Target$package", objectDef = objectDef)
    }

    /** Byte occurrences of [tag] in [bytes] -- a coarse structural signal, not a full TASTY decode; the
     *  authoritative round-trip proof is [TargetNameAcceptanceTest] against a real `dotc`. */
    private fun tagOccurrences(bytes: ByteArray, tag: Int): Int = bytes.count { (it.toInt() and 0xFF) == tag }

    @Test
    fun `a facade with no colliding vararg overloads pickles no targetName ANNOTATION at all -- Scala3TreePickler`() {
        val echo = ownerStatic(
            Scala3DefDef(
                name = "echo",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("parts", Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true)),
            ),
        )
        val unit = facadeUnit(listOf(echo))
        assertTrue(VarargOverloadDisambiguation.targetNames(unit.objectDef!!.methods).isEmpty())

        // Pickling is a pure function of the unit -- two independent runs must agree byte-for-byte.
        // Structurally, defDef's own `annotations` slot is `plain(ByteArray(0))` whenever the shared
        // decision assigns this def no target name (the case here), so it contributes zero extra bytes --
        // the mechanism this task adds is a true no-op for a facade with no vararg collision.
        val first = Scala3TreePickler(NameTableWriter()).pickle(unit)
        val second = Scala3TreePickler(NameTableWriter()).pickle(unit)
        assertArrayEquals(first, second, "pickling must be deterministic")
        assertEquals(0, tagOccurrences(first, TastyFormat.ANNOTATION()), "no ANNOTATION tag expected at all")
    }

    @Test
    fun `two colliding vararg overloads pickle a real targetName ANNOTATION carrying each disambiguated name`() {
        val stringType = Scala3TypeRef("java.lang", "String")
        val integerType = Scala3TypeRef("java.lang", "Integer")
        val byString = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("xs", Scala3TypeRef.array(stringType), isVararg = true)),
            ),
        )
        val byInteger = ownerStatic(
            Scala3DefDef(
                name = "merge",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("ys", Scala3TypeRef.array(integerType), isVararg = true)),
            ),
        )
        val unit = facadeUnit(listOf(byString, byInteger))
        val targets = VarargOverloadDisambiguation.targetNames(unit.objectDef!!.methods)
        assertEquals(2, targets.size, "targets was: $targets")

        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)

        assertTrue(tagOccurrences(asts, TastyFormat.ANNOTATION()) >= 2, "expected one ANNOTATION per overload")
        assertTrue(tagOccurrences(asts, TastyFormat.STRINGconst()) >= 2, "expected one STRINGconst per overload")

        // Every disambiguated name must already be interned by pickling itself -- re-requesting it now must
        // not grow the table.
        for (expectedName in targets.values) {
            val sizeBefore = names.size
            names.utf8(expectedName)
            assertEquals(sizeBefore, names.size, "'$expectedName' should already be interned by pickling")
        }
    }
}
