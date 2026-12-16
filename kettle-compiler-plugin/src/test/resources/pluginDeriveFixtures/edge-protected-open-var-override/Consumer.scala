package kettle.consumer.protectedopenvar

import kettle.sample.Base

final class ScalaBase extends Base {
  private var stored = 100
  override protected def level: Int = stored
  override protected def level_=(value: Int): Unit = stored = value * 2
}
