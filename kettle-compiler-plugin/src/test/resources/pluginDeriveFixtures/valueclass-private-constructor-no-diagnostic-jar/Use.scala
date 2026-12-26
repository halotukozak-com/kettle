package kettle.consumer

import kettle.sample.Mode

object Use {
  def run: String =
    val both = Mode.READ + Mode.WRITE
    s"${both.contains(Mode.READ)},${Mode.READ.contains(both)}"
}
