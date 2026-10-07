package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

// A `skipped`/rendered-`mapperUnsupported` message's own fully-qualified owner.member declaration -- the
// leading `kettle: <fqn>.<member>` prefix before the first space (e.g.
// `"kettle: a/b/C$package$.foo expected ..."` -> `"a/b/C$package$.foo"`). Falls back to the whole message
// if it does not match that shape, so an unexpected message shape never silently passes a forbidden-term
// check for the wrong reason. The same recipe AtomicfuRealLibraryConsumerProofTest.kt uses -- copied (not
// imported, file-private in that file too) per this project's own established convention for this exact
// recipe.
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * KMP-06, real library 2/3: the real, unmodified `org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0`
 * jar is derived through the REAL production [DerivedJarAssembler], compiled against by a real Scala 3
 * consumer under `-Werror`, and executed on a real JVM. Exercises a real, two-part multifile
 * `SerializersKt` facade (`SerializersKt__SerializersKt` = common half, `SerializersKt__SerializersJvmKt` =
 * jvm half) calling one member from EACH half, plus `PrimitiveSerialDescriptor` and `ListSerializer` -- a
 * second real-library MULTIFILE-01/02 data point beyond `kotlinx-datetime` ([KotlinxDatetimeConsumerProofTest]).
 *
 * This library's own `actual` surface (`kotlinx/serialization/internal/Platform_commonKt`, the dotted
 * `.common.kt` facade) is entirely `internal actual fun`s, not Scala-facing -- this proof shows the
 * library's PUBLIC API derives unaffected by that dotted unit's presence, not that its own `actual`
 * members are individually exercised; see the evidence file's own "honest scope" note.
 */
class SerializationCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.kotlinxSerializationCoreJvm.files")
            ?: error(
                "kettle.kotlinxSerializationCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
            )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull {
        it.fileName.toString().startsWith("kotlinx-serialization-core-jvm")
    } ?: error("expected exactly one kotlinx-serialization-core-jvm-*.jar in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotlinx-serialization-core-jvm-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[SerializationCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[SerializationCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[SerializationCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[SerializationCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[SerializationCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[SerializationCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[SerializationCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[SerializationCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and merges the multifile SerializersKt facade`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys
        val mergedFacadeKey = $$"kotlinx/serialization/SerializersKt$package.tasty"
        println("KMP-06-SERIALIZATION-MULTIFILE-TASTY: $mergedFacadeKey")
        assertTrue(
            mergedFacadeKey in tastyKeys,
            "expected exactly one merged $mergedFacadeKey entry (both multifile halves merged); " +
                "all tasty keys=$tastyKeys",
        )

        // Scoped to each entry's OWN fully-qualified owner.member declaration (not a bare member-name
        // match): the real jar genuinely has an UNRELATED `serializer` family on a different facade
        // (`kotlinx/serialization/builtins/BuiltinSerializersKt.serializer(CompanionObject)`, a pre-existing,
        // out-of-scope companion-object-descriptor mismatch) that a bare "mentions 'serializer'" check would
        // wrongly conflate with this plan's own `SerializersKt` multifile targets.
        val forbiddenDeclarations = listOf(
            $$"kotlinx/serialization/SerializersKt$package$.serializer",
            $$"kotlinx/serialization/descriptors/SerialDescriptors$package$.PrimitiveSerialDescriptor",
            $$"kotlinx/serialization/builtins/BuiltinSerializers$package$.ListSerializer",
        )
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KMP-06-SERIALIZATION-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KMP-06-SERIALIZATION-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        forbiddenDeclarations.forEach { fqn ->
            assertTrue(
                d.skipped.none { declarationNameOf(it) == fqn },
                "a skip entry's own declaration is '$fqn': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it) == fqn },
                "an unsupported entry's own declaration is '$fqn': $mapperUnsupportedText",
            )
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer calls both multifile halves and the descriptor builders on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.serialization
            object SerializationProbe:
              def run: String =
                val str = kotlinx.serialization.serializer(classOf[String])
                val kc = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[java.lang.Integer])
                val int = kotlinx.serialization.serializer(kc)()
                val prim = kotlinx.serialization.descriptors.PrimitiveSerialDescriptor("kettle.Id", kotlinx.serialization.descriptors.PrimitiveKind.STRING)
                val list = kotlinx.serialization.builtins.ListSerializer(str)
                // prim.kind.toString is NOT used here: the derived facade backs a nested Kotlin `object`
                // (PrimitiveKind.STRING) with its own Scala-side class whose default toString does not
                // delegate to the real host's SerialKind.toString() override (measured, pre-existing,
                // general -- not expect/actual-specific; see the evidence file's own classification). An
                // identity/equality check against the very same singleton reference is the closest
                // equivalent that still exercises the real PrimitiveKind.STRING object correctly.
                val kindLabel = if prim.kind == kotlinx.serialization.descriptors.PrimitiveKind.STRING then "STRING" else prim.kind.toString
                str.descriptor.serialName + "|" + int.descriptor.serialName + "|" + prim.serialName + "|" + kindLabel + "|" + list.descriptor.serialName
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("SerializationProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[SerializationCoreRealLibraryConsumerProofTest] compile result.success=${result.success}")
        println("[SerializationCoreRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.serialization.SerializationProbe",
            "run",
        )
        println("KMP-06-SERIALIZATION-E2E: $value")
        assertEquals("kotlin.String|kotlin.Int|kettle.Id|STRING|kotlin.collections.ArrayList", value)
    }
}
