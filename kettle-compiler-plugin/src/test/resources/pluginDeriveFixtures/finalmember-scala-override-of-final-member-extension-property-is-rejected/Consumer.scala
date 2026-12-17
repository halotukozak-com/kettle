package kettle.consumer.finalmember

import kettle.sample.*

final class ScalaSub extends Base {
  extension (receiver: Int)
    @scala.annotation.targetName("getTwice")
    override def twice: Int = 100
}
