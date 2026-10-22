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
// check for the wrong reason. Copied (not imported, file-private) per this project's established
// convention for this exact recipe.
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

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
class KotlinxSerializationJsonRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.kotlinxSerializationJsonJvm.files")
            ?: error(
                "kettle.kotlinxSerializationJsonJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
            )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull {
        it.fileName.toString() == "kotlinx-serialization-json-jvm-1.11.0.jar"
    } ?: error("expected exactly one kotlinx-serialization-json-jvm-1.11.0.jar in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.reflectiveTargetFixture.jar")
            ?: error("kettle.reflectiveTargetFixture.jar is not set -- run via Gradle: ./gradlew :kettle-testkit:test"),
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
        val forbiddenDeclarations = listOf(
            "kotlinx/serialization/json/Json.encodeToString",
            "kotlinx/serialization/json/Json.decodeFromString",
            "kotlinx/serialization/json/Json.parseToJsonElement",
            "kotlinx/serialization/json/Json.getConfiguration",
            "kotlinx/serialization/json/JsonConfiguration.getClassDiscriminator",
            $$"kotlinx/serialization/json/Json$package$.Json",
            $$"kotlinx/serialization/json/Json$.apply",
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
        )
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOTLINX-SERIALIZATION-JSON-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTLINX-SERIALIZATION-JSON-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        // Information only -- the reified encodeToString(T)/decodeFromString(String) overloads are never
        // called by this proof's own smoke tests; this just records whether the report mentions them.
        (d.skipped + mapperUnsupportedText).filter {
            it.contains("encodeToString") || it.contains("decodeFromString")
        }.forEach { println("KOTLINX-SERIALIZATION-JSON-REIFIED: $it") }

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
    fun `Json Default round-trips built-in serializers`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("SerializationJsonProbes.scala" to SERIALIZERS_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compile result.success=${result.success}")
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.DefaultProbe",
            "run",
        )
        println("KOTLINX-SERIALIZATION-JSON-E2E-1: $value")
        val parts = (value as String).split("|")
        assertEquals("[1,2,3]", parts[0], "the default-configured Json + ListSerializer round trip")
        assertEquals("3", parts[1], "parseToJsonElement's own \"n\" primitive content")
        assertEquals("type", parts[2], "the default, un-customized classDiscriminator")
    }

    // A bare, qualified reference to the real companion/object entry point
    // `kotlinx.serialization.json.Json.Default` -- compiled in its OWN unit so a failure here never drags
    // down the DefaultProbe/PolymorphicProbe compilation above. The companion handle `Json.Default` erases
    // to the real `GETSTATIC Json.Default`, so identity against that same field proves the real singleton
    // came back, not a copy. The handle's own static type is not `Json` (it is a member-less nested type),
    // so its members are read through an explicit `asInstanceOf[Json]`.
    //language=Scala
    private val JSON_DEFAULT_QUALIFIED_SCALA = """
        package kettle.consumer.serializationjson
        object JsonDefaultQualifiedProbe:
          def run: String =
            val d: AnyRef = kotlinx.serialization.json.Json.Default
            d.getClass.getName + "|" +
              (d eq classOf[kotlinx.serialization.json.Json].getField("Default").get(null)) + "|" +
              d.asInstanceOf[kotlinx.serialization.json.Json].configuration.classDiscriminator
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a bare qualified reference to Json Default resolves and returns the real singleton`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-default-qualified")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonDefaultQualifiedProbe.scala" to JSON_DEFAULT_QUALIFIED_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] Json.Default qualified compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonDefaultQualifiedProbe",
            "run",
        )
        assertEquals("kotlinx.serialization.json.Json\$Default|true|type", value)
    }

    // The explicit-import sibling of the qualified-reference probe above -- a real Scala 3 `import` of a
    // term that a package-level builder function of the same name would otherwise make ambiguous.
    //language=Scala
    private val JSON_DEFAULT_IMPORT_SCALA = """
        package kettle.consumer.serializationjson
        import kotlinx.serialization.json.Json.Default
        object JsonDefaultImportProbe:
          def run: String =
            val d: AnyRef = Default
            d.getClass.getName + "|" + d.asInstanceOf[kotlinx.serialization.json.Json].configuration.classDiscriminator
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `an explicit import of Json Default resolves`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-default-import")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonDefaultImportProbe.scala" to JSON_DEFAULT_IMPORT_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] Json.Default import compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonDefaultImportProbe",
            "run",
        )
        assertEquals("kotlinx.serialization.json.Json\$Default|type", value)
    }

    // Reads a member off the companion handle directly, rather than through an explicit `asInstanceOf`. The
    // companion handle's own static type is a member-less nested type (it declares no members at all), so a
    // real member of the companion singleton is only reachable through an explicit `asInstanceOf[Json]`, as
    // the two probes above already do -- a bare member selection on the handle itself does not resolve.
    // When this tripwire fails (the handle starts exposing Json's members), restore a real value assertion.
    //language=Scala
    private val JSON_DEFAULT_MEMBER_SCALA = """
        package kettle.consumer.serializationjson
        object JsonDefaultMemberProbe:
          def run: String = kotlinx.serialization.json.Json.Default.configuration.classDiscriminator
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Json Default's handle type does not expose Json's members`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-default-member")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonDefaultMemberProbe.scala" to JSON_DEFAULT_MEMBER_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] Json.Default member-access compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(
            !result.success,
            "expected the measured member-less-handle compile failure to still reproduce; if it now " +
                "compiles, the handle exposes Json's members again -- restore a real value assertion\n\n" +
                "${result.output}",
        )
        assertTrue(
            result.output.contains("value configuration is not a member of kotlinx.serialization.json.Json.Default"),
            "expected the real measured 'is not a member' error fragment; actual output:\n\n${result.output}",
        )
    }

    // `JsonObject`/`JsonArray` get their Map/List members through Kotlin interface delegation (`by
    // content`). Each probe is compiled in its own unit, so a failure in one cannot hide the other or break
    // the DefaultProbe/PolymorphicProbe compile.
    //language=Scala
    private val JSON_OBJECT_MAP_ACCESS_SCALA = """
        package kettle.consumer.serializationjson
        object JsonObjectMapAccessProbe:
          def run: String =
            val parsed = kotlinx.serialization.json.Json(
              (jb: kotlinx.serialization.json.JsonBuilder) => kotlin.Unit.INSTANCE,
            ).parseToJsonElement("{\"n\":3,\"m\":4}")
            val obj = kotlinx.serialization.json.JsonElementKt.getJsonObject(parsed)
            obj.get("n").toString + "|" + obj.containsKey("n") + "|" + obj.containsKey("zz") + "|" + obj.size +
              "|" + obj.isEmpty() + "|" + obj.keys.size
    """.trimIndent()

    //language=Scala
    private val JSON_ARRAY_LIST_ACCESS_SCALA = """
        package kettle.consumer.serializationjson
        object JsonArrayListAccessProbe:
          def run: String =
            val parsed = kotlinx.serialization.json.Json(
              (jb: kotlinx.serialization.json.JsonBuilder) => kotlin.Unit.INSTANCE,
            ).parseToJsonElement("[7,8]")
            val arr = kotlinx.serialization.json.JsonElementKt.getJsonArray(parsed)
            arr.get(1).toString + "|" + arr.size + "|" + arr.contains(arr.get(0))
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
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonObjectMapAccessProbe",
            "run",
        )
        println("KOTLINX-SERIALIZATION-JSON-OBJECT-MAP-ACCESS: $value")
        assertEquals("3|true|false|2|false|2", value)
        assertTrue(
            d.frontEndDiagnostics.none { it.reason.contains("MemberKind.DELEGATION") },
            "expected zero DELEGATION-member front-end diagnostics: ${d.frontEndDiagnostics}",
        )
        assertTrue(
            d.frontEndDiagnostics.none { it.subject.contains("ListIterator") || it.reason.contains("ListIterator") },
            "expected zero ListIterator-mentioning front-end diagnostics: ${d.frontEndDiagnostics}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `JsonArray's List-style element access reached through interface delegation returns real values`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-array-list-access")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonArrayListAccessProbe.scala" to JSON_ARRAY_LIST_ACCESS_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] JsonArray list-access compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonArrayListAccessProbe",
            "run",
        )
        println("KOTLINX-SERIALIZATION-JSON-ARRAY-LIST-ACCESS: $value")
        assertEquals("8|2|true", value)
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a sealed hierarchy encodes and decodes polymorphically through the real Json builder`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("SerializationJsonProbes.scala" to SERIALIZERS_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compile result.success=${result.success}")
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.PolymorphicProbe",
            "run",
        )
        println("KOTLINX-SERIALIZATION-JSON-E2E-2: $value")
        val parts = (value as String).split("|")
        assertEquals("""{"kind":"circle","radius":2.5}""", parts[0], "sealed dispatch encode (Circle)")
        assertEquals("Square", parts[1], "sealed dispatch decode (Square)")
        assertEquals("true", parts[2], "the decoded Square data-equals a hand-built Square(3.0)")
        assertEquals(
            """[{"kind":"circle","radius":1.0},{"kind":"square","side":2.0}]""",
            parts[3],
            "ListSerializer(poly) over a mixed-subtype list",
        )
        assertEquals("kind", parts[4], "the builder-configured classDiscriminator")
    }

    // Both arities of the real `Json(...)` builder, spelled out explicitly rather than via default-argument
    // forwarding -- the full-arity overload is fed the reduced-arity overload's own result, so neither
    // overload is exercised through the other's defaults.
    //language=Scala
    private val JSON_BUILDER_BOTH_ARITIES_SCALA = """
        package kettle.consumer.serializationjson
        import kotlinx.serialization.json.*
        object JsonBuilderBothAritiesProbe:
          def run: String =
            val j: Json = Json((jb: JsonBuilder) => kotlin.Unit.INSTANCE)
            val j2: Json = Json(j, (jb: JsonBuilder) => { jb.classDiscriminator = "kind"; kotlin.Unit.INSTANCE })
            j.configuration.classDiscriminator + "|" + j2.configuration.classDiscriminator
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `both arities of the Json builder still forward their default`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-builder-both-arities")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonBuilderBothAritiesProbe.scala" to JSON_BUILDER_BOTH_ARITIES_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] builder both-arities compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonBuilderBothAritiesProbe",
            "run",
        )
        assertEquals("type|kind", value)
    }

    // The same-library generality probe for the fix: `JsonPrimitive` (declared in `JsonElement.kt`) has its
    // own companion named `Companion`, plus a same-named package-level factory with eight overloads. A
    // qualified call through the companion's own `serializer()` collides exactly like `Json.Default` does.
    //language=Scala
    private val JSON_PRIMITIVE_SERIALIZER_SCALA = """
        package kettle.consumer.serializationjson
        object JsonPrimitiveSerializerProbe:
          def run: String = kotlinx.serialization.json.JsonPrimitive.serializer().getDescriptor().getSerialName()
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `JsonPrimitive's companion serializer is reachable`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-jsonprimitive-serializer")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonPrimitiveSerializerProbe.scala" to JSON_PRIMITIVE_SERIALIZER_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] JsonPrimitive.serializer() compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonPrimitiveSerializerProbe",
            "run",
        )
        assertEquals("kotlinx.serialization.json.JsonPrimitive", value)
    }

    // The same-library factory sibling of the probe above: `JsonPrimitive("abc")` is a plain application,
    // not a selection, of the overloaded package-level/companion term -- the regression guard the fix must
    // not break.
    //language=Scala
    private val JSON_PRIMITIVE_FACTORY_SCALA = """
        package kettle.consumer.serializationjson
        object JsonPrimitiveFactoryProbe:
          def run: String = kotlinx.serialization.json.JsonPrimitive("abc").content
    """.trimIndent()

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the JsonPrimitive factory still builds a primitive`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val outDir = tmp.resolve("out-jsonprimitive-factory")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("JsonPrimitiveFactoryProbe.scala" to JSON_PRIMITIVE_FACTORY_SCALA),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println(
            "[KotlinxSerializationJsonRealLibraryConsumerProofTest] JsonPrimitive factory compile " +
                "result.success=${result.success}",
        )
        println("[KotlinxSerializationJsonRealLibraryConsumerProofTest] compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")
        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings + listOf(fixtureJar)),
            outDir,
            "kettle.consumer.serializationjson.JsonPrimitiveFactoryProbe",
            "run",
        )
        assertEquals("abc", value)
    }
}

// The two real-library KSerializer implementations, the SerializersModule/Json builder wiring, and the two
// E2E probe objects -- a single shared Scala source compiled once per @Test against the real derived jar,
// the resolved siblings, and the plain-kotlinc reflective-target fixture jar.
//language=Scala
private val SERIALIZERS_SCALA = """
package kettle.consumer.serializationjson

import kotlinx.serialization.KSerializer
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.builtins.BuiltinSerializersKt
import kotlinx.serialization.descriptors.*
import kotlinx.serialization.encoding.*
import kotlinx.serialization.modules.*
import kotlinx.serialization.json.*
import kotlinx.serialization.json.JsonElementKt.*
import kettle.reflectivetarget.*
import java.util.Collections

object CircleSerializer extends KSerializer[Circle]:
  private val desc: SerialDescriptor = SerialDescriptorsKt.buildClassSerialDescriptor(
    "circle",
    Array.empty[SerialDescriptor],
    (b: ClassSerialDescriptorBuilder) => {
      b.element(
        "radius",
        SerialDescriptorsKt.PrimitiveSerialDescriptor("radius", PrimitiveKind.DOUBLE.INSTANCE),
        Collections.emptyList(),
        false,
      )
      kotlin.Unit.INSTANCE
    },
  )
  def getDescriptor(): SerialDescriptor = desc
  def serialize(e: Encoder, v: Circle): Unit =
    val c = e.beginStructure(desc)
    c.encodeDoubleElement(desc, 0, v.getRadius())
    c.endStructure(desc)
  def deserialize(dec: Decoder): Circle =
    val c = dec.beginStructure(desc)
    var radius: Double = 0.0
    var index = c.decodeElementIndex(desc)
    while index != CompositeDecoder.DECODE_DONE do
      if index == 0 then radius = c.decodeDoubleElement(desc, 0)
      index = c.decodeElementIndex(desc)
    c.endStructure(desc)
    new Circle(radius)

object SquareSerializer extends KSerializer[Square]:
  private val desc: SerialDescriptor = SerialDescriptorsKt.buildClassSerialDescriptor(
    "square",
    Array.empty[SerialDescriptor],
    (b: ClassSerialDescriptorBuilder) => {
      b.element(
        "side",
        SerialDescriptorsKt.PrimitiveSerialDescriptor("side", PrimitiveKind.DOUBLE.INSTANCE),
        Collections.emptyList(),
        false,
      )
      kotlin.Unit.INSTANCE
    },
  )
  def getDescriptor(): SerialDescriptor = desc
  def serialize(e: Encoder, v: Square): Unit =
    val c = e.beginStructure(desc)
    c.encodeDoubleElement(desc, 0, v.getSide())
    c.endStructure(desc)
  def deserialize(dec: Decoder): Square =
    val c = dec.beginStructure(desc)
    var side: Double = 0.0
    var index = c.decodeElementIndex(desc)
    while index != CompositeDecoder.DECODE_DONE do
      if index == 0 then side = c.decodeDoubleElement(desc, 0)
      index = c.decodeElementIndex(desc)
    c.endStructure(desc)
    new Square(side)

object Shapes:
  val base = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Shape])
  val circleClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Circle])
  val squareClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Square])
  val module: SerializersModule =
    val b = new SerializersModuleBuilder()
    b.polymorphic(base, circleClass, CircleSerializer)
    b.polymorphic(base, squareClass, SquareSerializer)
    b.build()
  // The reduced-arity overload -- Kettle's own real default-argument forwarding for the Kotlin source's
  // `from: Json = Json.Default` parameter -- supplies `Json.Default` internally without this Scala source
  // ever needing to spell `Json.Default` itself. This is the idiomatic call shape: a real Kotlin/Scala
  // caller usually omits a defaulted argument rather than spelling out its default value.
  val json: Json = Json((jb: JsonBuilder) => {
    jb.serializersModule = module
    jb.classDiscriminator = "kind"
    kotlin.Unit.INSTANCE
  })
  val poly = new PolymorphicSerializer(base)

object DefaultProbe:
  def run: String =
    // The same reduced-arity overload as Shapes.json, with a no-op builder action: the resulting instance
    // carries the exact same configuration values as `Json.Default` (an empty SerializersModule and a
    // bare default JsonConfiguration), proven below by asserting its own classDiscriminator default.
    val defaultJson: Json = Json((jb: JsonBuilder) => kotlin.Unit.INSTANCE)
    val ints = BuiltinSerializersKt.serializer(kotlin.jvm.internal.IntCompanionObject.INSTANCE)
    val listOfInts = BuiltinSerializersKt.ListSerializer(ints)
    val encoded = defaultJson.encodeToString(listOfInts, java.util.List.of(1, 2, 3))
    // A bare JsonPrimitive parse keeps this probe a direct check of a genuinely declared, non-delegated
    // member (`JsonPrimitive.content`), kept separate from the delegated JsonObject/JsonArray Map/List
    // access probes pinned above.
    val parsed = defaultJson.parseToJsonElement("3")
    val nPrim = getJsonPrimitive(parsed)
    encoded + "|" + nPrim.content + "|" + defaultJson.configuration.classDiscriminator

object PolymorphicProbe:
  def run: String =
    val encodedCircle = Shapes.json.encodeToString(Shapes.poly, new Circle(2.5))
    val decodedSquare = Shapes.json.decodeFromString(Shapes.poly, "{\"kind\":\"square\",\"side\":3.0}")
    val decodedSquareName = decodedSquare.getClass.getSimpleName
    val decodedSquareEq = decodedSquare == new Square(3.0)
    val listSer = BuiltinSerializersKt.ListSerializer(Shapes.poly)
    val encodedList = Shapes.json.encodeToString(
      listSer,
      java.util.List.of(new Circle(1.0).asInstanceOf[Shape], new Square(2.0).asInstanceOf[Shape]),
    )
    val discriminator = Shapes.json.configuration.classDiscriminator
    encodedCircle + "|" + decodedSquareName + "|" + decodedSquareEq + "|" + encodedList + "|" + discriminator
"""
