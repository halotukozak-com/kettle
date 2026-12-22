package kettle.consumer

import kettle.sample.{Labelled, Percent, UserName, describe}

object Consumer:
  private def refusal(construct: => Any): String =
    try
      construct
      "accepted"
    catch case e: IllegalArgumentException => e.getMessage

  def run: String =
    List(
      describe(Percent(40), UserName("ann")),
      Labelled("x").label,
      refusal(Percent(101)),
      refusal(UserName(" ")),
      refusal(Labelled("")),
    ).mkString("|")
