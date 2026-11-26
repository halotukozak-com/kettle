package kettle.consumer

import kettle.sample.{Color, shade}

object UseShade {
  def run: String = shade[String]("x", Color.GREEN)
}
