package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `io.insert-koin:koin-core-jvm:4.2.2` jar is derived through the real production
 * [DerivedJarAssembler] (headline jar only; the three Touchlab `stately-*-jvm:2.1.0` siblings are
 * classpath-only and never independently derived). The non-reified startup/retrieval surface --
 * `GlobalContext.startKoin`/`.get`/`.stopKoin` (a real Kotlin `object`, the companion/module-facade floor
 * item) plus `Koin.get`'s `KClass`-taking overload -- is exercised from a real Scala 3 consumer.
 * koin-core's registration DSL (`single<T>{}`/`factory<T>{}`) has no non-reified public twin, so a
 * plain-kotlinc glue fixture (`kettle.koinglue.KoinGlue`) builds the one real
 * [org.koin.core.module.Module] under test via that real, reified DSL -- never derived, never Kettle.
 * Every one of koin-core's seven reified-generics-only call sites (`KoinComponent.get`/`.inject`,
 * `Scope.get`/`.getOrNull`/`.inject` [no-KClass overloads], `Module.single`, `Module.factory`) is attempted
 * and pinned by exact declaration name against Kettle's permanent `REIFIED_TYPE_PARAMETER` boundary.
 *
 * `org.koin.java.KoinJavaComponent` -- the template's originally-locked smoke-test entry point -- is a real
 * Kotlin `object` whose `get`/`getOrNull`/`inject`/`injectOrNull`/`getKoin` members are compiled
 * STATIC-ONLY (confirmed via `javap -p`: zero instance-dispatchable forms exist), while Kettle's
 * object-member runtime backing always expects an instance-dispatchable form. This is a genuinely new,
 * previously-unknown gap (beyond the seven already-known reified refusals), isolated and pinned in its own
 * test below rather than fixed, per this milestone's scope override.
 */
class KoinCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.koinCoreJvm.files")
            ?: error("kettle.koinCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "koin-core-jvm-4.2.2.jar" }
        ?: error("expected exactly one koin-core-jvm-4.2.2.jar (exact filename) in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.koinModuleFixture.jar")
            ?: error("kettle.koinModuleFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs. The fixture jar is never passed to [DerivedJarAssembler.assemble] -- it is a
     *  classpath-only sibling for the Scala consumer's own [kettle.koinglue.Greeter] module. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("koin-core-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[KoinCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[KoinCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KoinCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KoinCoreRealLibraryConsumerProofTest] fixture jar: $fixtureJar")
                appendLine("[KoinCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KoinCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KoinCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KoinCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KoinCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    /**
     * [ConsumerJarOracle.run]'s own `kotlinStdlibJar` (derived by inspecting `kotlin.Unit`'s own code
     * source at THIS JVM's runtime) resolves, inside `kettle-testkit`'s own test JVM specifically, to
     * `kettle-runtime`'s DERIVED `kotlin-stdlib-derived.jar` rather than the real published
     * `kotlin-stdlib` jar -- `kettle-testkit:test`'s own project dependency on `kettle-runtime` shadows it.
     * Measured directly: that derived jar's own `kotlin.collections.ArrayDeque`/`AbstractMutableList` pair
     * is internally inconsistent (`ArrayDeque` overrides a method the derivation marked `final` on
     * `AbstractMutableList`), and koin-core's `Scope` class is the first real-library call path in this
     * whole sweep milestone to actually touch that pair at runtime (via
     * `ThreadLocal<ArrayDeque<ParametersHolder>>`), surfacing a real, previously-unknown, pre-existing
     * `kettle-testkit` test-infrastructure gap unrelated to koin-core's own derivation. Per the milestone's
     * scope override this is disclosed, not fixed: this helper works around it, IN THIS TEST FILE ONLY, by
     * selecting the real `kotlin-stdlib` jar already resolved onto `koinCoreProbe`'s own classpath (never
     * touching [ConsumerJarOracle] itself) and calling [ScalaOracle.invokeObjectMethod] directly with it
     * ordered ahead of every other jar.
     */
    private fun runReal(derived: DerivedJarAssembler.DerivedJar, outDir: Path, objectFqn: String, methodName: String): Any? {
        val stdlibJarShape = Regex("^kotlin-stdlib-[0-9]+\\.[0-9]+\\.[0-9]+\\.jar$")
        val realStdlib = siblings.single { stdlibJarShape.matches(it.fileName.toString()) }
        return ScalaOracle.invokeObjectMethod(
            listOf(outDir, derived.jar, realStdlib) + siblings.filterNot { it == realStdlib } + listOf(fixtureJar),
            objectFqn,
            methodName,
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives, its non-reified startup surface is unskipped, and all seven reified registrations and retrievals are refused by exact name`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOIN-CORE-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOIN-CORE-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }

        // requiredWorking: the companion/module-facade entry point this plan actually exercises in Task 3
        // (GlobalContext, a real Kotlin object with a genuine instance-dispatchable form, confirmed working
        // by real -Werror compile + JVM execution below) plus KoinApplication.modules. Neither name appears
        // anywhere in the skip/diagnostic/mapperUnsupported channels.
        val requiredWorkingOwners = listOf("GlobalContext", "KoinApplication")
        assertTrue(
            d.skipped.none { s -> requiredWorkingOwners.any { s.contains(it) } },
            "a skip entry mentions GlobalContext/KoinApplication: ${d.skipped}",
        )
        assertTrue(
            d.mapperUnsupported.none { u -> requiredWorkingOwners.any { u.declarationName.contains(it) } },
            "a mapperUnsupported entry mentions GlobalContext/KoinApplication: $mapperUnsupportedText",
        )
        assertTrue(
            d.frontEndDiagnostics.none { diag ->
                // Exact subject match only -- a substring check would false-positive on unrelated
                // classes sharing a word fragment (e.g. org/koin/core/module/KoinApplicationDslMarker, a
                // DSL marker annotation, not the real KoinApplication class/modules member).
                diag.subject == "org/koin/core/context/GlobalContext" || diag.subject == "org/koin/core/KoinApplication"
            },
            "a frontEndDiagnostics entry names GlobalContext/KoinApplication exactly: ${d.frontEndDiagnostics}",
        )

        // Koin.get(KClass,...) and Scope.get(KClass,...) (the real, working, non-reified overloads Task 3
        // also calls) are DELIBERATELY NOT asserted absent from mapperUnsupported here: the report's own
        // declaration-name format ("$ownerFullName.$name", no parameter list) cannot distinguish these
        // overloads from their reified no-KClass siblings sharing the IDENTICAL owner.member name
        // ("org.koin.core.Koin.get" / "org.koin.core.scope.Scope.get") -- both the reified sibling's own
        // mapperUnsupported entry (asserted present below, as one of the seven) and the real working
        // KClass-taking overload are real, measured facts, but this report format alone cannot tell them
        // apart by string matching. Task 3's own real -Werror compile + JVM execution of the exact
        // KClass-taking spelling is the authoritative confirmation instead, per this plan's own stated
        // methodology -- asserting "absent from mapperUnsupported" here would be a false precision.

        // The seven already-known, expected reified refusals this plan's own objective names precisely --
        // measured once via an exploratory run against this exact report, cited verbatim here.
        val expectedReifiedRefusals = listOf(
            "KoinComponent.get",
            "KoinComponent.inject",
            "org.koin.core.scope.Scope.get",
            "org.koin.core.scope.Scope.getOrNull",
            "org.koin.core.scope.Scope.inject",
            "org.koin.core.module.Module.single",
            "org.koin.core.module.Module.factory",
        )
        val confirmedRefusals = expectedReifiedRefusals.filter { name ->
            d.mapperUnsupported.any { it.declarationName == name && it.construct == UnsupportedConstruct.REIFIED_TYPE_PARAMETER }
        }
        println("KOIN-CORE-REIFIED-REFUSALS-CONFIRMED: ${confirmedRefusals.size} of 7")
        assertEquals(
            7,
            confirmedRefusals.size,
            "expected all seven reified refusals confirmed by exact name; got: $confirmedRefusals (wanted: $expectedReifiedRefusals)",
        )

        // A genuinely NEW, UNEXPECTED gap (beyond the seven already-known reified refusals): KoinJavaComponent's
        // own members are compiled static-only (javap -p: zero instance-dispatchable forms), so Kettle's
        // object-member runtime backing -- which always expects instance dispatch -- cannot wire a working
        // forwarder for ANY of its members, at ANY arity. The report's own skip channel already flags this;
        // the dedicated test below confirms it is genuinely broken at real runtime, not merely reported.
        val koinJavaComponentSkips = d.skipped.count { it.contains("KoinJavaComponent") }
        println("KOIN-CORE-KOINJAVACOMPONENT-SKIPPED (unexpected, not among the seven): $koinJavaComponentSkips")
        assertTrue(koinJavaComponentSkips > 0, "expected KoinJavaComponent's static-only members to be flagged in d.skipped: ${d.skipped}")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `UNEXPECTED GAP -- KoinJavaComponent's object members are compiled static-only, so a real retrieval call throws NoSuchMethodError`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.koin.gap
            import org.koin.java.KoinJavaComponent
            import kettle.koinglue.Greeter
            object KoinJavaComponentGapProbe:
              def run: String = KoinJavaComponent.get(classOf[Greeter]).toString
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("KoinJavaComponentGapProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[KoinCoreRealLibraryConsumerProofTest] gap probe compile result.success=${result.success}")
        println("[KoinCoreRealLibraryConsumerProofTest] gap probe compiler output:\n${result.output}")
        // The TASTY signature itself is emitted fine (compilation succeeds) -- only the RUNTIME BACKING is
        // broken, confirming this is a runtime (taxonomy 3), not a compile-time, gap.
        assertTrue(result.success, "expected -Werror compile to succeed (the TASTY signature itself is fine)\n\n${result.output}")

        val outcome = runCatching {
            runReal(d, outDir, "kettle.consumer.koin.gap.KoinJavaComponentGapProbe", "run")
        }
        val thrown = outcome.exceptionOrNull()
        println("KOIN-CORE-KOINJAVACOMPONENT-GAP-THROWN: $thrown")
        println("KOIN-CORE-KOINJAVACOMPONENT-GAP-CAUSE: ${thrown?.cause}")
        assertTrue(thrown is InvocationTargetException, "expected an InvocationTargetException wrapping the real runtime failure; got: $thrown")
        val cause = thrown?.cause
        assertTrue(cause is NoSuchMethodError, "expected the real cause to be a NoSuchMethodError; got: $cause")
        assertTrue(
            cause?.message?.contains("KoinJavaComponent\$.get") == true,
            "expected the exact measured NoSuchMethodError naming KoinJavaComponent\$.get; actual message: ${cause?.message}",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the fixture's real reified single-T DSL registers a default binding that GlobalContext plus Koin-get retrieves correctly`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.koin.default
            import org.koin.core.context.GlobalContext
            import kettle.koinglue.{Greeter, KoinGlueKt}
            object DefaultProbe:
              def run: String =
                GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
                  a.modules(KoinGlueKt.buildGreeterModule())
                  ()
                })
                try
                  val koin = GlobalContext.get()
                  val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Greeter])
                  val g: Greeter = koin.get(kClass, null, null)
                  g.getMessage
                finally
                  GlobalContext.stopKoin()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("DefaultProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[KoinCoreRealLibraryConsumerProofTest] DefaultProbe compile result.success=${result.success}")
        println("[KoinCoreRealLibraryConsumerProofTest] DefaultProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = runReal(d, outDir, "kettle.consumer.koin.default.DefaultProbe", "run")
        println("KOIN-CORE-E2E-1: $value")
        assertEquals("hello from koin", value, "the fixture's default (unqualified) Greeter binding")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Koin-get's KClass overload retrieves a qualifier-scoped binding from the same fixture Module`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.koin.qualifier
            import org.koin.core.context.GlobalContext
            import org.koin.core.qualifier.QualifierKt
            import kettle.koinglue.{Greeter, KoinGlueKt}
            object QualifierProbe:
              def run: String =
                GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
                  a.modules(KoinGlueKt.buildGreeterModule())
                  ()
                })
                try
                  val koin = GlobalContext.get()
                  val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Greeter])
                  val g: Greeter = koin.get(kClass, QualifierKt.named("alt"), null)
                  g.getMessage
                finally
                  GlobalContext.stopKoin()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("QualifierProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[KoinCoreRealLibraryConsumerProofTest] QualifierProbe compile result.success=${result.success}")
        println("[KoinCoreRealLibraryConsumerProofTest] QualifierProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = runReal(d, outDir, "kettle.consumer.koin.qualifier.QualifierProbe", "run")
        println("KOIN-CORE-E2E-2: $value")
        assertEquals("alt hello", value, "the fixture's named(\"alt\")-qualified Greeter binding")
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Koin-get's own JvmOverloads-defaulted qualifier and parameters arity resolves to the same default binding as the fully-explicit-arguments overload`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.koin.omitdefault
            import org.koin.core.context.GlobalContext
            import kettle.koinglue.{Greeter, KoinGlueKt}
            object OmitDefaultProbe:
              def run: String =
                GlobalContext.startKoin((a: org.koin.core.KoinApplication) => {
                  a.modules(KoinGlueKt.buildGreeterModule())
                  ()
                })
                try
                  val koin = GlobalContext.get()
                  val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[Greeter])
                  val shortest: Greeter = koin.get(kClass)
                  val explicit: Greeter = koin.get(kClass, null, null)
                  shortest.getMessage + "|" + (shortest == explicit).toString
                finally
                  GlobalContext.stopKoin()
        """.trimIndent()
        val outDir = tmp.resolve("out")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("OmitDefaultProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings + listOf(fixtureJar),
        )
        println("[KoinCoreRealLibraryConsumerProofTest] OmitDefaultProbe compile result.success=${result.success}")
        println("[KoinCoreRealLibraryConsumerProofTest] OmitDefaultProbe compiler output:\n${result.output}")
        assertTrue(result.success, "expected -Werror compile to succeed\n\n${result.output}")

        val value = runReal(d, outDir, "kettle.consumer.koin.omitdefault.OmitDefaultProbe", "run")
        println("KOIN-CORE-E2E-3: $value")
        val parts = (value as String).split("|")
        assertEquals(2, parts.size, "expected 2 pipe-joined segments: $value")
        assertEquals("hello from koin", parts[0], "omit-default retrieval resolves the default binding")
        assertEquals("true", parts[1], "data-class structural equality against the fully-explicit-arguments overload")
    }
}
