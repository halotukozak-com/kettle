package dev.kettle.testkit

/**
 * Hand-written Scala 3 consumer sources for the tier-3 round trip: they are compiled against emitted
 * output (placeholder or real Kettle-generated TASTY) by a real Scala 3 compiler.
 */
object ConsumerFixtures {
    const val CONSUMER_FILE_NAME: String = "Consumer.scala"
    const val CONSUMER_OBJECT: String = "kettle.consumer.Consumer"
    const val CONSUMER_METHOD: String = "run"

    /** Hand-derived from ScalaFixtures.PLACEHOLDER_SOURCE: ("kettle", 42) -> count+1 -> "kettle:43", plus "A7". */
    const val EXPECTED_RESULT: String = "kettle:43|A7"

    /** Exercises copy, a companion value, a derived method, and an exhaustive sealed match. */
    val CONSUMER_SOURCE: String =
        //language=Kotlin
        """
        package kettle.consumer

        import kettle.fixture.{Placeholder, Marker, MarkerA, MarkerB}

        object Consumer {
          def run(): String = {
            val bumped = Placeholder.Default.copy(count = Placeholder.Default.count + 1)
            val marker: Marker = MarkerA(7)
            val described = marker match {
              case MarkerA(value) => "A" + value.toString
              case MarkerB(value) => "B" + value
            }
            bumped.describe + "|" + described
          }
        }
        """.trimIndent()

    /** Missing the MarkerB case: must be rejected under -Werror if sealedness survived emission. */
    val NON_EXHAUSTIVE_SOURCE: String =
        //language=Kotlin
        """
        package kettle.consumer.bad

        import kettle.fixture.{Marker, MarkerA}

        object NonExhaustive {
          def describe(marker: Marker): String = marker match {
            case MarkerA(value) => "A" + value.toString
          }
        }
        """.trimIndent()

    /** Assigns a String-typed member to an Int: must be rejected outright. */
    val TYPE_ERROR_SOURCE: String =
        //language=Kotlin
        """
        package kettle.consumer.bad

        import kettle.fixture.Placeholder

        object TypeError {
          val wrong: Int = Placeholder.Default.label
        }
        """.trimIndent()
}
