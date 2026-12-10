package kettle.consumer.uconst

import kettle.uconst.*

object Consumer {
  def run: String = s"${Flags.SHIFT.toString}|${Flags.CTRL.toString}"
}
