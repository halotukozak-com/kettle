package halotukozak.kettle.plugin.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class LookupMatchersTest {
    private val classes = mapOf("a/Foo" to 1, "a/Bar" to 2)
    private val sites = ["INVOKEVIRTUAL a/Foo.load (I)V", "INVOKESTATIC a/Bar.get ()I"]

    @Test
    fun `shouldHaveValueFor returns the value of a present key`() {
        classes shouldHaveValueFor "a/Bar" shouldEqual 2
    }

    @Test
    fun `shouldHaveValueFor fails and lists the keys`() {
        val failure = shouldThrow<AssertionError> { classes shouldHaveValueFor "a/Baz" }
        failure.message shouldEqual "expected a value for key a/Baz but the keys were:\na/Foo\na/Bar"
    }

    @Test
    fun `shouldHaveEntryEndingWith passes when an entry has the suffix`() {
        sites shouldHaveEntryEndingWith ".get ()I"
    }

    @Test
    fun `shouldHaveEntryEndingWith fails and lists the entries`() {
        val failure = shouldThrow<AssertionError> { sites shouldHaveEntryEndingWith ".get (I)I" }
        failure.message shouldEqual
            "expected an entry ending with \".get (I)I\" but none of 2 entries did:\n" +
            "INVOKEVIRTUAL a/Foo.load (I)V\nINVOKESTATIC a/Bar.get ()I"
    }

    @Test
    fun `shouldHaveSingleEntryContaining returns the only matching entry`() {
        sites shouldHaveSingleEntryContaining "Bar.get" shouldEqual "INVOKESTATIC a/Bar.get ()I"
    }

    @Test
    fun `shouldHaveSingleEntryContaining fails when none or several entries match`() {
        val none = shouldThrow<AssertionError> { sites shouldHaveSingleEntryContaining "Baz" }
        none.message shouldEqual
            "expected exactly one entry containing \"Baz\" but found 0 among:\n" +
            "INVOKEVIRTUAL a/Foo.load (I)V\nINVOKESTATIC a/Bar.get ()I"
        val several = shouldThrow<AssertionError> { sites shouldHaveSingleEntryContaining "a/" }
        several.message shouldEqual
            "expected exactly one entry containing \"a/\" but found 2 among:\n" +
            "INVOKEVIRTUAL a/Foo.load (I)V\nINVOKESTATIC a/Bar.get ()I"
    }
}
