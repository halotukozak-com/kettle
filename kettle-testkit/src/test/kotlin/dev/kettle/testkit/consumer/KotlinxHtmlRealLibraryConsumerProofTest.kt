package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.jar.JarFile
import java.util.zip.ZipFile

/**
 * A `skipped`/rendered-`mapperUnsupported` message's own declaration name. Handles the two shapes measured
 * directly against this library's own real report: (1) `d.skipped`'s own
 * `"kettle: expected <fqn>.<member>$default(<descriptor>), but ...; skipped"` /
 * `"kettle: expected <fqn>.<member>(<descriptor>), but ...; skipped"` shape -- the member name sits right
 * before `$default(`/`(`; (2) `UnsupportedFeature.render()`'s own `"<kind> <Container>.<name>: <description>"`
 * shape (no `"kettle: "` prefix at all) -- the member name sits right before `": "`. Falls back to the
 * message's own first token if neither shape matches, so an unexpected message shape never silently passes a
 * forbidden-term check for the wrong reason.
 */
private fun declarationNameOf(message: String): String {
    if (!message.startsWith("kettle: ")) {
        val beforeColon = message.substringBefore(": ", message)
        val lastToken = beforeColon.substringAfterLast(' ', beforeColon)
        return lastToken.substringAfterLast('.', lastToken)
    }
    val afterPrefix = message.removePrefix("kettle: ")
    val member = Regex($$"""\.([A-Za-z_][\w]*)\$default\(""").find(afterPrefix)
        ?: Regex("""\.([A-Za-z_][\w]*)\(""").find(afterPrefix)
    if (member != null) return member.groupValues[1]
    val firstToken = afterPrefix.substringBefore(' ', afterPrefix)
    return firstToken.substringAfterLast('.', firstToken)
}

/**
 * The real, unmodified `org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0` jar is derived through the REAL
 * production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and
 * executed on a real JVM.
 *
 * Measured directly: every tag name this library declares in more than one of its own source files (`body`,
 * `div`, `p`, and the rest of the near-universal tag set) is co-located into one derived package object --
 * the contributing facade whose name sorts first -- so both the generic `TagConsumer`-receiver overload and
 * the concrete-receiver overload (`FlowContent` for `div`/`p`, `HTML` for `body`) resolve from that single
 * host class, with no dotty TASTY-unpickler toplevel-merge refusal. A hyphenated source file name
 * (`gen-consumer-tags.kt`) backs a derived package-object class sanitized the same way kotlinc sanitizes a
 * hyphenated file name (hyphen to underscore: `Gen_consumer_tagsKt`/`Gen_consumer_tags$package$`), matching
 * the name the compiled caller actually loads. `createHTML` itself (a `stream.kt`-derived, non-hyphenated
 * facade) and `TagConsumer<R>.finalize()` (a plain interface member) are unaffected and genuinely,
 * value-asserted reachable, as are `TagConsumer<R>`'s other plain interface members
 * (`onTagContent(CharSequence)`), both bypassing the extension-function sugar entirely.
 *
 * What still does not work: `html` has two overloads sharing the same leading defaulted `classes` parameter
 * (`html(String,String)`/`html(String,Function1)`) -- a Scala call supplying a block, with `classes` present,
 * omitted, or the block entirely empty, always resolves to the `(String,String)` sibling instead, reported
 * `Found: HTML => Unit; Required: String` (the same default-argument-overload-collision category this
 * report's two `html` entries tag `FIDELITY-01`). The library's own canonical receiver-lambda call shape
 * (`h.body(null) { (b: BODY) => ... }`, two curried argument lists) separately fails: Kettle derives a
 * default-argument function's defaulted trailing parameters as flat-arity overloads sharing ONE combined
 * argument list, never two curried lists, so Scala's own trailing-closure call sugar resolves the first
 * application alone against a shorter exact-arity overload before the intended full-arity one is reached.
 * The single-combined-argument-list call shape (`body(null, (b) => { ... })`) resolves correctly end to end
 * instead; `consumerFixtures/kotlinx-html-*` carries both the working single-list round trips and the
 * still-failing curried-call tripwires.
 *
 * The round-trip proofs for `createHTML`'s defaults, `TagConsumer`'s interface members, and the call-shape
 * gaps live as `consumerFixtures/kotlinx-html-*` folders (see `ConsumerFixtureFactoryTest`); this class keeps
 * only the whole-jar gates, which inspect `derived.skipped`/`mapperUnsupported` internals and the derived
 * jar's own class/`.tasty` layout that the folder-based `ConsumerFixture` format cannot express.
 */
class KotlinxHtmlRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.kotlinxHtmlJvm.files")
            ?: error("kettle.kotlinxHtmlJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "kotlinx-html-jvm-0.12.0.jar" }
        ?: error("expected exactly one kotlinx-html-jvm-0.12.0.jar (exact filename) in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    private fun classBytesFromJar(jar: Path, entry: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
        val zipEntry = zip.getEntry(entry) ?: error("no entry '$entry' in $jar")
        zip.getInputStream(zipEntry).use { it.readBytes() }
    }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotlinx-html-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[KotlinxHtmlRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[KotlinxHtmlRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotlinxHtmlRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotlinxHtmlRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotlinxHtmlRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KotlinxHtmlRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinxHtmlRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KotlinxHtmlRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and the tag-builder smoke call sites' gate matches the measured report exactly`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Every name below must carry no $default-bridge skip: the generic TagConsumer-receiver overload's
        // own bounded type parameter is now erased to its bound, not Object, when the $default descriptor is
        // computed. `html` still carries its own, separately tracked default-argument-overload collision
        // (FIDELITY-01), so it is checked for skips only, not for mapperUnsupported.
        val noSkip = listOf(
            "createHTML", "finalize",
            "html", "body", "div", "p", "htmlObject", "htmlVar",
            "colGroup", "hGroup", "map", "optGroup", "rp", "samp", "sup",
        )
        val noUnsupported = noSkip - "html"
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOTLINX-HTML-SKIPPED: ${d.skipped.size}")
        println("KOTLINX-HTML-UNSUPPORTED: ${d.mapperUnsupported.size}")

        // Scoped to each entry's OWN declaration name, not the whole free-text message -- a skip about an
        // unrelated member could legitimately mention one of these words as part of ITS OWN description
        // without that member itself being the forbidden declaration.
        noSkip.forEach { term ->
            assertTrue(
                d.skipped.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "expected '$term' to carry no skip entry, but one is named '$term': ${d.skipped}",
            )
        }
        noUnsupported.forEach { term ->
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "expected '$term' to carry no mapperUnsupported entry, but one is named '$term': $mapperUnsupportedText",
            )
        }
        val defaultSkips = d.skipped.filter { "kotlinx/html/" in it && "\$default(" in it }
        assertTrue(
            defaultSkips.isEmpty(),
            "expected no kotlinx/html \$default skip at all, found: $defaultSkips",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived jar names package objects like kotlinc and emits each duplicated tag name from one package object`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()

        // Anti-vacuity: a "no hyphen" check over an empty set would pass for the wrong reason.
        val kotlinxHtmlTastyKeys = tastyKeys.filter { it.startsWith("kotlinx/html/") }
        assertTrue(
            kotlinxHtmlTastyKeys.isNotEmpty(),
            "expected at least one kotlinx/html .tasty entry, found none in: $tastyKeys",
        )
        assertTrue(
            kotlinxHtmlTastyKeys.none { '-' in it },
            "expected every kotlinx/html .tasty entry sanitized like kotlinc names a hyphenated file, " +
                "found: ${kotlinxHtmlTastyKeys.filter { '-' in it }}",
        )
        assertTrue(
            "kotlinx/html/Gen_consumer_tags\$package.tasty" in tastyKeys,
            "expected the hyphenated gen-consumer-tags.kt source to back a sanitized package unit, found: $tastyKeys",
        )

        val hostEntry = "kotlinx/html/Gen_consumer_tags\$package\$.class"
        ZipFile(d.jar.toFile()).use { zip ->
            assertTrue(zip.getEntry(hostEntry) != null, "expected jar entry '$hostEntry' to exist in ${d.jar}")
        }

        val packageObjectPattern = Regex($$"""kotlinx/html/[^/]*\$package\$\.class""")
        val packageObjectEntries = JarFile(d.jar.toFile()).use { jar ->
            jar.entries().asSequence().map { it.name }.filter { packageObjectPattern.matches(it) }.toList()
        }
        assertTrue(
            packageObjectEntries.isNotEmpty(),
            "expected at least one kotlinx/html package-object class entry, found none in the derived jar",
        )

        fun hostsOf(methodName: String): List<String> = packageObjectEntries.filter { entry ->
            ClassFileFacts.read(classBytesFromJar(d.jar, entry)).methodSignatures.any { it.startsWith("$methodName(") }
        }

        listOf("body", "div", "p").forEach { tag ->
            val hosts = hostsOf(tag)
            assertEquals(
                listOf(hostEntry),
                hosts,
                "expected '$tag' to be declared by exactly one derived package object, found: $hosts",
            )
        }

        val hostFacts = ClassFileFacts.read(classBytesFromJar(d.jar, hostEntry))
        assertTrue(
            hostFacts.hasMethod(
                "body",
                "(Lkotlinx/html/TagConsumer;Ljava/lang/String;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;",
            ),
            "expected the generic TagConsumer-receiver body overload, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod(
                "body",
                "(Lkotlinx/html/HTML;Ljava/lang/String;Lkotlin/jvm/functions/Function1;)V",
            ),
            "expected the concrete HTML-receiver body overload, declared: ${hostFacts.methodSignatures}",
        )

        // Positive control: the generic TagConsumer-receiver omitted-default overloads of body/div/p are
        // emitted with the receiver erased to its TagConsumer bound, not Object, so the negative skip
        // assertions above cannot pass vacuously.
        assertTrue(
            hostFacts.hasMethod("body", "(Lkotlinx/html/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;"),
            "expected the omitted-block body overload, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("body", "(Lkotlinx/html/TagConsumer;)Ljava/lang/Object;"),
            "expected the omitted-classes-and-block body overload, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("div", "(Lkotlinx/html/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;"),
            "expected the omitted-block div overload, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("div", "(Lkotlinx/html/TagConsumer;)Ljava/lang/Object;"),
            "expected the omitted-classes-and-block div overload, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("p", "(Lkotlinx/html/TagConsumer;Ljava/lang/String;)Ljava/lang/Object;"),
            "expected the omitted-block p overload, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("p", "(Lkotlinx/html/TagConsumer;)Ljava/lang/Object;"),
            "expected the omitted-classes-and-block p overload, declared: ${hostFacts.methodSignatures}",
        )

        // Kotlin's trailing-lambda call omits the leading defaults and passes only the block; Scala needs a
        // real overload of that shape.
        assertTrue(
            hostFacts.hasMethod("body", "(Lkotlinx/html/TagConsumer;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;"),
            "expected the omitted-classes body overload that keeps only the block, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("div", "(Lkotlinx/html/TagConsumer;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;"),
            "expected the omitted-classes div overload that keeps only the block, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("p", "(Lkotlinx/html/TagConsumer;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;"),
            "expected the omitted-classes p overload that keeps only the block, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("html", "(Lkotlinx/html/TagConsumer;Lkotlin/jvm/functions/Function1;)Ljava/lang/Object;"),
            "expected the omitted-classes html overload that keeps only the block, declared: ${hostFacts.methodSignatures}",
        )
        assertTrue(
            hostFacts.hasMethod("body", "(Lkotlinx/html/HTML;Lkotlin/jvm/functions/Function1;)V"),
            "expected the omitted-classes concrete-receiver body overload that keeps only the block, declared: ${hostFacts.methodSignatures}",
        )

        // html's block-only overload sits beside, not instead of, the two still-refused colliding reduced forms.
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        val htmlDefaultCollisions = mapperUnsupportedText.filter {
            declarationNameOf(it) == "html" && it.contains("tracked as FIDELITY-01")
        }
        assertEquals(2, htmlDefaultCollisions.size) {
            "expected html's own default-argument-overload collision count unchanged, found: $htmlDefaultCollisions"
        }
    }
}
