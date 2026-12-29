package kettle.consumer

import kettle.sample.Flagged

object UseKind {
  def run: String =
    s"${Flagged.ON.kind(1)},${Flagged.OFF.kind("a")},${Flagged.ON.accepts[String]("a")},${Flagged.OFF.accepts[String](Integer.valueOf(1))},${Flagged.ON.f()}${Flagged.OFF.f()}"
}
