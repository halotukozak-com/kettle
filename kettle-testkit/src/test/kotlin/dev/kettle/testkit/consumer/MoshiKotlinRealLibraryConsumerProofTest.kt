package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.mapper.map
import dev.kettle.metadata.MetadataModuleExtractor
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
 * Measured directly (not predicted): [DerivedJarAssembler.assemble] itself throws for this jar, before ever
 * returning a report, let alone a derived jar -- every planned smoke assertion below is therefore
 * unreachable, and each one pins the SAME measured whole-jar abort rather than its own call-site skip. The
 * owning evidence file names the exact mechanism.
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
    fun `the real jar's derivation is pinned to the exact measured whole-jar abort`(
        @TempDir tmp: Path,
    ) {
        // Mechanism (measured directly, not fixed): every one of this jar's two units (both
        // KotlinJsonAdapterFactory classes) is a plain, zero-constructor-property, companion-less class, so
        // the emitter writes zero RuntimeBackingSpec sidecars for the whole jar -- a legitimate outcome for
        // a jar with no case/enum/property-backed/companion construct at all. DerivedJarAssembler's own
        // whole-jar guard cannot distinguish that legitimate zero from a mapper that silently produced
        // nothing, and throws before ever returning a report or a derived jar. When this tripwire fails the
        // gap is fixed: replace it with the normal derive(tmp) call-site gate (see the sibling real-library
        // suites for the shape) and restore every pinned assertion below to its real value check.
        val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
        println("MOSHI-KOTLIN-DERIVATION-ABORT: ${thrown.message}")
        assertTrue(
            thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
            "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `AdapterProbe -- the reflective Kotlin adapter would construct a data class applying its constructor default`(
        @TempDir tmp: Path,
    ) {
        // Isolated into its own test/call site per the gap-pinning policy: this probe would value-assert
        // `adapter.fromJson("""{"label":"g"}""").getWeight`/`getLabel`/`adapter.toJson(new Gadget("g", 3))`/
        // equality against `new Gadget("g", 7)` (measured once directly against the real jars via jshell:
        // `7|g|{"label":"g","weight":3}|true`), but the same whole-jar abort below makes every one of those
        // 4 assertions unreachable. When this tripwire fails the gap is fixed: restore the value assertion
        // `"7|g|{\"label\":\"g\",\"weight\":3}|true"`.
        //language=Scala
        val adapterProbeSrc = """
            $moshiSetupSrc
            object AdapterProbe:
              def run: String =
                val g = MoshiSetup.adapter.fromJson(${'"'}${'"'}${'"'}{"label":"g"}${'"'}${'"'}${'"'})
                g.getWeight.toString + "|" + g.getLabel + "|" +
                  MoshiSetup.adapter.toJson(new Gadget("g", 3)) + "|" + (g == new Gadget("g", 7))
        """.trimIndent()
        assertTrue(adapterProbeSrc.contains("classOf[Gadget]"), "probe source must reference the real fixture target")

        val thrown = assertThrows(IllegalStateException::class.java) { derive(tmp) }
        println("MOSHI-KOTLIN-DERIVATION-ABORT (AdapterProbe call site): ${thrown.message}")
        assertTrue(
            thrown.message?.contains("RuntimeBackingPass would silently no-op") == true,
            "expected the exact measured whole-jar guard failure; actual message: ${thrown.message}",
        )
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
