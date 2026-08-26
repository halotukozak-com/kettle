package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * TEMPORARY research spike (07-RESEARCH.md) — NOT part of any plan, to be deleted after research.
 *
 * Dumps the real TASTY AST shape of a hand-written Scala 3 `match` over a sealed hierarchy, reusing
 * `SealedGroundTruthTest`'s own fixture package (`kettle.ref`), so BODY-02's planner has a ground-truth
 * MATCH/CASEDEF/BIND/TYPETEST node sequence to target.
 */
class ResearchMatchShapeDumpTest {
    @Test
    fun `dump match-over-sealed-hierarchy TASTY shape`() {
        val tmp = Files.createTempDirectory("research-match-dump")
        val src =
            "package kettle.ref\n\n" +
                "sealed trait Shape\n" +
                "case class Circle(radius: Double) extends Shape\n" +
                "case class Square(side: Double) extends Shape\n\n" +
                "object Describer {\n" +
                "  def describe(s: Shape): String = s match {\n" +
                "    case Circle(r) => \"circle:\" + r\n" +
                "    case Square(side) => \"square:\" + side\n" +
                "  }\n" +
                "}\n"
        val out = Files.createTempDirectory(tmp, "out")
        val result = ScalaOracle.compile(mapOf("Shapes.scala" to src), out)
        println("RESEARCH: compile success=${result.success} output=${result.output}")
        check(result.success) { "fixture failed to compile:\n${result.output}" }

        val tastyFile: Path = out.resolve("kettle/ref/Describer.tasty")
        check(Files.exists(tastyFile)) { "no tasty at $tastyFile; found: " + Files.walk(out).toList() }
        val bytes = Files.readAllBytes(tastyFile)
        val layout = TastyDump.parse(bytes)
        val asts = layout.section("ASTs") ?: error("no ASTs section")
        println("RESEARCH: Describer.tasty node tree:")
        println(AstDecoder.render(asts.bytes, layout.names))
    }
}
