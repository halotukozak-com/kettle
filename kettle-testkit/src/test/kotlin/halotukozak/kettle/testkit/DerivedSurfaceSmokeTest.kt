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
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldEndWith
import io.kotest.matchers.string.shouldStartWith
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
            "kettle.smoke.exits",
            "kettle.smoke.facade",
            "kettle.smoke.generic",
            "kettle.smoke.lambda",
            "kettle.smoke.linkage",
            "kettle.smoke.none",
            "kettle.smoke.objects",
            "kettle.smoke.props",
            "kettle.smoke.throwing",
            "kettle.smoke.widened",
            "kettle.surface",
        ]
        representatives.getValue("kettle.smoke.facade").shouldNotBeNull().let {
            it.tier shouldEqual Tier.FACADE_FUNCTION
            it.id shouldEndWith ".addInts"
        }
        representatives.getValue("kettle.smoke.objects").shouldNotBeNull().let {
            it.tier shouldEqual Tier.OBJECT_FUNCTION
            it.id shouldEndWith "Tools.label"
        }
        representatives.getValue("kettle.smoke.classes").shouldNotBeNull().let {
            it.tier shouldEqual Tier.CONSTRUCTOR
            it.id shouldEndWith "Ledger"
        }
        representatives.getValue("kettle.smoke.lambda").shouldNotBeNull().tier shouldEqual Tier.FACADE_FUNCTION
        representatives.getValue("kettle.smoke.none").shouldBeNull()
    }

    @Test
    fun `one outcome per package and a throwing library member is threw, not a runtime failure`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)

        val report = DerivedSurfaceSmoke.run(derived, classpath, tmp.resolve("smoke"), sideEffectPackages = exiting)

        println(report.summary())
        report.results.map { it.pkg } shouldContainExactly [
            "kettle.smoke.classes",
            "kettle.smoke.exits",
            "kettle.smoke.facade",
            "kettle.smoke.generic",
            "kettle.smoke.lambda",
            "kettle.smoke.linkage",
            "kettle.smoke.none",
            "kettle.smoke.objects",
            "kettle.smoke.props",
            "kettle.smoke.throwing",
            "kettle.smoke.widened",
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
        byPackage.getValue("kettle.smoke.widened") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.generic") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.props") shouldEqual Outcome.Ok
        byPackage.getValue("kettle.smoke.exits") shouldEqual Outcome.Exited(3)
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
            sideEffectPackages = exiting,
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
            survey = withRepresentative(derived, broken),
            sideEffectPackages = exiting,
        )

        val facade = report.results.single { it.pkg == "kettle.smoke.facade" }.outcome
        (facade as Outcome.CompileFailed).cause shouldEqual "E008 Not Found Error"
        report.scalacFailures.map { it.pkg } shouldContainExactly ["kettle.smoke.facade"]
        report.results.filter { it.outcome == Outcome.Ok }.map { it.pkg } shouldContainExactly [
            "kettle.smoke.classes",
            "kettle.smoke.generic",
            "kettle.smoke.lambda",
            "kettle.smoke.linkage",
            "kettle.smoke.objects",
            "kettle.smoke.props",
            "kettle.smoke.widened",
            "kettle.surface",
        ]
    }

    @Test
    fun `a candidate that needs a widening ranks below an exact one and is marked widened`(
        @TempDir tmp: Path,
    ) {
        val representatives = DerivedSurfaceSmoke.representatives(derive(tmp), classpath)

        representatives.getValue("kettle.smoke.generic").shouldNotBeNull().let {
            it.id shouldEndWith ".identity"
            it.widened shouldEqual true
            it.call shouldEqual "kettle.smoke.generic.identity[Any](new Object())"
        }
        representatives.getValue("kettle.smoke.widened").shouldNotBeNull().let {
            it.id shouldEndWith ".countOf"
            it.widened shouldEqual true
            it.call shouldEqual "kettle.smoke.widened.countOf(new kettle.surface.Counter())"
        }
        representatives.getValue("kettle.smoke.facade").shouldNotBeNull().widened shouldEqual false
        DerivedSurfaceSmoke
            .select(
                listOf(
                    Candidate("p", Tier.FACADE_FUNCTION, "p.a", "p.a(new Object())", widened = true),
                    Candidate("p", Tier.CONSTRUCTOR, "p.B", "new p.B()"),
                ),
            ).getValue("p")
            .id shouldEqual "p.B"
    }

    @Test
    fun `a package with only properties is represented by a property read`(
        @TempDir tmp: Path,
    ) {
        val representative = DerivedSurfaceSmoke.representatives(derive(tmp), classpath).getValue("kettle.smoke.props")

        representative.shouldNotBeNull().let {
            it.tier shouldEqual Tier.PROPERTY
            it.id shouldEndWith ".label"
            it.call shouldEqual "kettle.smoke.props.label"
            it.widened shouldEqual false
        }
    }

    @Test
    fun `a widened candidate that does not compile leaves the package without a candidate and says so`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)
        val widenedBroken = Candidate(
            "kettle.smoke.facade",
            Tier.FACADE_FUNCTION,
            "kettle.smoke.facade.nothing",
            "kettle.smoke.facade.doesNotExist(new Object())",
            widened = true,
        )

        val report = DerivedSurfaceSmoke.run(
            derivedJar = derived,
            classpath = classpath,
            workDir = tmp.resolve("smoke"),
            survey = withRepresentative(derived, widenedBroken),
            sideEffectPackages = exiting,
        )

        report.results.single { it.pkg == "kettle.smoke.facade" }.outcome shouldEqual Outcome.NoCandidate
        report.noCandidateReasons.getValue("kettle.smoke.facade") shouldStartWith "widened-candidate-did-not-compile:"
        report.scalacFailures shouldHaveSize 0
    }

    @Test
    fun `a package with nothing instantiable has no candidate and the reason names what blocked it`(
        @TempDir tmp: Path,
    ) {
        val survey = DerivedSurfaceSmoke.survey(derive(tmp), classpath)

        survey.representatives.getValue("kettle.smoke.none").shouldBeNull()
        val reason = survey.noCandidateReasons.getValue("kettle.smoke.none")
        reason shouldContain "param-type-outside-table:interface-or-abstract:kettle.smoke.none.Gate"
        reason shouldContain "abstract-class-only"
        reason shouldContain "interface-or-trait-only"
        survey.noCandidateReasons.keys shouldContainExactly ["kettle.smoke.none"]
    }

    @Test
    fun `a package that ends the process is called in a child JVM and the exit is reported`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)

        val report = DerivedSurfaceSmoke.run(derived, classpath, tmp.resolve("smoke"), sideEffectPackages = exiting)

        report.results.single { it.pkg == "kettle.smoke.exits" }.outcome shouldEqual Outcome.Exited(3)
        report.results.single { it.pkg == "kettle.smoke.facade" }.outcome shouldEqual Outcome.Ok
        report.runtimeFailures shouldHaveSize 0
    }

    @Test
    fun `a side-effect package that returns normally reports the call outcome from the child JVM`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)

        val report = DerivedSurfaceSmoke.run(
            derived,
            classpath,
            tmp.resolve("smoke"),
            sideEffectPackages = exiting + "kettle.smoke.facade" + "kettle.smoke.throwing",
        )

        report.results.single { it.pkg == "kettle.smoke.facade" }.outcome shouldEqual Outcome.Ok
        report.results.single { it.pkg == "kettle.smoke.throwing" }.outcome shouldEqual
            Outcome.Threw("java.lang.IllegalStateException")
    }

    @Test
    fun `a jar whose only representatives are side-effect packages runs nothing in process`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)
        val onlyExits = DerivedSurfaceSmoke.Survey(
            DerivedSurfaceSmoke.representatives(derived, classpath).filterKeys { it == "kettle.smoke.exits" },
        )

        val report = DerivedSurfaceSmoke.run(
            derived,
            classpath,
            tmp.resolve("smoke"),
            survey = onlyExits,
            sideEffectPackages = exiting,
        )

        report.results.map { it.pkg to it.outcome } shouldContainExactly [("kettle.smoke.exits" to Outcome.Exited(3))]
    }

    @Test
    fun `the default side-effect packages are the suspendapp packages`() {
        DerivedSurfaceSmoke.DEFAULT_SIDE_EFFECT_PACKAGES shouldContainExactly
            setOf("arrow.continuations", "arrow.continuations.ktor")
    }

    private val exiting: Set<String> = setOf("kettle.smoke.exits")

    private fun withRepresentative(derived: Path, candidate: Candidate): DerivedSurfaceSmoke.Survey {
        val survey = DerivedSurfaceSmoke.survey(derived, classpath)
        return DerivedSurfaceSmoke
            .Survey(survey.representatives + (candidate.pkg to candidate), survey.noCandidateReasons)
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
