package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.ArrowEmittedClasspath
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import org.junit.jupiter.api.Test

/**
 * Exercises real Arrow extension functions end to end, against vendored arrow-core source rather than a
 * hand-built fixture -- Arrow's entire public API is delivered via extension functions, so this is the
 * test that most directly proves that machinery works. A single call exercises multifile-facade naming,
 * the `MODULE$` forwarder (without it every call below throws `NoSuchFieldError: MODULE$`), method-level
 * type parameters combined with an applied return type, and function-typed (higher-order) members/
 * extensions such as `.map`/`.flatMap`/`.mapLeft`/`.fold`. Calling a genuine INSTANCE MEMBER (`.mapLeft`,
 * below) proves real execution directly; a bare top-level EXTENSION sharing its name across multiple
 * receiver files (`.flatMap`/`.map`, e.g. both `Either.kt` and `Ior.kt`) hits a separate, already-documented
 * cross-file ambiguity instead.
 *
 * Facade naming: the Scala 3 facade for a Kotlin file's top-level declarations is named from the SOURCE
 * FILE, not the JVM `@file:JvmName`/`@file:JvmMultifileClass` annotation: `Either.kt` -> `Either$package`,
 * so `.right()`/`.left()`/`.flatten()`/`.merge()`/... all live at `arrow/core/Either$package.tasty`,
 * entirely separate from `arrow/core/Either.tasty` (the sealed class itself) and from the JVM-only
 * `EitherKt`/`EitherKt__EitherAKt` classes (those exist for kotlinc's own bytecode and for the MODULE$
 * forwarder target; a Scala 3 consumer never references them by name).
 *
 * The consumer-side cases (construct/read, match, variance, execution) live in the `arrowext-*` folders under
 * `pluginDeriveFixtures/`; the tests here inspect the emitted file list and diagnostics.
 */
class ArrowExtensionFunctionAcceptanceTest {
    @Test
    fun `which arrow extension functions kettle emitted`() {
        val out = ArrowEmittedClasspath.output
        val packageFacades = out.files.filter { it.startsWith("arrow/core/") && it.endsWith($$"$package.tasty") }
        withClue(
            $$"expected at least one arrow/core/*$package.tasty facade (Kotlin top-level/extension functions) " +
                "to survive; all files: ${out.files}; kettleWarnings: ${out.kettleWarnings}",
        ) {
            packageFacades.shouldNotBeEmpty()
        }
        withClue(
            "expected Either.kt's top-level extensions (right/left/flatten/merge/...) at " +
                $$"arrow/core/Either$package.tasty; all files: $${out.files}",
        ) {
            packageFacades shouldContain $$"arrow/core/Either$package.tasty"
        }
        withClue(
            "expected Option.kt's top-level extensions (some/none/flatten/...) at " +
                $$"arrow/core/Option$package.tasty; all files: $${out.files}",
        ) {
            packageFacades shouldContain $$"arrow/core/Option$package.tasty"
        }
    }

    @Test
    @Suppress("ktlint:standard:max-line-length")
    fun `two same-named arrow extension functions exist on different receivers but real arrow cannot exercise EXT-02's dual-import resolution`() {
        val out = ArrowEmittedClasspath.output
        // A REAL same-named pair on different receivers, both zero-parameter:
        //   Either.kt:  fun <A, B> Either<A, Either<A, B>>.flatten(): Either<A, B>
        //   Option.kt:  fun <A> Option<Option<A>>.flatten(): Option<A>
        val packageFacades = out.files.filter { it.startsWith("arrow/core/") && it.endsWith($$"$package.tasty") }
        withClue(
            $$"expected both Either$package and Option$package to survive so their respective flatten() " +
                "extensions could even be considered",
        ) {
            packageFacades shouldContain $$"arrow/core/Either$package.tasty"
            packageFacades shouldContain $$"arrow/core/Option$package.tasty"
        }
        // A plain substring match on "flatten" is too broad here: real Arrow ALSO declares
        // `Ior<A, Ior<A, B>>.flatten()` (Ior.kt) and `Iterable<Iterable<...>>.flattenOrAccumulate` (both
        // genuinely refused -- Kotlin function type), which would otherwise false-positive this check.
        // The two overloads THIS test is about are Either's and Option's, named "Either.flatten"/
        // "Option.flatten" in a rendered warning (KotlinToScala3Mapper.mapFunction's own `"$ownerFullName.
        // ${fn.name}"` fullName format).
        withClue(
            "expected neither Either.flatten() nor Option.flatten() to be refused (neither has a " +
                "function-typed parameter of its own)",
        ) {
            out.kettleWarnings.filter { "Either.flatten" in it || "Option.flatten" in it }.shouldBeEmpty()
        }
        // Not exercised here: the "imported together, both resolve" claim. Against real scalac 3.8.4,
        // Scala 3's SIP-54 multi-source extension-method resolution activates only when each same-named
        // candidate is reached through an explicit import of its own named container (a Kotlin `object`
        // wrapping the extension) -- see `ExtensionAmbiguityAcceptanceTest`'s object-wrapped fixture. A
        // single import of two bare top-level same-named extensions does not engage multi-candidate
        // resolution at all; it resolves to whichever wins ordinary shadowing, producing a wrong-receiver-
        // type failure for the loser rather than success or an "Ambiguous extension methods" diagnostic.
        // Real Arrow never wraps its extension functions in a Kotlin `object` -- both `flatten()` overloads
        // above are bare top-level declarations, so they structurally cannot engage SIP-54. This is a fact
        // about how the real-world library is shaped, not a gap here: `ExtensionAmbiguityAcceptanceTest`
        // separately exercises SIP-54 itself end to end with synthetic object-wrapped fixtures; this test
        // just records why unmodified real Arrow source can't additionally exercise it.
    }
}
