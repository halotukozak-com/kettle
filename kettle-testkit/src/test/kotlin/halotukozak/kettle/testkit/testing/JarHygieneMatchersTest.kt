package halotukozak.kettle.testkit.testing

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class JarHygieneMatchersTest {
    private val plainNames = listOf("kettle/sample/Point.class", "META-INF/MANIFEST.MF")

    @Test
    fun `shouldBeUnsignedJar returns the names when no signature entry is present`() {
        plainNames.shouldBeUnsignedJar() shouldEqual plainNames
    }

    @Test
    fun `shouldBeUnsignedJar fails naming the signature entries`() {
        val names = plainNames + "META-INF/ALIAS.SF" + "META-INF/ALIAS.RSA"

        val error = shouldThrow<AssertionError> { names.shouldBeUnsignedJar() }

        error.message.orEmpty() shouldContain
            "jar should be unsigned but carries signature entries [META-INF/ALIAS.SF, META-INF/ALIAS.RSA]"
    }

    @Test
    fun `shouldBeSingleReleaseJar returns the names when no versioned entry is present`() {
        plainNames.shouldBeSingleReleaseJar() shouldEqual plainNames
    }

    @Test
    fun `shouldBeSingleReleaseJar fails naming the versioned entries`() {
        val names = plainNames + "META-INF/versions/9/kettle/sample/Point.class"

        val error = shouldThrow<AssertionError> { names.shouldBeSingleReleaseJar() }

        error.message.orEmpty() shouldContain
            "jar should be single-release but carries versioned entries " +
            "[META-INF/versions/9/kettle/sample/Point.class]"
    }

    @Test
    fun `shouldBeFreeOfKettleMarkers returns the text when neither marker is present`() {
        "CAFEBABE plain bytes" shouldBeFreeOfKettleMarkers "kettle/sample/Point.class" shouldEqual
            "CAFEBABE plain bytes"
    }

    @Test
    fun `shouldBeFreeOfKettleMarkers fails naming the entry and every marker found`() {
        val error = shouldThrow<AssertionError> {
            "xxTASTYxx halotukozak/kettle/Foo" shouldBeFreeOfKettleMarkers "kettle/sample/Point.class"
        }

        error.message.orEmpty() shouldContain
            "kettle/sample/Point.class should not have been produced by Kettle but its bytes contain " +
            "[TASTY, halotukozak/kettle]"
    }

    @Test
    fun `shouldBeFreeOfKettleMarkers names only the marker that is present`() {
        val error = shouldThrow<AssertionError> { "halotukozak/kettle" shouldBeFreeOfKettleMarkers "a/B.class" }

        error.message.orEmpty() shouldContain
            "a/B.class should not have been produced by Kettle but its bytes contain [halotukozak/kettle]"
    }
}
