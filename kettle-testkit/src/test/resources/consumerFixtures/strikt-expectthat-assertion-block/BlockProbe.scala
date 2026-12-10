package kettle.consumer.strikt

import strikt.api.expectThat
import strikt.assertions.isEqualTo

object BlockProbe:
  def run: String =
    expectThat("kettle", builder => { builder.isEqualTo("kettle"); () })
    "ok"
