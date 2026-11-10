package kettle.consumer

import kettle.sample.AExt.*
import kettle.sample.BExt.*

object E {
  def one(a: kettle.sample.A): Int = a.show()
  def two(b: kettle.sample.B): Int = b.show()
}
