package halotukozak.kettle.testkit

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceSmoke.Candidate
import halotukozak.kettle.testkit.DerivedSurfaceSmoke.Outcome
import halotukozak.kettle.testkit.DerivedSurfaceSmoke.ParamType
import halotukozak.kettle.testkit.DerivedSurfaceSmoke.Tier
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldEndWith
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream

class DerivedSurfaceSmokeTest {
    private val fixtureJar: Path = Path.of(System.getProperty("kettle.surfaceFixture.jar").shouldNotBeNull())

    private val classpath: List<Path> get() = [ConsumerJarOracle.kotlinStdlibJar]

    private fun derive(tmp: Path): Path = DerivedJarAssembler
        .assemble(
            plainJar = fixtureJar,
            classpath = classpath,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("surface-derived.jar"),
        ).jar

    private fun named(name: String, vararg args: ParamType) = ParamType.Named(name, args.toList())

    @Test
    fun `the synthesis table covers the closed set and nothing else`() {
        DerivedSurfaceSmoke.synthesize(named("scala.Int")) shouldEqual "0"
        DerivedSurfaceSmoke.synthesize(named("scala.Long")) shouldEqual "0L"
        DerivedSurfaceSmoke.synthesize(named("scala.Boolean")) shouldEqual "false"
        DerivedSurfaceSmoke.synthesize(named("java.lang.String")) shouldEqual "\"\""
        DerivedSurfaceSmoke.synthesize(named("scala.Unit")) shouldEqual "()"
        DerivedSurfaceSmoke.synthesize(named("java.util.List")) shouldEqual "java.util.Collections.emptyList()"
        DerivedSurfaceSmoke.synthesize(named("java.util.Set")) shouldEqual "java.util.Collections.emptySet()"
        DerivedSurfaceSmoke.synthesize(named("java.util.Map")) shouldEqual "java.util.Collections.emptyMap()"
        DerivedSurfaceSmoke.synthesize(named("scala.Function0", named("java.lang.String"))) shouldEqual "() => \"\""
        DerivedSurfaceSmoke.synthesize(
            named("scala.Function2", named("scala.Int"), named("scala.Int"), named("scala.Boolean")),
        ) shouldEqual "(_, _) => false"
        DerivedSurfaceSmoke.synthesize(named("kettle.surface.Counter")).shouldBeNull()
        DerivedSurfaceSmoke.synthesize(ParamType.Other).shouldBeNull()
        DerivedSurfaceSmoke
            .synthesize(named("scala.Function1", named("scala.Int"), named("kettle.surface.Counter")))
            .shouldBeNull()
    }

    @Test
    fun `the representative is the first match by tier and then by member id`() {
        val candidates = listOf(
            Candidate("p", Tier.CONSTRUCTOR, "p.Account", "new p.Account()"),
            Candidate("p", Tier.OBJECT_FUNCTION, "p.Tools.z", "p.Tools.z()"),
            Candidate("p", Tier.OBJECT_FUNCTION, "p.Tools.a", "p.Tools.a()"),
            Candidate("q", Tier.CONSTRUCTOR, "q.B", "new q.B()"),
            Candidate("q", Tier.CONSTRUCTOR, "q.A", "new q.A()"),
            Candidate("r", Tier.FACADE_FUNCTION, "r.F\$package.f", "r.f()"),
            Candidate("r", Tier.OBJECT_FUNCTION, "r.Tools.a", "r.Tools.a()"),
        )

        val chosen = DerivedSurfaceSmoke.select(candidates)

        chosen.keys shouldContainExactly ["p", "q", "r"]
        chosen.getValue("p").id shouldEqual "p.Tools.a"
        chosen.getValue("q").id shouldEqual "q.A"
        chosen.getValue("r").id shouldEqual "r.F\$package.f"
    }

