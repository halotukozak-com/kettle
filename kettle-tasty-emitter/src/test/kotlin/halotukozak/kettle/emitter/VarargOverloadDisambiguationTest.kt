package halotukozak.kettle.emitter

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.emitter.pickle.NameTableWriter
import halotukozak.kettle.emitter.pickle.Scala3TreePickler
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.maps.shouldBeEmpty
import io.kotest.matchers.maps.shouldHaveSize
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

/**
 * Pins [VarargOverloadDisambiguation] -- the single shared, deterministic decision both
 * [halotukozak.kettle.emitter.classfile.RuntimeBackingSpec] and [halotukozak.kettle.emitter.pickle.Scala3TreePickler]
 * consult to decide which same-named vararg overloads on a facade need a distinct real JVM name -- plus
 * [halotukozak.kettle.emitter.pickle.Scala3TreePickler]'s own byte-level `@targetName` pickling driven by it.
 */
class VarargOverloadDisambiguationTest {
    private val pkg = NES("kettle.sample")

    private fun Scala3DefDef.withStaticOwner() = copy(
        jvmOwnerInternalName = JvmInternalName("kettle/sample/VarargKt"),
        jvmOwnerIsStatic = true,
    )

    @Test
    fun `descriptorsOf matches RuntimeBackingSpec's own pre-existing forwarderDescriptors shape for every input`() {
        val nonVararg = Scala3DefDef(
            name = NES("plain"),
            returnType = Scala3TypeRef.STRING,
        ).withStaticOwner()
        val nonVarargDescriptors = VarargOverloadDisambiguation.descriptorsOf(nonVararg).shouldNotBeNull()
        nonVarargDescriptors.host shouldEqual nonVarargDescriptors.facade
        nonVarargDescriptors.varargElementInternalName.shouldBeNull()

        val referenceElementVararg = Scala3DefDef(
            name = NES("echo"),
            returnType = Scala3TypeRef.INT,
            params = listOf(
                Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true),
            ),
        ).withStaticOwner()
        val refDescriptors = VarargOverloadDisambiguation.descriptorsOf(referenceElementVararg).shouldNotBeNull()
        refDescriptors.facade shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        refDescriptors.host shouldEqual Descriptor("([Ljava/lang/String;)I")
        refDescriptors.varargElementInternalName shouldEqual JvmInternalName("java/lang/String")

