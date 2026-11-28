package kettle.consumer

import kettle.sample.Flagged

object UseKind {
  def run: String = Flagged.ON.kind(1)
}