    @Test
    fun `fixture packages get their representative or no candidate`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)

        val representatives = DerivedSurfaceSmoke.representatives(derived, classpath)

        representatives.keys.toList() shouldContainExactly [
            "kettle.smoke.classes",
            "kettle.smoke.facade",
            "kettle.smoke.lambda",
            "kettle.smoke.linkage",
            "kettle.smoke.none",
            "kettle.smoke.objects",
            "kettle.smoke.throwing",
            "kettle.surface",
        ]
        representatives.getValue("kettle.smoke.facade")!!.let {
            it.tier shouldEqual Tier.FACADE_FUNCTION
            it.id shouldEndWith ".addInts"
        }
        representatives.getValue("kettle.smoke.objects")!!.let {
            it.tier shouldEqual Tier.OBJECT_FUNCTION
            it.id shouldEndWith "Tools.label"
        }
        representatives.getValue("kettle.smoke.classes")!!.let {
            it.tier shouldEqual Tier.CONSTRUCTOR
            it.id shouldEndWith "Ledger"
        }
        representatives.getValue("kettle.smoke.lambda")!!.tier shouldEqual Tier.FACADE_FUNCTION
        representatives.getValue("kettle.smoke.none").shouldBeNull()
    }

    @Test
    fun `one outcome per package and a throwing library member is threw, not a runtime failure`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)

        val report = DerivedSurfaceSmoke.run(derived, classpath, tmp.resolve("smoke"))

        println(report.summary())
        report.results.map { it.pkg } shouldContainExactly [
            "kettle.smoke.classes",
            "kettle.smoke.facade",
            "kettle.smoke.lambda",
            "kettle.smoke.linkage",
            "kettle.smoke.none",
            "kettle.smoke.objects",
            "kettle.smoke.throwing",
            "kettle.surface",
        ]
        val byPackage = report.results.associate { it.pkg to it.outcome }
        byPackage.getValue("kettle.smoke.facade") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.objects") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.classes") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.lambda") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.linkage") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.surface") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.none") shouldEqual Outcome.NoCandidate
        byPackage.getValue("kettle.smoke.throwing") shouldEqual Outcome.Threw("java.lang.IllegalStateException")
        report.runtimeFailures shouldHaveSize 0
        report.scalacFailures shouldHaveSize 0
    }

    @Test
    fun `a missing class at run time is a linkage failure and counts as a runtime failure`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)
        val withoutHelper = tmp.resolve("without-helper.jar")
        copyJarWithout(derived, withoutHelper) { it.startsWith("kettle/smoke/linkage/Helper") }

        val report = DerivedSurfaceSmoke.run(
            derivedJar = derived,
            classpath = classpath,
            workDir = tmp.resolve("smoke"),
            runtimeClasspath = [withoutHelper] + classpath,
        )

        val linkage = report.results.single { it.pkg == "kettle.smoke.linkage" }.outcome
        (linkage as Outcome.Linkage).errorClass shouldEqual "java.lang.NoClassDefFoundError"
        report.runtimeFailures.map { it.pkg } shouldContainExactly ["kettle.smoke.linkage"]
    }

    @Test
    fun `a caller that does not compile is a scalac failure of that package alone`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)
        val broken =
            Candidate(
                "kettle.smoke.facade",
                Tier.FACADE_FUNCTION,
                "kettle.smoke.facade.nothing",
                "kettle.smoke.facade.doesNotExist(0)",
            )

        val report = DerivedSurfaceSmoke.run(
            derivedJar = derived,
            classpath = classpath,
            workDir = tmp.resolve("smoke"),
            representatives =
                DerivedSurfaceSmoke.representatives(derived, classpath) + ("kettle.smoke.facade" to broken),
        )

        val facade = report.results.single { it.pkg == "kettle.smoke.facade" }.outcome
        (facade as Outcome.CompileFailed).cause shouldEqual "E008 Not Found Error"
        report.scalacFailures.map { it.pkg } shouldContainExactly ["kettle.smoke.facade"]
        report.results.filter { it.outcome == Outcome.Ok }.map { it.pkg } shouldContainExactly [
            "kettle.smoke.classes",
            "kettle.smoke.lambda",
            "kettle.smoke.linkage",
            "kettle.smoke.objects",
            "kettle.surface",
        ]
    }

    private fun copyJarWithout(
        source: Path,
        target: Path,
        exclude: (String) -> Boolean
    ) {
        JarFile(source.toFile()).use { jar ->
            JarOutputStream(target.toFile().outputStream()).use { out ->
                for (entry in jar.entries()) {
                    if (exclude(entry.name)) continue
                    out.putNextEntry(JarEntry(entry.name))
                    jar.getInputStream(entry).use { it.copyTo(out) }
                    out.closeEntry()
                }
            }
        }
    }
}