        val primitiveElementVararg = Scala3DefDef(
            name = NES("sumInts"),
            returnType = Scala3TypeRef.INT,
            params = listOf(
                Scala3Param(NES("values"), Scala3TypeRef.array(Scala3TypeRef.INT), isVararg = true),
            ),
        ).withStaticOwner()
        val primitiveDescriptors = VarargOverloadDisambiguation.descriptorsOf(primitiveElementVararg).shouldNotBeNull()
        primitiveDescriptors.facade shouldEqual Descriptor("(Lscala/collection/immutable/Seq;)I")
        primitiveDescriptors.host shouldEqual Descriptor("([I)I")
        primitiveDescriptors.varargElementInternalName shouldEqual JvmInternalName("[I")
    }

    @Test
    fun `two same-erasure overloads merged from different Kotlin facades get distinct real JVM names`() {
        fun pick(owner: String) = Scala3DefDef(
            name = NES("pick"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(Scala3Param(NES("b"), Scala3TypeRef(pkg, NES("Box")))),
            jvmOwnerInternalName = JvmInternalName("kettle/sample/$owner"),
        )
        val alpha = pick("AlphaKt")
        val beta = pick("BetaKt")

        val names = VarargOverloadDisambiguation.targetNames(listOf(beta, alpha))

        names shouldHaveSize 1
        names[VarargOverloadDisambiguation.keyOf(beta)] shouldEqual $$"pick$BetaKt"
        names[VarargOverloadDisambiguation.keyOf(alpha)].shouldBeNull()
    }

    @Test
    fun `same-erasure overloads without a known owner are left unnamed`() {
        fun pick() = Scala3DefDef(
            name = NES("pick"),
            returnType = Scala3TypeRef.STRING,
            params = listOf(Scala3Param(NES("b"), Scala3TypeRef(pkg, NES("Box")))),
        )

        VarargOverloadDisambiguation.targetNames(listOf(pick(), pick())).shouldBeEmpty()
    }

    @Test
    fun `two same-named primitive vararg overloads get distinct valid JVM names`() {
        fun sum(array: Scala3TypeRef) = Scala3DefDef(
            name = NES("sum"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(NES("values"), Scala3TypeRef.array(array), isVararg = true)),
        ).withStaticOwner()

        val names = VarargOverloadDisambiguation.targetNames(
            listOf(sum(Scala3TypeRef.BYTE), sum(Scala3TypeRef.SHORT)),
        )
        names.values.toSet() shouldEqual setOf($$"sum$vararg$Byte", $$"sum$vararg$Short")
    }

    @Test
    fun `a vararg whose element is itself an array keeps the whole host array descriptor as its element`() {
        fun rows(element: Scala3TypeRef, typeParams: List<Scala3TypeParam> = []) = Scala3DefDef(
            name = NES("rows"),
            returnType = Scala3TypeRef.INT,
            typeParams = typeParams,
            params = listOf(Scala3Param(NES("values"), Scala3TypeRef.array(element), isVararg = true)),
        ).withStaticOwner()
        val t = Scala3TypeRef.typeParam(NES("T"))

        val shapes = listOf(
            rows(Scala3TypeRef.array(Scala3TypeRef.INT)),
            rows(Scala3TypeRef.array(Scala3TypeRef.STRING)),
            rows(Scala3TypeRef.array(t), listOf(Scala3TypeParam(NES("T")))),
            rows(Scala3TypeRef.array(Scala3TypeRef.array(Scala3TypeRef.INT))),
        ).map { VarargOverloadDisambiguation.descriptorsOf(it).shouldNotBeNull() }

        shapes.map { it.facade }.toSet() shouldEqual setOf(Descriptor("(Lscala/collection/immutable/Seq;)I"))
        shapes.map { it.host } shouldEqual listOf(
            Descriptor("([[I)I"),
            Descriptor("([[Ljava/lang/String;)I"),
            Descriptor("([[Ljava/lang/Object;)I"),
            Descriptor("([[[I)I"),
        )
        shapes.map { it.varargElementInternalName } shouldEqual listOf(
            JvmInternalName("[[I"),
            JvmInternalName("[[Ljava/lang/String;"),
            JvmInternalName("[[Ljava/lang/Object;"),
            JvmInternalName("[[[I"),
        )
    }

    @Test
    fun `colliding vararg overloads over an element and an array of it get distinct names`() {
        fun sum(element: Scala3TypeRef) = Scala3DefDef(
            name = NES("sum"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(NES("values"), Scala3TypeRef.array(element), isVararg = true)),
        ).withStaticOwner()

        val names = VarargOverloadDisambiguation.targetNames(
            listOf(
                sum(Scala3TypeRef.INT),
                sum(Scala3TypeRef.array(Scala3TypeRef.INT)),
                sum(Scala3TypeRef.array(Scala3TypeRef.STRING)),
            ),
        )
        names.values.toSet() shouldEqual setOf($$"sum$vararg$Int", $$"sum$vararg$IntArray", $$"sum$vararg$StringArray")
    }

    // Arrow's real sort(A, vararg A) shape: a leading bounded param plus a bounded vararg -- kotlinc erases
    // both the leading param and the vararg's own bracketed element to the bound, javap-measured.
    @Test
    fun `descriptorsOf erases a bounded vararg element to its bound in host and element name, matching Arrow's sort shape`() {
        val bounded = Scala3DefDef(
            name = NES("sort"),
            returnType = Scala3TypeRef(
                NES("java.util"),
                NES("List"),
                typeArguments = listOf(Scala3TypeRef.typeParam(NES("A"))),
            ),
            typeParams = listOf(
                Scala3TypeParam(
                    NES("A"),
                    upperBound = Scala3TypeRef(
                        NES("java.lang"),
                        NES("Comparable"),
                        typeArguments = listOf(Scala3TypeRef.typeParam(NES("A"))),
                    ),
                ),
            ),
            params = listOf(
                Scala3Param(NES("a"), Scala3TypeRef.typeParam(NES("A"))),
                Scala3Param(
                    NES("aas"),
                    Scala3TypeRef.array(Scala3TypeRef.typeParam(NES("A"))),
                    isVararg = true,
                ),
            ),
        ).withStaticOwner()
        val d = VarargOverloadDisambiguation.descriptorsOf(bounded).shouldNotBeNull()
        d.host shouldEqual Descriptor("(Ljava/lang/Comparable;[Ljava/lang/Comparable;)Ljava/util/List;")
        d.facade shouldEqual Descriptor("(Ljava/lang/Comparable;Lscala/collection/immutable/Seq;)Ljava/util/List;")
        d.varargElementInternalName shouldEqual JvmInternalName("java/lang/Comparable")

        val unbounded = Scala3DefDef(
            name = NES("sort"),
            returnType = Scala3TypeRef(
                NES("java.util"),
                NES("List"),
                typeArguments = listOf(Scala3TypeRef.typeParam(NES("A"))),
            ),
            typeParams = listOf(Scala3TypeParam(NES("A"))),
            params = listOf(
                Scala3Param(NES("a"), Scala3TypeRef.typeParam(NES("A"))),
                Scala3Param(
                    NES("aas"),
                    Scala3TypeRef.array(Scala3TypeRef.typeParam(NES("A"))),
                    isVararg = true,
                ),
            ),
        ).withStaticOwner()
        val unboundedDescriptors = VarargOverloadDisambiguation.descriptorsOf(unbounded).shouldNotBeNull()
        unboundedDescriptors.host shouldEqual Descriptor("(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/util/List;")
        unboundedDescriptors.varargElementInternalName shouldEqual JvmInternalName("java/lang/Object")
    }

    // scalac 3.9.0 always links a Scala call site against Lscala/runtime/Nothing$; (javap-measured on
    // scala-library-3.9.0), regardless of what the derived facade's host method declares -- the facade must
    // keep that shape while the real kotlinc host erases Nothing to java.lang.Void.
    @Test
    fun `a Nothing return keeps scalac erasure on the facade and kotlinc's Void on the host`() {
        val boom = Scala3DefDef(
            name = NES("boom"),
            returnType = Scala3TypeRef.NOTHING,
            params = listOf(Scala3Param(NES("msg"), Scala3TypeRef.STRING)),
        ).withStaticOwner()
        val d = VarargOverloadDisambiguation.descriptorsOf(boom).shouldNotBeNull()
        d.facade shouldEqual Descriptor("(Ljava/lang/String;)Lscala/runtime/Nothing$;")
        d.host shouldEqual Descriptor("(Ljava/lang/String;)Ljava/lang/Void;")
        d.varargElementInternalName.shouldBeNull()
    }

    // Arrow's real Raise.raise(using Raise<Error>)(r: Error): Nothing shape -- javap of the real
    // arrow-core-jvm-2.2.3 jar measures the host descriptor below.
    @Test
    fun `a context-parameter Nothing return matches Arrow's real raise host descriptor`() {
        val raise = Scala3DefDef(
            name = NES("raise"),
            returnType = Scala3TypeRef.NOTHING,
            typeParams = listOf(Scala3TypeParam(NES("Error"))),
            contextParams = listOf(
                Scala3Param(
                    NES("raise"),
                    Scala3TypeRef(
                        NES("arrow.core.raise"),
                        NES("Raise"),
                        typeArguments = listOf(Scala3TypeRef.typeParam(NES("Error"))),
                    ),
                ),
            ),
            params = listOf(Scala3Param(NES("r"), Scala3TypeRef.typeParam(NES("Error")))),
        ).withStaticOwner()
        val d = VarargOverloadDisambiguation.descriptorsOf(raise).shouldNotBeNull()
        d.host shouldEqual Descriptor("(Larrow/core/raise/Raise;Ljava/lang/Object;)Ljava/lang/Void;")
        d.facade shouldEqual Descriptor("(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing$;")
    }

    @Test
    fun `a Nothing parameter keeps scalac erasure on the facade and Void on the host`() {
        val pick = Scala3DefDef(
            name = NES("pick"),
            returnType = Scala3TypeRef.OBJECT,
            params = listOf(
                Scala3Param(NES("value"), Scala3TypeRef.OBJECT),
                Scala3Param(NES("thisRef"), Scala3TypeRef.NOTHING),
            ),
        ).withStaticOwner()
        val d = VarargOverloadDisambiguation.descriptorsOf(pick).shouldNotBeNull()
        d.facade shouldEqual Descriptor("(Ljava/lang/Object;Lscala/runtime/Nothing$;)Ljava/lang/Object;")
        d.host shouldEqual Descriptor("(Ljava/lang/Object;Ljava/lang/Void;)Ljava/lang/Object;")
    }

    @Test
    fun `a Nothing-free def keeps facade and host identical`() {
        val plain = Scala3DefDef(
            name = NES("greet"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(NES("name"), Scala3TypeRef.STRING)),
        ).withStaticOwner()
        val d = VarargOverloadDisambiguation.descriptorsOf(plain).shouldNotBeNull()
        d.facade shouldEqual Descriptor("(Ljava/lang/String;)I")
        d.host shouldEqual d.facade
    }

    @Test
    fun `targetNames on a single vararg def with no collision returns an empty map`() {
        val echo = Scala3DefDef(
            name = NES("echo"),
            returnType = Scala3TypeRef.INT,
            params = listOf(
                Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true),
            ),
        ).withStaticOwner()
        VarargOverloadDisambiguation.targetNames(listOf(echo)).shouldBeEmpty()
    }

    @Test
    fun `targetNames on two colliding vararg overloads returns two distinct entries`() {
        val handlerType = Scala3TypeRef(pkg, NES("RoutingHttpHandler"))
        val pairType = Scala3TypeRef(NES("kotlin"), NES("Pair"))
        val byHandler = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = listOf(Scala3Param(NES("handlers"), Scala3TypeRef.array(handlerType), isVararg = true)),
        ).withStaticOwner()
        val byPair = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = listOf(Scala3Param(NES("pairs"), Scala3TypeRef.array(pairType), isVararg = true)),
        ).withStaticOwner()
        val targets = VarargOverloadDisambiguation.targetNames(listOf(byHandler, byPair))
        withClue("targets was: $targets") { targets shouldHaveSize 2 }
        targets.values.toSet() shouldHaveSize 2
        targets[VarargOverloadDisambiguation.keyOf(byHandler)] shouldEqual $$"routes$vararg$RoutingHttpHandler"
        targets[VarargOverloadDisambiguation.keyOf(byPair)] shouldEqual $$"routes$vararg$Pair"
    }

    @Test
    fun `targetNames is independent of declaration order`() {
        val handlerType = Scala3TypeRef(pkg, NES("RoutingHttpHandler"))
        val pairType = Scala3TypeRef(NES("kotlin"), NES("Pair"))
        val stringType = Scala3TypeRef.STRING
        val byHandler = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = listOf(Scala3Param(NES("handlers"), Scala3TypeRef.array(handlerType), isVararg = true)),
        ).withStaticOwner()
        val byPair = Scala3DefDef(
            name = NES("routes"),
            returnType = handlerType,
            params = listOf(Scala3Param(NES("pairs"), Scala3TypeRef.array(pairType), isVararg = true)),
        ).withStaticOwner()
        val unrelated = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(NES("parts"), Scala3TypeRef.array(stringType), isVararg = true)),
        ).withStaticOwner()
        val forward = VarargOverloadDisambiguation.targetNames(listOf(unrelated, byHandler, byPair))
        val shuffled = VarargOverloadDisambiguation.targetNames(listOf(byPair, unrelated, byHandler))
        val reversed = VarargOverloadDisambiguation.targetNames(listOf(byPair, byHandler, unrelated))
        shuffled shouldEqual forward
        reversed shouldEqual forward
    }

    @Test
    fun `two colliding overloads whose vararg element simple names are equal decline -- empty map for that group`() {
        val boxA = Scala3TypeRef(NES("a"), NES("Box"))
        val boxB = Scala3TypeRef(NES("b"), NES("Box"))
        val returnType = Scala3TypeRef.INT
        val first = Scala3DefDef(
            name = NES("pack"),
            returnType = returnType,
            params = listOf(Scala3Param(NES("xs"), Scala3TypeRef.array(boxA), isVararg = true)),
        ).withStaticOwner()
        val second = Scala3DefDef(
            name = NES("pack"),
            returnType = returnType,
            params = listOf(Scala3Param(NES("ys"), Scala3TypeRef.array(boxB), isVararg = true)),
        ).withStaticOwner()
        VarargOverloadDisambiguation.targetNames(listOf(first, second)).shouldBeEmpty()
    }

    @Test
    fun `a proposed target name colliding with an existing sibling method name declines -- empty map for that group`() {
        val stringType = Scala3TypeRef.STRING
        val byString = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = listOf(Scala3Param(NES("xs"), Scala3TypeRef.array(stringType), isVararg = true)),
        ).withStaticOwner()
        val byInteger = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = listOf(
                Scala3Param(NES("ys"), Scala3TypeRef.array(Scala3TypeRef.INTEGER), isVararg = true),
            ),
        ).withStaticOwner()
        // A sibling declaration already named exactly what "merge" would be disambiguated to.
        val collidingSibling = Scala3DefDef(
            name = NES($$"merge$vararg$String"),
            returnType = Scala3TypeRef.INT,
        ).withStaticOwner()
        val targets = VarargOverloadDisambiguation.targetNames(listOf(byString, byInteger, collidingSibling))
        targets.shouldBeEmpty()
    }

    @Test
    fun `a non-vararg def sharing a name and descriptor with a vararg def is never itself renamed`() {
        val stringType = Scala3TypeRef.STRING
        val seqType = Scala3TypeRef.SCALA_IMMUTABLE_SEQ
        // A hand-built non-vararg def whose own params ALREADY use the Seq shape directly -- its facade
        // descriptor collides with the vararg overload's Seq-shaped facade descriptor by construction.
        val nonVarargSeq = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("xs"), seqType)],
        ).withStaticOwner()
        val vararg = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("xs"), Scala3TypeRef.array(stringType), isVararg = true)],
        ).withStaticOwner()
        val targets = VarargOverloadDisambiguation.targetNames([nonVarargSeq, vararg])
        targets.keys.filter { it == VarargOverloadDisambiguation.keyOf(nonVarargSeq) }.shouldBeEmpty()
    }

    @Test
    fun `keyOf is equal for structurally identical defs and differs across a vararg element type change`() {
        val stringType = Scala3TypeRef.STRING
        val integerType = Scala3TypeRef.INTEGER
        val byString = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("xs"), Scala3TypeRef.array(stringType), isVararg = true)],
        ).withStaticOwner()
        val byStringAgain = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("xs"), Scala3TypeRef.array(stringType), isVararg = true)],
        ).withStaticOwner()
        val byInteger = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("ys"), Scala3TypeRef.array(integerType), isVararg = true)],
        ).withStaticOwner()
        VarargOverloadDisambiguation.keyOf(byStringAgain) shouldEqual VarargOverloadDisambiguation.keyOf(byString)
        VarargOverloadDisambiguation.keyOf(byString) shouldNotEqual VarargOverloadDisambiguation.keyOf(byInteger)
    }

    private fun facadeUnit(methods: List<Scala3DefDef>): Scala3SourceUnit {
        val objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Target$package"),
            isSynthetic = true,
            methods = methods,
            jvmFacadeInternalName = JvmInternalName("kettle/sample/TargetKt"),
        )
        return Scala3ObjectUnit(pkg, NES($$"Target$package"), objectDef = objectDef)
    }

    /** Byte occurrences of [tag] in [bytes] -- a coarse structural signal, not a full TASTY decode; the
     *  authoritative round-trip proof is [TargetNameAcceptanceTest] against a real `dotc`. */
    private fun tagOccurrences(bytes: ByteArray, tag: Int): Int = bytes.count { (it.toInt() and 0xFF) == tag }

    @Test
    fun `a facade with no colliding vararg overloads pickles no targetName ANNOTATION at all -- Scala3TreePickler`() {
        val echo = Scala3DefDef(
            name = NES("echo"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("parts"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true)],
        ).withStaticOwner()
        val unit = facadeUnit([echo])
        VarargOverloadDisambiguation.targetNames(unit.objectDef.shouldNotBeNull().methods).shouldBeEmpty()

        // Pickling is a pure function of the unit -- two independent runs must agree byte-for-byte.
        // Structurally, defDef's own `annotations` slot is `plain(ByteArray(0))` whenever the shared
        // decision assigns this def no target name (the case here), so it contributes zero extra bytes --
        // the mechanism this task adds is a true no-op for a facade with no vararg collision.
        val first = Scala3TreePickler(NameTableWriter()).pickle(unit)
        val second = Scala3TreePickler(NameTableWriter()).pickle(unit)
        second.toList() shouldEqual first.toList()
        tagOccurrences(first, TastyFormat.ANNOTATION()) shouldEqual 0
    }

    @Test
    fun `two colliding vararg overloads pickle a real targetName ANNOTATION carrying each disambiguated name`() {
        val stringType = Scala3TypeRef.STRING
        val integerType = Scala3TypeRef.INTEGER
        val byString = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("xs"), Scala3TypeRef.array(stringType), isVararg = true)],
        ).withStaticOwner()
        val byInteger = Scala3DefDef(
            name = NES("merge"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("ys"), Scala3TypeRef.array(integerType), isVararg = true)],
        ).withStaticOwner()
        val unit = facadeUnit([byString, byInteger])
        val targets = VarargOverloadDisambiguation.targetNames(unit.objectDef.shouldNotBeNull().methods)
        withClue("targets was: $targets") { targets shouldHaveSize 2 }

        val names = NameTableWriter()
        val asts = Scala3TreePickler(names).pickle(unit)

        withClue(
            "expected one ANNOTATION per overload",
        ) {
            tagOccurrences(asts, TastyFormat.ANNOTATION()) shouldBeGreaterThanOrEqualTo 2
        }
        withClue(
            "expected one STRINGconst per overload",
        ) {
            tagOccurrences(asts, TastyFormat.STRINGconst()) shouldBeGreaterThanOrEqualTo 2
        }

        // Every disambiguated name must already be interned by pickling itself -- re-requesting it now must
        // not grow the table.
        for (expectedName in targets.values) {
            val sizeBefore = names.size
            names.utf8(expectedName)
            withClue("'$expectedName' should already be interned by pickling") { names.size shouldEqual sizeBefore }
        }
    }

    @Test
    fun `a multi-bound type parameter erases to its Scala erasure on the facade and to its first bound on the host`() {
        val comparable = Scala3TypeRef(NES("java.lang"), NES("Comparable"))
        val serializable = Scala3TypeRef(NES("java.io"), NES("Serializable"))
        val t = Scala3TypeRef.typeParam(NES("T"))
        val def = Scala3DefDef(
            name = NES("pick"),
            returnType = t,
            typeParams = [
                Scala3TypeParam(
                    NES("T"),
                    upperBound = comparable,
                    additionalUpperBounds = [serializable],
                    scalaErasure = serializable,
                ),
            ],
            params = [Scala3Param(NES("a"), t)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/PickKt"),
        )

        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def).shouldNotBeNull()

        descriptors.facade shouldEqual Descriptor("(Ljava/io/Serializable;)Ljava/io/Serializable;")
        descriptors.host shouldEqual Descriptor("(Ljava/lang/Comparable;)Ljava/lang/Comparable;")
    }
}
