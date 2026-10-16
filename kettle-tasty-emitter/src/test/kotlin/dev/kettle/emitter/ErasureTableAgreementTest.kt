package dev.kettle.emitter

import dev.kettle.emitter.classfile.JvmDescriptors
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource

/**
 * [JvmDescriptors] (kettle-tasty-emitter) and `dev.kettle.mapper.JvmErasure` (kettle-mapper, `internal` and
 * genuinely unreachable from here at compile time) are a hand-synced duplicate across two modules that
 * cannot see each other. This test is what keeps the two tables in sync; the kotlinc host-only Nothing
 * mapping is deliberately emitter-only and must never leak into the mapper's own copy.
 */
class ErasureTableAgreementTest {

    @Suppress("UNCHECKED_CAST")
    private val jvmErasureDescriptorOf:
        DeepRecursiveFunction<Pair<Scala3TypeRef, Map<String, Scala3TypeRef>>, String> by lazy {
        val cls = Class.forName("dev.kettle.mapper.JvmErasure")
        val instance = cls.getField("INSTANCE").get(null)
        cls.getMethod("getDescriptorOf").invoke(instance)
            as DeepRecursiveFunction<Pair<Scala3TypeRef, Map<String, Scala3TypeRef>>, String>
    }

    @ParameterizedTest
    @MethodSource("agreementTable")
    fun `both scalac-side erasure tables agree row for row`(ref: Scala3TypeRef) {
        assertEquals(JvmDescriptors.descriptorOf(ref), jvmErasureDescriptorOf(ref to emptyMap()))
    }

    @Test
    fun `the kotlinc host-only Nothing mapping exists only on the emitter side`() {
        assertEquals("Lscala/runtime/Nothing\$;", jvmErasureDescriptorOf(Scala3TypeRef.NOTHING to emptyMap()))
        assertEquals("Ljava/lang/Void;", JvmDescriptors.descriptorOf(Scala3TypeRef.NOTHING, kotlincHost = true))
    }

    companion object {
        @JvmStatic
        fun agreementTable(): List<Scala3TypeRef> {
            val either = Scala3TypeRef("arrow.core", "Either")
            val eitherLeft = Scala3TypeRef("", "Left", owner = either)
            val listOfString = Scala3TypeRef("java.util", "List", typeArguments = listOf(Scala3TypeRef.STRING))
            val aliasToString = Scala3TypeRef("p", "Alias", aliasExpansion = Scala3TypeRef.STRING)
            return listOf(
                Scala3TypeRef("scala", "Int"),
                Scala3TypeRef("scala", "Long"),
                Scala3TypeRef("scala", "Short"),
                Scala3TypeRef("scala", "Byte"),
                Scala3TypeRef("scala", "Boolean"),
                Scala3TypeRef("scala", "Char"),
                Scala3TypeRef("scala", "Float"),
                Scala3TypeRef("scala", "Double"),
                Scala3TypeRef("scala", "Unit"),
                Scala3TypeRef.ANY,
                Scala3TypeRef("scala", "AnyRef"),
                Scala3TypeRef.OBJECT,
                Scala3TypeRef.NOTHING,
                Scala3TypeRef("scala", "Null"),
                Scala3TypeRef.STRING,
                Scala3TypeRef.array(Scala3TypeRef.STRING),
                Scala3TypeRef.array(Scala3TypeRef.INT),
                Scala3TypeRef.typeParam("T"),
                eitherLeft,
                listOfString,
                aliasToString,
            )
        }
    }
}
