package dev.kettle.model.scala3

import dev.kettle.model.scala3.JvmErasure.descriptor
import dev.kettle.model.scala3.JvmErasure.internalNameOf
import dev.kettle.util.NES
import dev.kettle.util.onSmallStack
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Pins two pieces of [JvmErasure] that neither of its callers tests by itself. `hostAliases` is consulted
 * ahead of the ordinary primitive/reference tables and is forwarded through alias expansion --
 * kettle-tasty-emitter's `JvmDescriptors` is the only caller that ever passes a non-empty one (its
 * `kotlincHost` flag). And only `scala.Array` itself erases to a JVM array descriptor: a type from another
 * package that shares the simple name `Array` keeps its own class descriptor. [JvmErasureBoundsTest] and
 * kettle-tasty-emitter's own `JvmDescriptorsTest` already pin the ordinary (empty-hostAliases) erasure
 * table row by row.
 */
class JvmErasureTest {
    @Test
    fun `hostAliases overrides the ordinary reference-alias table`() {
        assertEquals(
            NES("Lscala/runtime/Nothing$;"),
            Scala3TypeRef.NOTHING.descriptor(),
        )
        assertEquals(
            NES("Ljava/lang/Void;"),
            Scala3TypeRef.NOTHING.descriptor(
                emptyMap(),
                mapOf(NES("scala.Nothing") to NES("Ljava/lang/Void;")),
            ),
        )
    }

    @Test
    fun `hostAliases is forwarded through alias expansion`() {
        val aliasToNothing = Scala3TypeRef(NES("p"), NES("Never"), aliasExpansion = Scala3TypeRef.NOTHING)
        assertEquals(
            NES("Ljava/lang/Void;"),
            aliasToNothing.descriptor(
                emptyMap(),
                mapOf(NES("scala.Nothing") to NES("Ljava/lang/Void;")),
            ),
        )
    }

    @Test
    fun `a row hostAliases does not name falls through to the ordinary tables unchanged`() {
        assertEquals(
            NES("Lscala/runtime/Null$;"),
            Scala3TypeRef.NULL.descriptor(
                emptyMap(),
                mapOf(NES("scala.Nothing") to NES("Ljava/lang/Void;")),
            ),
        )
    }

    @Test
    fun `a type named Array outside package scala erases to its own class descriptor`() {
        val userArray = Scala3TypeRef(NES("com.example"), NES("Array"), typeArguments = [Scala3TypeRef.INT])
        assertEquals(NES("Lcom/example/Array;"), userArray.descriptor())
    }

    // --- internalNameOf, every Scala3TypeRef shape ---

    @Test
    fun `internalNameOf for a top-level ref is the slash-joined package and simple name`() {
        val ref = Scala3TypeRef(NES("java.util"), NES("List"))
        assertEquals(NES("java/util/List"), JvmErasure.internalNameOf(ref))
    }

    @Test
    fun `internalNameOf for a two-level nested ref dollar-joins through the owner chain`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        assertEquals(NES($$"a/b/Root$Mid$Leaf"), JvmErasure.internalNameOf(leaf))
    }

    @Test
    fun `internalNameOf for an alias ref is its expansion's internal name`() {
        val alias = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        assertEquals(NES("java/lang/String"), JvmErasure.internalNameOf(alias))
    }

    @Test
    fun `internalNameOf for a type-param ref is the bare name`() {
        assertEquals(NES("T"), JvmErasure.internalNameOf(Scala3TypeRef.typeParam(NES("T"))))
    }

    // --- descriptor, every Scala3TypeRef shape ---

    @Test
    fun `descriptor for a top-level reference type is its class descriptor`() {
        assertEquals(NES("Ljava/lang/String;"), Scala3TypeRef.STRING.descriptor())
    }

    @Test
    fun `descriptor for a top-level primitive type is its one-letter code`() {
        assertEquals(NES("I"), Scala3TypeRef.INT.descriptor())
    }

    @Test
    fun `descriptor for a two-level nested ref is its dollar-joined class descriptor`() {
        val root = Scala3TypeRef(NES("a.b"), NES("Root"))
        val mid = Scala3TypeRef(null, NES("Mid"), owner = root)
        val leaf = Scala3TypeRef(null, NES("Leaf"), owner = mid)
        assertEquals(NES($$"La/b/Root$Mid$Leaf;"), leaf.descriptor())
    }

    @Test
    fun `descriptor for an alias ref is its expansion's descriptor`() {
        val alias = Scala3TypeRef(NES("p.q"), NES("Str"), aliasExpansion = Scala3TypeRef.STRING)
        assertEquals(NES("Ljava/lang/String;"), alias.descriptor())
    }

    @Test
    fun `descriptor for an unbounded type-param ref falls back to Object`() {
        assertEquals(NES("Ljava/lang/Object;"), Scala3TypeRef.typeParam(NES("T")).descriptor())
    }

    @Test
    fun `descriptor for a bounded type-param ref is the bound's descriptor`() {
        val ref = Scala3TypeRef.typeParam(NES("T"))
        assertEquals(
            NES("Ljava/lang/String;"),
            ref.descriptor(typeParamBounds = mapOf(NES("T") to Scala3TypeRef.STRING)),
        )
    }

    @Test
    fun `descriptor for an applied non-array ref drops its type arguments`() {
        val ref = Scala3TypeRef(NES("java.util"), NES("List"), typeArguments = [Scala3TypeRef.STRING])
        assertEquals(NES("Ljava/util/List;"), ref.descriptor())
    }

    @Test
    fun `descriptor for scala Array keeps its element type as an array descriptor`() {
        assertEquals(NES("[I"), Scala3TypeRef.array(Scala3TypeRef.INT).descriptor())
    }

    @Test
    fun `an array nested two thousand levels deep still erases`() {
        val depth = 2_000
        val nested = (1..depth).fold(Scala3TypeRef.INT) { element, _ -> Scala3TypeRef.array(element) }
        assertEquals(NES("[".repeat(depth) + "I"), nested.descriptor())
    }

    @Test
    fun `descriptor follows an array element chain 20000 deep on a 256 KiB stack`() {
        val ref = (1..DEPTH).fold(Scala3TypeRef.INT) { element, _ ->
            Scala3TypeRef(NES("scala"), NES("Array"), typeArguments = [element])
        }
        onSmallStack(STACK_BYTES) {
            assertEquals("[".repeat(DEPTH) + "I", ref.descriptor().toString())
        }
    }

    @Test
    fun `internalNameOf follows an owner chain 20000 deep on a 256 KiB stack`() {
        val ref = (1..DEPTH).fold(Scala3TypeRef(NES("p"), NES("Root"))) { owner, _ ->
            Scala3TypeRef.Nested(owner, NES("a"))
        }
        onSmallStack(STACK_BYTES) {
            assertEquals("p/Root" + "\$a".repeat(DEPTH), internalNameOf(ref).toString())
        }
    }
}

private const val STACK_BYTES = 262144L
private const val DEPTH = 20000
