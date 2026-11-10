package kettle.consumer

import kettle.sample.BoxExt.*
import kettle.sample.MoneyExt.*

object D {
  def bad(b: kettle.sample.Box): String = b.describe()
}
