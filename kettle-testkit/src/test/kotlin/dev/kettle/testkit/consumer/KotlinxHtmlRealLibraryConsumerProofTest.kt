package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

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
 * Measured directly (not predicted): this library's own receiver-lambda tag-builder DSL -- the entire reason
 * it was swept -- is unreachable from Scala for this derived jar, for THREE separate, independently measured
 * reasons: (1) nearly every generated tag name (`body`, `div`, `p`, ...) is declared TWICE -- once generically
 * in `Gen_consumer_tagsKt` and again, separately, in a per-container/per-letter facade (`Gen_tags_hKt.body`,
 * `Gen_tag_groupsKt.div`); dotty's own TASTY unpickler treats the two same-named top-level declarations as a
 * hard classpath conflict the instant either name is referenced at all; (2) `html` itself, though declared
 * only once, has two overloads sharing the same leading defaulted `classes` parameter
 * (`html(String,String)`/`html(String,Function1)`) -- a Scala call supplying a block, with `classes` present,
 * omitted, or the block entirely empty, always resolves to the `(String,String)` sibling instead, silently
 * (never listed as `skipped`/`mapperUnsupported`); (3) the ONE `html` overload Scala can actually select
 * compiles cleanly but throws `NoClassDefFoundError` at real JVM execution -- the derived package-object
 * backing class is named from the Kotlin source file's own literal, un-sanitized name
 * (`gen-consumer-tags.kt`), escaped as `Gen$minusconsumer$minustags$package$`, which has no real backing
 * `.class` entry in the derived jar; the real JVM facade class is `Gen_consumer_tagsKt` (Kotlin's own
 * hyphen-to-underscore file-name sanitization). `createHTML` itself (a `stream.kt`-derived, non-hyphenated
 * facade) and `TagConsumer<R>.finalize()` (a plain interface member) are unaffected and genuinely,
 * value-asserted reachable, as are `TagConsumer<R>`'s other plain interface members
 * (`onTagContent(CharSequence)`), both bypassing the broken extension-function sugar entirely.
 *
 * The round-trip proofs for `createHTML`'s defaults, `TagConsumer`'s interface members, and the two
 * tripwire-pinned toplevel-collision gaps (`body`, `div`) live as `consumerFixtures/kotlinx-html-*`
 * folders (see `ConsumerFixtureFactoryTest`); this class keeps only the whole-fixture gate, which inspects
 * `derived.skipped`/`mapperUnsupported` internals the folder-based `ConsumerFixture` format cannot express.
 */
class KotlinxHtmlRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.kotlinxHtmlJvm.files")
            ?: error("kettle.kotlinxHtmlJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "kotlinx-html-jvm-0.12.0.jar" }
        ?: error("expected exactly one kotlinx-html-jvm-0.12.0.jar (exact filename) in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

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

        // Measured directly (not predicted): `createHTML` and `finalize` are clean -- neither's declaration
        // appears in `skipped` or `mapperUnsupported`. The other five are NOT clean: each one's own
        // `$default` reduced-arity bridge is in `d.skipped` ("the real $default method genuinely does not
        // exist -- most likely an abstract member"), and `html` additionally carries two `mapperUnsupported`
        // entries of its own, explicitly citing the library's OWN tracked default-argument category
        // (FIDELITY-01: omitting a defaulted parameter would produce a JVM descriptor another real overload
        // of the same name already occupies). This gate pins the EXACT measured split rather than asserting
        // a blanket "none skipped" that the real report already contradicts.
        val clean = listOf("createHTML", "finalize")
        val gapped = listOf("html", "body", "div", "p", "htmlObject", "htmlVar")
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOTLINX-HTML-SKIPPED: ${d.skipped.size}")
        println("KOTLINX-HTML-UNSUPPORTED: ${d.mapperUnsupported.size}")

        // Scoped to each entry's OWN declaration name, not the whole free-text message -- a skip about an
        // unrelated member could legitimately mention one of these words as part of ITS OWN description
        // without that member itself being the forbidden declaration.
        clean.forEach { term ->
            assertTrue(
                d.skipped.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "expected '$term' clean, but a skip entry's own declaration is named '$term': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "expected '$term' clean, but an unsupported entry's own declaration is named '$term': $mapperUnsupportedText",
            )
        }
        gapped.forEach { term ->
            val skippedHit = d.skipped.filter { declarationNameOf(it).equals(term, ignoreCase = false) }
            println("KOTLINX-HTML-GATE-GAP: '$term' skipped=${skippedHit.size}")
            assertTrue(
                skippedHit.isNotEmpty(),
                $$"expected '$$term' to reproduce the measured default-argument $default-bridge skip, but it is clean: $${d.skipped}",
            )
        }
    }
}
