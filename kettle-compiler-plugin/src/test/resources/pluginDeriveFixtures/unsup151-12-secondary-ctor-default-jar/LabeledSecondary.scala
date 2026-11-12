package kettle.consumer.ctors

object LabeledSecondary:
  def run: String =
    List(
      new kettle.sample.Labeled("x", 2).render(),
      new kettle.sample.Labeled("x", true).render(),
      new kettle.sample.Labeled("x", 5, true).render(),
      new kettle.sample.Labeled("x", 5, false).render()
    ).mkString("|")
