package kettle.consumer.ctors

object FoldedUse:
  def run: String =
    List(
      new kettle.sample.Folded(1).render(),
      new kettle.sample.Folded(1, 2).render()
    ).mkString("|")
