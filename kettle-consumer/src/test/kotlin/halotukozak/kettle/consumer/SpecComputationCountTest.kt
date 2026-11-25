package halotukozak.kettle.consumer

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap

/**
 * Pins how often the runtime-backing spec list of a unit is computed during one derivation: once per unit.
 * The spec function is injected through the internal `assemble` overload and wraps the real
 * `RuntimeBackingSpec.allFor`, so every observed call is a real computation.
 */
class SpecComputationCountTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        withClue("kettle.dataEnumSealedFixture.jar is not set") {
            System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
        },
    )

    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private fun key(unit: Scala3SourceUnit) = "${unit.packageName}.${unit.rootName}"

    @Test
    fun `every unit's backing specs are computed exactly once per derivation`(
        @TempDir tmp: Path,
    ) {
        val calls = ConcurrentHashMap<String, Int>()
        val sizes = ConcurrentHashMap<String, Int>()
        val result = DerivedJarAssembler.assemble(
            plainJar = dataEnumSealedFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
            specsFor = { unit ->
                RuntimeBackingSpec.allFor(unit).also {
                    calls.merge(key(unit), 1, Int::plus)
                    sizes[key(unit)] = it.size
                }
            },
        )
        result.jar.shouldExist()
        calls.keys.shouldNotBeEmpty()
        withClue({ "the fixture must cover units with and without specs: $sizes" }) {
            sizes.values.any { it > 0 } shouldEqual true
            sizes.values.any { it == 0 } shouldEqual true
        }
        withClue({ "calls per unit: $calls" }) {
            calls.values.toSet() shouldEqual setOf(1)
        }
    }

    @Test
    fun `a throwing spec function escapes assemble and no derived jar is produced`(
        @TempDir tmp: Path,
    ) {
        val outJar = tmp.resolve("derived.jar")
        val thrown = shouldThrow<IllegalStateException> {
            DerivedJarAssembler.assemble(
                plainJar = dataEnumSealedFixtureJar,
                classpath = [kotlinStdlibJar],
                workRoot = tmp,
                outJar = outJar,
                specsFor = { error("spec computation failed for ${key(it)}") },
            )
        }
        thrown.message.orEmpty() shouldContain "spec computation failed for"
        outJar.shouldNotExist()
    }
}
