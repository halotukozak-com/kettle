package kettle.consumer.gvcabstractprop

import kettle.sample.{Box, KotlinNamed, KotlinSource, Named, Source, box, drive}

final class ScalaSource extends Source {
  override val b: Box[String] = box("scala")
}

final class ScalaNamed extends Named {
  override val label: Box[String] = box("scala-named")
}

object Consumer {
  def run: String =
    List(
      new KotlinSource().b.v,
      new KotlinNamed().label.v,
      new ScalaSource().b.v,
      new ScalaNamed().label.v,
      new ScalaSource().read(),
      drive(new KotlinSource(), new ScalaNamed()),
      drive(new ScalaSource(), new KotlinNamed())
    ).mkString("|")
}
