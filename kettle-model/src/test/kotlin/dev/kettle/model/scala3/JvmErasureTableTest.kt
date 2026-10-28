package dev.kettle.model.scala3

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Pins the one piece of [JvmErasureTable] both its callers rely on but neither tests by itself:
 * `hostAliases` is consulted ahead of the ordinary primitive/reference tables, and is forwarded through
 * alias expansion -- kettle-tasty-emitter's `JvmDescriptors` is the only caller that ever passes a
 * non-empty one (its `kotlincHost` flag). kettle-mapper's `JvmErasureTest` and kettle-tasty-emitter's own
 * `JvmDescriptorsTest` already pin the ordinary (empty-hostAliases) erasure table row by row through their
 * own thin wrappers.
 */
class JvmErasureTableTest {
    @Test
    fun `hostAliases overrides the ordinary reference-alias table`() {
        val nothing = Scala3TypeRef.NOTHING
        assertEquals(
            "Lscala/runtime/Nothing\$;",
            JvmErasureTable.descriptorOf(Triple(nothing, emptyMap(), emptyMap())),
        )
        assertEquals(
            "Ljava/lang/Void;",
            JvmErasureTable.descriptorOf(Triple(nothing, emptyMap(), mapOf("scala.Nothing" to "Ljava/lang/Void;"))),
        )
    }

    @Test
    fun `hostAliases is forwarded through alias expansion`() {
        val aliasToNothing = Scala3TypeRef("p", "Never", aliasExpansion = Scala3TypeRef.NOTHING)
        assertEquals(
            "Ljava/lang/Void;",
            JvmErasureTable.descriptorOf(
                Triple(aliasToNothing, emptyMap(), mapOf("scala.Nothing" to "Ljava/lang/Void;")),
            ),
        )
    }

    @Test
    fun `a row hostAliases does not name falls through to the ordinary tables unchanged`() {
        assertEquals(
            "Lscala/runtime/Null\$;",
            JvmErasureTable.descriptorOf(
                Triple(Scala3TypeRef("scala", "Null"), emptyMap(), mapOf("scala.Nothing" to "Ljava/lang/Void;")),
            ),
        )
    }
}
