package kettle.consumer.mockk

import io.mockk.*

object MockProbe:
  def run: String =
    val list = mockk[java.util.List[String]]()
    every(list.size()).returns(3)
    list.size().toString
