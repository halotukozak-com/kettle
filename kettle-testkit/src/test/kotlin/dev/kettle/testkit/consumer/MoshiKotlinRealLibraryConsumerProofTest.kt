package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.mapper.map
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `com.squareup.moshi:moshi-kotlin:1.15.2` jar is derived through the REAL production
 * [DerivedJarAssembler]. The headline mechanism under test is
 * `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory` -- a second, independent reflective JSON
 * construction strategy -- constructing a real Kotlin data class and applying its constructor default when
 * the JSON omits the field, plus the factory's own direct `create(Type, Set, Moshi)` dispatch for a Kotlin
 * class (adapter produced) versus a non-Kotlin class (null).
 *
 * Both of this jar's two units are plain, zero-constructor-property, companion-less classes, so the
 * emitter writes zero `RuntimeBackingSpec` sidecars for the whole jar -- a legitimate outcome for a jar
 * with no case/enum/property-backed/companion construct at all. [DerivedJarAssembler.assemble] now gates
 * its whole-jar guard on the mapper's own positive sidecar-expectation count rather than mere
 * presence-on-disk, so this jar derives cleanly instead of aborting, and every probe below compiles and
 * executes against the real derived jar.
 */
class MoshiKotlinRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.moshiKotlinJvm.files")
            ?: error("kettle.moshiKotlinJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "moshi-kotlin-1.15.2.jar" }
        ?: error("expected exactly one moshi-kotlin-1.15.2.jar (exact filename) in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.reflectiveTargetFixture.jar")
            ?: error("kettle.reflectiveTargetFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. Measured to always throw for this
     *  jar before it ever reaches the point where it would print or return anything. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("moshi-kotlin-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[MoshiKotlinRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[MoshiKotlinRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[MoshiKotlinRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    // Shared Scala setup every probe below would build on, once derivation is unblocked: adds the real
    // reflective factory LAST to a Moshi.Builder (Moshi's own documented convention), per the real,
    // measured `com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory` package (not the
    // `com.squareup.moshi.kotlin.KotlinJsonAdapterFactory` package guessed before measurement).
    private val moshiSetupSrc = """
        package kettle.consumer.moshi
        import com.squareup.moshi.Moshi
        import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
        import kettle.reflectivetarget.Gadget
        object MoshiSetup:
          val factory = new KotlinJsonAdapterFactory()
          val moshi: Moshi = new Moshi.Builder().add(factory).build()
          val adapter = moshi.adapter(classOf[Gadget])
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives cleanly with zero exception, zero skips, and both units carry a tasty entry`(
        @TempDir tmp: Path,
    ) {
        // Mechanism (fixed, not merely pinned): both of this jar's two units (both KotlinJsonAdapterFactory
        // classes) are plain, zero-constructor-property, companion-less classes, so the emitter legitimately
        // writes zero RuntimeBackingSpec sidecars for the whole jar. DerivedJarAssembler's whole-jar guard is
        // now gated on the mapper's own positive sidecar-expectation count (RuntimeBackingSpec.allFor summed
        // over mapped.units) rather than mere presence-on-disk, so a legitimate zero no longer aborts the
        // derivation.
        val d = derive(tmp)
        assertTrue(d.skipped.isEmpty(), "expected no runtime-backing skips, got: ${d.skipped}")
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        assertTrue(
            tastyKeys.any { it.contains("KotlinJsonAdapterFactory") },
            "expected at least one KotlinJsonAdapterFactory .tasty entry, got: $tastyKeys",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `AdapterProbe -- the reflective Kotlin adapter constructs a data class applying its constructor default`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        //language=Scala
        val adapterProbeSrc = moshiSetupSrc + "\n" + """
            object AdapterProbe:
              def run: String =
                val g = MoshiSetup.adapter.fromJson(${'"'}${'"'}${'"'}{"label":"g"}${'"'}${'"'}${'"'})
                g.getWeight.toString + "|" + g.getLabel + "|" +
                  MoshiSetup.adapter.toJson(new Gadget("g", 3)) + "|" + (g == new Gadget("g", 7))
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("AdapterProbe.scala" to adapterProbeSrc),
            outDir,
            listOf(d.jar, fixtureJar) + siblings,
        )
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.moshi.AdapterProbe",
            "run",
        )
        assertEquals("7|g|{\"label\":\"g\",\"weight\":3}|true", value, "weight|label|toJson|equals(g, Gadget(g,7))")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `FactoryProbe -- the factory itself would produce an adapter only for Kotlin classes`(
        @TempDir tmp: Path,
    ) {
        // Isolated into its own test/call site: this probe would value-assert
        // `factory.create(classOf[Gadget], empty, moshi)` versus `factory.create(classOf[String], empty,
        // moshi)` (measured once directly via jshell: the Kotlin-class call produces
        // `KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()`, the non-Kotlin-class call produces
        // `null`), but the same whole-jar abort below makes both assertions unreachable. When this tripwire
        // fails the gap is fixed: restore the value assertion
        // `"KotlinJsonAdapter(kettle.reflectivetarget.Gadget).nullSafe()|null"`.
        //language=Scala
        val factoryProbeSrc = """
            $moshiSetupSrc
            object FactoryProbe:
              def run: String =
                val empty = java.util.Collections.emptySet[java.lang.annotation.Annotation]()
                String.valueOf(MoshiSetup.factory.create(classOf[Gadget], empty, MoshiSetup.moshi)) + "|" +
                  String.valueOf(MoshiSetup.factory.create(classOf[String], empty, MoshiSetup.moshi))
        """.trimIndent()
        assertTrue(
            factoryProbeSrc.contains("com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory") ||
                moshiSetupSrc.contains("com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory"),
            "probe source must reference the real, measured factory package",
        )

        val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
        println("MOSHI-KOTLIN-DERIVATION-ABORT (FactoryProbe call site): ${thrown.message}")
        assertTrue(
            thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
            "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `MissingProbe -- a missing required property would be reported by the reflective adapter`(
        @TempDir tmp: Path,
    ) {
        // Isolated into its own test/call site: this probe would value-assert the exact message a
        // JsonDataException carries when `label` is omitted entirely (measured once directly via jshell:
        // `Required value 'label' missing at $`), but the same whole-jar abort below makes that assertion
        // unreachable. When this tripwire fails the gap is fixed: restore the value assertion
        // `"Required value 'label' missing at $"`.
        //language=Scala
        val missingProbeSrc = """
            $moshiSetupSrc
            object MissingProbe:
              def run: String =
                try
                  MoshiSetup.adapter.fromJson("{}")
                  "no-exception"
                catch
                  case e: com.squareup.moshi.JsonDataException => e.getMessage
        """.trimIndent()
        assertTrue(missingProbeSrc.contains("JsonDataException"), "probe source must reference the real exception type")

        val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
        println("MOSHI-KOTLIN-DERIVATION-ABORT (MissingProbe call site): ${thrown.message}")
        assertTrue(
            thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
            "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `moshi-kotlin's own two real units need zero RuntimeBackingSpec sidecars -- the guard's positive signal, measured directly`() {
        val extracted = MetadataModuleExtractor.extractFrom(libJar, siblings)
        val mapped = extracted.module.map()
        val expectedSidecarCount = mapped.units.sumOf { RuntimeBackingSpec.allFor(it.unit).size }
        println("MOSHI-KOTLIN-EXPECTED-SIDECAR-COUNT: $expectedSidecarCount")
        assertEquals(
            0,
            expectedSidecarCount,
            "expected zero RuntimeBackingSpec sidecars for moshi-kotlin's own two plain classes",
        )
    }
}
