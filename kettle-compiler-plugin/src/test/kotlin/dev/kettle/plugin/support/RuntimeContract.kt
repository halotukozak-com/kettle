package dev.kettle.plugin.support

import dev.kettle.testkit.ClassFacts
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.MemberRef
import dev.kettle.testkit.RefKind
import org.objectweb.asm.Type
import java.nio.file.Path

/**
 * The exact JVM member set real scalac requires from Kettle-emitted `Point`/`Color` — frozen from a real
 * scalac compile of [CONSUMER_SOURCE] against real Kettle TASTY output (`RuntimeContractGroundTruthTest`).
 *
 * Shared by 04-11/04-12/04-13: [missingFrom] is the reusable gap probe those plans drive to zero.
 */
object RuntimeContract {
    const val PACKAGE_PREFIX: String = "kettle/sample/"

    /** The Kotlin fixture sources every runtime-contract test compiles. */
    //language=kotlin
    val POINT_SOURCE: Pair<String, String> =
        "Point.kt" to
            """
            package kettle.sample

            data class Point(val x: Int, val y: Int)
            """.trimIndent()

    //language=kotlin
    val COLOR_SOURCE: Pair<String, String> =
        "Color.kt" to
            """
            package kettle.sample

            enum class Color { RED, GREEN, BLUE }
            """.trimIndent()

    /** The Scala 3 consumer whose emitted references DEFINE the contract. */
    //language=Scala
    val CONSUMER_SOURCE: String =
        """
        package kettle.consumer
        import kettle.sample.*

        object Consumer:
          def run: String =
            val p = Point(1, 2)
            val r = p.copy(3, 4)
            val eq = p == Point(1, 2)
            val h = p.hashCode()
            val s = p.toString()
            val a = p.x + p.y
            val arity = p.productArity
            val pe = p.productElement(0)
            val pen = p.productElementName(1)
            val pp = p.productPrefix
            val ce = p.canEqual(p)
            val d = p match { case Point(x, y) => x + y }
            val c: Color = Color.RED
            val cs = Color.values.length
            val cv = Color.valueOf("GREEN")
            val co = c.ordinal
            val cf = Color.fromOrdinal(2)
            val m = c match { case Color.RED => "r"; case Color.GREEN => "g"; case Color.BLUE => "b" }
            val mp = summon[scala.deriving.Mirror.ProductOf[Point]]
            val fp = mp.fromProduct(Tuple2(7, 8))
            s"${'$'}r ${'$'}eq ${'$'}h ${'$'}s ${'$'}a ${'$'}arity ${'$'}pe ${'$'}pen ${'$'}pp ${'$'}ce ${'$'}d ${'$'}c ${'$'}cs ${'$'}cv ${'$'}co ${'$'}cf ${'$'}m ${'$'}fp"
        """.trimIndent()

    /**
     * Frozen: exactly what real scalac emits against Kettle's TASTY, measured by
     * `RuntimeContractGroundTruthTest`. See that test's own KDoc for how this was filled in.
     *
     * NOTE (measurement finding, see SUMMARY): `p match { case Point(x, y) => ... }` in
     * [CONSUMER_SOURCE] was observed to compile to `_1()I`/`_2()I` calls on SOME real-pipeline runs and
     * to skip them entirely on OTHERS, with byte-for-byte identical Kotlin/Scala source across runs.
     * Per this plan's own measurement methodology, the unstable members are excluded here (the safe
     * intersection) rather than silently included/branched -- 04-11/04-12 must not assume `_1`/`_2` are
     * exercised by every real consumer's pattern match, only that the case class DECLARES them (already
     * covered by `NativeScalaRuntimeShapeTest`).
     */
    val REQUIRED: Set<MemberRef> =
        setOf(
            MemberRef(RefKind.FIELD, "kettle/sample/Point$", "MODULE$", "Lkettle/sample/Point$;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point$", "apply", "(II)Lkettle/sample/Point;"),
            MemberRef(
                RefKind.METHOD,
                "kettle/sample/Point$",
                "unapply",
                "(Lkettle/sample/Point;)Lkettle/sample/Point;",
            ),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "x", "()I"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "y", "()I"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "copy", "(II)Lkettle/sample/Point;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "hashCode", "()I"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "toString", "()Ljava/lang/String;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "canEqual", "(Ljava/lang/Object;)Z"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "productArity", "()I"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "productElement", "(I)Ljava/lang/Object;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "productElementName", "(I)Ljava/lang/String;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Point", "productPrefix", "()Ljava/lang/String;"),
            MemberRef(RefKind.FIELD, "kettle/sample/Color$", "MODULE$", "Lkettle/sample/Color$;"),
            MemberRef(RefKind.FIELD, "kettle/sample/Color$", "RED", "Lkettle/sample/Color;"),
            MemberRef(RefKind.FIELD, "kettle/sample/Color$", "GREEN", "Lkettle/sample/Color;"),
            MemberRef(RefKind.FIELD, "kettle/sample/Color$", "BLUE", "Lkettle/sample/Color;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Color$", "values", "()[Lkettle/sample/Color;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Color$", "valueOf", "(Ljava/lang/String;)Lkettle/sample/Color;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Color$", "fromOrdinal", "(I)Lkettle/sample/Color;"),
            MemberRef(RefKind.METHOD, "kettle/sample/Color", "ordinal", "()I"),
        )

    /** Contract entries that the class files under [classesDir] do NOT provide. */
    fun missingFrom(classesDir: Path): Set<MemberRef> {
        val declared = ClassFileFacts.readAll(classesDir)
        return REQUIRED.filterNot { ref -> isProvided(ref, declared) }.toSet()
    }

    private fun isProvided(
        ref: MemberRef,
        declared: Map<String, ClassFacts>,
    ): Boolean {
        var owner: String? = ref.ownerInternalName
        var facts = declared[owner] ?: return providedByJvmSupertype(ref, owner!!)
        while (true) {
            val found =
                when (ref.kind) {
                    RefKind.FIELD -> facts.hasField(ref.name, ref.descriptor)
                    RefKind.METHOD, RefKind.INTERFACE_METHOD -> facts.hasMethod(ref.name, ref.descriptor)
                }
            if (found) return true
            if (ref.kind == RefKind.FIELD) return false // fields never inherited for this contract's purposes
            val superName = facts.superName ?: return false
            val superFacts = declared[superName]
            if (superFacts == null) {
                return providedByJvmSupertype(ref, superName)
            }
            owner = superName
            facts = superFacts
        }
    }

    /**
     * Falls back to reflection on the test JVM's own classloader for a supertype outside [classesDir]
     * (e.g. `java/lang/Enum`) -- this is what lets `Color.ordinal()I` (final on `java.lang.Enum`) count as
     * provided once `Color` genuinely extends `java.lang.Enum` in the emitted bytecode.
     */
    private fun providedByJvmSupertype(
        ref: MemberRef,
        internalName: String,
    ): Boolean {
        if (ref.kind == RefKind.FIELD) return false
        val binaryName = internalName.replace('/', '.')
        val cls =
            try {
                Class.forName(binaryName)
            } catch (e: ClassNotFoundException) {
                return false
            }
        return cls.declaredMethods.any { method ->
            method.name == ref.name && Type.getMethodDescriptor(method) == ref.descriptor
        }
    }
}
