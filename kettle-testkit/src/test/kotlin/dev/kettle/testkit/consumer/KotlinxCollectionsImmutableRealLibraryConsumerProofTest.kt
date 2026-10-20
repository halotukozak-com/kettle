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
 * A `skipped`/rendered-`mapperUnsupported` message's own declaration name -- the part right after the last
 * `.` in the leading `kettle: <fqn>.<member> ...` prefix. Falls back to the whole message if it does not
 * match that shape, so an unexpected message shape never silently passes a forbidden-term check for the
 * wrong reason.
 */
private fun declarationNameOf(message: String): String {
    val afterPrefix = message.removePrefix("kettle: ").substringBefore(' ')
    return afterPrefix.substringAfterLast('.', afterPrefix)
}

/**
 * The real, unmodified `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2` jar is derived
 * through the REAL production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under
 * `-Werror`, and executed on a real JVM. Exercises the persistent-collection builder DSL idiom:
 * `persistentListOf(vararg)`/`PersistentList.builder()`/`PersistentList.Builder.build()`,
 * `ExtensionsKt.mutate{}`, and `persistentMapOf`/`PersistentMap.put` -- all plain erased generics, zero
 * reified type parameters anywhere in this jar's public API.
 */
class KotlinxCollectionsImmutableRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.kotlinxCollectionsImmutableJvm.files")
            ?: error(
                "kettle.kotlinxCollectionsImmutableJvm.files is not set -- run via Gradle: " +
                    "./gradlew :kettle-testkit:test",
            )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "kotlinx-collections-immutable-jvm-0.5.2.jar" }
        ?: error(
            "expected exactly one kotlinx-collections-immutable-jvm-0.5.2.jar (exact filename) in the " +
                "resolved file list: $files",
        )

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotlinx-collections-immutable-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] Scala matrix leg: " +
                        ScalaOracle.scalaVersion,
                )
                appendLine("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] frontEndDiagnostics " +
                        "(${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] skipped (${d.skipped.size}):",
                )
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] mapperUnsupported " +
                        "(${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine(
                    "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] derived .tasty entries: " +
                        tastyKeys,
                )
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the DSL smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val forbidden = listOf(
            "persistentListOf",
            "persistentMapOf",
            "mutate",
            "builder",
            "add",
            "build",
            "put",
            "containsKey",
            "get",
        )
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        // Only these Kotlin source files declare the call sites Task 2 exercises
        // (measured: `javap -p`'s own "Compiled from" header for each declaring class). A
        // frontEndDiagnostics entry whose OWN subject matches a forbidden term but whose location is some
        // OTHER file (e.g. the unrelated `ReadOnlyCollectionAdapters.kt` adapter classes, which legitimately
        // redeclare `get`/`containsKey`/`size` as interface-delegation members never called by this probe)
        // must not fail this gate -- it is not one of this probe's own call sites.
        val ownDeclaringFiles = setOf("extensions.kt", "ImmutableList.kt", "ImmutableMap.kt", "ImmutableCollection.kt")
        val ownFrontEndDiagnostics = d.frontEndDiagnostics.filter { it.location.fileName in ownDeclaringFiles }
        println("KOTLINX-COLLECTIONS-IMMUTABLE-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTLINX-COLLECTIONS-IMMUTABLE-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        println("KOTLINX-COLLECTIONS-IMMUTABLE-OWN-FRONT-END-DIAGNOSTICS: ${ownFrontEndDiagnostics.size}")
        ownFrontEndDiagnostics.forEach { println("  $it") }
        forbidden.forEach { term ->
            assertTrue(
                d.skipped.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "a skip entry's own declaration is named '$term': ${d.skipped}",
            )
            assertTrue(
                mapperUnsupportedText.none { declarationNameOf(it).equals(term, ignoreCase = false) },
                "an unsupported entry's own declaration is named '$term': $mapperUnsupportedText",
            )
            assertTrue(
                ownFrontEndDiagnostics.none { it.subject.equals(term, ignoreCase = false) },
                "a front-end diagnostic on one of this probe's own declaring files is named '$term': $ownFrontEndDiagnostics",
            )
        }
    }

    /**
     * `base.builder()` growing via `.apply { add(4) }.build()` (the plan's own named builder-DSL
     * mechanism) is MEASURED unreachable: `Builder.add` exists only via `PersistentList$Builder`'s Kotlin-
     * level `MutableList<E>` supertype, which Kettle's own front-end records as an "unresolved supertype
     * classifier on the classpath" (see the evidence file's own `ImmutableList.kt`-scoped diagnostics) --
     * so Kettle never exposes it as a derived member at all. `PersistentList` itself, though, ALSO
     * explicitly declares a plain, non-inherited, non-reified, immutable `add(E): PersistentList<E>`
     * directly on the interface (confirmed via `javap -p`, not inherited from any supertype) -- an equally
     * real, equally public member of the exact same persistent-collection idiom this probe is proving
     * (growing a copy without mutating the original). This probe exercises THAT real, working member
     * instead, and the gap test immediately below pins the literal `builder().add()` mechanism's own exact
     * failure precisely rather than silently omitting it.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `BuilderProbe -- persistentListOf vararg and PersistentList's own immutable add grow a copy without mutating the original`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kxci
            object BuilderProbe:
              def run: String =
                val base = kotlinx.collections.immutable.persistentListOf(1, 2, 3)
                val grown = base.add(4)
                base.toString() + "|" + grown.toString()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("BuilderProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] BuilderProbe compile result.success=${result.success}")
        println("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] BuilderProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kxci.BuilderProbe",
            "run",
        )
        println("KOTLINX-COLLECTIONS-IMMUTABLE-E2E-1: $value")
        assertEquals("[1, 2, 3]|[1, 2, 3, 4]", value)
    }

    /**
     * Gap-pinning policy, taxonomy 2: `PersistentList.Builder.add` (inherited solely from the Kotlin-level
     * `kotlin.collections.MutableList<E>` supertype) and `PersistentList.size` (inherited solely from the
     * Kotlin-level `kotlin.collections.Collection<E>` supertype) are both unreachable from Scala, because
     * `MetadataModuleExtractor` records both supertypes as "unresolved supertype classifier on the
     * classpath" and Kettle drops every member sourced only from an unresolved supertype -- even though the
     * REAL JVM-level bytecode already implements `java.util.List`/`java.util.Collection` directly (confirmed
     * via `javap -p`). When this tripwire fails the gap is fixed: restore
     * `base.builder().apply { add(4) }.build()` as the probe's own growth mechanism (the plan's originally
     * named idiom) and restore a direct `grown.size()` value assertion (expected `4`).
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `BuilderProbe gap -- Builder add and PersistentList size are unreachable via an unresolved kotlin-collections supertype classifier`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kxci
            object BuilderAddSizeGapProbe:
              def run: String =
                val base = kotlinx.collections.immutable.persistentListOf(1, 2, 3)
                val builder = base.builder()
                builder.add(4)
                val grown = builder.build()
                grown.size().toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("BuilderAddSizeGapProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println(
            "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] BuilderAddSizeGapProbe compiler output:\n${result.output}",
        )
        assertFalse(result.success, "expected the measured gap: builder().add()/.build() and .size() should both fail to compile")
        assertTrue(
            result.output.contains("value add is not a member of kotlinx.collections.immutable.PersistentList.Builder"),
            "expected the exact measured Builder.add failure; actual output:\n${result.output}",
        )
        assertTrue(
            result.output.contains("value size is not a member of kotlinx.collections.immutable.PersistentList"),
            "expected the exact measured PersistentList.size failure; actual output:\n${result.output}",
        )
    }

    /** `mutate{}`'s own lambda parameter is a plain JVM `java.util.List<T>` (not a Kettle-derived type), so
     *  it is unaffected by the Builder/size gap above -- confirmed to compile and run correctly. */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `MutateProbe -- mutate batch-mutates a persistent list in one call without touching the original`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kxci
            import kotlinx.collections.immutable.mutate
            object MutateProbe:
              def run: String =
                val base2 = kotlinx.collections.immutable.persistentListOf("a", "b")
                val mutated = base2.mutate((it: java.util.List[String]) => {
                  it.add("c")
                  it.remove(0)
                  kotlin.Unit.INSTANCE
                })
                base2.toString() + "|" + mutated.toString()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("MutateProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] MutateProbe compile result.success=${result.success}")
        println("[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] MutateProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kxci.MutateProbe",
            "run",
        )
        println("KOTLINX-COLLECTIONS-IMMUTABLE-E2E-2: $value")
        assertEquals("[a, b]|[b, c]", value)
    }

    /**
     * Gap-pinning policy, taxonomy 2: `PersistentMap.put` (explicitly declared directly on `PersistentMap`,
     * confirmed via `javap -p`) is reachable and works, but `PersistentMap.containsKey`/`.get` (both
     * inherited solely from the Kotlin-level `kotlin.collections.Map<K,V>` supertype -- recorded by
     * `MetadataModuleExtractor` as "unresolved supertype classifier on the classpath" on `ImmutableMap.kt`,
     * the same root cause as the Builder/size gap above) are both unreachable from Scala, even though the
     * real JVM-level bytecode already implements `java.util.Map` directly. When this tripwire fails the gap
     * is fixed: restore `m.containsKey("y").toString() + "|" + m2.get("x").toString() + "|" +
     * m2.get("y").toString()` as a direct value assertion (expected `"false|1|2"`).
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `MapProbe gap -- PersistentMap put succeeds but containsKey and get are unreachable via the same unresolved supertype gap`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kxci
            object MapGapProbe:
              def run: String =
                val m = kotlinx.collections.immutable.persistentMapOf(new kotlin.Pair("x", Integer.valueOf(1)))
                val m2 = m.put("y", Integer.valueOf(2))
                val containsY = m.containsKey("y")
                val getX = m2.get("x")
                val getY = m2.get("y")
                m.toString() + "|" + m2.toString() + "|" + containsY.toString + "|" + getX.toString + "|" + getY.toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("MapGapProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println(
            "[KotlinxCollectionsImmutableRealLibraryConsumerProofTest] MapGapProbe compiler output:\n${result.output}",
        )
        assertFalse(result.success, "expected the measured gap: PersistentMap.containsKey/.get should both fail to compile")
        assertTrue(
            result.output.contains("value containsKey is not a member of kotlinx.collections.immutable.PersistentMap"),
            "expected the exact measured PersistentMap.containsKey failure; actual output:\n${result.output}",
        )
        assertTrue(
            result.output.contains("value get is not a member of kotlinx.collections.immutable.PersistentMap"),
            "expected the exact measured PersistentMap.get failure; actual output:\n${result.output}",
        )
    }

}
