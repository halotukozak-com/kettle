package dev.kettle.model.scala3

import dev.kettle.model.scala3.JvmErasure.descriptorOf
import dev.kettle.util.Name
import dev.kettle.util.invoke
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Pins the one piece of [JvmErasure] both its callers rely on but neither tests by itself: `hostAliases`
 * is consulted ahead of the ordinary primitive/reference tables, and is forwarded through alias expansion
 * -- kettle-tasty-emitter's `JvmDescriptors` is the only caller that ever passes a non-empty one (its
 * `kotlincHost` flag). [JvmErasureBoundsTest] and kettle-tasty-emitter's own `JvmDescriptorsTest` already
 * pin the ordinary (empty-hostAliases) erasure table row by row.
 */
class JvmErasureTest {
    @Test
    fun `hostAliases overrides the ordinary reference-alias table`() {
        val nothing = Scala3TypeRef.NOTHING
        assertEquals(
            Name("Lscala/runtime/Nothing$;"),
            descriptorOf(nothing, emptyMap(), emptyMap()),
        )
        assertEquals(
            Name("Ljava/lang/Void;"),
            descriptorOf(nothing, emptyMap(), mapOf(Name("scala.Nothing") to Name("Ljava/lang/Void;"))),
        )
    }

    @Test
    fun `hostAliases is forwarded through alias expansion`() {
        val aliasToNothing = Scala3TypeRef(Name("p"), Name("Never"), aliasExpansion = Scala3TypeRef.NOTHING)
        assertEquals(
            Name("Ljava/lang/Void;"),
            descriptorOf(aliasToNothing, emptyMap(), mapOf(Name("scala.Nothing") to Name("Ljava/lang/Void;"))),
        )
    }

    @Test
    fun `a row hostAliases does not name falls through to the ordinary tables unchanged`() {
        assertEquals(
            Name("Lscala/runtime/Null$;"),
            descriptorOf(
                Scala3TypeRef.NULL,
                emptyMap(),
                mapOf(Name("scala.Nothing") to Name("Ljava/lang/Void;")),
            ),
        )
    }
}
