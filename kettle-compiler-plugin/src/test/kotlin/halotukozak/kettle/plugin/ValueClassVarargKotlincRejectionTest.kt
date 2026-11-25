package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleCompilation
import halotukozak.kettle.plugin.support.shouldCompile
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldContainIgnoringCase
import org.junit.jupiter.api.Test

/**
 * The pinned kotlinc refuses a vararg of a value class before any plugin runs, so the mapper never sees one.
 * The controls show the refusal is caused by the vararg and not by the value class.
 */
class ValueClassVarargKotlincRejectionTest {
    private val valueClass = "package demo\n@JvmInline value class UserId(val raw: Int)"

    @Test
    fun `kotlinc rejects a vararg of a value class`() {
        val result = KettleCompilation.compile(
            "VarargVc.kt" to "$valueClass\nfun count(vararg ids: UserId): Int = ids.size\n",
        )
        result.success shouldEqual false
        result.messages shouldContainIgnoringCase "vararg parameter type"
        result.messages shouldContain "UserId"
    }

    @Test
    fun `an array of the same value class compiles`() {
        KettleCompilation
            .compile(
                "ArrayVc.kt" to "$valueClass\nfun count(ids: Array<UserId>): Int = ids.size\n",
            ).shouldCompile()
    }

    @Test
    fun `a vararg of a non value class element compiles`() {
        KettleCompilation
            .compile(
                "VarargInt.kt" to "package demo\nfun count(vararg ids: Int): Int = ids.size\n",
            ).shouldCompile()
    }
}
