package kettle.consumer.shapefive

import kettle.shapefive.*
import kettle.shapefive.lib.*

object Consumer:
  def run: String =
    List(
      isSolo(theSolo), isSolo(soloOf(Solo)), greetWith(new Echo(Solo)), greetWith(viaFactory),
      describe(Level.Low), describe(new Level.High(2)), levelName(Level.Low), entry(4).id
    ).mkString("|")
