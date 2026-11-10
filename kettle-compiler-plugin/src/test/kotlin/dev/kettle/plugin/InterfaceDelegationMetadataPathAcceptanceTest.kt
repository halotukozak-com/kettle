package dev.kettle.plugin

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.compilePlainFixtureJar
import dev.kettle.testkit.ConsumerJarOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * kotlinc's interface-delegation forwarders (`MemberKind.DELEGATION` in metadata) on the metadata
 * (derived-jar) path: user interfaces, Kotlin built-in supertypes with no classfile (`Map`, `List`,
 * `CharSequence`, `Function1`), a Java interface, and primitive-bound generic returns, which kotlinc
 * compiles boxed. The compile-and-run shapes live in the `ifacedelegmeta-*` fixture folders (bare kctfork
 * compile, real `DerivedJarAssembler`, `-Werror` scalac, real JVM execution); what stays here are the
 * derive-only diagnostic-channel checks.
 */
class InterfaceDelegationMetadataPathAcceptanceTest {
    companion {
        //language=kotlin
        const val FIXTURE = """
            package kettle.deleg

            interface Greeter { fun greet(name: String): String; val salutation: String; var uses: Int }
            class PoliteGreeter : Greeter {
                override fun greet(name: String): String = salutation + ", " + name
                override val salutation: String = "Hello"
                override var uses: Int = 0
            }
            class LoudGreeter(g: Greeter) : Greeter by g

            interface Scorer<T> { fun score(t: T): Int }
            class LenScorer : Scorer<String> { override fun score(t: String): Int = t.length }
            class StringScorer(s: Scorer<String>) : Scorer<String> by s

            interface Box<T> { val v: T; fun peek(): T }
            class IntBoxImpl : Box<Int> { override val v: Int = 9; override fun peek(): Int = 8 }
            class IntBox(b: Box<Int>) : Box<Int> by b

            interface Cell<T> { var value: T }
            class IntCellImpl : Cell<Int> { override var value: Int = 0 }
            class IntCell(c: Cell<Int>) : Cell<Int> by c

            class Registry(m: Map<String, Int>) : Map<String, Int> by m
            class Names(l: List<String>) : List<String> by l
            class Ints(l: List<Int>) : List<Int> by l
            class Text(s: CharSequence) : CharSequence by s
            class Doubler(f: (Int) -> Int) : (Int) -> Int by f
            class Cmp(c: Comparator<String>) : Comparator<String> by c
            """
    }

    /** Derives the shared [FIXTURE] through the real metadata (derived-jar) path. PRINTS every skip/
     *  diagnostic/unsupported channel before returning, so a RED run keeps its evidence -- it asserts
     *  nothing about those channels, because dropped built-in supertypes (Map/List/CharSequence/Function1)
     *  still produce located "unresolved supertype classifier" diagnostics after this phase; reinstating
     *  that built-in supertype mechanism is a separate, later phase's job. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val plainJar = compilePlainFixtureJar(tmp, "Delegations.kt", FIXTURE)
        val derived = DerivedJarAssembler.assemble(
            plainJar = plainJar,
            classpath = [ConsumerJarOracle.kotlinStdlibJar],
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("derived.jar"),
        )
        println("InterfaceDelegationMetadataPath derive: skipped=${derived.skipped}")
        println("InterfaceDelegationMetadataPath derive: frontEndDiagnostics=${derived.frontEndDiagnostics}")
        println("InterfaceDelegationMetadataPath derive: mapperUnsupported=${derived.mapperUnsupported}")
        println(
            "InterfaceDelegationMetadataPath derive: " +
                "runtimeBacking.skipped=${derived.report.runtimeBacking.skipped}",
        )
        return derived
    }

    @Test
    fun `no delegated member is dropped as MemberKind DELEGATION`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        assertTrue(
            d.frontEndDiagnostics.none { "MemberKind.DELEGATION" in it.reason },
            "expected no MemberKind.DELEGATION diagnostics; got: ${d.frontEndDiagnostics}",
        )
    }

    @Test
    fun `List delegation adds no spurious ListIterator unresolved-classifier diagnostic`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        assertTrue(
            d.frontEndDiagnostics.none { "ListIterator" in it.subject || "ListIterator" in it.reason },
            "expected no ListIterator diagnostics; got: ${d.frontEndDiagnostics}",
        )
    }
}
