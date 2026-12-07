package halotukozak.kettle.testkit

import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * The published-jar sibling of [ScalaOracle]. Given a Kettle-derived jar, it compiles a Scala 3 consumer
 * `-Werror` and executes it on a real JVM, asserting a concrete value -- never `.compile(...).success`
 * alone. It is deliberately decoupled from whatever produced the derived jar.
 */
data class DerivedJarResult(
    val derivedJar: Path,
    val skipped: List<String> = [],
    /**
     * Extra jars the derived jar's own un-attributed `.class` files reference at runtime/compile time but
     * that are themselves left un-derived -- resolve-only classpath, never fed through
     * [halotukozak.kettle.consumer.DerivedJarAssembler.assemble] as a `plainJar`. Real Arrow needs this:
     * `arrow-core-jvm`'s derived jar still imports `arrow.core.raise.*` / `arrow.core.NonFatal` from its
     * three sibling jars (`arrow-atomic-jvm`, `arrow-annotations-jvm`, `arrow-exception-utils-jvm`) and
     * executes against `kotlin.jvm.internal.Intrinsics` from `kotlin-stdlib` -- none of which this project
     * derives. Defaults to empty so every pre-existing caller is unaffected.
     */
    val extraRuntimeJars: List<Path> = [],
)

object ConsumerJarOracle {
    const val TOY_FIXTURE_JAR_PROPERTY: String = "kettle.toyFixture.jar"

    /** The plain-kotlinc toy fixture jar, injected by the owning module's test task. */
    val toyFixtureJar: Path by lazy {
        val raw = System.getProperty(TOY_FIXTURE_JAR_PROPERTY)
            ?: error("$TOY_FIXTURE_JAR_PROPERTY is not set — the test task must inject the toy fixture jar")
        Path.of(raw).also { check(Files.exists(it)) { "toy fixture jar does not exist: $it" } }
    }

    /**
     * Compiles [sources] against ONLY [derived].derivedJar. The ORIGINAL jar is deliberately absent:
     * delivery is dependency SUBSTITUTION, not prepending — with the original first on the classpath its
     * un-attributed `.class` files win and the generated `.tasty` is silently ignored.
     */
    fun compile(
        sources: Map<String, String>,
        outDir: Path,
        derived: DerivedJarResult,
        options: List<String> = ["-Werror"],
    ): ScalaCompileResult = ScalaOracle.compile(sources, outDir, [derived.derivedJar], options)

    /** Escape hatch for negative controls that need a deliberately WRONG classpath order. */
    fun compileAgainst(
        sources: Map<String, String>,
        outDir: Path,
        classpath: List<Path>,
        options: List<String> = ["-Werror"],
    ): ScalaCompileResult = ScalaOracle.compile(sources, outDir, classpath, options)

    private val REAL_KOTLIN_STDLIB_JAR = Regex("^kotlin-stdlib-[0-9]+\\.[0-9]+\\.[0-9]+(-[A-Za-z0-9.]+)?\\.jar$")

    // The derived jar's untouched kotlinc-compiled .class files call kotlin-stdlib runtime helpers
    // (kotlin.jvm.internal.Intrinsics) at execution time, and a derived signature can reference a real stdlib
    // class such as kotlin.Pair at compile time, so callers need the real published kotlin-stdlib jar. It is
    // selected by filename from the JVM classpath, never from kotlin.Unit's own code source: a project
    // dependency on kettle-runtime also puts its derived kotlin-stdlib-derived.jar on the classpath, and
    // whichever copy the classloader reaches first would win.
    val kotlinStdlibJar: Path by lazy {
        val candidates = System
            .getProperty("java.class.path")
            .orEmpty()
            .split(File.pathSeparator)
            .filter { it.isNotBlank() }
            .map { Path.of(it) }
            .filter { REAL_KOTLIN_STDLIB_JAR.matches(it.fileName.toString()) }
            .distinct()
        candidates.singleOrNull()
            ?: error("expected exactly one real kotlin-stdlib-X.Y.Z.jar on java.class.path, found $candidates")
    }

    fun run(
        derived: DerivedJarResult,
        outDir: Path,
        objectFqn: String,
        methodName: String,
    ): Any? = ScalaOracle.invokeObjectMethod(
        listOf(outDir, derived.derivedJar, kotlinStdlibJar) + derived.extraRuntimeJars,
        objectFqn,
        methodName,
    )

    /** Like [run], but returns what the entry point printed to standard output and ignores its return value. */
    fun runCapturingStdout(
        derived: DerivedJarResult,
        outDir: Path,
        objectFqn: String,
        methodName: String,
    ): String = ScalaOracle.invokeObjectMethodCapturingStdout(
        listOf(outDir, derived.derivedJar, kotlinStdlibJar) + derived.extraRuntimeJars,
        objectFqn,
        methodName,
    )

    /**
     * A single round-trip assertion: `skipped` empty, `-Werror` compile succeeds, real JVM execution returns
     * [expected]. Throws IllegalStateException with the compiler output on any failure.
     */
    fun assertRoundTrips(
        sources: Map<String, String>,
        outDir: Path,
        derived: DerivedJarResult,
        objectFqn: String,
        methodName: String,
        expected: Any?,
        options: List<String> = ["-Werror"],
    ): Any? {
        check(derived.skipped.isEmpty()) { "runtime-backing skipped non-empty: ${derived.skipped}" }
        val result = compile(sources, outDir, derived, options)
        check(result.success) { "compile failed (errorCount=${result.errorCount}):\n${result.output}" }
        val value = run(derived, outDir, objectFqn, methodName)
        check(value == expected) { "expected $expected but got $value. Compiler output:\n${result.output}" }
        return value
    }

    /**
     * The multi-jar sibling of [assertRoundTrips], for a derived jar whose own un-attributed `.class`
     * files reference other, un-derived jars at both compile and execution time -- real Arrow's
     * `arrow-core-jvm` derived jar plus its three sibling jars is the motivating case. Compiles [sources]
     * against `[derived.derivedJar] + derived.extraRuntimeJars` (via [compileAgainst], never [compile]'s
     * single-jar substitution) and executes against
     * `[outDir, derived.derivedJar, kotlinStdlibJar] + derived.extraRuntimeJars` (via [run], which already
     * appends [DerivedJarResult.extraRuntimeJars]).
     */
    fun assertRoundTripsAgainst(
        sources: Map<String, String>,
        outDir: Path,
        derived: DerivedJarResult,
        objectFqn: String,
        methodName: String,
        expected: Any?,
        options: List<String> = ["-Werror"],
    ): Any? {
        check(derived.skipped.isEmpty()) { "runtime-backing skipped non-empty: ${derived.skipped}" }
        val classpath = listOf(derived.derivedJar) + derived.extraRuntimeJars
        val result = compileAgainst(sources, outDir, classpath, options)
        check(result.success) { "compile failed (errorCount=${result.errorCount}):\n${result.output}" }
        val value = run(derived, outDir, objectFqn, methodName)
        check(value == expected) { "expected $expected but got $value. Compiler output:\n${result.output}" }
        return value
    }
}
