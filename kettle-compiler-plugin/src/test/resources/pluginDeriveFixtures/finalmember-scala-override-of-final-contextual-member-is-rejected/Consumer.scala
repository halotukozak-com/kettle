package kettle.consumer.finalmember

import kettle.sample.*

final class ScalaSub extends Base {
  override def read(using scope: Scope)(): Int = 100
}
