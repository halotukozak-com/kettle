package dev.kettle.model.scala3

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
            "Lscala/runtime/Nothing$;",
            JvmErasure.descriptorOf(nothing, emptyMap(), emptyMap()),
        )
        assertEquals(
            "Ljava/lang/Void;",
            JvmErasure.descriptorOf(nothing, emptyMap(), mapOf("scala.Nothing" to "Ljava/lang/Void;")),
        )
    }

    @Test
    fun `hostAliases is forwarded through alias expansion`() {
        val aliasToNothing = Scala3TypeRef("p", "Never", aliasExpansion = Scala3TypeRef.NOTHING)
        assertEquals(
            "Ljava/lang/Void;",
            JvmErasure.descriptorOf(aliasToNothing, emptyMap(), mapOf("scala.Nothing" to "Ljava/lang/Void;")),
        )
    }

    @Test
    fun `a row hostAliases does not name falls through to the ordinary tables unchanged`() {
        assertEquals(
            "Lscala/runtime/Null$;",
            JvmErasure.descriptorOf(
                Scala3TypeRef("scala", "Null"),
                emptyMap(),
                mapOf("scala.Nothing" to "Ljava/lang/Void;"),
            ),
        )
    }
}
