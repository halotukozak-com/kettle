package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.11.0` jar is derived through
 * the REAL production [DerivedJarAssembler] (headline jar only; the `kotlinx-serialization-core-jvm` sibling
 * is classpath-only, never independently derived here). A real Scala 3 consumer under `-Werror` drives
 * discriminator-based sealed-class polymorphic JSON through the derived headline jar via a real
 * `Json(...)` builder with a `SerializersModule` registering `kettle.reflectivetarget.Circle`/`Square` under
 * `PolymorphicSerializer(Shape::class)` -- with two hand-written `KSerializer`s implemented directly in
 * Scala. No Kotlin serialization compiler plugin is applied anywhere in this repository: nothing generates
 * a `.serializer()`/`$serializer` companion for the sealed hierarchy, so the two serializers are written by
 * hand against the library's own fully public, non-reified `KSerializer`/`SerializersModuleBuilder`/
 * `PolymorphicSerializer` API -- this is a deliberate scope decision, not an engine gap.
 */
@Suppress("ktlint:standard:property-naming")
class KotlinxSerializationJsonRealLibraryConsumerProofTest {
    private val files: List<Path> = withClue(
        "kettle.kotlinxSerializationJsonJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.kotlinxSerializationJsonJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = withClue({
        "expected exactly one kotlinx-serialization-json-jvm-1.11.0.jar in the resolved file list: $files"
    }) {
        files.singleOrNull { it.fileName.toString() == "kotlinx-serialization-json-jvm-1.11.0.jar" }.shouldNotBeNull()
    }

    private val siblings: List<Path> = files.filterNot { it == libJar }

    private val fixtureJar: Path = Path.of(
        withClue("kettle.reflectiveTargetFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test") {
            System.getProperty("kettle.reflectiveTargetFixture.jar").shouldNotBeNull()
        },
    )

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. The fixture jar is NOT passed to
     *  [DerivedJarAssembler.assemble]: it is a classpath-only test target, never derived. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotlinx-serialization-json-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine(
                    "[KotlinxSerializationJsonRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}",
                )
                appendLine("[KotlinxSerializationJsonRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotlinxSerializationJsonRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotlinxSerializationJsonRealLibraryConsumerProofTest] fixture jar: $fixtureJar")
                appendLine("[KotlinxSerializationJsonRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotlinxSerializationJsonRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KotlinxSerializationJsonRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinxSerializationJsonRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KotlinxSerializationJsonRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the JSON smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Every headline-jar member the smoke tests (below) call, named by its own OWN fully-qualified
        // owner.member declaration -- scoped per call site, not a bare substring match across the whole
        // skip/unsupported message (a skip about an unrelated member could legitimately mention one of
        // these names as part of ITS OWN unrelated text).
        val forbiddenDeclarations = [
            "kotlinx/serialization/json/Json.encodeToString",
            "kotlinx/serialization/json/Json.decodeFromString",
            "kotlinx/serialization/json/Json.parseToJsonElement",
            "kotlinx/serialization/json/Json.getConfiguration",
            "kotlinx/serialization/json/JsonConfiguration.getClassDiscriminator",
            $$"kotlinx/serialization/json/Json$package$.Json",
            "kotlinx/serialization/json/Json$.apply",
            "kotlinx/serialization/json/JsonBuilder.setSerializersModule",
            "kotlinx/serialization/json/JsonBuilder.setClassDiscriminator",
            $$"kotlinx/serialization/json/JsonElement$package$.getJsonObject",
            $$"kotlinx/serialization/json/JsonElement$package$.getJsonPrimitive",
            "kotlinx/serialization/json/JsonPrimitive.getContent",
            "kotlinx/serialization/json/JsonObject.get",
            "kotlinx/serialization/json/JsonObject.containsKey",
            "kotlinx/serialization/json/JsonObject.getSize",
            "kotlinx/serialization/json/JsonObject.isEmpty",
            "kotlinx/serialization/json/JsonObject.getKeys",
            "kotlinx/serialization/json/JsonArray.get",
            "kotlinx/serialization/json/JsonArray.getSize",
        ]
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOTLINX-SERIALIZATION-JSON-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTLINX-SERIALIZATION-JSON-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        // Information only -- the reified encodeToString(T)/decodeFromString(String) overloads are never
        // called by this proof's own smoke tests; this just records whether the report mentions them.
        (d.skipped + mapperUnsupportedText)
            .filter {
                "encodeToString" in it || "decodeFromString" in it
            }.forEach { println("KOTLINX-SERIALIZATION-JSON-REIFIED: $it") }

        forbiddenDeclarations.forAll { fqn ->
            d.skipped.filter { declarationNameOf(it) == fqn }.shouldBeEmpty()
            mapperUnsupportedText.filter { declarationNameOf(it) == fqn }.shouldBeEmpty()
        }
    }

    // `JsonObject`/`JsonArray` get their Map/List members through Kotlin interface delegation (`by
    // content`). Each probe is compiled in its own unit, so a failure in one cannot hide the other or break
    // the DefaultProbe/PolymorphicProbe compile.
    //language=Scala
    private val JSON_OBJECT_MAP_ACCESS_SCALA = """
        package kettle.consumer.serializationjson
        object JsonObjectMapAccessProbe {
          def run: String = {
            val parsed = kotlinx.serialization.json.Json(
              (jb: kotlinx.serialization.json.JsonBuilder) => (),
            ).parseToJsonElement("{\"n\":3,\"m\":4}")
            val obj = kotlinx.serialization.json.JsonElementKt.getJsonObject(parsed)
            obj.get("n").toString + "|" + obj.containsKey("n") + "|" + obj.containsKey("zz") + "|" + obj.size +
              "|" + obj.isEmpty() + "|" + obj.keys.size
          }
        }
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `JsonObject's Map-style element access reached through interface delegation returns real values`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-object-map-access")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonObjectMapAccessProbe.scala" to JSON_OBJECT_MAP_ACCESS_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] JsonObject map-access compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonObjectMapAccessProbe",
            "run",
        )
        println("KOTLINX-SERIALIZATION-JSON-OBJECT-MAP-ACCESS: $value")
        value shouldBe "3|true|false|2|false|2"
        d.frontEndDiagnostics.filter { "MemberKind.DELEGATION" in it.reason }.shouldBeEmpty()
        d.frontEndDiagnostics.filter { "ListIterator" in it.subject || "ListIterator" in it.reason }.shouldBeEmpty()
    }
}
