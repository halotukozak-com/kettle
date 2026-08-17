package dev.kettle.testkit

/**
 * Hand-written Scala 3 sources used as stand-ins for Kettle-emitted TASTY until the real emitter
 * exists (Phase 2+). Compiled in-process by [ScalaOracle].
 */
object ScalaFixtures {
    const val PLACEHOLDER_FILE_NAME: String = "Placeholder.scala"
    const val PLACEHOLDER_CLASS: String = "kettle.fixture.Placeholder"
    const val MARKER_CLASS: String = "kettle.fixture.Marker"
    const val MARKER_A_CLASS: String = "kettle.fixture.MarkerA"

    /** Relative path of the .tasty file dotc produces for [PLACEHOLDER_CLASS]. */
    const val PLACEHOLDER_TASTY_PATH: String = "kettle/fixture/Placeholder.tasty"

    /** Relative path of the .class file dotc produces for [PLACEHOLDER_CLASS]. */
    const val PLACEHOLDER_CLASS_PATH: String = "kettle/fixture/Placeholder.class"

    val PLACEHOLDER_SOURCE: String =
        """
        package kettle.fixture

        final case class Placeholder(label: String, count: Int) {
          def describe: String = label + ":" + count.toString
        }

        object Placeholder {
          val Default: Placeholder = Placeholder("kettle", 42)
        }

        sealed trait Marker
        final case class MarkerA(value: Int) extends Marker
        final case class MarkerB(value: String) extends Marker
        """.trimIndent()

    fun placeholderSources(): Map<String, String> = mapOf(PLACEHOLDER_FILE_NAME to PLACEHOLDER_SOURCE)
}
