package halotukozak.kettle.plugin.compat

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import java.util.ServiceLoader

class KettleCompatsTest {
    private fun factory(minVersion: CompilerVersion) = object : KettleCompat.Factory {
        override val minVersion: CompilerVersion = minVersion

        override fun create(): KettleCompat = error("not used")
    }

    private val loaded = ServiceLoader.load(KettleCompat.Factory::class.java).toList()

    private fun band(version: String): String {
        val parsed = CompilerVersion.parse(version).shouldNotBeNull()
        return KettleCompats.resolve(parsed, loaded)::class.java.enclosingClass.simpleName
    }

    @Test
    fun `versions read as their release numbers whatever follows`() {
        CompilerVersion.parse("2.3.21") shouldEqual CompilerVersion(2, 3, 21)
        CompilerVersion.parse("2.5.0-Beta2") shouldEqual CompilerVersion(2, 5, 0)
        CompilerVersion.parse("2.4.20-dev-1234") shouldEqual CompilerVersion(2, 4, 20)
        CompilerVersion.parse("2.2") shouldEqual CompilerVersion(2, 2, 0)
        CompilerVersion.parse("not a version") shouldEqual null
    }

    @Test
    fun `a version takes the newest factory it reaches`() {
        val factories = listOf(CompilerVersion(2, 0, 0), CompilerVersion(2, 3, 0), CompilerVersion(2, 4, 0))
            .map(::factory)
        KettleCompats.resolve(CompilerVersion(2, 2, 21), factories).minVersion shouldEqual CompilerVersion(2, 0, 0)
        KettleCompats.resolve(CompilerVersion(2, 3, 0), factories).minVersion shouldEqual CompilerVersion(2, 3, 0)
        KettleCompats.resolve(CompilerVersion(2, 3, 99), factories).minVersion shouldEqual CompilerVersion(2, 3, 0)
        KettleCompats.resolve(CompilerVersion(2, 9, 0), factories).minVersion shouldEqual CompilerVersion(2, 4, 0)
    }

    @Test
    fun `the order the factories are listed in does not matter`() {
        val factories = listOf(CompilerVersion(2, 4, 0), CompilerVersion(2, 0, 0), CompilerVersion(2, 3, 0))
            .map(::factory)
        KettleCompats.resolve(CompilerVersion(2, 3, 5), factories).minVersion shouldEqual CompilerVersion(2, 3, 0)
    }

    @Test
    fun `a version older than every factory is refused naming the oldest supported`() {
        val message = shouldThrow<IllegalStateException> {
            KettleCompats.resolve(CompilerVersion(1, 9, 25), listOf(factory(CompilerVersion(2, 0, 0))))
        }.message.orEmpty()
        message shouldContain "supports Kotlin 2.0.0 and newer"
        message shouldContain "1.9.25"
    }

    @Test
    fun `every shipped factory is registered and each Kotlin line gets its own band`() {
        loaded.map { it.minVersion }.sorted() shouldEqual listOf(
            CompilerVersion(2, 0, 0),
            CompilerVersion(2, 3, 0),
            CompilerVersion(2, 4, 0),
            CompilerVersion(2, 5, 0),
        )
        band("2.0.21") shouldEqual "K20Compat"
        band("2.1.21") shouldEqual "K20Compat"
        band("2.2.21") shouldEqual "K20Compat"
        band("2.3.21") shouldEqual "K23Compat"
        band("2.4.21") shouldEqual "K24Compat"
        band("2.4.99") shouldEqual "K24Compat"
        band("2.5.0") shouldEqual "CurrentCompat"
        band("2.5.0-Beta2") shouldEqual "CurrentCompat"
    }
}
