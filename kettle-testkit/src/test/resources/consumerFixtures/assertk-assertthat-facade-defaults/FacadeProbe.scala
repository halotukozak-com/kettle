package kettle.consumer.assertk

import assertk.assertThat
import assertk.assertions.isEqualTo

object FacadeProbe:
  def run: String =
    assertThat(3).isEqualTo(3)
    val failed =
      try
        assertThat(3).isEqualTo(4)
        false
      catch case _: AssertionError => true
    s"ok|$failed"
