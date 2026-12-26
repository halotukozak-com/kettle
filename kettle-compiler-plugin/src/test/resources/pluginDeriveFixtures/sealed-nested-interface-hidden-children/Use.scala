package kettle.consumer

import kettle.sample.{Builder, Builders}

object Use {
  def label(b: Builder.WithDate): String = b match {
    case _: Builder.WithAll => "all"
    case _ => "other"
  }

  def run: String = Builders.dated().day() + "," + label(Builders.dated())
}
