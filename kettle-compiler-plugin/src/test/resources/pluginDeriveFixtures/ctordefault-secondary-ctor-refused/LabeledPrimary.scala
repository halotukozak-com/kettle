package kettle.consumer.ctors

object LabeledPrimary:
  def run: String =
    new kettle.sample.Labeled("x", 2).render()
