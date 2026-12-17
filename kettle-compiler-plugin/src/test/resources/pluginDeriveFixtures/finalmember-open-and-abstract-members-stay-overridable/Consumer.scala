package kettle.consumer.finalmember

import kettle.sample.*

final class ScalaSub extends Base {
  @scala.annotation.targetName("getTag")
  override val tag: String = "scala"
  override def greet(): String = "hello"
  override val size: Int = 10
  override def read(): Int = 30
  override def add(a: Int, b: Int): Int = 40
  extension (receiver: Int)
    @scala.annotation.targetName("getTwice")
    override def twice: Int = 50
  extension (receiver: Int)
    @scala.annotation.targetName("getThrice")
    override def thrice: Int = 60
}

object Consumer {
  def run: String = new ScalaSub().summary()
}
