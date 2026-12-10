package kettle.consumer.strikt

import strikt.api.expectThat
import strikt.assertions.isEqualTo

object ExpectProbe:
  def run: String =
    expectThat(3).isEqualTo(3)
    val failed =
      try
        expectThat(3).isEqualTo(4)
        false
      catch case _: AssertionError => true
    s"ok|$failed"
