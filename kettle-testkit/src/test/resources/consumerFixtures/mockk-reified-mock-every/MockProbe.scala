package kettle.consumer.mockk

import io.mockk.*

object MockProbe:
  private def noInterfaces[A]: A =
    java.lang.reflect.Array.newInstance(classOf[kotlin.reflect.KClass[?]], 0).asInstanceOf[A]

  def run: String =
    val list = mockk[java.util.List[String]](noInterfaces)
    every(_ => list.size()).returns(3)
    list.size().toString
