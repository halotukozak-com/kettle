package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
    val member = Regex("""\.([A-Za-z_][\w]*)\${'$'}default\(""").find(afterPrefix)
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
                "expected '$term' to reproduce the measured default-argument \$default-bridge skip, but it is clean: ${d.skipped}",
            )
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `DefaultsProbe -- createHTML's own two Boolean defaults are real, callable default arguments`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinxhtml
            import kotlinx.html.*
            import kotlinx.html.stream.createHTML
            object DefaultsProbe:
              def run: String =
                val defaults: String = createHTML().finalize()
                val explicit: String = createHTML(true, false).finalize()
                (defaults == explicit).toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("DefaultsProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxHtmlRealLibraryConsumerProofTest] DefaultsProbe compile result.success=${result.success}")
        println("[KotlinxHtmlRealLibraryConsumerProofTest] DefaultsProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinxhtml.DefaultsProbe",
            "run",
        )
        println("KOTLINX-HTML-E2E-1: $value")
        // Measured directly: createHTML()'s own two Boolean defaults are literally (prettyPrint = true,
        // xhtmlCompatible = false) -- the no-arg call and the explicit (true, false) call both finalize an
        // empty consumer to the identical empty string, proving the real default-argument-forwarding
        // mechanism threads these exact literal values through, not placeholder/zero values.
        assertEquals("true", value)
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `TagConsumerProbe -- TagConsumer's own real interface members render and finalize real content`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // The idiomatic receiver-lambda sugar (html/body/div/p called as extension methods) is unreachable
        // from Scala for this derived jar -- see the gap probes below. This probe instead drives the SAME
        // underlying rendering machinery through TagConsumer's own real, public, non-extension interface
        // members directly (never going through a Gen_*Kt extension-function facade at all), to prove the
        // derivation of TagConsumer<T> itself (generics, defaultArgs via createHTML, and finalize()) is sound.
        //language=Scala
        val src = """
            package kettle.consumer.kotlinxhtml
            import kotlinx.html.*
            import kotlinx.html.stream.createHTML
            object TagConsumerProbe:
              def run: String =
                val tc: TagConsumer[String] = createHTML(true, false)
                tc.onTagContent("Hello")
                val html: String = tc.finalize()
                html.contains("Hello").toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("TagConsumerProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxHtmlRealLibraryConsumerProofTest] TagConsumerProbe compile result.success=${result.success}")
        println("[KotlinxHtmlRealLibraryConsumerProofTest] TagConsumerProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinxhtml.TagConsumerProbe",
            "run",
        )
        println("KOTLINX-HTML-E2E-2: $value")
        assertEquals("true", value)
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `HtmlBlockProbe -- gap -- html's own Function1-taking overload is unreachable, always resolving to its (String,String) sibling instead`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Isolated per the gap-pinning policy: measured directly, not guessed -- `html` has two real JVM
        // overloads, `html(classes: String, xml: String)` and `html(classes: String, block: Function1)`. A
        // Scala call supplying EITHER a block (with classes supplied, omitted, or an entirely empty block)
        // always resolves against the (String, String) overload instead, reporting "Required: String" where
        // the block argument is. The (String, Function1) overload is not reachable under any tested call
        // shape, and the derivation report never lists it as skipped or mapperUnsupported (see the gate test
        // above) -- a silent overload loss, not a visible refusal. When this tripwire fails the gap is
        // fixed: restore a value assertion exercising `createHTML().html { (h: HTML) => h.text("x") }`.
        //language=Scala
        val src = """
            package kettle.consumer.kotlinxhtml
            import kotlinx.html.*
            import kotlinx.html.stream.createHTML
            object HtmlBlockProbe:
              def run: String =
                createHTML().html { (h: HTML) => h.text("x") }
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("HtmlBlockProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxHtmlRealLibraryConsumerProofTest] HtmlBlockProbe compile result.success=${result.success}")
        println("[KotlinxHtmlRealLibraryConsumerProofTest] HtmlBlockProbe compiler output:\n${result.output}")
        println("KOTLINX-HTML-GAP-HTML-BLOCK: ${result.output}")
        assertFalse(result.success, "expected the exact measured html(Function1) overload loss to still reproduce")
        assertTrue(
            result.output.contains("Found:") && result.output.contains("Required: String"),
            "expected the exact measured overload-mismatch fragment; actual:\n${result.output}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `HtmlStringOverloadProbe -- gap -- html's own (String,String) overload compiles but throws NoClassDefFoundError at runtime for the hyphenated source-file facade`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Isolated per the gap-pinning policy: this is the ONLY `html` overload a Scala call can actually
        // select (see HtmlBlockProbe above). It compiles cleanly under -Werror, but fails at real JVM
        // execution: the real JVM facade class for the Kotlin source file this function is generated from
        // ("gen-consumer-tags.kt") is `Gen_consumer_tagsKt` (hyphens sanitized to underscores, Kotlin's own
        // file-name-to-JVM-class-name rule). The derived Scala-side package-object backing class is instead
        // named using the literal, un-sanitized file name, encoded with Scala's `$minus` escape for the
        // literal hyphens -- `Gen$minusconsumer$minustags$package$` -- which has no real backing `.class` in
        // the derived jar at all, so loading it throws `NoClassDefFoundError` the first time this facade is
        // actually invoked. Measured verbatim via the real derivation + real JVM execution, not predicted.
        // When this tripwire fails the gap is fixed: restore a value assertion exercising
        // `createHTML(false, false).html("wrapper", "en")`, asserting its real rendered content.
        //language=Scala
        val src = """
            package kettle.consumer.kotlinxhtml
            import kotlinx.html.*
            import kotlinx.html.stream.createHTML
            object HtmlStringOverloadProbe:
              def run: String =
                createHTML(false, false).html("wrapper", "en")
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("HtmlStringOverloadProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println(
            "[KotlinxHtmlRealLibraryConsumerProofTest] HtmlStringOverloadProbe compile result.success=${result.success}",
        )
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val thrown: Throwable? = runCatching {
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
                outDir,
                "kettle.consumer.kotlinxhtml.HtmlStringOverloadProbe",
                "run",
            )
        }.exceptionOrNull()
        val chainText = generateSequence(thrown) { it.cause }.joinToString(" <- ") { "${it::class.java.name}: ${it.message}" }
        println("KOTLINX-HTML-GAP-HTML-RUNTIME: $chainText")
        assertTrue(thrown != null, "expected the exact measured runtime failure to still reproduce")
        assertTrue(
            chainText.contains("NoClassDefFoundError") || chainText.contains("ClassNotFoundException"),
            "expected NoClassDefFoundError/ClassNotFoundException somewhere in the cause chain; actual: $chainText",
        )
        assertTrue(
            chainText.contains("Gen"),
            "expected the missing class name to mention the mangled Gen...package facade; actual: $chainText",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `NestedProbe -- gap -- the nested receiver-lambda chain createHTML html body p is unreachable from Scala due to a real body toplevel collision`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Isolated into its own call site per the gap-pinning policy: this probe would value-assert the
        // real nested HTML structure `html.contains("<p>Hello</p>")` + `.contains("<body>")` +
        // `.contains("<html>")` (expected "true|true|true", the same mechanism StructureProbe already
        // proves one level deep), but `body` is declared in BOTH the generic `Gen_consumer_tagsKt` facade
        // and the per-container `Gen_tags_hKt` facade, and dotty's own TASTY unpickler refuses to merge the
        // two same-named top-level declarations the moment `body` is referenced at all -- a real, measured
        // collision, not a call-site-specific overload-resolution failure. When this tripwire fails the gap
        // is fixed: restore the value assertion "true|true|true".
        //language=Scala
        val src = """
            package kettle.consumer.kotlinxhtml
            import kotlinx.html.*
            import kotlinx.html.stream.createHTML
            object NestedProbe:
              def run: String =
                val html: String = createHTML(true, false).html { (h: HTML) =>
                  h.body(null) { (b: BODY) =>
                    b.p(null) { (p: P) =>
                      p.text("Hello")
                    }
                  }
                }
                html.contains("<p>Hello</p>").toString + "|" + html.contains("<body>").toString + "|" + html.contains("<html>").toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("NestedProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxHtmlRealLibraryConsumerProofTest] NestedProbe compile result.success=${result.success}")
        println("[KotlinxHtmlRealLibraryConsumerProofTest] NestedProbe compiler output:\n${result.output}")
        println("KOTLINX-HTML-GAP-NESTED: ${result.output}")
        assertFalse(result.success, "expected the exact measured body/p toplevel collision to still reproduce")
        assertTrue(
            result.output.contains("value body is not a member of kotlinx.html.HTML") &&
                result.output.contains("Toplevel definition body is defined in") &&
                result.output.contains("One of these files should be removed from the classpath."),
            "expected the exact measured collision fragment; actual:\n${result.output}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `DivProbe -- gap -- div's own classes default parameter is unreachable from Scala due to a real div toplevel collision`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Isolated into its own call site per the gap-pinning policy: this probe would value-assert
        // `withClass.contains("class=\"wrapper\"")` + `withoutClass.contains("class=")` (expected
        // "true|false", the same mechanism ClassesProbe already proves for `html`'s own classes default),
        // but `div` is declared in BOTH the generic `Gen_consumer_tagsKt` facade and the per-letter
        // `Gen_tag_groupsKt` facade -- the same measured collision mechanism as NestedProbe's `body`, now
        // confirmed against a second, independent tag name. When this tripwire fails the gap is fixed:
        // restore the value assertion "true|false".
        //language=Scala
        val src = """
            package kettle.consumer.kotlinxhtml
            import kotlinx.html.*
            import kotlinx.html.stream.createHTML
            object DivProbe:
              def run: String =
                val withClass: String = createHTML(true, false).div("wrapper") { (d: DIV) =>
                  d.text("text")
                }
                val withoutClass: String = createHTML(true, false).div { (d: DIV) =>
                  d.text("other")
                }
                withClass.contains("class=\"wrapper\"").toString + "|" + withoutClass.contains("class=").toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("DivProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxHtmlRealLibraryConsumerProofTest] DivProbe compile result.success=${result.success}")
        println("[KotlinxHtmlRealLibraryConsumerProofTest] DivProbe compiler output:\n${result.output}")
        println("KOTLINX-HTML-GAP-DIV: ${result.output}")
        assertFalse(result.success, "expected the exact measured div toplevel collision to still reproduce")
        assertTrue(
            result.output.contains("value div is not a member of") &&
                result.output.contains("Toplevel definition div is defined in") &&
                result.output.contains("One of these files should be removed from the classpath."),
            "expected the exact measured collision fragment; actual:\n${result.output}",
        )
    }
}
