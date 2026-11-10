package kettle.consumer

import kettle.sample.BoxExt.*
import kettle.sample.MoneyExt.*

object C {
  def a(b: kettle.sample.Box): Int = b.describe()
  def m(x: kettle.sample.Money): Int = x.describe()
}
