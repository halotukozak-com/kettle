package halotukozak.kettle.testkit

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.DerivedSurfaceScalac.MemberKind
import halotukozak.kettle.testkit.DerivedSurfaceScalac.MemberResult
import halotukozak.kettle.testkit.DerivedSurfaceScalac.ReferenceForm
import halotukozak.kettle.testkit.DerivedSurfaceScalac.SurfaceMember
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DerivedSurfaceScalacTest {
    private val fixtureJar: Path = Path.of(System.getProperty("kettle.surfaceFixture.jar").shouldNotBeNull())

    private fun derive(tmp: Path): Path = DerivedJarAssembler
        .assemble(
            plainJar = fixtureJar,
            classpath = [ConsumerJarOracle.kotlinStdlibJar],
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("surface-derived.jar"),
        ).jar

    private val classpath: List<Path> get() = [ConsumerJarOracle.kotlinStdlibJar]

    @Test
    fun `an error block is parsed into file, line, code, title and first message line`() {
        val output = """
            -- [E008] Not Found Error: /tmp/src/Surface0.scala:3:25 -----------------------
            3 |val r2 = kettle.surface.nothing
              |         ^^^^^^^^^^^^^^^^^^^^^^
              |         value nothing is not a member of kettle.surface
            -- [E178] Type Error: /tmp/src/Surface0.scala:7:9 ------------------------------
            7 |val r6 = kettle.surface.shout
              |         ^^^^^^^^^^^^^^^^^^^^
              |         missing argument list for method shout in package kettle.surface
              |
              |           def shout(self: String)(): String
            2 errors found
        """.trimIndent()

        val errors = DerivedSurfaceScalac.parseErrorBlocks(output)

        errors.map { it.line } shouldContainExactly [3, 7]
        errors.map { it.cause } shouldContainExactly ["E008 Not Found Error", "E178 Type Error"]
        errors[0].file shouldEqual "/tmp/src/Surface0.scala"
        errors[0].message shouldEqual "value nothing is not a member of kettle.surface"
        errors[1].message shouldEqual "missing argument list for method shout in package kettle.surface"
    }

    @Test
    fun `a block without an error code keeps the title as the cause`() {
        val output = """
            -- Error: /tmp/src/Surface0.scala:5:1 ------------------------------------------
            5 |val r4 = broken
              |^^^^^^^^^^^^^^
              |Some message
        """.trimIndent()

        DerivedSurfaceScalac.parseErrorBlocks(output).map { it.cause } shouldContainExactly ["Error"]
    }

    @Test
    fun `output without any error block parses to no errors`() {
        DerivedSurfaceScalac.parseErrorBlocks("Exception in thread main: boom\n\tat x.y.Z").shouldBeEmpty()
    }

    @Test
    fun `errors are attributed to the member on their line and unmapped lines stay unattributed`() {
        val errors = DerivedSurfaceScalac.parseErrorBlocks(
            """
            -- [E008] Not Found Error: /tmp/src/Surface0.scala:3:25 -----------------------
            3 |val r2 = kettle.surface.nothing
              |         ^^^^
              |         value nothing is not a member of kettle.surface
            -- [E008] Not Found Error: /tmp/src/Surface0.scala:40:1 ------------------------
            40 |val r9 = x
               |^
               |value x is not found
            """.trimIndent(),
        )

        val attribution = DerivedSurfaceScalac.attribute(errors, mapOf(2 to "m1", 3 to "m2"))

        attribution.failed.keys shouldContainExactly ["m2"]
        attribution.failed.getValue("m2").cause shouldEqual "E008 Not Found Error"
        attribution.unattributed shouldHaveSize 1
    }

    @Test
    fun `every public member of the fixture is referenced or reported unreferenced, and the compile is green -Werror`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)
        val members = DerivedSurfaceScalac.listMembers(derived, classpath)
        members.map { it.id } shouldContain "kettle.surface.Box"

        val report = DerivedSurfaceScalac.check(members, [derived] + classpath, tmp.resolve("check"))

        println(report.summary())
        report.failed.forEach { println("FAILED ${it.member} [${it.cause}] ${it.detail.substringBefore(" (/")}") }
        report.unreferenced.forEach { println("UNREF ${it.member}: ${it.reason}") }
        withClue({ "failures: ${report.failed}" }) { report.failed.shouldBeEmpty() }
        report.results shouldHaveSize members.size
        (report.ok.size + report.unreferenced.size + report.failed.size) shouldEqual members.size
        report.ok.map { it.member } shouldContain "kettle.surface.Box"
        report.ok.map { it.member } shouldContain "kettle.surface.Box.get"
        report.ok.map { it.member } shouldContain "kettle.surface.Registry.size"
        report.ok.map { it.member } shouldContain "kettle.surface.Surface\$package.twice"
        report.ok.map { it.member } shouldContain "kettle.surface.Surface\$package.shout"
        report.ok.map { it.member } shouldContain "kettle.surface.Color.RED"
        report.ok.map { it.member } shouldContain "kettle.surface.Greeter.greet"
        report.ok.map { it.member } shouldContain "kettle.surface.Counter.count"
        report.ok.map { it.member } shouldContain "kettle.surface.Surface\$package.answer"
        report.unreferenced.map { it.member } shouldContainExactlyInAnyOrder [
            "kettle.surface.Surface\$package.pick#1",
            "kettle.surface.Surface\$package.pick#2",
            "kettle.surface.Color.<init>",
            "kettle.surface.Greeter.<init>",
            "kettle.surface.Holder.Nested.<init>",
            "kettle.surface.Namespace.Inner.<init>",
            "kettle.smoke.none.Base.<init>",
            "kettle.smoke.none.Gate.<init>",
        ]
        report.unreferenced
            .filter { "pick" in it.member }
            .map { it.reason }
            .distinct() shouldContainExactly
            ["overloaded name: siblings with the same parameter counts"]
    }

    @Test
    fun `one reference to a member that does not exist fails alone with a not-found cause`(
        @TempDir tmp: Path,
    ) {
        val derived = derive(tmp)
        val real = DerivedSurfaceScalac.listMembers(derived, classpath)
        val missing = SurfaceMember(
            id = "kettle.surface.doesNotExist",
            kind = MemberKind.METHOD,
            form = ReferenceForm.Value("kettle.surface.doesNotExist(???)"),
        )

        val report = DerivedSurfaceScalac.check(real + missing, [derived] + classpath, tmp.resolve("check"))

        report.failed.map { it.member } shouldContainExactly ["kettle.surface.doesNotExist"]
        val failure: MemberResult.Failed = report.failed.single()
        failure.cause shouldEqual "E008 Not Found Error"
        failure.detail shouldContain "doesNotExist"
        report.ok shouldHaveSize real.size - report.unreferenced.size
    }

    /**
     * Scala forbids a package-level function and a package of one name in one compilation, so the two halves are
     * compiled apart and joined into one jar, the shape a Kotlin library produces for `fun shadowed` next to a
     * package `shadowed`.
     */
    private fun shadowedJar(tmp: Path): Path {
        val function = ScalaOracle.compile(
            mapOf(
                "Shadow.scala" to "package scratch\n" +
                    "def shadowed(a: String): String = a\n" +
                    "def plain(a: String): String = a\n",
            ),
            tmp.resolve("function-out"),
        )
        val sibling = ScalaOracle.compile(
            mapOf("Inner.scala" to "package scratch.shadowed\nclass Inner\n"),
            tmp.resolve("package-out"),
        )
        withClue({ function.output + sibling.output }) { (function.success && sibling.success) shouldEqual true }
        val jar = tmp.resolve("shadowed.jar")
        ZipOutputStream(Files.newOutputStream(jar)).use { zip ->
            for (root in [function.outDir, sibling.outDir]) {
                Files.walk(root).use { paths ->
                    paths.filter { Files.isRegularFile(it) }.forEach { file ->
                        zip.putNextEntry(ZipEntry(root.relativize(file).joinToString("/")))
                        zip.write(Files.readAllBytes(file))
                        zip.closeEntry()
                    }
                }
            }
        }
        return jar
    }

    @Test
    fun `a function named like a sibling package is referenced through its facade and compiles`(
        @TempDir tmp: Path,
    ) {
        val jar = shadowedJar(tmp)
        val classpath = ScalaOracle.classpathEntries
        val members = DerivedSurfaceScalac.listMembers(jar, classpath)

        val shadowed = members.single { it.id == "scratch.Shadow\$package.shadowed" }
        val plain = members.single { it.id == "scratch.Shadow\$package.plain" }
        shadowed.form shouldEqual ReferenceForm.Value("scratch.Shadow\$package.shadowed(???)")
        plain.form shouldEqual ReferenceForm.Value("scratch.plain(???)")

        val report = DerivedSurfaceScalac.check(members, [jar] + classpath, tmp.resolve("check"))

        withClue({ "failures: ${report.failed}" }) { report.failed.shouldBeEmpty() }
        report.ok.map { it.member } shouldContain "scratch.Shadow\$package.shadowed"
    }
}
