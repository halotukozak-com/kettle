package kettle.consumer

import kettle.sample.Mode

object UseMode {
  def run: String = Mode.A.f().toString + "|" + Mode.B.f().toString + "|" + Mode.values.length.toString
}
