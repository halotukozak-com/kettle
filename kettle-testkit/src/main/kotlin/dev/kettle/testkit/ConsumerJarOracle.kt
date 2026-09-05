package dev.kettle.testkit

import java.nio.file.Files
import java.nio.file.Path

/**
 * The published-jar sibling of [ScalaOracle] (v1.2 / CSPIKE-01). Given a Kettle-DERIVED jar, it
 * compiles a Scala 3 consumer `-Werror` and EXECUTES it on a real JVM, asserting a concrete value —
 * never `.compile(...).success` alone (the rung-3 bar). It is deliberately DECOUPLED from whatever
 * produced the derived jar: in Phase 19 that is a throwaway test helper, from Phase 21 the real
 * assembler.
 */
data class DerivedJarResult(
    val derivedJar: Path,
    val skipped: List<String> = emptyList(),
)

object ConsumerJarOracle {
    const val TOY_FIXTURE_JAR_PROPERTY: String = "kettle.toyFixture.jar"

    /** The plain-kotlinc toy fixture jar, injected by the owning module's test task. */
    val toyFixtureJar: Path by lazy {
        val raw =
            System.getProperty(TOY_FIXTURE_JAR_PROPERTY)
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
        options: List<String> = listOf("-Werror"),
    ): ScalaCompileResult = ScalaOracle.compile(sources, outDir, listOf(derived.derivedJar), options)

    /** Escape hatch for negative controls that need a deliberately WRONG classpath order. */
    fun compileAgainst(
        sources: Map<String, String>,
        outDir: Path,
        classpath: List<Path>,
        options: List<String> = listOf("-Werror"),
    ): ScalaCompileResult = ScalaOracle.compile(sources, outDir, classpath, options)

    // The derived jar's untouched, kotlinc-compiled .class files (e.g. a constructor taking a reference-typed
    // parameter) still call into kotlin-stdlib runtime helpers (kotlin.jvm.internal.Intrinsics) at EXECUTION
    // time, even though a Scala 3 consumer resolves everything through TASTY at COMPILE time and never
    // itself references kotlin-stdlib. Phase 19's toy fixture (Point/Box, Int-only members) never exercised
    // this path; Phase 20's core fixture does (EnglishGreeter's String parameter) -- a genuine, previously
    // latent runtime-classpath gap this rung-3 bar exists to catch. "Borrow a real class's own jar" (the
    // same trick 20-02/20-04/20-05/20-06's own tests use): kotlin.Unit's own class file lives inside the
    // real kotlin-stdlib jar already on this module's own runtime classpath.
    private val kotlinStdlibJar: Path by lazy { Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI()) }

    fun run(
        derived: DerivedJarResult,
        outDir: Path,
        objectFqn: String,
        methodName: String,
    ): Any? = ScalaOracle.invokeObjectMethod(listOf(outDir, derived.derivedJar, kotlinStdlibJar), objectFqn, methodName)

    /**
     * The rung-3 bar in one call: `skipped` empty, `-Werror` compile succeeds, real JVM execution returns
     * [expected]. Throws IllegalStateException with the compiler output on any failure.
     */
    fun assertRoundTrips(
        sources: Map<String, String>,
        outDir: Path,
        derived: DerivedJarResult,
        objectFqn: String,
        methodName: String,
        expected: Any?,
        options: List<String> = listOf("-Werror"),
    ): Any? {
        check(derived.skipped.isEmpty()) { "runtime-backing skipped non-empty: ${derived.skipped}" }
        val result = compile(sources, outDir, derived, options)
        check(result.success) { "compile failed (errorCount=${result.errorCount}):\n${result.output}" }
        val value = run(derived, outDir, objectFqn, methodName)
        check(value == expected) { "expected $expected but got $value. Compiler output:\n${result.output}" }
        return value
    }
}
