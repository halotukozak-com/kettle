package dev.kettle.model.scala3

import dev.kettle.model.scala3.JvmErasure.descriptor
import dev.kettle.util.NES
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
        val aliasToNothing =
            Scala3TypeRef(NES("p"), NES("Never"), aliasExpansion = Scala3TypeRef.NOTHING)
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
        val userArray =
            Scala3TypeRef(NES("com.example"), NES("Array"), typeArguments = [Scala3TypeRef.INT])
        assertEquals(NES("Lcom/example/Array;"), userArray.descriptor())
    }
}
